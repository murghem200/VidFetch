package app.marsa;

import static app.marsa.Lang.t;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.system.Os;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.zip.*;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;

final class Engine {
    static final String UA="Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    static final Pattern URLS=Pattern.compile("(?i)https?://[^\\s<>\"\\u200e\\u200f\\u202a-\\u202e]+");
    static final Pattern PROGRESS=Pattern.compile("([\\d.]+)%");
    static final ScheduledExecutorService clock=Executors.newScheduledThreadPool(1);
    static class Run {
        volatile boolean stopped;
        volatile Process proc;
        volatile HttpURLConnection http;
        void cancel(){
            stopped=true;
            Process p=proc;if(p!=null)p.destroyForcibly();
            HttpURLConnection h=http;if(h!=null)new Thread(h::disconnect).start();
        }
        void check() throws IOException {if(stopped)throw new IOException(t(R.string.task_stopped));}
        void progress(int pc,String msg){}
    }
    static boolean valid(String s){
        try{URL u=new URL(s);return ("https".equals(u.getProtocol())||"http".equals(u.getProtocol()))&&!u.getHost().isEmpty()&&u.getUserInfo()==null;}catch(Exception ex){return false;}
    }
    static List<String> links(String s){
        Set<String> out=new LinkedHashSet<>();Matcher m=URLS.matcher(s);
        while(m.find()&&out.size()<100){
            String u=m.group().replaceAll("[،؛。.,!؟]+$","");
            if(u.endsWith(")")&&!u.contains("("))u=u.substring(0,u.length()-1);
            if(valid(u))out.add(u);
        }return new ArrayList<>(out);
    }
    static String size(long n){
        if(n<=0)return "";
        int i=0;double d=n;while(d>=1024&&i<4){d/=1024;i++;}
        return String.format(Locale.US,"%.1f %s",d,new String[]{"B","KB","MB","GB","TB"}[i]);
    }
    static String clean(String s){
        s=s.replaceAll("[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}]"," ").replaceAll("\\s+"," ").trim().replaceAll("^\\.+|[. ]+$","");
        if(s.length()>75)s=s.substring(0,75);
        return s.isEmpty()?"VidFetch":s;
    }
    static String ext(String s){
        int i=s.lastIndexOf('.');String e=i<0?"":s.substring(i+1).toLowerCase(Locale.US);
        return e.matches("[a-z0-9]{1,8}")?e:"";
    }
    static String mime(String ext){
        String m=MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        if(m!=null)return m;
        switch(ext){case "mkv":return "video/x-matroska";case "m4a":return "audio/mp4";case "opus":return "audio/ogg";default:return "application/octet-stream";}
    }
    static String kind(String e){String m=mime(e);return m.startsWith("image/")?t(R.string.image):m.startsWith("video/")?t(R.string.video):m.startsWith("audio/")?t(R.string.audio):t(R.string.action_file);}
    static void erase(File f){
        if(java.nio.file.Files.isSymbolicLink(f.toPath())){f.delete();return;}
        File[] fs=f.listFiles();if(fs!=null)for(File a:fs)erase(a);f.delete();
    }
    static synchronized File runtime(Context c)throws Exception{
        File base=new File(c.getNoBackupFilesDir(),"runtime1"), ready=new File(base,"ready");
        if(!ready.exists()){
            erase(base);base.mkdirs();
            try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(c.getAssets().open("runtime.zip"),131072))){
                ZipEntry e;byte[] buf=new byte[65536];
                while((e=z.getNextEntry())!=null){
                    String name=e.getName();
                    if(name.startsWith("/")||name.contains("../"))throw new IOException();
                    File file=new File(base,name);file.getParentFile().mkdirs();
                    if(name.endsWith(".link")){
                        ByteArrayOutputStream bytes=new ByteArrayOutputStream();int n;
                        while((n=z.read(buf))!=-1)bytes.write(buf,0,n);
                        String target=bytes.toString("UTF-8");
                        if(target.contains("..")||target.startsWith("/"))throw new IOException();
                        Os.symlink(target,file.toString().substring(0,file.toString().length()-5));
                    }else try(OutputStream out=new FileOutputStream(file)){
                        int n;while((n=z.read(buf))!=-1)out.write(buf,0,n);
                    }
                }
            }
            ready.createNewFile();
        }
        return base;
    }
    static String exec(Context c,Run r,File dir,boolean ff,int timeout,String... args)throws Exception{
        r.check();File b=runtime(c);String bin=c.getApplicationInfo().nativeLibraryDir;
        List<String> cmd=new ArrayList<>();
        boolean updater=!ff&&args.length==4&&args[0].equals("update-components");
        if(updater||!ff&&args.length==2&&(args[0].equals("instagram-media")||args[0].equals("public-story"))){
            String script=updater?"component_update.py":args[0].equals("public-story")?"public_story.py":"instagram_media.py";
            try(InputStream in=c.getAssets().open(script)){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] buf=new byte[4096];int count;
                while((count=in.read(buf))!=-1)bytes.write(buf,0,count);
                Collections.addAll(cmd,bin+"/libpython.so","-B","-s","-P","-c",bytes.toString("UTF-8"));
                cmd.addAll(Arrays.asList(args).subList(1,args.length));
            }
            args=new String[0];
        }else if(ff)Collections.addAll(cmd,bin+"/libffmpeg.so","-nostdin","-loglevel","error","-y");
        else Collections.addAll(cmd,bin+"/libpython.so","-m","yt_dlp","--ignore-config","--no-cache-dir","--no-warnings","--no-colors","--socket-timeout","32","--retries","5","--fragment-retries","5","--extractor-retries","2","--ffmpeg-location",bin+"/libffmpeg.so","--js-runtimes","quickjs:"+bin+"/libqjs.so");
        Collections.addAll(cmd,args);
        ProcessBuilder pb=new ProcessBuilder(cmd).redirectErrorStream(true).directory(dir);
        Map<String,String> env=pb.environment();
        env.put("LD_LIBRARY_PATH",b+"/python/usr/lib:"+b+"/ffmpeg/usr/lib");
        env.put("PYTHONHOME",b+"/python/usr");File chosen=updater?null:Updates.active(c);
        env.put("PYTHONPATH",(chosen==null?"":chosen+File.pathSeparator)+b+"/modules");
        env.put("PYTHONDONTWRITEBYTECODE","1");env.put("PYTHONUTF8","1");
        env.put("SSL_CERT_FILE",(chosen==null?b+"/modules":chosen.toString())+"/certifi/cacert.pem");env.put("HOME",c.getFilesDir().toString());
        env.put("TMPDIR",c.getCacheDir().toString());env.put("PATH",env.get("PATH")+":"+bin);
        r.check();Process p=pb.start();r.proc=p;
        ScheduledFuture<?> timer=clock.schedule(()->{if(p.isAlive())p.destroyForcibly();},timeout,TimeUnit.SECONDS);
        StringBuilder out=new StringBuilder();String last="";
        try(BufferedReader br=new BufferedReader(new InputStreamReader(p.getInputStream(),"UTF-8"))){
            r.check();String s;
            while((s=br.readLine())!=null){
                r.check();if(s.startsWith("{")){
                    if(out.length()+s.length()>16000000)throw new IOException(t(R.string.too_much_data_select_a_single));
                    out.append(s).append('\n');
                }else{
                    if(s.startsWith("[download]")){
                        Matcher m=PROGRESS.matcher(s);if(m.find())r.progress((int)Double.parseDouble(m.group(1)),t(R.string.downloading));
                    }else if(s.startsWith("[Merger]")||s.startsWith("[ExtractAudio]"))r.progress(-1,t(R.string.preparing_file));
                    if(!s.trim().isEmpty())last=s;
                }
            }
            r.check();if(p.waitFor()!=0&&out.length()==0)throw new IOException(last.isEmpty()?t(R.string.connection_timed_out):last);
            return out.toString().trim();
        }finally{timer.cancel(false);r.proc=null;if(p.isAlive())p.destroyForcibly();}
    }
    static String error(Throwable e){
        String s=String.valueOf(e.getMessage()),l=s.toLowerCase(Locale.US);
        if(l.contains("no video formats")||l.contains("no video in this post"))return t(R.string.no_image_links_found_open_the);
        if(l.contains("sign in")||l.contains("login")||l.contains("log in"))return t(R.string.this_site_requires_sign_in_or);
        if(l.contains("ip address is blocked"))return t(R.string.the_site_blocked_this_video_on);
        if(l.contains("this video is unavailable"))return t(R.string.video_unavailable_at_this_link);
        if(l.contains("drm"))return t(R.string.this_content_is_protected_and_cannot);
        if(l.contains("unsupported url"))return t(R.string.no_available_media_found_on_this);
        if(l.contains("resolve host")||l.contains("name resolution"))return t(R.string.could_not_reach_the_site_check);
        if(l.contains("403")||l.contains("forbidden"))return t(R.string.the_site_refused_the_request_try);
        if(l.contains("unexpected_eof")||l.contains("connection reset"))return t(R.string.the_server_closed_the_connection_try);
        if(l.contains("timed out"))return t(R.string.connection_timed_out_try_the_original);
        if(l.contains("no space"))return t(R.string.not_enough_storage);
        s=s.replaceAll("https?://\\S+","…").replace("ERROR: ","");
        return s.equals("null")?t(R.string.could_not_complete_this_action):s.substring(0,Math.min(s.length(),220));
    }
    static HttpURLConnection open(String url,Run r,long start,String tag)throws Exception{
        boolean publicRelay=Instagram.relay(url);
        for(int i=0;i<9;i++){
            if(publicRelay&&!Instagram.relay(url)&&!Instagram.cdn(url))throw new IOException(t(R.string.invalid_link));
            r.check();if(!valid(url))throw new IOException(t(R.string.invalid_link));
            HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();r.http=h;
            h.setConnectTimeout(13000);h.setReadTimeout(20000);h.setInstanceFollowRedirects(false);
            if(Instagram.cdn(url))h.setRequestProperty("Referer","https://www.instagram.com/");
            h.setRequestProperty("User-Agent",UA);h.setRequestProperty("Accept-Encoding","identity");
            if(start>0){h.setRequestProperty("Range","bytes="+start+"-");if(!tag.isEmpty())h.setRequestProperty("If-Range",tag);}
            int status=h.getResponseCode();
            if(status>=300&&status<400&&h.getHeaderField("Location")!=null){
                url=new URL(h.getURL(),h.getHeaderField("Location")).toString();h.disconnect();continue;
            }
            if(status<200||status>=300){h.disconnect();throw new IOException("HTTP "+status);}
            return h;
        }throw new IOException(t(R.string.too_many_redirects));
    }
    static String type(HttpURLConnection h){String t=h.getContentType();return t==null?"":t.split(";")[0].trim().toLowerCase(Locale.US);}
    static class Option {
        String title,sub,url,mode,fmt,ext,mirrors=""; int width,height,bitrate,fps;long exactBytes; File prepared; double duration;
        Option(String a,String b,String u,String m,String f,String e){title=a;sub=b;url=u;mode=m;fmt=f;ext=e;}
    }
    static class Info {
        String title,host,thumb="",source=""; double duration;
        String storyAudio="";
        boolean requireAudio,missingAudio;
        final Map<String,String> covers=new HashMap<>();
        boolean batch;
        List<Option> options=new ArrayList<>();
        LinkedHashMap<String,String> more=new LinkedHashMap<>();
        Info(String u){host=Uri.parse(u).getHost();title=host;}
        void add(String a,String b,String u,String m,String f,String e){options.add(new Option(a,b,u,m,f,e));}
        void audio(String u,boolean direct,String source){
            for(String x:new String[]{"mp3","m4a","opus","wav"}){
                for(String rate:(x.equals("wav")?new String[]{""}:x.equals("mp3")?new String[]{"128","192","320"}:new String[]{"128","192"}))
                    add(t(R.string.audio_alt)+x.toUpperCase(Locale.US)+(rate.isEmpty()?"":"   "+rate+" kbps"),t(R.string.convert_from_available_source),u,direct?"audio":"extract",rate,x);
            }
        }
    }
    static void collect(Document d,Info a){
        for(Element el:d.select("video,video source,audio,audio source,meta[property=og:video],meta[property=og:audio],meta[property=og:image],meta[name=twitter:image],img,source[srcset],a[href]")){
            if(a.more.size()>=80)break;
            String key=el.hasAttr("content")?"content":el.hasAttr("data-src")?"data-src":el.hasAttr("href")?"href":"src";
            String u=el.absUrl(key);
            if(el.hasAttr("srcset")){
                String[] items=el.attr("srcset").split(",");
                try{u=new URL(new URL(d.baseUri()),items[items.length-1].trim().split("\\s+")[0]).toString();}catch(Exception ignored){}
            }
            if(!valid(u))continue;
            String e=ext(Uri.parse(u).getLastPathSegment()==null?"":Uri.parse(u).getLastPathSegment());
            if(key.equals("href")&&kind(e).equals(t(R.string.action_file))&&!e.matches("pdf|zip|rar|7z|docx?|xlsx?|pptx?|m3u8|mpd|epub"))continue;
            String label=el.tagName().equals("img")||el.attr("property").contains("image")?t(R.string.image):kind(e);
            if(label.equals(t(R.string.image))&&a.thumb.isEmpty())a.thumb=u;
            a.more.put(u,label+"  ·  "+(Uri.parse(u).getLastPathSegment()==null?"":Uri.parse(u).getLastPathSegment()));
        }
    }
    static boolean site(String host){return host.matches("(?i)(.*\\.)?(youtube\\.com|youtu\\.be|youtube-nocookie\\.com|vimeo\\.com|facebook\\.com|fb\\.watch|instagram\\.com|x\\.com|twitter\\.com|tiktok\\.com|soundcloud\\.com|dailymotion\\.com|reddit\\.com|twitch\\.tv|pinterest\\.com|pin\\.it|bilibili\\.com)");}
    static Info inspect(Context c,Run r,String u)throws Exception{
        Info a=new Info(u);String path=Uri.parse(u).getLastPathSegment();if(path==null)path="VidFetch";
        String target=Instagram.canonical(u);
        if(target!=null){
            Info media=Instagram.resolve(c,r,target);
            if(media!=null)return media;
        }
        boolean manifest=ext(path).matches("m3u8|mpd");
        if(!site(a.host)&&!manifest){
            HttpURLConnection h=null;
            try{
                h=open(u,r,0,"");String t=type(h);String disp=h.getHeaderField("Content-Disposition");
                if(t.contains("html")&&disp==null){
                    try(InputStream in=h.getInputStream()){
                        ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;
                        while(bytes.size()<2500000&&(n=in.read(buf))!=-1){r.check();bytes.write(buf,0,n);}
                        Document d=Jsoup.parse(new ByteArrayInputStream(bytes.toByteArray()),null,h.getURL().toString());
                        a.title=d.title().isEmpty()?a.host:d.title();collect(d,a);
                    }
                    if(!a.more.isEmpty()&&a.more.values().stream().allMatch(v->v.startsWith(t(R.string.image)))&&a.more.size()>1){a.batch=true;return a;}
                }else if(!t.contains("mpegurl")&&!t.contains("dash+xml")){
                    if(disp!=null){Matcher m=Pattern.compile("(?i)filename\\*?=(?:UTF-8'')?\"?([^\";]+)").matcher(disp);if(m.find())path=Uri.decode(m.group(1));}
                    String e=ext(path),guess=MimeTypeMap.getSingleton().getExtensionFromMimeType(t);
                    if(guess!=null&&!t.equals("application/octet-stream")&&(e.isEmpty()||!mime(e).split("/")[0].equals(t.split("/")[0])))e=guess;
                    if(e.isEmpty())e="bin";
                    a.title=clean(path.replaceFirst("(?i)\\."+Pattern.quote(e)+"$",""));
                    a.add(kind(e)+"  ·  "+e.toUpperCase(Locale.US),t(R.string.original_file)+size(h.getContentLengthLong()),u,"direct","",e);
                    if(t.startsWith("video/")||t.startsWith("audio/")||kind(e).matches(t(R.string.video_audio)))a.audio(u,true,e);
                    if(t.startsWith("image/")||kind(e).equals(t(R.string.image))){
                        a.thumb=u;
                        if(!e.matches("gif|svg|svgz")){
                            a.add(t(R.string.image_jpg),t(R.string.quality_92_quality),u,"image","92","jpg");
                            a.add(t(R.string.image_jpg),t(R.string.quality_75_quality),u,"image","75","jpg");
                            a.add(t(R.string.image_png),t(R.string.no_added_lossy_compression),u,"image","100","png");
                        }
                    }
                    return a;
                }
            }catch(Exception ex){r.check();if(ex.getMessage()!=null&&ex.getMessage().startsWith("HTTP 404"))throw ex;}
            finally{if(h!=null)h.disconnect();r.http=null;}
        }
        try{
            String data=exec(c,r,c.getCacheDir(),false,155,"--no-playlist","--playlist-end","1","--skip-download","--dump-json","--",u);
            String raw=data.split("\n")[0];JSONObject v=new JSONObject(raw);a.duration=v.optDouble("duration",0);a.title=v.optString("title",a.host);
            if(valid(v.optString("thumbnail")))a.thumb=v.optString("thumbnail");
            JSONArray fs=v.optJSONArray("formats");
            boolean video=false,audio=false;
            List<Option> ranked=new ArrayList<>();
            if(fs!=null)for(int i=fs.length()-1;i>=0;i--){
                JSONObject f=fs.getJSONObject(i);
                String id=f.optString("format_id"),e=f.optString("ext"),vc=f.optString("vcodec"),ac=f.optString("acodec");
                if(!id.matches("[a-zA-Z0-9_.-]+")||e.equals("mhtml")||f.optBoolean("has_drm")||!e.matches("[a-z0-9]{2,6}"))continue;
                int h=f.optInt("height"),w=f.optInt("width");boolean tik="TikTok".equalsIgnoreCase(v.optString("extractor_key"))||a.host.toLowerCase(Locale.US).endsWith("tiktok.com");
                if(vc.equals("bytevc2")||f.optString("format_note").equals("UNPLAYABLE"))continue;
                // Some TikTok web formats report an estimated frame size (540p is mapped to 576p).
                // Retain the representation's advertised tier, then measure the saved video separately.
                Matcher tier=Pattern.compile("_(\\d{3,4})p_").matcher(id);
                boolean estimated=tik&&tier.find()&&w>0&&h>0;
                if(estimated){
                    double factor=Integer.parseInt(tier.group(1))/(double)Math.min(w,h);
                    w=(int)Math.round(w*factor/2)*2;h=(int)Math.round(h*factor/2)*2;
                }
                int resolution=h>0&&w>0?Math.min(w,h):h;
                boolean only=vc.equals("none");if(only&&ac.equals("none"))continue;
                boolean merge=!only&&ac.equals("none");
                String fmt=merge?id+(e.equals("mp4")?"+ba[ext=m4a]/"+id+"+ba":e.equals("webm")?"+ba[ext=webm]/"+id+"+ba":"+ba"):id;
                int fps=(int)Math.round(f.optDouble("fps",0)),br=(int)Math.round(f.optDouble(only?"abr":"tbr",f.optDouble("tbr",0)));
                String rate=only?(br>0?br+" kbps":t(R.string.original)):resolution>0?resolution+"p":t(R.string.original);
                String label=(only?t(R.string.audio):t(R.string.video))+"  ·  "+e.toUpperCase(Locale.US)+"   "+rate;
                String bytes=size(f.optLong("filesize",f.optLong("filesize_approx",0)));
                String detail=(estimated?resolution+"p  ·  "+br+" kbps   ":w>0&&h>0?w+" × "+h+"   ":"")+(fps>0?fps+" fps   ":"")+(merge?t(R.string.merge_audio):bytes.isEmpty()?t(R.string.from_source):"≈ "+bytes);
                Option o=new Option(label,detail,u,"stream",fmt,e);
                o.width=w;o.height=h;o.bitrate=br;o.fps=fps;if(tik&&!merge&&!only)o.exactBytes=f.optLong("filesize",0);
                ranked.add(o);video|=!only;audio|=only||!ac.equals("none");
            }
            Collections.sort(ranked,(x,y)->{
                int k=Long.compare((long)y.width*y.height,(long)x.width*x.height);
                if(k==0)k=Integer.compare(y.height,x.height);
                if(k==0)k=Integer.compare(y.fps,x.fps);
                if(k==0)k=Integer.compare(y.bitrate,x.bitrate);return k;
            });
            LinkedHashMap<String,Option> unique=new LinkedHashMap<>();
            for(Option o:ranked){
                String key=o.title+"|"+o.width+"|"+o.height;
                Option old=unique.get(key);
                if(old==null)unique.put(key,o);
                else if(old.fps==o.fps&&old.bitrate==o.bitrate&&old.exactBytes==o.exactBytes&&!old.fmt.equals(o.fmt)&&old.mirrors.length()<280)
                    old.mirrors+=(old.mirrors.isEmpty()?"":";")+o.fmt;
            }
            a.options.addAll(unique.values());
            if(video||a.options.isEmpty()){
                Option high=null;
                for(Option o:unique.values())if(o.title.startsWith(t(R.string.video))){high=o;break;}
                if(high!=null&&high.height>0){
                    Option best=new Option(t(R.string.video_best_quality),high.ext.toUpperCase(Locale.US)+"   "+high.sub,u,"stream",high.fmt,high.ext);
                    best.exactBytes=high.exactBytes;best.width=high.width;best.height=high.height;best.mirrors=high.mirrors;best.bitrate=high.bitrate;best.fps=high.fps;
                    a.options.add(0,best);
                }else a.options.add(0,new Option(t(R.string.video_best_quality),t(R.string.choose_format_automatically),u,"stream","bv*+ba/b","mkv"));
            }
            if(video||audio)a.audio(u,false,"");
            if(valid(a.thumb))a.more.put(a.thumb,t(R.string.cover_image));
            if(!v.optBoolean("is_live")&&v.optJSONArray("formats")!=null){
                File folder=new File(c.getCacheDir(),"inspected");folder.mkdirs();
                File[] stale=folder.listFiles();if(stale!=null)for(File f:stale)if(System.currentTimeMillis()-f.lastModified()>600000)f.delete();
                try{
                    File local=File.createTempFile("media",".json",folder);
                    try(FileOutputStream out=new FileOutputStream(local)){out.write(raw.getBytes("UTF-8"));}
                    for(Option o:a.options){o.prepared=local;o.duration=a.duration;}
                }catch(IOException ignored){}
            }
        }catch(Exception e){r.check();if(a.more.isEmpty())throw e;a.batch=a.more.size()>1;}
        return a;
    }
    static Info list(Context c,Run r,String q,boolean search)throws Exception{
        Info a=new Info(q.startsWith("http")?q:"https://youtube.com");a.title=search?t(R.string.search_results):t(R.string.playlist_items);a.batch=!search;
        String s=exec(c,r,c.getCacheDir(),false,130,"--flat-playlist","--playlist-end",search?"12":"60","--dump-json","--",search?"ytsearch12:"+q:q);
        for(String line:s.split("\n"))if(line.startsWith("{")){
            JSONObject j=new JSONObject(line);String u=j.optString("webpage_url",j.optString("url"));if(valid(u))a.more.put(u,j.optString("title",u));
        }
        if(a.more.isEmpty())throw new IOException(t(R.string.no_results_available));
        return a;
    }
    static Option batchOption(Info a,String format)throws IOException{
        for(Option o:a.options){
            if(format.equals("original"))return o;
            if(format.equals("mp3")&&o.ext.equals("mp3")&&o.fmt.equals("192"))return o;
            if(format.equals("720")&&o.ext.equals("mp4")&&o.title.startsWith(t(R.string.video))){
                Matcher m=Pattern.compile("(\\d+)p").matcher(o.title);
                if(m.find()&&Integer.parseInt(m.group(1))<=720)return o;
            }
        }
        throw new IOException(t(R.string.format_unavailable_select_other_formats_for));
    }
}
