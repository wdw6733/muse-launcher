package com.seekstars.muselauncher;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** PanelOverlayHelper（1.5.22 满屏浮层）脚本内容单测。 */
public class PanelOverlayHelperTest {

    @Test
    public void applyScript_promotesPanelToFullscreenOverlay() {
        String js = PanelOverlayHelper.buildApplyScript();
        assertTrue(js.contains("__pmoPanelOverlay"));
        assertTrue(js.contains("data-pmo-panel-overlay"));
        assertTrue(js.contains("'position','fixed'"));
        assertTrue(js.contains("'width','100vw'"));
        assertTrue(js.contains("'height','100vh'"));
        assertTrue(js.contains("预定任务"));
        assertTrue(js.contains("MutationObserver"));
    }

    @Test
    public void pollerScript_selfChecksAndCallbacks() {
        String js = PanelOverlayHelper.buildPollerScript(7);
        assertTrue(js.contains("__pmoPanelPoller"));
        assertTrue(js.contains("onOverlayApplied(7)"));
        assertTrue(js.contains("onOverlayTimeout(7)"));
        assertTrue(js.contains("setInterval(tick,250)"));
        assertTrue(PanelOverlayHelper.buildCancelPollerScript().contains("clearInterval"));
    }

    @Test
    public void applyScript_hidesSiblingsAndAddsCloseButton() {
        String js = PanelOverlayHelper.buildApplyScript();
        assertTrue(js.contains("pmoHidden"));
        assertTrue(js.contains("pmo-overlay-close"));
        assertTrue(js.contains("onOverlayCloseRequested"));
        assertTrue(PanelOverlayHelper.buildRemoveScript().contains("data-pmo-hidden"));
    }

    @Test
    public void removeScript_restoresOriginalStyle() {
        String js = PanelOverlayHelper.buildRemoveScript();
        assertTrue(js.contains("pmoOrigStyle"));
        assertTrue(js.contains("removeAttribute('data-pmo-panel-overlay')"));
        assertTrue(js.contains("__pmoPanelOverlay=null"));
    }
}
