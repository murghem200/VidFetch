package app.marsa;

import static app.marsa.Lang.t;


import android.net.Uri;
import android.webkit.*;
import android.widget.*;
import org.json.*;

import static app.marsa.Engine.*;

/** First-party page shown only by an explicit user action. No native JS bridge or cookie export. */
final class InstagramWindow {
    static boolean trusted(Uri u){
        return u!=null&&"https".equals(u.getScheme())&&Instagram.host(u.getHost())&&u.getUserInfo()==null;
    }
    static void show(Main a,String target){
        boolean story=target.contains("/stories/");
        LinearLayout p=a.sheet("www.instagram.com");
        WebView v=new WebView(a);
        WebSettings settings=v.getSettings();
        settings.setAllowContentAccess(false);settings.setAllowFileAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setDomStorageEnabled(true);settings.setJavaScriptEnabled(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(v,false);
        TextView status=a.text(t(R.string.download_options_appear_when_the_requested),13,a.muted,false);
        Story scan=story?new Story(a,v,target,status):null;
        if(story){
            a.add(p,status,-1,-2,4);
            // Request the browser layout instead of the mobile "open in app" landing page.
            settings.setUserAgentString(settings.getUserAgentString()
                .replaceFirst("[(]Linux[^)]*[)]","(X11; Linux x86_64)").replace(" Mobile "," "));
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
            settings.setBuiltInZoomControls(true);
            settings.setDisplayZoomControls(false);
        }
        v.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon){
                if(scan!=null)scan.stop();
            }
            @Override public void onPageFinished(WebView view,String url){
                if(scan!=null&&url.equals(view.getUrl()))scan.start(false);
            }
            @Override public void doUpdateVisitedHistory(WebView view,String url,boolean reload){
                if(scan!=null&&target.equals(Instagram.canonical(url)))scan.start(false);
            }
            @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error){
                if(scan!=null&&request.isForMainFrame()){
                    scan.stop();status.setText(t(R.string.instagram_could_not_load_check_your));
                }
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
                return !trusted(request.getUrl());
            }
        });
        a.add(p,v,-1,1,8);v.getLayoutParams().height=a.getResources().getDisplayMetrics().heightPixels/2;
        v.setOnTouchListener((view,event)->{view.getParent().requestDisallowInterceptTouchEvent(true);return false;});
        LinearLayout row=a.box(true);a.add(p,row,-1,-2,10);
        a.fill(row,a.btn(story?t(R.string.find_story):t(R.string.select_media),a.navy,a.mint,()->{
            if(scan!=null){scan.start(true);return;}
            String actual=v.getUrl();
            if(actual==null||!trusted(Uri.parse(actual))||!target.equals(Instagram.canonical(actual))){
                a.toast(t(R.string.open_the_requested_link_first_use));return;
            }
            visible(a,v,actual,()->a.toast(t(R.string.no_downloadable_media_found_wait_for)));
        }));
        a.gap(row,6);
        row.addView(a.btn(story?t(R.string.open_story):t(R.string.open_post),a.tint,a.accent,()->v.loadUrl(target)));
        a.add(p,a.btn(t(R.string.sign_in_to_instagram),a.paper,a.accent,()->{
            String next=Uri.parse(target).getPath();
            v.loadUrl("https://www.instagram.com/accounts/login/?next="+Uri.encode(next));
        }),-1,-2,6);
        v.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(android.view.View view){}
            public void onViewDetachedFromWindow(android.view.View view){
                if(scan!=null)scan.stop();
                v.stopLoading();new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{p.removeView(v);v.destroy();});
            }
        });
        v.loadUrl(target);
    }
    static void visible(Main a,WebView view,String url,Runnable empty){
        if(Uri.parse(url).getPathSegments().contains("stories")){
            String target=Instagram.canonical(url);
            if(target==null||!target.contains("/stories/")){a.toast(t(R.string.story_not_found_check_that_you));return;}
            new Story(a,view,target,null).start(true);
            return;
        }
        String script="(()=>{const root=document.querySelector('article')||document.querySelector('main')||document;"
            +"if(location.pathname.startsWith('/accounts/'))return [];"
            +"return Array.from(root.querySelectorAll('video,img')).filter(x=>{let r=x.getBoundingClientRect(),style=getComputedStyle(x);"
            +"return style.visibility!=='hidden'&&style.opacity!=='0'&&r.width>=125&&r.height>=140&&r.bottom>0&&r.top<innerHeight&&r.left<innerWidth&&r.right>0})"
            +".map(x=>{let r=x.getBoundingClientRect(),url=x.currentSrc||x.src;"
            +"if(x.tagName==='IMG'&&x.srcset){let items=x.srcset.split(',').map(t=>t.trim().split(/ +/)).filter(t=>t.length===2&&t[1].endsWith('w'));"
            +"items.sort((a,b)=>parseInt(b[1])-parseInt(a[1]));if(items.length)url=items[0][0]}"
            +"return [x.tagName,url,Math.min(r.right,innerWidth)-Math.max(r.left,0)]}).sort((a,b)=>b[2]-a[2]).slice(0,35)})()";
        view.evaluateJavascript(script,value->{
            if(a.isDestroyed()||a.isFinishing()||!view.isAttachedToWindow()||!url.equals(view.getUrl()))return;
            Info media=new Info(url);media.title="Instagram";
            String canonical=Instagram.canonical(url);
            if(canonical!=null)media.source=canonical;
            try{
                JSONArray items=new JSONArray(value);
                for(int i=0;i<items.length();i++){
                    JSONArray pair=items.getJSONArray(i);
                    Instagram.add(media,pair.getString(1),"VIDEO".equals(pair.getString(0)));
                }
            }catch(Exception ignored){}
            if(media.more.isEmpty())empty.run();else a.gallery(media);
        });
    }
}
