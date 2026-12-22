package app.marsa;

import static app.marsa.Lang.t;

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
    static String canonical(String url){
        if(url==null)return null;
        Uri uri=Uri.parse(url);
        if(!valid(url)||!host(uri.getHost()))return null;
        List<String> path=uri.getPathSegments();
        if(path.size()>=2&&path.get(0).equals("stories")&&path.get(1).matches("[a-zA-Z0-9._]{1,30}")
                &&!path.get(1).equalsIgnoreCase("highlights")&&!path.get(1).matches("[.]+")){
            String id=path.size()==3?path.get(2):path.size()==2?uri.getQueryParameter("story_media_id"):null;
            if(id!=null&&id.matches("[0-9]{6,25}(_[0-9]{1,25})?"))
                return "https://www.instagram.com/stories/"+path.get(1).toLowerCase(Locale.ROOT)+"/"+id.split("_")[0]+"/";
            return null;
        }
        int i=path.indexOf("p");
        if(i>=0&&i<=1&&path.size()==i+2&&path.get(i+1).matches("[a-zA-Z0-9_-]{3,64}"))
            return "https://www.instagram.com/p/"+path.get(i+1)+"/";
        return null;
    }
    static boolean matches(JSONObject obj,String key){
        if(key.equals(obj.optString("code"))||key.equals(obj.optString("shortcode")))return true;
        String number=obj.optString("pk",obj.optString("id")).split("_",2)[0];
        if(!number.matches("[0-9]{1,25}"))return false;
        java.math.BigInteger x=new java.math.BigInteger(number);
        String chars="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
        StringBuilder out=new StringBuilder();
        while(x.signum()>0){out.append(chars.charAt(x.intValue()&63));x=x.shiftRight(6);}
        return key.equals(out.reverse().toString());
    }
    static boolean albumMatches(JSONObject obj,String key){
        if(matches(obj,key))return true;
        JSONArray children=obj.optJSONArray("carousel_media");
        JSONObject side=obj.optJSONObject("edge_sidecar_to_children");
        if(side!=null)children=side.optJSONArray("edges");
        for(int i=0;children!=null&&i<Math.min(35,children.length());i++){
            JSONObject child=children.optJSONObject(i);
            if(child!=null&&child.optJSONObject("node")!=null)child=child.optJSONObject("node");
            if(child!=null&&matches(child,key))return true;
        }
        return false;
    }
    static boolean cdn(String u){
        if(!valid(u))return false;
        Uri uri=Uri.parse(u);String h=uri.getHost();
        return "https".equals(uri.getScheme())&&h!=null&&(h.endsWith(".cdninstagram.com")||h.endsWith(".fbcdn.net")||h.endsWith(".instagram.com"));
    }
    static boolean relay(String value){
        if(value==null||!value.startsWith("https://")||!valid(value))return false;
        Uri uri=Uri.parse(value);
        return uri.getPort()==-1&&uri.getUserInfo()==null&&uri.getHost()!=null
            &&uri.getHost().matches("p(?:-[a-z0-9]+)?\\.insnoop\\.com");
    }
    static boolean file(String url){return cdn(url)||relay(url);}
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
    static String thumbnail(JSONArray list){
        String choice="";int distance=Integer.MAX_VALUE;
        for(int i=0;list!=null&&i<list.length();i++){
            JSONObject f=list.optJSONObject(i);if(f==null)continue;
            String u=f.optString("url",f.optString("src",""));
            int w=f.optInt("width",f.optInt("config_width"));
            int delta=Math.abs(w-400);
            if(w>0&&delta<distance&&cdn(u)){choice=u;distance=delta;}
        }
        return choice;
    }
    static void add(Info a,String u,boolean video){
        if(!file(u)||u.contains("t51.2885-19")||u.contains("t51.82787-19")||u.contains("profile_pic")||a.more.size()>=35||a.more.containsKey(u))return;
        a.more.put(u,(video?t(R.string.video):t(R.string.image))+"  "+(a.more.size()+1));a.batch=true;
    }
    static boolean hasMusic(JSONObject o){
        JSONArray stickers=o.optJSONArray("story_music_stickers");
        JSONObject metadata=o.optJSONObject("music_metadata");
        return stickers!=null&&stickers.length()>0||metadata!=null&&metadata.length()>0;
    }
    static void item(Info a,JSONObject o){item(a,o,0);}
    static void item(Info a,JSONObject o,int level){
        if(o==null||level>2)return;
        JSONArray children=o.optJSONArray("carousel_media");
        JSONObject side=o.optJSONObject("edge_sidecar_to_children");
        if(side!=null)children=side.optJSONArray("edges");
        if(children!=null){
            for(int i=0;i<children.length()&&i<35;i++){
                JSONObject child=children.optJSONObject(i);
                if(child!=null)item(a,child.has("node")?child.optJSONObject("node"):child,level+1);
            }
            return;
        }
        String video=best(o.optJSONArray("video_versions"));
        if(video.isEmpty())video=best(o.optJSONArray("video_resources"));
        if(video.isEmpty())video=o.optString("video_url","");
        if(file(video)){
            add(a,video,true);
            JSONObject pics=o.optJSONObject("image_versions2");
            String preview=pics==null?o.optString("display_url",""):thumbnail(pics.optJSONArray("candidates"));
            if(file(preview))a.covers.put(video,preview);
            if(a.source.contains("/stories/"))a.requireAudio=o.optBoolean("has_audio")||hasMusic(o);
            return;
        }
        if(o.optBoolean("is_video")||o.optInt("media_type")==2||o.has("video_dash_manifest")&&!o.isNull("video_dash_manifest"))return;
        JSONObject images=o.optJSONObject("image_versions2");
        JSONArray sizes=images!=null?images.optJSONArray("candidates"):o.optJSONArray("display_resources");
        String image=best(sizes);
        if(image.isEmpty())image=o.optString("display_url","");
        if(a.source.contains("/stories/")){
            String audio=o.optString("audio_url","");
            if(file(image)&&file(audio)){
                a.storyAudio=audio;a.requireAudio=true;
                add(a,image,true);a.covers.put(image,image);
                return;
            }
            if(hasMusic(o)||o.optBoolean("has_audio")||!audio.isEmpty()&&!"null".equals(audio)){
                a.missingAudio=true;return;
            }
        }
        add(a,image,false);
        String small=thumbnail(sizes);
        if(cdn(small))a.covers.put(image,small);
    }
    static void search(Info a,Object value,String id,boolean story,int depth,int[] limit){
        if(depth>36||--limit[0]<0||!a.more.isEmpty())return;
        if(value instanceof JSONObject){
            JSONObject o=(JSONObject)value;
            if(story?id.equals(o.optString("pk").split("_",2)[0])||id.equals(o.optString("id").split("_",2)[0])||id.equals(o.optString("pk_id")):
                albumMatches(o,id))item(a,o);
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
        Info a=new Info(url);a.title="Instagram "+id;a.source=url;
        int[] budget={65000};
        for(Element script:d.select("script[type=application/json],script[type=application/ld+json]")){
            String raw=script.data();if(!raw.contains(id)&&!raw.contains("carousel_media")&&!raw.contains("edge_sidecar_to_children"))continue;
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
    static Info resolve(android.content.Context c,Run run,String target)throws Exception{
        boolean story=target.contains("/stories/");
        Info page=null;int storyError=R.string.story_lookup_failed;
        if(story){
            try{page=read(target,run);}catch(Exception ignored){run.check();}
            if(page!=null){page.source=target;return page;}
            if(Transfers.prefs(c).getBoolean("storyProvider",true)){
                try{
                    JSONObject result=new JSONObject(exec(c,run,c.getCacheDir(),false,26,"public-story",target));
                    if("missing_audio".equals(result.optString("state")))throw new StoryUnavailable(R.string.story_no_sound);
                    if("private".equals(result.optString("state")))throw new StoryUnavailable(R.string.story_private);
                    if(Uri.parse(target).getLastPathSegment().equals(result.optString("pk"))){
                        Info found=new Info(target);found.title="Instagram Story "+result.getString("pk");
                        found.source=target;item(found,result);
                        if(found.more.size()==1)return found;
                    }
                    if("unavailable".equals(result.optString("state")))storyError=R.string.story_missing;
                }catch(StoryUnavailable e){throw e;}catch(Exception ignored){run.check();}
            }
        }
        // The normal page can be a shell. The extractor also handles image-only carousels.
        if(!story){
            try{page=read(target.substring(0,target.length()-1),run);}catch(Exception ignored){run.check();}
            if(page!=null&&page.more.size()>1){page.source=target;return page;}
        }
        try{
            String result=exec(c,run,c.getCacheDir(),false,32,"instagram-media",target);
            JSONObject product=new JSONObject(result);
            Info media=new Info(target);media.source=target;
            media.title=(story?"Story ":"Instagram ")+Uri.parse(target).getLastPathSegment();
            item(media,product);
            if(media.missingAudio)storyError=R.string.story_no_sound;
            if(!media.more.isEmpty()){
                if(!story&&media.more.size()==1&&media.more.values().iterator().next().startsWith(t(R.string.video)))return null;
                return media;
            }
        }catch(Exception ignored){run.check();}
        if(story)throw new StoryUnavailable(Transfers.prefs(c).getBoolean("storyProvider",true)?
            storyError:R.string.story_disabled);
        if(page!=null){page.source=target;return page;}
        throw new IOException(t(R.string.the_public_page_did_not_provide));
    }
    static final class StoryUnavailable extends IOException{
        final int label;
        StoryUnavailable(int label){this.label=label;}
    }
    static Info read(String url,Run run)throws Exception{
        HttpURLConnection h=open(url,run,0,"");
        try(InputStream in=h.getInputStream()){
            String target=h.getURL().toString();
            if(!host(h.getURL().getHost())||!type(h).contains("html"))return null;
            if(url.contains("/stories/")&&!url.equals(canonical(target)))return null;
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[16384];int n;
            while(data.size()<6000000&&(n=in.read(buf))!=-1){run.check();data.write(buf,0,n);}
            return parse(Jsoup.parse(data.toString("UTF-8"),target),url.contains("/stories/")?url:target);
        }finally{h.disconnect();run.http=null;}
    }
}
