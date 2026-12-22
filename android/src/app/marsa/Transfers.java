package app.marsa;

import static app.marsa.Lang.t;

import android.app.*;
import android.graphics.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static app.marsa.Engine.*;

public class Transfers extends Service {
    static final String CHANNEL="downloads";
    static final List<Job> jobs=new CopyOnWriteArrayList<>();
    static boolean loaded;
    static volatile Runnable listener;
    static class Job extends Run {
        String id=UUID.randomUUID().toString(),name,url,mode,fmt,ext,label,uri="",tag="";
        volatile String path="",source="";
        volatile String status="queued",note="";
        volatile int percent=-1;
        String storyAudio="";boolean requireAudio;
        String mirrors="",resolution="";int width,height;long bytes=0,stamp,exactBytes; File prepared; double duration;
        Job(String title,Option o){
            name=clean(title);url=o.url;mode=o.mode;fmt=o.fmt;ext=o.ext;label=o.title;mirrors=o.mirrors;exactBytes=o.exactBytes;width=o.width;height=o.height;prepared=o.prepared;duration=o.duration;
        }
        Job(JSONObject j)throws Exception{
            storyAudio=j.optString("storyAudio");requireAudio=j.optBoolean("requireAudio");
            source=j.optString("source");path=j.optString("path");id=j.getString("id");name=j.getString("name");url=j.getString("url");mode=j.getString("mode");fmt=j.getString("fmt");ext=j.getString("ext");
            label=j.getString("label");mirrors=j.optString("mirrors");exactBytes=j.optLong("exactBytes");width=j.optInt("width");height=j.optInt("height");resolution=j.optString("resolution");uri=j.optString("uri");tag=j.optString("tag");duration=j.optDouble("duration",0);bytes=j.optLong("bytes");status=j.getString("status");note=j.optString("note");
            if(active()){status="paused";note=t(R.string.app_stopped_you_can_resume);}
        }
        JSONObject json()throws Exception{return new JSONObject().put("storyAudio",storyAudio).put("requireAudio",requireAudio).put("source",source).put("path",path).put("id",id).put("name",name).put("url",url).put("mode",mode).put("fmt",fmt).put("ext",ext).put("label",label).put("width",width).put("height",height).put("resolution",resolution).put("mirrors",mirrors).put("exactBytes",exactBytes).put("uri",uri).put("tag",tag).put("bytes",bytes).put("duration",duration).put("status",status).put("note",note);}
        boolean active(){return status.equals("queued")||status.equals("working");}
        File folder(Context c){return new File(c.getFilesDir(),"job-"+id);}
        @Override void progress(int pc,String s){
            percent=pc;if(!stopped)note=s;
            long now=SystemClock.elapsedRealtime();
            if(now-stamp>430){stamp=now;refresh();}
        }
    }
    static synchronized void load(Context c){
        if(loaded)return;loaded=true;
        try{JSONArray ar=new JSONArray(prefs(c).getString("jobs","[]"));for(int i=0;i<ar.length();i++)jobs.add(new Job(ar.getJSONObject(i)));}catch(Exception ex){throw new IllegalStateException(ex);}
        Library.loadEntries(c);Library.prune(c);
    }
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("marsa",MODE_PRIVATE);}
    static synchronized void save(Context c){
        JSONArray ar=new JSONArray();try{
            for(Job j:jobs)ar.put(j.json());
            prefs(c).edit().putString("jobs",ar.toString()).putString("journal",Library.snapshot()).apply();
        }catch(Exception ex){throw new IllegalStateException(ex);}
        refresh();
    }
    static void refresh(){Runnable f=listener;if(f!=null)f.run();}
    static void queue(Context c,Job j){
        enqueue(c,Collections.singletonList(j));
    }
    static void enqueue(Context c,List<Job> tasks){
        for(Job j:tasks){
            synchronized(j){
                j.stopped=false;j.status="queued";j.note=t(R.string.queued);j.percent=-1;
                if(!jobs.contains(j))jobs.add(0,j);
            }
        }
        save(c);
        try{c.startForegroundService(new Intent(c,Transfers.class));}catch(Exception e){for(Job j:tasks){j.status="failed";j.note=error(e);}save(c);}
    }
    static void pause(Context c,Job j){
        synchronized(j){
            if(j.status.equals("queued")){j.status="paused";j.note=t(R.string.paused);}
            else if(j.status.equals("working")){j.note=t(R.string.pausing);j.cancel();}
        }
        save(c);
    }
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    volatile Job current;NotificationManager nm;Handler main=new Handler(Looper.getMainLooper());
    Notification notice(String name,String s,int percent){
        PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,Main.class).putExtra("jobs",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.status).setContentTitle(name).setContentText(s).setContentIntent(pi).setOnlyAlertOnce(true).setAutoCancel(true);
        if(percent<100)b.setProgress(100,Math.max(0,percent),percent<0);
        return b.build();
    }
    Runnable ticker=new Runnable(){public void run(){
        Job j=current;if(j!=null&&j.active())nm.notify(23,notice(j.name,j.note+(j.percent<0?"":" "+j.percent+"%"),Math.min(99,j.percent)));
        main.postDelayed(this,1200);
    }};
    @Override public void onCreate(){
        super.onCreate();load(this);nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,t(R.string.vidfetch_downloads),NotificationManager.IMPORTANCE_LOW));
        main.post(ticker);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        startForeground(23,notice("VidFetch",t(R.string.preparing_downloads),-1));
        worker.execute(()->{
            for(;;){
                Job next=null;
                for(Job j:jobs)if(j.status.equals("queued"))next=j;
                if(next==null)break;
                current=next;executeJob(next);current=null;
            }
            main.post(()->stopSelfResult(startId));
        });return START_NOT_STICKY;
    }
    @Override public void onTimeout(int id,int type){if(current!=null)current.cancel();stopSelf();}
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onDestroy(){main.removeCallbacks(ticker);if(current!=null)current.cancel();worker.shutdown();super.onDestroy();}
    void executeJob(Job j){
        PowerManager.WakeLock lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"marsa:transfer");
        try{
            synchronized(j){if(!j.status.equals("queued"))return;j.status="working";}
            lock.acquire(3*60*60*1000L);j.note=t(R.string.connecting);save(this);
            if(prefs(this).getBoolean("wifi",false)){
                ConnectivityManager cm=getSystemService(ConnectivityManager.class);
                NetworkCapabilities cp=cm.getNetworkCapabilities(cm.getActiveNetwork());
                if(cp==null||!cp.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))throw new IOException(t(R.string.connect_to_wi_fi_and_resume));
            }
            File dir=j.folder(this);dir.mkdirs();File f;
            if(j.mode.equals("batch")){
                j.progress(-1,t(R.string.analyzing_link));
                Info a=inspect(this,j,j.url);Option o=batchOption(a,j.fmt);
                j.check();j.name=clean(a.title);j.mode=o.mode;j.fmt=o.fmt;j.ext=o.ext;j.label=o.title;j.mirrors=o.mirrors;j.exactBytes=o.exactBytes;j.width=o.width;j.height=o.height;j.prepared=o.prepared;j.duration=o.duration;save(this);
            }
            if(j.mode.equals("stream")||j.mode.equals("extract")){
                List<String> args=new ArrayList<>(Arrays.asList("--no-playlist","--playlist-end","1","--no-simulate","--newline","--no-mtime","--continue","--abort-on-unavailable-fragments","--concurrent-fragments","3","-o",new File(dir,"media.%(ext)s").getAbsolutePath()));
                if(j.mode.equals("extract")){
                    Collections.addAll(args,"-f","ba/b","-x","--audio-format",j.ext);
                    if(!j.fmt.isEmpty())Collections.addAll(args,"--audio-quality",j.fmt+"K");
                }else{
                    Collections.addAll(args,"-f",j.fmt);
                    if(j.fmt.contains("+"))Collections.addAll(args,"--merge-output-format",j.ext.matches("mp4|webm")?j.ext:"mkv");
                }
                boolean cached=j.prepared!=null&&j.prepared.isFile()&&System.currentTimeMillis()-j.prepared.lastModified()<600000;
                if(cached){
                    String[] variants=(j.fmt+(j.mirrors.isEmpty()?"":";"+j.mirrors)).split(";");
                    cached=false;
                    try{
                        for(int attempt=0;attempt<variants.length;attempt++){
                            List<String> quick=new ArrayList<>(args);
                            if(!j.mode.equals("extract"))quick.set(quick.indexOf("-f")+1,variants[attempt]);
                            if(attempt>0)j.progress(-1,t(R.string.trying_another_source_at_the_same));
                            Collections.addAll(quick,"--socket-timeout",variants.length>1?"15":"32","--retries",variants.length>1?"0":"1","--load-info-json",j.prepared.toString());
                            try{exec(this,j,dir,false,14400,quick.toArray(new String[0]));cached=true;break;}
                            catch(IOException ex){j.check();if(ex.getMessage()!=null&&ex.getMessage().contains("no space"))throw ex;}
                        }
                    }finally{j.prepared.delete();j.prepared=null;}
                }
                if(!cached){
                    j.progress(-1,t(R.string.refreshing_media_link));
                    if(!j.mirrors.isEmpty()&&j.mode.equals("stream")){
                        Info fresh=inspect(this,j,j.url);
                        Option selected=null;
                        for(Option o:fresh.options)if(o.mode.equals("stream")&&o.ext.equals(j.ext)&&o.width==j.width&&o.height==j.height&&o.fmt.equals(j.fmt)){selected=o;break;}
                        if(selected==null||selected.prepared==null)throw new IOException(t(R.string.could_not_refresh_this_quality_analyze));
                        try{
                            String[] variants=(selected.fmt+(selected.mirrors.isEmpty()?"":";"+selected.mirrors)).split(";");
                            for(int i=variants.length-1;i>=0;i--){
                                List<String> next=new ArrayList<>(args);next.set(next.indexOf("-f")+1,variants[i]);
                                Collections.addAll(next,"--retries","1","--socket-timeout","20","--load-info-json",selected.prepared.toString());
                                try{exec(this,j,dir,false,14400,next.toArray(new String[0]));break;}
                                catch(IOException ex){j.check();if(i==0)throw ex;}
                            }
                        }finally{selected.prepared.delete();}
                    }else{Collections.addAll(args,"--retries","2","--",j.url);exec(this,j,dir,false,14400,args.toArray(new String[0]));}
                }
                f=null;File[] files=dir.listFiles();if(files!=null)for(File file:files)if(file.getName().matches("media\\.[a-zA-Z0-9]{1,8}")&&!file.getName().matches(".*\\.(part|ytdl|temp)")&&(!j.mode.equals("extract")||ext(file.getName()).equals(j.ext)))f=file;
                if(f==null)throw new IOException(t(R.string.file_preparation_failed));
            }else{
                File raw=new File(dir,"data.part");
                if(!new File(dir,"complete").exists()){
                    download(j,raw);new File(dir,"complete").createNewFile();
                }
                if(j.mode.equals("direct"))f=raw;
                else{
                    f=new File(dir,"result."+j.ext);j.progress(-1,t(R.string.converting));
                    if(j.mode.equals("storyAudio")){
                        StoryMovie.render(this,j,raw,f);
                    }else if(j.mode.equals("audio")){
                        List<String> cmd=new ArrayList<>(Arrays.asList("-protocol_whitelist","file,pipe","-i",raw.toString(),"-map","0:a:0","-vn","-c:a",j.ext.equals("mp3")?"libmp3lame":j.ext.equals("opus")?"libopus":j.ext.equals("wav")?"pcm_s16le":"aac"));
                        if(!j.fmt.isEmpty())Collections.addAll(cmd,"-b:a",j.fmt+"k");
                        cmd.add(f.toString());exec(this,j,dir,true,10800,cmd.toArray(new String[0]));
                    }else{
                        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(raw.toString(),o);
                        if((long)o.outHeight*o.outWidth>Math.min(34000000,Runtime.getRuntime().maxMemory()/9))throw new IOException(t(R.string.image_too_large_to_convert_download));
                        Bitmap b=BitmapFactory.decodeFile(raw.toString());if(b==null)throw new IOException(t(R.string.could_not_convert_image_download_the));
                        try(OutputStream out=new FileOutputStream(f)){if(!b.compress(j.ext.equals("png")?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,Integer.parseInt(j.fmt),out))throw new IOException(t(R.string.could_not_convert_image));}finally{b.recycle();}
                    }
                }
            }
            j.check();if(f.length()==0)throw new IOException(t(R.string.empty_file));
            if(j.mode.equals("direct")&&kind(j.ext).equals(t(R.string.image))&&Instagram.file(j.url)){
                BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                BitmapFactory.decodeFile(f.getPath(),bounds);
                if(bounds.outWidth<=0||bounds.outHeight<=0){
                    f.delete();new File(dir,"complete").delete();
                    throw new IOException(t(R.string.image_unreadable_reopen_the_post_to));
                }
                j.resolution=bounds.outWidth+" × "+bounds.outHeight;
                if("image/webp".equals(bounds.outMimeType))j.ext="webp";
                if("image/png".equals(bounds.outMimeType))j.ext="png";
                if("image/jpeg".equals(bounds.outMimeType))j.ext="jpg";
            }
            if(j.mode.equals("stream")||j.mode.equals("storyAudio")||j.mode.equals("direct")&&kind(j.ext).equals(t(R.string.video))){
                android.media.MediaMetadataRetriever retriever=new android.media.MediaMetadataRetriever();
                long length=0;int w=0,h=0;boolean audio=false;
                try{retriever.setDataSource(f.toString());
                    audio="yes".equalsIgnoreCase(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));
                    w=Integer.parseInt(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                    h=Integer.parseInt(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                    length=Long.parseLong(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));}
                catch(Exception ignored){}finally{retriever.release();}
                if(j.requireAudio&&!audio){
                    f.delete();new File(dir,"complete").delete();
                    throw new IOException(t(R.string.story_no_sound));
                }
                if(j.source!=null&&j.source.startsWith("https://www.instagram.com/stories/")&&(w<=0||h<=0||length<=0)){
                    f.delete();new File(dir,"complete").delete();
                    throw new IOException(t(R.string.invalid_story_video));
                }
                if(j.exactBytes>0&&f.length()!=j.exactBytes){f.delete();throw new IOException(t(R.string.file_size_differs_from_the_selected));}
                if(w>0&&h>0){
                    j.resolution=w+" × "+h;
                    if(Math.min(w,h)<Math.min(j.width,j.height)||(j.exactBytes<=0&&Math.max(w,h)<Math.max(j.width,j.height))){f.delete();throw new IOException(t(R.string.the_site_returned_a_lower_resolution));}
                }
                if(j.duration==0&&length>0)j.duration=length/1000d;
                if(length>0&&length+Math.max(1800,j.duration*5)<j.duration*1000){f.delete();throw new IOException(t(R.string.file_shorter_than_advertised_try_again));}
            }
            j.progress(-1,t(R.string.saving));publish(j,f);Library.finish(this,j);
            erase(dir);
        }catch(Exception e){
            j.status=j.stopped?"paused":"failed";j.note=j.stopped?t(R.string.paused):error(e);
        }finally{
            j.http=null;if(lock.isHeld())lock.release();save(this);
            if(!j.active())nm.notify(j.id.hashCode(),notice(j.name,j.note,100));
        }
    }
    void download(Job j,File file)throws Exception{
        long start=j.tag.isEmpty()?0:file.length();HttpURLConnection h;
        try{h=open(j.url,j,start,j.tag);}catch(Exception e){if(start==0)throw e;start=0;h=open(j.url,j,0,"");}
        try{
            if(type(h).contains("html")&&!j.ext.matches("html?"))throw new IOException(t(R.string.the_site_returned_a_page_instead));
            boolean resume=h.getResponseCode()==206&&start>0&&String.valueOf(h.getHeaderField("Content-Range")).startsWith("bytes "+start+"-");
            if(!resume){if(h.getResponseCode()==206&&start>0)throw new IOException(t(R.string.could_not_resume_file));start=0;}
            String tag=h.getHeaderField("ETag");if(tag==null||tag.startsWith("W/"))tag=h.getHeaderField("Last-Modified");j.tag=tag==null?"":tag;
            long expected=h.getContentLengthLong();if(expected>0)expected+=start;
            long pos=start,t=SystemClock.elapsedRealtime();byte[] buf=new byte[131072];
            try(InputStream in=h.getInputStream();FileOutputStream out=new FileOutputStream(file,resume)){
                save(this);int n;
                while((n=in.read(buf))!=-1){
                    j.check();out.write(buf,0,n);pos+=n;
                    if(SystemClock.elapsedRealtime()-j.stamp>430){
                        long speed=(pos-start)*1000/Math.max(1,SystemClock.elapsedRealtime()-t);
                        j.progress(expected<=0?-1:(int)(pos*100/expected),size(pos)+(expected>0?" / "+size(expected):"")+"  ·  "+size(speed)+"/s");
                    }
                }
            }
            if(expected>0&&pos!=expected)throw new IOException(t(R.string.connection_lost_before_the_download_finished));
        }finally{h.disconnect();j.http=null;}
    }
    void publish(Job j,File file)throws Exception{
        String e=j.mode.equals("stream")?ext(file.getName()):j.ext;
        ContentValues v=new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME,j.name+"."+e);
        v.put(MediaStore.MediaColumns.MIME_TYPE,mime(e));
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/VidFetch");
        v.put(MediaStore.MediaColumns.IS_PENDING,1);
        ContentResolver cr=getContentResolver();Uri uri=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
        if(uri==null)throw new IOException(t(R.string.could_not_create_file));
        try{
            try(InputStream in=new FileInputStream(file);OutputStream out=cr.openOutputStream(uri)){
                byte[] buf=new byte[131072];int n;while((n=in.read(buf))!=-1){j.check();out.write(buf,0,n);}
            }
            j.check();v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);
            if(cr.update(uri,v,null,null)<1)throw new IOException(t(R.string.could_not_publish_file));
            if(!j.source.isEmpty())j.url=j.source;
            j.storyAudio="";
            j.path=Library.ROOT+"VidFetch/";j.uri=uri.toString();j.ext=e;j.bytes=file.length();
        }catch(Exception e1){cr.delete(uri,null,null);throw e1;}
    }
}
