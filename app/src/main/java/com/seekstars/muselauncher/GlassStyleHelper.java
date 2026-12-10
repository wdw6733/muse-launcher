package com.seekstars.muselauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;

/**
 * 毛玻璃拟态（Glassmorphism）样式工厂 + 真背景模糊快照。
 *
 * 口径：
 * - 浅色：白/浅灰半透明 + 细白边；深色：深灰半透明 + 细浅边。文字色由调用方
 *   按日夜取强对比色，保证可读性。
 * - 抽屉背景不是纯色假玻璃：打开时对抽屉下方的页面内容做一次降采样快照，
 *   小图盒式模糊后放大铺底，再叠半透明渐变罩。快照只在打开/切号/主题或
 *   模式切换时刷新，不逐帧截图；位图尺寸受限（宽 <=128px），旧图及时回收。
 * - 快照失败（页面未布局/WebView 未绘制等）时回退半透明渐变，仍是玻璃观感。
 */
final class GlassStyleHelper {

    private GlassStyleHelper() {
    }

    // ---------- 配色 ----------

    static int textPrimary(boolean dark) {
        return dark ? 0xFFF5F7FA : 0xFF111418;
    }

    static int textMuted(boolean dark) {
        return dark ? 0xFFC6CDD8 : 0xFF454E5C;
    }

    static int textDim(boolean dark) {
        return dark ? 0xFF9AA3B2 : 0xFF6B7482;
    }

    static int iconPrimary(boolean dark) {
        return dark ? 0xFFE8ECF2 : 0xFF23282F;
    }

    private static int strokeColor(boolean dark) {
        return dark ? 0x3DFFFFFF : 0xB8FFFFFF;
    }

