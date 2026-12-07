package com.seekstars.muselauncher;

/**
 * 状态屏满屏浮层（1.5.22，WB 补丁方案）：面板在宽布局下打开后，
 * 把面板元素在页内提升为 fixed 满屏浮层，宿主随即把 WebView 恢回
 * 手机视口，站点按手机断点重排、全程不缩放。替代 debug29-32 的
 * 「宽布局 + 缩放取景」（缩放比恒约 0.31、字太小且取景不收敛），
 * 取景代码保留为注入失败时的降级路径。
 *
 * 本类只产出自包含 JS：apply 找面板（与 ThreadActivityProbe 的
 * panelInfo 同口径：可见弹层含「预定任务」+「审批」或
 * role=dialog 含「预定任务」）、爬外层容器、打标记并注入满屏
 * 样式，成功返回 "1"；remove 恢复原样式并清标记。面板被站点
 * 移除时 MutationObserver 清标记，探针据此报 closed。
 */
public final class PanelOverlayHelper {

    private PanelOverlayHelper() {
    }

    public static String buildApplyScript() {
        StringBuilder sb = new StringBuilder();
        sb.append("(function(){\n");
        sb.append("  try {\n");
        sb.append("    if (window.__pmoPanelOverlay && window.__pmoPanelOverlay.isConnected) return 1;\n");
        sb.append("    function norm(t){ return (t||'').replace(/\\s+/g,''); }\n");
        sb.append("    function visible(e){ try{ var s=getComputedStyle(e); if(s.display==='none'||s.visibility==='hidden') return false; }catch(err){} var r=e.getBoundingClientRect(); return r && r.width>=120 && r.height>=120; }\n");
        sb.append("    function overlayPos(e){ try{ var p=getComputedStyle(e).position; return p==='fixed'||p==='absolute'; }catch(err){ return false; } }\n");
        sb.append("    var cands=document.querySelectorAll('[role=\"dialog\"],[data-state=\"open\"],[class*=\"fixed\"],[class*=\"absolute\"]');\n");
        sb.append("    var best=null, bestArea=Infinity;\n");
        sb.append("    for (var i=0;i<cands.length;i++){\n");
        sb.append("      var e=cands[i]; if(!visible(e)) continue;\n");
        sb.append("      var txt=norm(e.textContent);\n");
        sb.append("      var hits=0; var kws=['预定任务','审批','身份','邮箱','动态']; for(var k=0;k<kws.length;k++){ if(txt.indexOf(kws[k])>=0) hits++; }\n");
        sb.append("      if(hits<2) continue;\n");
        sb.append("      var isDlg=false; try{ isDlg=e.getAttribute('role')==='dialog'; }catch(err){}\n");
        sb.append("      var rr=e.getBoundingClientRect(); var tall=rr.height>=(window.innerHeight||0)*0.5;\n");
        sb.append("      if(!isDlg && !overlayPos(e) && !tall) continue;\n");
        sb.append("      var r=e.getBoundingClientRect(); var area=r.width*r.height;\n");
        sb.append("      if(area<bestArea){ bestArea=area; best=e; }\n");
        sb.append("    }\n");
        sb.append("    if(!best) return 0;\n");
        sb.append("    var inner=best.getBoundingClientRect();\n");
        sb.append("    var outer=best, cur=best.parentElement, depth=0;\n");
        sb.append("    var maxW=Math.max(inner.width*1.6, inner.width+120);\n");
        sb.append("    while(cur && depth<8){\n");
        sb.append("      depth++; var cr=null; try{ cr=cur.getBoundingClientRect(); }catch(err){}\n");
        sb.append("      if(!cr || cr.width<=0 || cr.height<=0) break;\n");
        sb.append("      if(cr.width>maxW || cr.left<inner.left-120) break;\n");
        sb.append("      if(cr.width<inner.width-2 || cr.height<inner.height*0.9) break;\n");
        sb.append("      var isDlg2=false; try{ isDlg2=cur.getAttribute('role')==='dialog'; }catch(err){}\n");
        sb.append("      if(isDlg2 || overlayPos(cur)) outer=cur;\n");
        sb.append("      cur=cur.parentElement;\n");
        sb.append("    }\n");
        sb.append("    outer.setAttribute('data-pmo-panel-overlay','1');\n");
        sb.append("    if(outer.dataset.pmoOrigStyle===undefined) outer.dataset.pmoOrigStyle=outer.getAttribute('style')||'';\n");
        sb.append("    var st=outer.style;\n");
        sb.append("    st.setProperty('position','fixed','important');\n");
        sb.append("    st.setProperty('inset','0','important');\n");
        sb.append("    st.setProperty('width','100vw','important');\n");
        sb.append("    st.setProperty('max-width','100vw','important');\n");
        sb.append("    st.setProperty('height','100vh','important');\n");
        sb.append("    st.setProperty('max-height','100vh','important');\n");
        sb.append("    st.setProperty('margin','0','important');\n");
        sb.append("    st.setProperty('transform','none','important');\n");
        sb.append("    st.setProperty('overflow','auto','important');\n");
        sb.append("    st.setProperty('z-index','2147483647','important');\n");
        sb.append("    st.setProperty('box-sizing','border-box','important');\n");
        sb.append("    st.setProperty('overflow-x','hidden','important');\n");
        sb.append("    st.setProperty('padding-bottom','env(safe-area-inset-bottom)','important');\n");
        sb.append("    var chain=outer;\n");
        sb.append("    while(chain && chain!==document.body){\n");
        sb.append("      var par=chain.parentElement; if(!par) break;\n");
        sb.append("      if(par!==document.body && par!==document.documentElement){\n");
        sb.append("        if(par.dataset.pmoAncStyle===undefined) par.dataset.pmoAncStyle=par.getAttribute('style')||'';\n");
        sb.append("        par.style.setProperty('transform','none','important');\n");
        sb.append("        par.style.setProperty('filter','none','important');\n");
        sb.append("        par.style.setProperty('perspective','none','important');\n");
        sb.append("        par.style.setProperty('contain','none','important');\n");
        sb.append("      }\n");
        sb.append("      for(var ci=0;ci<par.children.length;ci++){ var sib=par.children[ci]; if(sib===chain) continue;\n");
        sb.append("        if(sib.dataset.pmoHidden===undefined){ sib.dataset.pmoHidden=sib.style.visibility||''; sib.style.setProperty('visibility','hidden','important'); } }\n");
        sb.append("      chain=par;\n");
        sb.append("    }\n");
        sb.append("    if(document.documentElement.dataset.pmoScroll===undefined){ document.documentElement.dataset.pmoScroll=document.documentElement.style.overflow||''; document.documentElement.style.setProperty('overflow','hidden','important'); }\n");
        sb.append("    if(document.body && document.body.dataset.pmoScroll===undefined){ document.body.dataset.pmoScroll=document.body.style.overflow||''; document.body.style.setProperty('overflow','hidden','important'); }\n");
        sb.append("    if(!document.getElementById('pmo-overlay-close')){\n");
        sb.append("      var btn=document.createElement('button'); btn.id='pmo-overlay-close'; btn.textContent='\\u2715';\n");
        sb.append("      btn.setAttribute('style','position:fixed;top:12px;right:12px;width:40px;height:40px;border-radius:50%;border:none;background:rgba(128,128,128,.35);color:inherit;font-size:18px;z-index:2147483647;');\n");
        sb.append("      btn.onclick=function(){ try{ if(window.MuseCharm && MuseCharm.onOverlayCloseRequested) MuseCharm.onOverlayCloseRequested(window.__pmoPanelSession||0); }catch(e){} };\n");
        sb.append("      outer.appendChild(btn);\n");
        sb.append("    }\n");
        sb.append("    window.__pmoPanelOverlay=outer;\n");
        sb.append("    if(window.__pmoPanelObserver) window.__pmoPanelObserver.disconnect();\n");
        sb.append("    window.__pmoPanelObserver=new MutationObserver(function(){\n");
        sb.append("      if(window.__pmoPanelOverlay && !window.__pmoPanelOverlay.isConnected){\n");
        sb.append("        window.__pmoPanelOverlay=null;\n");
        sb.append("        try{ if(window.MuseCharm && MuseCharm.onOverlayClosed) MuseCharm.onOverlayClosed(window.__pmoPanelSession||0); }catch(err){}\n");
        sb.append("        if(window.__pmoPanelObserver) window.__pmoPanelObserver.disconnect();\n");
        sb.append("      }\n");
        sb.append("    });\n");
        sb.append("    window.__pmoPanelObserver.observe(document.documentElement,{childList:true,subtree:true});\n");
        sb.append("    return 1;\n");
        sb.append("  } catch(e) { return 0; }\n");
        sb.append("})()");
        return sb.toString();
    }

