package com.seekstars.muselauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** CEO 平台入口地址逻辑：默认值、空值回退、http/https 校验与持久化 */
public class CeoPlatformHelperTest {

    @Test
    public void normalize_emptyFallsBackToDefault() {
        assertEquals("http://192.168.124.251:39290", CeoPlatformHelper.normalize(null));
        assertEquals(CeoPlatformHelper.DEFAULT_URL, CeoPlatformHelper.normalize(""));
        assertEquals(CeoPlatformHelper.DEFAULT_URL, CeoPlatformHelper.normalize("   "));
    }

    @Test
    public void normalize_trimsButKeepsCustomUrl() {
        assertEquals("https://ceo.example.com:8443/path",
                CeoPlatformHelper.normalize("  https://ceo.example.com:8443/path  "));
    }

    @Test
    public void isValidHttpUrl_acceptsHttpAndHttpsWithHost() {
        assertTrue(CeoPlatformHelper.isValidHttpUrl("http://192.168.124.251:39290"));
        assertTrue(CeoPlatformHelper.isValidHttpUrl("https://ceo.example.com"));
        assertTrue(CeoPlatformHelper.isValidHttpUrl("HTTP://192.168.1.10:39290"));
        assertTrue(CeoPlatformHelper.isValidHttpUrl("  http://192.168.1.10:39290  "));
        assertTrue(CeoPlatformHelper.isValidHttpUrl("http://[::1]:39290"));
    }

    @Test
    public void isValidHttpUrl_rejectsOtherSchemesAndMissingHost() {
        assertFalse(CeoPlatformHelper.isValidHttpUrl(null));
        assertFalse(CeoPlatformHelper.isValidHttpUrl(""));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("192.168.124.251:39290"));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("ftp://192.168.1.10"));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("file:///etc/passwd"));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("javascript:alert(1)"));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("http://"));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("https://"));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("http://:39290"));
        assertFalse(CeoPlatformHelper.isValidHttpUrl("http://exa mple.com"));
    }

    @Test
    public void store_defaultsThenPersistsCustomUrl() {
        AccountsStoreTest.FakeKv kv = new AccountsStoreTest.FakeKv();
        AccountsStore store = new AccountsStore(kv);
        assertEquals(CeoPlatformHelper.DEFAULT_URL, store.getCeoPlatformUrl());

        store.setCeoPlatformUrl("  http://10.0.0.8:39290  ");
        assertEquals("http://10.0.0.8:39290", new AccountsStore(kv).getCeoPlatformUrl());

        // 清空恢复默认
        store.setCeoPlatformUrl("");
        assertEquals(CeoPlatformHelper.DEFAULT_URL, store.getCeoPlatformUrl());
    }
}
