package com.seekstars.muselauncher;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 安卓原生系统通知（NotificationManager），与页面 Toast/提示音相互独立。
 *
 * 设计口径：
 * - 待确认走高优先级渠道，任务完成走默认优先级渠道；两者均锁屏可见、带声音与震动。
 * - 每个账号每种类型只保留一条通知（稳定 ID 更新汇总），避免多条请求刷屏。
 * - PendingIntent 只携带 accountId/type/url，不携带 CK、令牌或其它凭据；通知上不放
 *   批准/回复动作，确认仍必须回到 App 内由用户人工点击。
 * - 纯逻辑（ID、去重 key、文本清理、前台抑制判定）不依赖 Android UI，可 JVM 单测。
 */
public final class SystemNotificationHelper {

    public static final String CHANNEL_PENDING = "pending_requests";
    public static final String CHANNEL_COMPLETED = "task_completed";

    public static final String TYPE_PENDING = "pending";
    public static final String TYPE_COMPLETED = "completed";
    public static final String TYPE_TEST = "test";

    public static final String EXTRA_TYPE = "muse_notification_type";
    public static final String EXTRA_ACCOUNT_ID = "muse_notification_account_id";
    public static final String EXTRA_URL = "muse_notification_url";

    static final int MAX_TITLE_CHARS = 64;
    static final int MAX_BODY_CHARS = 180;
    static final long COMPLETED_DEDUPE_MS = 15_000L;

    /** 本进程实际发出过的通知 ID，关闭总开关时可准确取消（不误伤下载等其它通知）。 */
    private static final Set<Integer> issuedNotificationIds =
            Collections.synchronizedSet(new HashSet<>());

    private SystemNotificationHelper() {
    }

    // ---------- 纯逻辑（可单测） ----------

    /**
     * 按账号 + 类型生成稳定通知 ID。账号 id 为本机顺序号；乘数与类型位保证相邻账号、
     * 两种类型互不碰撞，ID 恒为正数。PendingIntent requestCode 复用同一数值。
     */
    public static int notificationId(long accountId, String type) {
        int typeBit = TYPE_COMPLETED.equals(type) ? 1 : TYPE_TEST.equals(type) ? 2 : 0;
        long mixed = (Math.max(0L, accountId) * 31L + typeBit) & 0x0fffffffL;
        return 0x20000000 | (int) mixed;
    }

    public static String pendingKey(long accountId, String requestStableText) {
        return accountId + "|pending|" + sanitize(requestStableText, 512);
    }

    public static String completedKey(long accountId, String chatUrl) {
        String normalized = TaskBoardStore.normalizeChatUrl(chatUrl);
        return accountId + "|completed|" + normalized;
    }

    /** 清理空白并截断通知文本；截断时加省略号，避免把超长页面文本塞进通知。 */
    public static String sanitize(String raw, int maxChars) {
        if (raw == null) return "";
        String cleaned = raw.replaceAll("\\s+", " ").trim();
        int limit = Math.max(1, maxChars);
        if (cleaned.length() <= limit) return cleaned;
        int end = Math.max(0, limit - 1);
        // 不切开代理对，避免通知里出现半个 emoji/生僻字
        if (end > 0 && Character.isHighSurrogate(cleaned.charAt(end - 1))) end--;
        return cleaned.substring(0, end).trim() + "…";
    }

    /**
     * 前台抑制判定：
     * - App 在后台/锁屏：通知；
     * - App 在前台但事件属于其它账号：通知；
     * - App 在前台且正看着同一账号的对应上下文（待确认浮层/当前会话）：不重复打扰；
     * - 同账号但不在对应上下文：通知。
     */
    public static boolean shouldNotify(boolean inBackground, boolean sameAccount,
                                       boolean viewingSameContext) {
        if (inBackground) return true;
        if (!sameAccount) return true;
        return !viewingSameContext;
    }

