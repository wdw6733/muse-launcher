package com.seekstars.muselauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** 客户端登录锁：默认开启、默认 admin/admin、改密只存哈希、验证码过期。 */
public class LoginLockTest {

    @Test
    public void defaultsEnabledWithAdminAdmin() {
        AccountsStore store = new AccountsStore(new AccountsStoreTest.FakeKv());
        assertTrue(store.isLoginEnabled());
        assertEquals("admin", store.getLoginUsername());
        assertTrue(store.verifyLogin("admin", "admin"));
        assertFalse(store.verifyLogin("admin", "wrong"));
        assertFalse(store.verifyLogin("other", "admin"));
        assertFalse(store.verifyLogin(null, null));
    }

    @Test
    public void canDisableAndReEnable() {
        AccountsStore store = new AccountsStore(new AccountsStoreTest.FakeKv());
        store.setLoginEnabled(false);
        assertFalse(store.isLoginEnabled());
        store.setLoginEnabled(true);
        assertTrue(store.isLoginEnabled());
    }

    @Test
    public void changeCredentialsStoresHashOnly() throws Exception {
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        AccountsStore store = new AccountsStore(kv);
        store.setLoginCredentials("ww", "s3cret");
        assertEquals("ww", store.getLoginUsername());
        assertTrue(store.verifyLogin("ww", "s3cret"));
        assertFalse(store.verifyLogin("admin", "admin"));

        Object stored = kv.m.get("login_password_hash");
        assertTrue(stored instanceof String);
        assertFalse(((String) stored).contains("s3cret"));
        // 与 Windows 版同口径：SHA-256("MuseLauncherLogin|" + 密码) 大写十六进制
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest("MuseLauncherLogin|s3cret".getBytes(StandardCharsets.UTF_8));
        StringBuilder expected = new StringBuilder();
        for (byte b : digest) expected.append(String.format("%02X", b));
        assertEquals(expected.toString(), stored);
    }

    @Test
    public void blankPasswordKeepsOldAndBlankUserKeepsOld() {
        AccountsStore store = new AccountsStore(new AccountsStoreTest.FakeKv());
        store.setLoginCredentials("ww", "s3cret");
        store.setLoginCredentials("", "");
        assertEquals("ww", store.getLoginUsername());
        assertTrue(store.verifyLogin("ww", "s3cret"));
        store.setLoginCredentials("  ", null);
        assertEquals("ww", store.getLoginUsername());
        assertTrue(store.verifyLogin("ww", "s3cret"));
    }

    @Test
    public void captchaIsFourDigitsAndExpires() {
        LoginCaptcha captcha = new LoginCaptcha();
        long now = System.currentTimeMillis();
        String code = captcha.refresh(now);
        assertEquals(4, code.length());
        assertTrue(code.matches("\\d{4}"));
        assertTrue(captcha.verify(code, now));
        assertTrue(captcha.verify(" " + code + " ", now));
        assertFalse(captcha.verify("00000", now));
        assertFalse(captcha.verify(null, now));
        assertFalse(captcha.verify(code, now + LoginCaptcha.TTL_MS + 1));
    }
}
