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
        sb.append("      var txt=norm(e.textContent); if(txt.indexOf('预定任务')<0) continue;\n");
        sb.append("      var isDlg=false; try{ isDlg=e.getAttribute('role')==='dialog'; }catch(err){}\n");
        sb.append("      if(!isDlg && (txt.indexOf('审批')<0 || !overlayPos(e))) continue;\n");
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
        sb.append("    window.__pmoPanelOverlay=outer;\n");
        sb.append("    if(window.__pmoPanelObserver) window.__pmoPanelObserver.disconnect();\n");
        sb.append("    window.__pmoPanelObserver=new MutationObserver(function(){\n");
        sb.append("      if(window.__pmoPanelOverlay && !window.__pmoPanelOverlay.isConnected){\n");
        sb.append("        window.__pmoPanelOverlay=null;\n");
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
        sb.append("    window.__pmoPanelOverlay=null;\n");
        sb.append("    if(window.__pmoPanelObserver){ window.__pmoPanelObserver.disconnect(); window.__pmoPanelObserver=null; }\n");
        sb.append("    return 1;\n");
        sb.append("  } catch(e) { return 0; }\n");
        sb.append("})()");
        return sb.toString();
    }
}