    public static String buildRemoveScript() {
        StringBuilder sb = new StringBuilder();
        sb.append("(function(){\n");
        sb.append("  try {\n");
        sb.append("    var el=window.__pmoPanelOverlay || document.querySelector('[data-pmo-panel-overlay=\"1\"]');\n");
        sb.append("    if(el){\n");
        sb.append("      var orig=(el.dataset && el.dataset.pmoOrigStyle!==undefined) ? el.dataset.pmoOrigStyle : '';\n");
        sb.append("      if(orig) el.setAttribute('style',orig); else el.removeAttribute('style');\n");
        sb.append("      el.removeAttribute('data-pmo-panel-overlay');\n");
        sb.append("    }\n");
        sb.append("    var btn=document.getElementById('pmo-overlay-close'); if(btn) btn.remove();\n");
        sb.append("    var hidden=document.querySelectorAll('[data-pmo-hidden]');\n");
        sb.append("    for(var i=0;i<hidden.length;i++){ var h=hidden[i]; if(h.dataset.pmoHidden) h.style.visibility=h.dataset.pmoHidden; else h.style.removeProperty('visibility'); delete h.dataset.pmoHidden; }\n");
        sb.append("    var ancs=document.querySelectorAll('[data-pmo-anc-style]');\n");
        sb.append("    for(var j=0;j<ancs.length;j++){ var a=ancs[j]; if(a.dataset.pmoAncStyle) a.setAttribute('style',a.dataset.pmoAncStyle); else a.removeAttribute('style'); delete a.dataset.pmoAncStyle; }\n");
        sb.append("    [document.documentElement,document.body].forEach(function(n){ if(n && n.dataset.pmoScroll!==undefined){ if(n.dataset.pmoScroll) n.style.overflow=n.dataset.pmoScroll; else n.style.removeProperty('overflow'); delete n.dataset.pmoScroll; } });\n");
        sb.append("    window.__pmoPanelOverlay=null;\n");
        sb.append("    if(window.__pmoPanelObserver){ window.__pmoPanelObserver.disconnect(); window.__pmoPanelObserver=null; }\n");
        sb.append("    return 1;\n");
        sb.append("  } catch(e) { return 0; }\n");
        sb.append("})()");
        return sb.toString();
    }

