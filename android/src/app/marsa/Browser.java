package app.marsa;

import static app.marsa.Lang.t;
import android.app.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import android.view.inputmethod.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static app.marsa.Engine.*;

final class Browser {
    final Main a;
    final LinearLayout pane;
    final FrameLayout window;
    final ProgressBar progress;
    final EditText address;
    final TextView tabs,shield;
    final ArrayList<WebView> pages=new ArrayList<>();
    final HashMap<WebView,AtomicInteger> counts=new HashMap<>();
    WebView web;
    View video; WebChromeClient.CustomViewCallback videoEnd;
    volatile boolean block;
    static final Set<String> denied=new HashSet<>(),allowed=new HashSet<>();
    static volatile boolean ready;
    static synchronized void load(android.content.Context ctx){
        if(ready)return;
        try{
            for(String file:new String[]{"adhosts.txt","allowed.txt"}){
                try(BufferedReader r=new BufferedReader(new InputStreamReader(ctx.getAssets().open(file),"UTF-8"))){
                    String line;while((line=r.readLine())!=null)(file.startsWith("ad")?denied:allowed).add(line.trim().toLowerCase(Locale.ROOT));
                }
            }
            ready=true;
        }catch(IOException ignored){}
    }
    static boolean denied(String host){
        if(host==null)return false;
        String s=host.toLowerCase(Locale.ROOT).replaceFirst("\\.$","");
        for(;s.contains(".");s=s.substring(s.indexOf('.')+1)){
            if(allowed.contains(s))return false;
            if(denied.contains(s))return true;
        }
        return false;
    }
    Browser(Main owner){
        a=owner;block=a.settings.getBoolean("block",true);
        pane=a.box(false);pane.setBackgroundColor(a.bg);pane.setVisibility(View.GONE);
        a.outer.addView(pane,0,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout top=a.box(true);a.pad(top,5,4);a.add(pane,top,-1,-2,0);
        top.addView(a.icon(R.drawable.ic_close,t(R.string.close_browser),()->a.page(0)));
        address=a.field(t(R.string.search_or_enter_an_address),"");address.setSelectAllOnFocus(true);address.setSingleLine(true);
        address.setTextDirection(View.TEXT_DIRECTION_LTR);address.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);address.setTextSize(13);a.pad(address,11,6);address.setMinHeight(a.dp(42));
        address.setOnEditorActionListener((v,k,e)->{go(address.getText().toString());return true;});a.fill(top,address);
        shield=a.btn("",a.bg,a.accent,this::privacy);shield.setTextSize(11);a.pad(shield,4,1);shield.setMinWidth(a.dp(42));shield.setCompoundDrawablesWithIntrinsicBounds(null,a.glyph(R.drawable.ic_shield,a.accent,19),null,null);top.addView(shield);
        progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);a.add(pane,progress,-1,3,0);
        window=new FrameLayout(a);pane.addView(window,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout tools=a.box(false);a.pad(tools,6,5);LinearLayout controls=a.box(true);controls.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        a.add(pane,tools,-1,-2,0);a.add(tools,controls,-1,-2,0);
        a.fill(controls,a.icon(R.drawable.ic_back,t(R.string.back),this::back));
        a.fill(controls,a.icon(R.drawable.ic_next,t(R.string.forward),()->{if(web.canGoForward())web.goForward();}));
        a.fill(controls,a.icon(R.drawable.ic_reload,t(R.string.reload),()->web.reload()));
        tabs=a.btn("1",a.tint,a.accent,this::tabList);a.pad(tabs,3,2);tabs.setMinHeight(a.dp(36));a.fill(controls,tabs);
        a.fill(controls,a.icon(R.drawable.ic_bookmark,t(R.string.bookmark_page),()->{
            String url=web.getUrl();if(!valid(url))return;
            a.settings.edit().putString("fav:"+url,web.getTitle()==null?url:web.getTitle()).apply();a.toast(t(R.string.page_bookmarked));
        }));
        a.fill(controls,a.icon(R.drawable.ic_save,t(R.string.download_from_page),()->{if(valid(web.getUrl()))pageMedia();else a.toast(t(R.string.open_a_link_first));},true));
    }
    void pageMedia(){
        WebView view=web;String url=view.getUrl();
        if(!Instagram.host(Uri.parse(url).getHost())){a.analyze(url,0);return;}
        InstagramWindow.visible(a,view,url,()->{if(view==web)a.analyze(url,0);});
    }
    void show(String url){
        pane.setVisibility(View.VISIBLE);a.scroll.setVisibility(View.GONE);a.nav.setVisibility(View.GONE);
        if(web==null)create();else web.onResume();
        if(url!=null&&!url.trim().isEmpty())go(url);
        else if(!valid(web.getUrl())){address.requestFocus();address.postDelayed(()->a.getSystemService(InputMethodManager.class).showSoftInput(address,0),220);}
    }
    void hide(){
        if(video!=null)exitFullscreen();
        pane.setVisibility(View.GONE);if(web!=null)web.onPause();a.scroll.setVisibility(View.VISIBLE);a.nav.setVisibility(View.VISIBLE);
    }
    void go(String s){
        s=s.trim();if(s.isEmpty())return;
        if(!s.matches("(?i)^https?://.*")&&s.matches("(?i)^[\\w.-]+\\.[a-z]{2,}(:\\d+)?([/?#].*)?$"))s="https://"+s;
        if(!valid(s)){
            if(s.contains("://")||s.startsWith("javascript:")||s.startsWith("data:")){a.toast(t(R.string.invalid_address));return;}
            s="https://duckduckgo.com/?q="+Uri.encode(s);
        }
        a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();web.requestFocus();web.loadUrl(s);
    }
    void privacy(){
        LinearLayout p=a.sheet(t(R.string.browser_protection));
        a.add(p,a.text(t(R.string.requests_blocked_on_this_page)+counts.get(web).get(),16,a.ink,true),-1,-2,14);
        a.add(p,a.text(t(R.string.the_browser_blocks_known_ad_and),14,a.muted,false),-1,-2,9);
        a.add(p,a.btn(block?t(R.string.disable_blocking_and_reload):t(R.string.enable_blocking_and_reload),a.tint,a.accent,()->{
            block=!block;a.settings.edit().putBoolean("block",block).apply();a.modal.dismiss();web.reload();
        }),-1,-2,12);
        a.add(p,a.btn(t(R.string.clear_browsing_data),a.paper,a.ink,()->{
            new AlertDialog.Builder(a).setMessage(t(R.string.clear_cookies_and_site_data_and)).setNegativeButton(t(R.string.cancel),null).setPositiveButton(t(R.string.clear),(d,w)->{
                web.clearCache(true);CookieManager.getInstance().removeAllCookies(null);WebStorage.getInstance().deleteAllData();
                a.modal.dismiss();a.page(0);destroy();a.browser=null;
            }).show();
        }),-1,-2,9);
    }
    void back(){if(video!=null)exitFullscreen();else if(web.canGoBack())web.goBack();else a.page(0);}
    void exitFullscreen(){
        if(video==null)return;
        ((ViewGroup)video.getParent()).removeView(video);video=null;videoEnd.onCustomViewHidden();
    }
    void tabList(){
        LinearLayout p=a.sheet(t(R.string.tabs));
        a.add(p,a.btn(t(R.string.new_tab),a.tint,a.accent,()->{
            if(pages.size()>=8){a.toast(t(R.string.close_a_tab_first));return;}
            a.modal.dismiss();create();show(null);
        }),-1,-2,10);
        for(WebView v:pages){
            LinearLayout row=a.box(true);a.add(p,row,-1,-2,8);
            TextView t=a.btn(v.getTitle()==null?t(R.string.new_page):v.getTitle(),web==v?a.tint:a.paper,a.ink,()->{a.modal.dismiss();switchTo(v);});
            t.setMaxLines(2);a.fill(row,t);row.addView(a.icon(R.drawable.ic_close,t(R.string.close_tab),()->{
                a.modal.dismiss();pages.remove(v);counts.remove(v);window.removeView(v);v.destroy();
                if(pages.isEmpty()){web=null;a.page(0);}else switchTo(v==web?pages.get(pages.size()-1):web);
            }));
        }
    }
    void switchTo(WebView v){
        for(WebView other:pages)if(other!=v){other.setVisibility(View.GONE);other.onPause();}
        web=v;v.setVisibility(View.VISIBLE);v.onResume();tabs.setText(String.valueOf(pages.size()));address.setText(valid(v.getUrl())?v.getUrl():"");shield.setText(block?String.valueOf(counts.get(v).get()):"–");
        progress.setProgress(v.getProgress());progress.setVisibility(v.getProgress()==100?View.INVISIBLE:View.VISIBLE);
    }
    void destroy(){for(WebView v:pages){window.removeView(v);v.destroy();}pages.clear();a.outer.removeView(pane);}
    void create(){
        final WebView v=new WebView(a);
        AtomicInteger hits=new AtomicInteger();counts.put(v,hits);
        v.setBackgroundColor(Color.WHITE);
        WebSettings cfg=v.getSettings();cfg.setJavaScriptEnabled(true);cfg.setDomStorageEnabled(true);cfg.setSafeBrowsingEnabled(true);
        cfg.setAllowFileAccess(false);cfg.setAllowContentAccess(false);cfg.setJavaScriptCanOpenWindowsAutomatically(false);cfg.setSupportMultipleWindows(true);
        cfg.setMediaPlaybackRequiresUserGesture(true);cfg.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        cfg.setBuiltInZoomControls(true);cfg.setDisplayZoomControls(false);cfg.setUseWideViewPort(true);cfg.setLoadWithOverviewMode(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(v,false);
        v.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){return !valid(req.getUrl().toString());}
            public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest req){
                if(block&&!req.isForMainFrame()){
                    if(!ready)load(a);
                    if(denied(req.getUrl().getHost())){
                        int n=hits.incrementAndGet();
                        w.post(()->{if(w==web)shield.setText(String.valueOf(n));});
                        return new WebResourceResponse("text/plain","utf-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
                    }
                }
                return null;
            }
            public void onPageStarted(WebView w,String url,Bitmap ico){
                hits.set(0);if(w==web){shield.setText(block?"0":"–");address.setText(url);}
            }
            public void doUpdateVisitedHistory(WebView w,String url,boolean reload){if(w==web&&!address.hasFocus())address.setText(url);}
            public void onPageFinished(WebView w,String url){
                if(block)w.evaluateJavascript("(()=>{let t=document.createElement('style'); t.textContent='ins.adsbygoogle,iframe[src*=\"doubleclick.net\"],[id^=\"div-gpt-ad\"],[id^=\"google_ads_iframe\"],.ad-banner,.ad-container,.advertisement,ytm-promoted-sparkles-web-renderer,ytm-promoted-video-renderer,ytd-ad-slot-renderer,ytm-ad-slot-renderer{display:none!important}'; document.head?.append(t)})()",null);
            }
            public void onReceivedError(WebView w,WebResourceRequest req,WebResourceError err){if(w==web&&req.isForMainFrame())a.toast(t(R.string.could_not_open_the_page_check));}
            public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
                pages.remove(view);window.removeView(view);counts.remove(view);view.destroy();
                if(web==view){web=null;if(pages.isEmpty())a.page(0);else switchTo(pages.get(0));}
                return true;
            }
        });
        v.setWebChromeClient(new WebChromeClient(){
            public void onProgressChanged(WebView w,int pct){if(w==web){progress.setProgress(pct);progress.setVisibility(pct<100?View.VISIBLE:View.INVISIBLE);}}
            public void onShowCustomView(View view,CustomViewCallback cb){if(video!=null){cb.onCustomViewHidden();return;}video=view;videoEnd=cb;a.addContentView(view,new ViewGroup.LayoutParams(-1,-1));}
            public void onHideCustomView(){exitFullscreen();}
        });
        v.setDownloadListener((url,ua,disposition,mime,size)->{if(valid(url)&&v==web)a.analyze(url,0);});
        v.setOnLongClickListener(view->{
            WebView.HitTestResult hit=v.getHitTestResult();if(hit==null||!valid(hit.getExtra()))return false;
            String u=hit.getExtra();LinearLayout p=a.sheet(t(R.string.link));
            a.add(p,a.btn(t(R.string.show_download_options),a.tint,a.accent,()->a.analyze(u,0)),-1,-2,8);
            a.add(p,a.btn(t(R.string.open_in_new_tab),a.paper,a.ink,()->{if(pages.size()<8){a.modal.dismiss();create();go(u);}else a.toast(t(R.string.tab_limit_reached));}),-1,-2,8);
            return true;
        });
        pages.add(v);window.addView(v,new FrameLayout.LayoutParams(-1,-1));switchTo(v);
    }
}
