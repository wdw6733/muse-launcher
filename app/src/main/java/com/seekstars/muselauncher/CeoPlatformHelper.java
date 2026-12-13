package com.seekstars.muselauncher;

import java.util.Locale;

/**
 * CEO 平台入口的地址逻辑：默认地址、空值回退与 http/https 校验。
 * 纯逻辑无 Android 依赖，供全局设置卡与单测共用（与 Windows CeoPlatformHelper 保持同口径）。
 */
public final class CeoPlatformHelper {

    /** CEO 平台默认地址（用户未配置 / 配置为空时使用） */
    public static final String DEFAULT_URL = "http://192.168.124.251:39290";

    private CeoPlatformHelper() {
    }

    /** 去空白；空值回退默认地址，非空原样返回（不改写用户填写的地址） */
    public static String normalize(String url) {
        String trimmed = url == null ? "" : url.trim();
        return trimmed.isEmpty() ? DEFAULT_URL : trimmed;
    }

    /**
     * 是否可交给系统浏览器打开：必须以 http:// 或 https:// 开头（大小写不敏感），
     * 且 scheme 后带非空主机名、无空白。file:/javascript: 等其它 scheme 一律拒绝。
     */
    public static boolean isValidHttpUrl(String url) {
        if (url == null) return false;
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        int schemeLen;
        if (lower.startsWith("http://")) {
            schemeLen = "http://".length();
        } else if (lower.startsWith("https://")) {
            schemeLen = "https://".length();
        } else {
            return false;
        }
        String rest = trimmed.substring(schemeLen);
        if (rest.isEmpty()) return false;
        for (int i = 0; i < rest.length(); i++) {
            if (Character.isWhitespace(rest.charAt(i))) return false;
        }
        // 主机名 = authority（到第一个 / ? # 为止）去掉 userinfo@ 与 :port 后的部分
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '/' || c == '?' || c == '#') {
                end = i;
                break;
            }
        }
        String authority = rest.substring(0, end);
        int at = authority.lastIndexOf('@');
        if (at >= 0) authority = authority.substring(at + 1);
        if (authority.startsWith("[")) {
            // IPv6 字面量：] 前为地址本体
            int close = authority.indexOf(']');
            return close > 1;
        }
        int colon = authority.indexOf(':');
        String host = colon >= 0 ? authority.substring(0, colon) : authority;
        return !host.isEmpty();
    }
}