    /**
     * 页内自检轮询器（1.5.23）：点卡进入面板模式时注入，不等探针
     * 上报。250ms x 48 次（约 12s）反复尝试 apply，命中即回调
     * MuseCharm.onOverlayApplied(session)，超时回调
     * onOverlayTimeout(session) 由宿主回滚。session 作代次守卫，
     * 退出/切号时宿主注入 cancel 脚本停掉旧轮询。
     */
    public static String buildPollerScript(int session) {
        StringBuilder sb = new StringBuilder();
        sb.append("(function(){\n");
        sb.append("  try {\n");
        sb.append("    if (window.__pmoPanelPoller) { clearInterval(window.__pmoPanelPoller); window.__pmoPanelPoller=null; }\n");
        sb.append("    window.__pmoPanelSession=").append(session).append(";\n");
        sb.append("    var tries=0;\n");
        sb.append("    var tryApply=function(){ return ").append(buildApplyScript()).append("; };\n");
        sb.append("    function tick(){\n");
        sb.append("      tries++;\n");
        sb.append("      var ok=0; try{ ok=tryApply(); }catch(e){}\n");
        sb.append("      if(ok===1){\n");
        sb.append("        clearInterval(window.__pmoPanelPoller); window.__pmoPanelPoller=null;\n");
        sb.append("        try{ if(window.MuseCharm && MuseCharm.onOverlayApplied) MuseCharm.onOverlayApplied(").append(session).append("); }catch(e){}\n");
        sb.append("        return;\n");
        sb.append("      }\n");
        sb.append("      if(tries>=48){\n");
        sb.append("        clearInterval(window.__pmoPanelPoller); window.__pmoPanelPoller=null;\n");
        sb.append("        try{ if(window.MuseCharm && MuseCharm.onOverlayTimeout) MuseCharm.onOverlayTimeout(").append(session).append("); }catch(e){}\n");
        sb.append("      }\n");
        sb.append("    }\n");
        sb.append("    window.__pmoPanelPoller=setInterval(tick,250);\n");
        sb.append("    tick();\n");
        sb.append("    return 1;\n");
        sb.append("  } catch(e) { return 0; }\n");
        sb.append("})()");
        return sb.toString();
    }

    /** 停掉页内轮询器（退出面板模式/切号/切会话时注入，幂等） */
    public static String buildCancelPollerScript() {
        return "(function(){try{if(window.__pmoPanelPoller){clearInterval(window.__pmoPanelPoller);"
                + "window.__pmoPanelPoller=null;}return 1;}catch(e){return 0;}})()";
    }
}
