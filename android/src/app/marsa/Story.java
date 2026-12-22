package app.marsa;

import android.net.Uri;
import android.webkit.WebView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import static app.marsa.Lang.t;

/** One bounded scan of one story in a user-visible WebView. */
final class Story {
    private final Main activity;
    private final WebView view;
    private final String target;
    private final TextView status;
    private int generation;
    private boolean picked;
    private static String script;

    Story(Main activity, WebView view, String target, TextView status) {
        this.activity=activity;
        this.view=view;
        this.target=target;
        this.status=status;
    }

    private String script() throws Exception {
        if(script==null){
            try(InputStream in=activity.getAssets().open("story.js");
                ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];
                for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);
                script=out.toString("UTF-8");
            }
        }
        return script;
    }

    void stop(){generation++;}

    void start(boolean manual){
        if(picked)return;
        int token=++generation;
        if(status!=null)status.setText(t(R.string.checking_the_visible_story));
        scan(token,manual,manual?8:40);
    }

    private void report(int label){
        if(status!=null)status.setText(t(label));else activity.toast(t(label));
    }

    private boolean active(int token){
        return token==generation&&!picked&&!activity.isDestroyed()&&!activity.isFinishing()
            &&view.isAttachedToWindow()&&view.isShown()&&(status!=null||activity.modal==null||!activity.modal.isShowing());
    }

    private boolean matches(){
        String url=view.getUrl();
        if(url==null||!url.startsWith("https://www.instagram.com/"))return false;
        String actual=Instagram.canonical(url);
        return target.equals(actual);
    }

    private void moved(){
        String url=view.getUrl();
        report(url!=null&&url.startsWith("https://www.instagram.com/stories/")?
            R.string.the_page_moved_to_another_story:R.string.sign_in_here_if_instagram_asks);
    }

    private void scan(int token,boolean manual,int remaining){
        if(!active(token))return;
        if(!matches()){moved();return;}
        String id=Uri.parse(target).getLastPathSegment();
        try{
            view.evaluateJavascript(script()+"("+JSONObject.quote(id)+","+manual+")",value->{
                if(!active(token))return;
                if(!matches()){moved();return;}
                if("\"login\"".equals(value)){report(R.string.sign_in_here_if_instagram_asks);return;}
                if(value!=null&&value.startsWith("[")){
                    try{
                        JSONArray entry=new JSONArray(value);
                        String kind=entry.getString(0),url=entry.getString(1),poster=entry.optString(2);
                        Engine.Info media=new Engine.Info(target);
                        media.title="Instagram Story "+id;media.source=target;
                        if(kind.equals("VIDEO")||kind.equals("IMG"))Instagram.add(media,url,kind.equals("VIDEO"));
                        if(!media.more.isEmpty()){
                            if(Instagram.cdn(poster))media.covers.put(url,poster);
                            picked=true;
                            activity.gallery(media);
                            return;
                        }
                    }catch(Exception ignored){}
                }
                if(remaining>0)view.postDelayed(()->scan(token,manual,remaining-1),350);
                else report(manual?R.string.no_direct_file_available_for_this:R.string.story_not_found_check_that_you);
            });
        }catch(Exception ex){report(R.string.instagram_could_not_load_check_your);}
    }
}
