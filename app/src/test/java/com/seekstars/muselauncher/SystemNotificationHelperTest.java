package com.seekstars.muselauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 原生系统通知纯逻辑：稳定 ID、去重 key、文本截断、前台抑制判定。 */
public class SystemNotificationHelperTest {

    @Test
    public void notificationId_stableAndDistinctByAccountAndType() {
        assertEquals(SystemNotificationHelper.notificationId(3L, SystemNotificationHelper.TYPE_PENDING),
                SystemNotificationHelper.notificationId(3L, SystemNotificationHelper.TYPE_PENDING));
        assertNotEquals(SystemNotificationHelper.notificationId(3L, SystemNotificationHelper.TYPE_PENDING),
                SystemNotificationHelper.notificationId(3L, SystemNotificationHelper.TYPE_COMPLETED));
        assertNotEquals(SystemNotificationHelper.notificationId(3L, SystemNotificationHelper.TYPE_PENDING),
                SystemNotificationHelper.notificationId(4L, SystemNotificationHelper.TYPE_PENDING));
        assertTrue(SystemNotificationHelper.notificationId(0L, SystemNotificationHelper.TYPE_PENDING) > 0);
    }

    @Test
    public void channelsAndTypes_areDistinct() {
        assertNotEquals(SystemNotificationHelper.CHANNEL_PENDING,
                SystemNotificationHelper.CHANNEL_COMPLETED);
        assertTrue(SystemNotificationHelper.isNotificationType(SystemNotificationHelper.TYPE_PENDING));
        assertTrue(SystemNotificationHelper.isNotificationType(SystemNotificationHelper.TYPE_COMPLETED));
        assertTrue(SystemNotificationHelper.isNotificationType(SystemNotificationHelper.TYPE_TEST));
        assertFalse(SystemNotificationHelper.isNotificationType("approve"));
        assertFalse(SystemNotificationHelper.isNotificationType(null));
    }

    @Test
    public void testNotificationId_distinctFromAccountNotifications() {
        int testId = SystemNotificationHelper.notificationId(-1L,
                SystemNotificationHelper.TYPE_TEST);
        assertTrue(testId > 0);
        assertNotEquals(testId, SystemNotificationHelper.notificationId(0L,
                SystemNotificationHelper.TYPE_PENDING));
        assertNotEquals(testId, SystemNotificationHelper.notificationId(0L,
                SystemNotificationHelper.TYPE_COMPLETED));
        assertNotEquals(testId, SystemNotificationHelper.notificationId(1L,
                SystemNotificationHelper.TYPE_PENDING));
        assertNotEquals(testId, SystemNotificationHelper.notificationId(1L,
                SystemNotificationHelper.TYPE_COMPLETED));
    }

    @Test
    public void sanitize_collapsesWhitespaceAndTruncates() {
        assertEquals("a b c", SystemNotificationHelper.sanitize("  a\n\t b   c  ", 20));
        assertEquals("", SystemNotificationHelper.sanitize(null, 20));
        String out = SystemNotificationHelper.sanitize("1234567890", 6);
        assertEquals("12345…", out);
        assertEquals(6, out.length());
    }

    @Test
    public void dedupeKeys_includeAccountAndNormalizedTarget() {
        assertEquals("2|pending|Allow? [Allow, Deny]",
                SystemNotificationHelper.pendingKey(2L, " Allow?   [Allow, Deny] "));
        assertEquals(SystemNotificationHelper.completedKey(2L, "https://muse.ai/chat/abc/"),
                SystemNotificationHelper.completedKey(2L, "https://muse.ai/chat/abc"));
        assertNotEquals(SystemNotificationHelper.completedKey(2L, "https://muse.ai/chat/abc"),
                SystemNotificationHelper.completedKey(3L, "https://muse.ai/chat/abc"));
    }

    @Test
    public void shouldNotify_backgroundAndOtherAccountAlways() {
        assertTrue(SystemNotificationHelper.shouldNotify(true, true, true));
        assertTrue(SystemNotificationHelper.shouldNotify(false, false, false));
        assertTrue(SystemNotificationHelper.shouldNotify(false, true, false));
        assertFalse(SystemNotificationHelper.shouldNotify(false, true, true));
    }
}
