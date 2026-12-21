package app.marsa;

import android.net.Uri;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.io.*;
import java.net.*;
import java.util.*;
import static app.marsa.Engine.*;

/** Read only media exposed by the requested page. Never copy session cookies. */
final class Instagram {
    static boolean host(String h){
        return h!=null && (h.equalsIgnoreCase("instagram.com")||h.toLowerCase(Locale.ROOT).endsWith(".instagram.com"));
    }
    static boolean cdn(String u){
        if(!valid(u))return false;
        Uri uri=Uri.parse(u);String h=uri.getHost();
        return "https".equals(uri.getScheme())&&h!=null&&(h.endsWith(".cdninstagram.com")||h.endsWith(".fbcdn.net")||h.endsWith(".instagram.com"));
    }
    static String best(JSONArray list){
        String url="";long score=-1;
        if(list!=null)for(int i=0;i<list.length();i++){
            JSONObject f=list.optJSONObject(i);if(f==null)continue;
            String u=f.optString("url",f.optString("src",""));
            long area=(long)f.optInt("width",f.optInt("config_width"))*f.optInt("height",f.optInt("config_height"));
            if(cdn(u)&&area>score){score=area;url=u;}
        }
        return url;
    }
    static void add(Info a,String u,boolean video){
        if(!cdn(u)||a.more.size()>=35||a.more.containsKey(u))return;
        a.more.put(u,(video?"فيديو":"صورة")+"  "+(a.more.size()+1));a.batch=true;
    }
    static void item(Info a,JSONObject o){
        if(o==null)return;
        JSONArray children=o.optJSONArray("carousel_media");
        JSONObject side=o.optJSONObject("edge_sidecar_to_children");
        if(side!=null)children=side.optJSONArray("edges");
        if(children!=null){
            for(int i=0;i<children.length()&&i<35;i++){
                JSONObject child=children.optJSONObject(i);
                if(child!=null)item(a,child.has("node")?child.optJSONObject("node"):child);
            }
            return;
        }
        String video=best(o.optJSONArray("video_versions"));
        if(video.isEmpty())video=o.optString("video_url","");
        if(cdn(video)){add(a,video,true);return;}
        if(o.optBoolean("is_video")||o.optInt("media_type")==2)return;
        JSONObject images=o.optJSONObject("image_versions2");
        String image=best(images!=null?images.optJSONArray("candidates"):o.optJSONArray("display_resources"));
        add(a,image.isEmpty()?o.optString("display_url",""):image,false);
    }
    static void search(Info a,Object value,String id,boolean story,int depth,int[] limit){
        if(depth>36||--limit[0]<0||!a.more.isEmpty())return;
        if(value instanceof JSONObject){
            JSONObject o=(JSONObject)value;
            if(story?id.equals(o.optString("pk"))||id.equals(o.optString("id").split("_")[0]):
                id.equals(o.optString("shortcode"))||id.equals(o.optString("code")))item(a,o);
            Iterator<String> it=o.keys();
            while(it.hasNext()&&a.more.isEmpty()&&limit[0]>0)search(a,o.opt(it.next()),id,story,depth+1,limit);
        }else if(value instanceof JSONArray){
            JSONArray array=(JSONArray)value;
            for(int i=0;i<array.length()&&a.more.isEmpty()&&limit[0]>0;i++)search(a,array.opt(i),id,story,depth+1,limit);
        }
    }
    static Info parse(Document d,String url){
        Uri uri=Uri.parse(url);List<String> path=uri.getPathSegments();
        if(!host(uri.getHost())||path.size()<2)return null;
        boolean story=path.get(0).equals("stories");
        if(story&&path.size()<3||!story&&!path.contains("p"))return null;
        String id=story?path.get(2):path.get(path.size()-1);
        Info a=new Info(url);a.title="Instagram "+id;
        int[] budget={65000};
        for(Element script:d.select("script[type=application/json],script[type=application/ld+json]")){
            String raw=script.data();if(!raw.contains(id))continue;
            try{search(a,new JSONTokener(raw).nextValue(),id,story,0,budget);}catch(JSONException ignored){}
            if(!a.more.isEmpty())return a;
        }
        if(!story&&d.select("meta[property=og:video],meta[property=og:video:url]").isEmpty()){
            Element canonical=d.selectFirst("meta[property=og:url]");
            if(canonical!=null&&!Uri.parse(canonical.attr("content")).getPathSegments().contains(id))return null;
            for(Element el:d.select("meta[property=og:image]")){
                String src=el.attr("content");
                if(!src.contains("t51.2885-19")&&!src.contains("profile_pic"))add(a,src,false);
            }
        }
        return a.more.isEmpty()?null:a;
    }
    static Info read(String url,Run run)throws Exception{
        HttpURLConnection h=open(url,run,0,"");
        try(InputStream in=h.getInputStream()){
            String target=h.getURL().toString();
            if(!host(h.getURL().getHost())||!type(h).contains("html"))return null;
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[16384];int n;
            while(data.size()<6000000&&(n=in.read(buf))!=-1){run.check();data.write(buf,0,n);}
            return parse(Jsoup.parse(data.toString("UTF-8"),target),target);
        }finally{h.disconnect();run.http=null;}
    }
}
