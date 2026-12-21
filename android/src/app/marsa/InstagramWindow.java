package app.marsa;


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
        v.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
                return !trusted(request.getUrl());
            }
        });
        a.add(p,v,-1,1,8);v.getLayoutParams().height=a.getResources().getDisplayMetrics().heightPixels/2;
        v.setOnTouchListener((view,event)->{view.getParent().requestDisallowInterceptTouchEvent(true);return false;});
        LinearLayout row=a.box(true);a.add(p,row,-1,-2,10);
        a.fill(row,a.btn("اختيار الوسائط",a.navy,a.mint,()->{
            String actual=v.getUrl();
            if(actual==null||!trusted(Uri.parse(actual))||!target.equals(Instagram.canonical(actual))){
                a.toast("اعرض الرابط المطلوب أولًا. يمكنك إعادة فتحه من الزر المجاور.");return;
            }
            visible(a,v,actual,()->a.toast("لم تظهر وسائط قابلة للحفظ. انتظر اكتمال العرض أو تحقّق من صلاحية الرابط."));
        }));
        a.gap(row,6);
        row.addView(a.btn(story?"فتح القصة":"فتح المنشور",a.tint,a.accent,()->v.loadUrl(target)));
        a.add(p,a.btn("تسجيل الدخول إلى إنستغرام",a.paper,a.accent,()->{
            String next=Uri.parse(target).getPath();
            v.loadUrl("https://www.instagram.com/accounts/login/?next="+Uri.encode(next));
        }),-1,-2,6);
        v.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(android.view.View view){}
            public void onViewDetachedFromWindow(android.view.View view){
                v.stopLoading();new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{p.removeView(v);v.destroy();});
            }
        });
        v.loadUrl(target);
    }
    static void visible(Main a,WebView view,String url,Runnable empty){
        boolean story=url.contains("/stories/");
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
            Info media=new Info(url);media.title=story?"Instagram Story":"Instagram";
            String canonical=Instagram.canonical(url);
            if(canonical!=null)media.source=canonical;
            try{
                JSONArray items=new JSONArray(value);
                for(int i=0;i<items.length();i++){
                    JSONArray pair=items.getJSONArray(i);
                    Instagram.add(media,pair.getString(1),"VIDEO".equals(pair.getString(0)));
                    if(story&&!media.more.isEmpty())break;
                }
            }catch(Exception ignored){}
            if(media.more.isEmpty())empty.run();else a.gallery(media);
        });
    }
}
