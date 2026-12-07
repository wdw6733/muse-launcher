package com.seekstars.muselauncher;

import java.security.SecureRandom;
import java.util.Locale;

/** 动态 4 位验证码：生成即刷新，2 分钟过期，校验失败由调用方刷新。 */
public final class LoginCaptcha {
    public static final long TTL_MS = 2L * 60L * 1000L;

    private final SecureRandom random = new SecureRandom();
    private String code = "";
    private long expiresAtMs;

    public LoginCaptcha() {
        refresh(System.currentTimeMillis());
    }

    public String refresh(long nowMs) {
        code = String.format(Locale.ROOT, "%04d", random.nextInt(10000));
        expiresAtMs = nowMs + TTL_MS;
        return code;
    }

    public String code() {
        return code;
    }

    public boolean verify(String input, long nowMs) {
        if (input == null || nowMs > expiresAtMs) return false;
        return code.equals(input.trim());
    }
}