    public static boolean isNotificationType(String type) {
        return TYPE_PENDING.equals(type) || TYPE_COMPLETED.equals(type) || TYPE_TEST.equals(type);
    }

    // ---------- 渠道与权限 ----------

    public static void ensureChannels(Context context) {
        if (context == null) return;
        NotificationManager manager = notificationManager(context);
        if (manager == null) return;
        try {
            NotificationChannel pending = new NotificationChannel(
                    CHANNEL_PENDING,
                    context.getString(R.string.notification_channel_pending),
                    NotificationManager.IMPORTANCE_HIGH);
            pending.setDescription(context.getString(R.string.notification_channel_pending_desc));
            configureChannel(pending);

            NotificationChannel completed = new NotificationChannel(
                    CHANNEL_COMPLETED,
                    context.getString(R.string.notification_channel_completed),
                    NotificationManager.IMPORTANCE_DEFAULT);
            completed.setDescription(context.getString(R.string.notification_channel_completed_desc));
            configureChannel(completed);

            manager.createNotificationChannel(pending);
            manager.createNotificationChannel(completed);
        } catch (Exception ignored) {
            // 渠道创建失败不阻塞主流程；后续 notify 会再尝试并静默降级
        }
    }

    private static void configureChannel(NotificationChannel channel) {
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0L, 200L, 120L, 200L});
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (sound != null) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            channel.setSound(sound, attrs);
        }
    }

    /** 当前是否真的能发出系统通知（权限 + App 总开关 + 渠道未被用户关闭）。 */
    public static boolean canPost(Context context, String type) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager manager = notificationManager(context);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        ensureChannels(context);
        NotificationChannel channel = manager.getNotificationChannel(channelFor(type));
        return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    private static String channelFor(String type) {
        return TYPE_PENDING.equals(type) ? CHANNEL_PENDING : CHANNEL_COMPLETED;
    }

    // ---------- 发送 / 取消 ----------

    /**
     * 发送或更新某账号的待确认汇总通知。alert=false 时只静默更新已有通知内容。
     * 返回是否已实际提交给系统（权限被拒/渠道关闭时为 false，调用方可降级提醒）。
     */
    public static boolean notifyPending(Context context, long accountId, String accountName,
                                        int count, String question, boolean alert) {
        if (!canPost(context, TYPE_PENDING)) return false;
        String name = sanitize(accountName, 32);
        if (name.isEmpty()) name = context.getString(R.string.task_account_fallback, accountId);
        String title = sanitize(context.getString(
                R.string.notification_pending_title_fmt, name, Math.max(1, count)), MAX_TITLE_CHARS);
        String body = sanitize(question, MAX_BODY_CHARS);
        if (body.isEmpty()) body = context.getString(R.string.pending_question_fallback);
        return post(context, accountId, TYPE_PENDING, title, body, "", alert,
                NotificationCompat.PRIORITY_HIGH, NotificationCompat.CATEGORY_REMINDER);
    }

    /** 发送或更新某账号的任务完成通知；正文优先 summary，其次 title。 */
    public static boolean notifyCompleted(Context context, long accountId, String accountName,
                                          String eventTitle, String eventSummary, String chatUrl) {
        if (!canPost(context, TYPE_COMPLETED)) return false;
        String name = sanitize(accountName, 32);
        if (name.isEmpty()) name = context.getString(R.string.task_account_fallback, accountId);
        String title = sanitize(context.getString(
                R.string.notification_completed_title_fmt, name), MAX_TITLE_CHARS);
        String body = sanitize(eventSummary, MAX_BODY_CHARS);
        if (body.isEmpty()) body = sanitize(eventTitle, MAX_BODY_CHARS);
        if (body.isEmpty()) body = context.getString(R.string.task_default_summary_done);
        String safeUrl = MuseUrlHelper.isMusePage(chatUrl)
                ? TaskBoardStore.normalizeChatUrl(chatUrl) : "";
        return post(context, accountId, TYPE_COMPLETED, title, body, safeUrl, true,
                NotificationCompat.PRIORITY_DEFAULT, NotificationCompat.CATEGORY_MESSAGE);
    }

    /** 发送明确标注的测试通知；不绑定账号，点击只打开 App。 */
    public static boolean notifyTest(Context context) {
        if (!canPost(context, TYPE_TEST)) return false;
        return post(context, -1L, TYPE_TEST,
                context.getString(R.string.notification_test_title),
                context.getString(R.string.notification_test_body),
                "", true, NotificationCompat.PRIORITY_DEFAULT,
                NotificationCompat.CATEGORY_MESSAGE);
    }

    private static boolean post(Context context, long accountId, String type, String title,
                                String body, String url, boolean alert, int priority,
                                String category) {
        NotificationManager manager = notificationManager(context);
        if (manager == null) return false;
        try {
            int id = notificationId(accountId, type);
            Notification notification = new NotificationCompat.Builder(context, channelFor(type))
                    .setSmallIcon(R.drawable.ic_stat_muse)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                    .setContentIntent(contentIntent(context, accountId, type, url, id))
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(!alert)
                    .setPriority(priority)
                    .setCategory(category)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setDefaults(NotificationCompat.DEFAULT_SOUND
                            | NotificationCompat.DEFAULT_VIBRATE)
                    .build();
            manager.notify(id, notification);
            issuedNotificationIds.add(id);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static PendingIntent contentIntent(Context context, long accountId, String type,
                                               String url, int requestCode) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setAction("com.seekstars.muselauncher.action.NOTIFICATION." + type);
        // PendingIntent 相等判定不看 extras，用 data 区分账号/类型，避免串号
        intent.setData(Uri.parse("muse-launcher://notification/" + type + "/" + accountId));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(EXTRA_TYPE, type);
        intent.putExtra(EXTRA_ACCOUNT_ID, accountId);
        if (url != null && !url.isEmpty()) intent.putExtra(EXTRA_URL, url);
        return PendingIntent.getActivity(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void cancelPending(Context context, long accountId) {
        cancel(context, notificationId(accountId, TYPE_PENDING));
    }

    public static void cancelCompleted(Context context, long accountId) {
        cancel(context, notificationId(accountId, TYPE_COMPLETED));
    }

    public static void cancelForAccount(Context context, long accountId) {
        cancelPending(context, accountId);
        cancelCompleted(context, accountId);
    }

    /**
     * 取消本功能发出/可追踪的全部待确认与完成通知：本进程发出过的 ID，
     * 加上当前全部账号按稳定 ID 推导出的通知（覆盖进程重启后仍挂在通知栏的旧通知）。
     */
    public static void cancelAllTracked(Context context, Collection<Long> accountIds) {
        NotificationManager manager = notificationManager(context);
        if (manager == null) return;
        Set<Integer> ids = new HashSet<>();
        synchronized (issuedNotificationIds) {
            ids.addAll(issuedNotificationIds);
            issuedNotificationIds.clear();
        }
        if (accountIds != null) {
            for (Long accountId : accountIds) {
                if (accountId == null) continue;
                ids.add(notificationId(accountId, TYPE_PENDING));
                ids.add(notificationId(accountId, TYPE_COMPLETED));
            }
        }
        for (Integer id : ids) {
            try {
                manager.cancel(id);
            } catch (Exception ignored) {
            }
        }
    }

    private static void cancel(Context context, int id) {
        NotificationManager manager = notificationManager(context);
        if (manager == null) return;
        try {
            manager.cancel(id);
        } catch (Exception ignored) {
        }
        issuedNotificationIds.remove(id);
    }

    private static NotificationManager notificationManager(Context context) {
        if (context == null) return null;
        try {
            return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        } catch (Exception ignored) {
            return null;
        }
    }
}