    private static GradientDrawable gradient(boolean dark, int topAlpha, int bottomAlpha,
                                             float radiusPx, int strokePx) {
        int base = dark ? 0x2A2E36 : 0xF4F6F9;
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(base, topAlpha), withAlpha(base, bottomAlpha)});
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) d.setStroke(strokePx, strokeColor(dark));
        return d;
    }

    private static int withAlpha(int rgb, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)),
                Color.red(rgb), Color.green(rgb), Color.blue(rgb));
    }

    // ---------- 控件底 ----------

    /** 大面板（抽屉/全局设置弹窗）：高透、细边、大圆角 */
    static Drawable panel(boolean dark, float radiusPx, int strokePx) {
        return gradient(dark, dark ? 0xD9 : 0xCC, dark ? 0xE6 : 0xD9, radiusPx, strokePx);
    }

    /** 卡片（设置卡/任务卡） */
    static Drawable card(boolean dark, float radiusPx, int strokePx) {
        return gradient(dark, dark ? 0x8C : 0x8C, dark ? 0x73 : 0x66, radiusPx, strokePx);
    }

    /** 胶囊按钮：selected 为实心白（浅色）/浅灰（深色），未选为半透明 */
    static Drawable pill(boolean dark, boolean selected, int strokePx) {
        if (selected) {
            GradientDrawable d = new GradientDrawable();
            d.setColor(dark ? 0xE6F2F4F8 : 0xF2FFFFFF);
            d.setCornerRadius(999f);
            if (strokePx > 0) d.setStroke(strokePx, strokeColor(dark));
            return d;
        }
        return gradient(dark, dark ? 0x66 : 0x99, dark ? 0x4D : 0x73, 999f, strokePx);
    }

    /** 选中态蓝胶囊（开关开/语言选中等语义保持蓝色） */
    static Drawable pillAccent(boolean dark, int strokePx) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{dark ? 0xD93D7FFF : 0xE62F7CF6, dark ? 0xBF2F6BE0 : 0xD9266FE8});
        d.setCornerRadius(999f);
        if (strokePx > 0) d.setStroke(strokePx, dark ? 0x59FFFFFF : 0x8CFFFFFF);
        return d;
    }

    /** 圆形玻璃按钮（顶部日夜/收起、rail 按钮、行内图标按钮） */
    static Drawable circle(boolean dark, int strokePx) {
        GradientDrawable d = gradient(dark, dark ? 0x73 : 0xB3, dark ? 0x59 : 0x8C, 999f, strokePx);
        d.setShape(GradientDrawable.OVAL);
        return d;
    }

    /** rail 头像外框：选中带蓝环+淡蓝底，未选半透明圆 */
    static Drawable railWrap(boolean dark, boolean active, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(active ? (dark ? 0x592F6BE0 : 0x4D7FB2F5)
                : (dark ? 0x40FFFFFF : 0x59FFFFFF));
        d.setStroke(Math.max(strokePx, active ? strokePx * 2 : strokePx),
                active ? (dark ? 0xFF5B93FF : 0xFF2F7CF6) : strokeColor(dark));
        return d;
    }

    /** 账号行：选中淡蓝半透明，未选近透明卡片 */
    static Drawable row(boolean dark, boolean selected, float radiusPx, int strokePx) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                selected
                        ? new int[]{dark ? 0x663D7FFF : 0x597FB2F5, dark ? 0x4D2F6BE0 : 0x409FC4F7}
                        : new int[]{dark ? 0x33FFFFFF : 0x59FFFFFF, dark ? 0x1FFFFFFF : 0x33FFFFFF});
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            d.setStroke(strokePx, selected
                    ? (dark ? 0x665B93FF : 0x8CFFFFFF) : strokeColor(dark));
        }
        return d;
    }

    /** 搜索/输入框胶囊 */
    static Drawable input(boolean dark, int strokePx) {
        return gradient(dark, dark ? 0x59 : 0x8C, dark ? 0x40 : 0x66, 999f, strokePx);
    }

    /** 分段控件容器（账号/任务） */
    static Drawable segmentContainer(boolean dark, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(dark ? 0x33000000 : 0x2E8A94A6);
        d.setCornerRadius(999f);
        if (strokePx > 0) d.setStroke(strokePx, strokeColor(dark));
        return d;
    }

    /** rail 本体：半透明竖面板（圆角由调用方裁剪/边距形成浮岛感） */
    static Drawable railPanel(boolean dark, float radiusPx, int strokePx) {
        return gradient(dark, dark ? 0xCC : 0xBF, dark ? 0xD9 : 0xCC, radiusPx, strokePx);
    }

    // ---------- 真背景模糊 ----------

    /**
     * 抽屉背景：模糊快照铺底 + 半透明渐变罩 + 细边。bitmap 为 null 时只有渐变罩。
     * 调用方负责 bitmap 生命周期（替换/退出毛玻璃时 recycle）。
     */
    static Drawable backdrop(Context ctx, Bitmap bitmap, boolean dark,
                             float radiusPx, int strokePx) {
        GradientDrawable tint = gradient(dark, dark ? 0xB8 : 0xA6,
                dark ? 0xCC : 0xB8, radiusPx, strokePx);
        if (bitmap == null || bitmap.isRecycled()) return tint;
        BitmapDrawable bmp = new BitmapDrawable(ctx.getResources(), bitmap);
        bmp.setFilterBitmap(true);
        bmp.setAntiAlias(true);
        return new LayerDrawable(new Drawable[]{bmp, tint});
    }

    /**
     * 对抽屉下方内容做降采样快照并模糊。只截抽屉覆盖的左侧区域
     * （cropWidthPx × cropHeightPx），缩到宽 <=128px 后盒式模糊两遍，
     * 放大显示即是毛玻璃的背景透出效果。失败返回 null。
     */
    static Bitmap captureBlurredBackdrop(View content, int cropWidthPx, int cropHeightPx) {
        if (content == null || cropWidthPx <= 0 || cropHeightPx <= 0) return null;
        if (content.getWidth() <= 0 || content.getHeight() <= 0) return null;
        int targetW = Math.max(48, Math.min(128, cropWidthPx / 4));
        float scale = (float) targetW / cropWidthPx;
        int targetH = Math.max(48, Math.min(360, Math.round(cropHeightPx * scale)));
        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.scale(scale, (float) targetH / cropHeightPx);
            content.draw(canvas);
            boxBlur(bmp, 2);
            boxBlur(bmp, 2);
            return bmp;
        } catch (Exception | OutOfMemoryError e) {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
            return null;
        }
    }

    /** 小图盒式模糊（水平+垂直各一遍，边缘钳制），尺寸受限故主线程可承受 */
    private static void boxBlur(Bitmap bmp, int radius) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 2 || h <= 2 || radius <= 0) return;
        int[] src = new int[w * h];
        int[] dst = new int[w * h];
        bmp.getPixels(src, 0, w, 0, 0, w, h);
        blurPass(src, dst, w, h, radius, true);
        blurPass(dst, src, w, h, radius, false);
        bmp.setPixels(src, 0, w, 0, 0, w, h);
    }

    private static void blurPass(int[] src, int[] dst, int w, int h, int radius,
                                 boolean horizontal) {
        int window = radius * 2 + 1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                long a = 0, r = 0, g = 0, b = 0;
                for (int k = -radius; k <= radius; k++) {
                    int sx = horizontal ? clamp(x + k, 0, w - 1) : x;
                    int sy = horizontal ? y : clamp(y + k, 0, h - 1);
                    int px = src[sy * w + sx];
                    a += Color.alpha(px);
                    r += Color.red(px);
                    g += Color.green(px);
                    b += Color.blue(px);
                }
                dst[y * w + x] = Color.argb((int) (a / window), (int) (r / window),
                        (int) (g / window), (int) (b / window));
            }
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
