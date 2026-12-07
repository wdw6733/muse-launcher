package com.seekstars.muselauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 客户端登录界面（程序化构建，与 Windows LoginWindow 同形态）：
 * 用户名 / 密码 + 动态 4 位验证码，验证通过才回调进入主界面；退出则关闭 App。
 */
public final class LoginGateView {

    private LoginGateView() {
    }

    public static ScrollView create(Context ctx, AccountsStore store, boolean darkTheme,
                                    Runnable onSuccess, Runnable onExit) {
        float density = ctx.getResources().getDisplayMetrics().density;
        java.util.function.IntFunction<Integer> dp = v -> Math.round(v * density);

        int bg = darkTheme ? 0xFF121419 : 0xFFF4F5F7;
        int inputBg = darkTheme ? 0xFF0F1114 : 0xFFFFFFFF;
        int border = darkTheme ? 0xFF23262D : 0xFFD8DBE0;
        int fg = darkTheme ? 0xFFE9EBEE : 0xFF1B1E24;
        int muted = darkTheme ? 0xFF8A9099 : 0xFF6B7280;
        int label = darkTheme ? 0xFFC3C8D0 : 0xFF3A3F47;
        int accent = 0xFF3D7FFF;

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp.apply(28), dp.apply(48), dp.apply(28), dp.apply(24));
        root.setBackgroundColor(bg);

        TextView logo = new TextView(ctx);
        logo.setText("m");
        logo.setTextSize(30);
        logo.setTypeface(Typeface.create("serif", Typeface.BOLD_ITALIC));
        logo.setTextColor(0xFF2F7CF6);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(rounded(darkTheme ? 0xFF151C28 : 0xFFE3ECFB, dp.apply(14), 0, 0));
        root.addView(logo, new LinearLayout.LayoutParams(dp.apply(56), dp.apply(56)));

        TextView title = text(ctx, "客户端登录", 18, fg, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = wrap();
        titleLp.topMargin = dp.apply(14);
        root.addView(title, titleLp);

        TextView sub = text(ctx, "默认账号 admin / admin，可在全局设置中修改或关闭登录", 11.5f, muted, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = wrap();
        subLp.topMargin = dp.apply(5);
        subLp.bottomMargin = dp.apply(18);
        root.addView(sub, subLp);

        root.addView(text(ctx, "用户名", 12, label, false), match());
        EditText userBox = input(ctx, inputBg, border, fg, dp);
        userBox.setText(store.getLoginUsername());
        userBox.setInputType(InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams userLp = match();
        userLp.topMargin = dp.apply(6);
        userLp.bottomMargin = dp.apply(12);
        root.addView(userBox, userLp);

        root.addView(text(ctx, "密码", 12, label, false), match());
        EditText passwordBox = input(ctx, inputBg, border, fg, dp);
        passwordBox.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams passLp = match();
        passLp.topMargin = dp.apply(6);
        passLp.bottomMargin = dp.apply(12);
        root.addView(passwordBox, passLp);

        root.addView(text(ctx, "动态验证码（4 位）", 12, label, false), match());
        LoginCaptcha captcha = new LoginCaptcha();
        LinearLayout codeRow = new LinearLayout(ctx);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);
        codeRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText codeBox = input(ctx, inputBg, border, fg, dp);
        codeBox.setInputType(InputType.TYPE_CLASS_NUMBER);
        codeBox.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        codeBox.setImeOptions(EditorInfo.IME_ACTION_DONE);
        codeRow.addView(codeBox, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView codeText = text(ctx, captcha.code(), 16, accent, true);
        codeText.setGravity(Gravity.CENTER);
        codeText.setPadding(dp.apply(14), dp.apply(7), dp.apply(14), dp.apply(7));
        codeText.setBackground(rounded(darkTheme ? 0xFF1E2127 : 0xFFE8EAEE, dp.apply(8), 0, 0));
        LinearLayout.LayoutParams codeLp = wrap();
        codeLp.leftMargin = dp.apply(8);
        codeRow.addView(codeText, codeLp);
        LinearLayout.LayoutParams rowLp = match();
        rowLp.topMargin = dp.apply(6);
        root.addView(codeRow, rowLp);

        TextView error = text(ctx, "", 12, 0xFFD9535E, false);
        error.setVisibility(android.view.View.GONE);
        LinearLayout.LayoutParams errLp = match();
        errLp.topMargin = dp.apply(10);
        root.addView(error, errLp);

        Runnable refreshCode = () -> {
            codeText.setText(captcha.refresh(System.currentTimeMillis()));
            codeBox.setText("");
        };
        codeText.setOnClickListener(v -> refreshCode.run());

        TextView loginBtn = text(ctx, "登录", 14, Color.WHITE, true);
        loginBtn.setGravity(Gravity.CENTER);
        loginBtn.setPadding(0, dp.apply(10), 0, dp.apply(10));
        loginBtn.setBackground(rounded(accent, dp.apply(8), 0, 0));
        LinearLayout.LayoutParams loginLp = match();
        loginLp.topMargin = dp.apply(16);
        root.addView(loginBtn, loginLp);

        Runnable doLogin = () -> {
            if (!captcha.verify(codeBox.getText().toString(), System.currentTimeMillis())) {
                error.setText("验证码不正确或已过期，已刷新，请重新输入。");
                error.setVisibility(android.view.View.VISIBLE);
                refreshCode.run();
                return;
            }
            if (!store.verifyLogin(userBox.getText().toString(),
                    passwordBox.getText().toString())) {
                error.setText("用户名或密码不正确。");
                error.setVisibility(android.view.View.VISIBLE);
                refreshCode.run();
                passwordBox.setText("");
                passwordBox.requestFocus();
                return;
            }
            onSuccess.run();
        };
        loginBtn.setOnClickListener(v -> doLogin.run());
        codeBox.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                doLogin.run();
                return true;
            }
            return false;
        });

        TextView exitBtn = text(ctx, "退出", 12, muted, false);
        exitBtn.setGravity(Gravity.CENTER);
        exitBtn.setPadding(0, dp.apply(8), 0, dp.apply(8));
        LinearLayout.LayoutParams exitLp = match();
        exitLp.topMargin = dp.apply(6);
        root.addView(exitBtn, exitLp);
        exitBtn.setOnClickListener(v -> onExit.run());

        passwordBox.requestFocus();

        ScrollView scroll = new ScrollView(ctx);
        scroll.setBackgroundColor(bg);
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private static TextView text(Context ctx, String value, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(value);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private static EditText input(Context ctx, int bg, int border, int fg,
                                  java.util.function.IntFunction<Integer> dp) {
        EditText et = new EditText(ctx);
        et.setBackground(rounded(bg, dp.apply(8), border, Math.max(1, dp.apply(1))));
        et.setTextColor(fg);
        et.setTextSize(13);
        et.setSingleLine(true);
        et.setPadding(dp.apply(10), dp.apply(8), dp.apply(10), dp.apply(8));
        return et;
    }

    private static GradientDrawable rounded(int fill, int radius, int stroke, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (strokeWidth > 0) d.setStroke(strokeWidth, stroke);
        return d;
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }
}
