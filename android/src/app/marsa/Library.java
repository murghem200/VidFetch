package app.marsa;

import static app.marsa.Lang.t;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static app.marsa.Transfers.*;

/** Serializes MediaStore changes. The history never owns a physical file. */
final class Library {
    static final ExecutorService disk=Executors.newSingleThreadExecutor();
    static final String ROOT=Environment.DIRECTORY_DOWNLOADS+"/";
    static final long DAY=86400000L;
    static class Entry {
        final String id,name,url,ext,res;
        final long bytes,when;
        final double seconds;final boolean estimated;
        Entry(Job j,long time){
            id=j.id;name=j.name;url=j.url;ext=j.ext;res=j.resolution;bytes=j.bytes;when=time;seconds=j.duration;estimated=false;
        }
        Entry(JSONObject v)throws JSONException{
            id=v.getString("id");name=v.getString("name");url=v.optString("url");ext=v.optString("ext");
            res=v.optString("res");bytes=v.optLong("bytes");when=v.getLong("when");seconds=v.optDouble("seconds",0);estimated=v.optBoolean("estimated");
        }
        JSONObject json()throws JSONException{
            return new JSONObject().put("id",id).put("name",name).put("url",url).put("ext",ext)
                .put("res",res).put("bytes",bytes).put("when",when).put("seconds",seconds).put("estimated",estimated);
        }
    }
    static final List<Entry> entries=new CopyOnWriteArrayList<>();
    static void loadEntries(Context c){
        SharedPreferences p=prefs(c);
        if(!p.contains("journal")){
            // v3.0 had no completion timestamps. Retain the entries until the first reconciliation.
            for(Job j:jobs)if("done".equals(j.status))entries.add(new Entry(j,0));
        }else try{
            JSONArray a=new JSONArray(p.getString("journal","[]"));
            for(int i=0;i<a.length();i++)entries.add(new Entry(a.getJSONObject(i)));
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    static String snapshot()throws JSONException{
        JSONArray a=new JSONArray();for(Entry e:entries)a.put(e.json());return a.toString();
    }
    static synchronized void finish(Context c,Job j){
        synchronized(Transfers.class){
            j.status="done";j.note=t(R.string.completed);j.percent=100;
            entries.add(0,new Entry(j,System.currentTimeMillis()));save(c);
        }
    }
    static void prune(Context c){
        int days=prefs(c).getInt("retention",0);
        if(days<=0)return;
        long edge=System.currentTimeMillis()-DAY*days;
        synchronized(Transfers.class){if(entries.removeIf(e->e.when>0&&e.when<=edge))save(c);}
    }
    static void forget(Context c,Set<String> ids){
        synchronized(Transfers.class){entries.removeIf(e->ids.contains(e.id));save(c);}
    }
    static void discard(Context c,Job j){
        jobs.remove(j);
        prefs(c).edit().remove("playback:"+j.uri).apply();
        c.getSystemService(android.app.NotificationManager.class).cancel(j.id.hashCode());
        Main.previews.remove(j.id);
    }
    static void sync(Context activity){
        Context c=activity.getApplicationContext();
        disk.execute(()->{
            prune(c);
            if(!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState()))return;
            boolean changed=false;
            Map<String,Long> dates=new HashMap<>();
            for(Job j:jobs){
                if(!"done".equals(j.status)||j.uri.isEmpty())continue;
                Uri uri=Uri.parse(j.uri);
                String[] cols=Build.VERSION.SDK_INT>=30?new String[]{"date_added","relative_path","is_trashed"}:new String[]{"date_added","relative_path"};
                try(Cursor row=c.getContentResolver().query(uri,cols,null,null,null)){
                    if(row==null)continue;
                    boolean missing=!row.moveToFirst();
                    if(!missing){
                        long time=row.getLong(0)*1000;
                        if(time>0)dates.put(j.id,time);
                        String folder=row.getString(1);
                        if(folder!=null&&!folder.equals(j.path)){j.path=folder;changed=true;}
                        missing=cols.length==3&&row.getInt(2)!=0;
                        if(!missing){
                            try(ParcelFileDescriptor fd=c.getContentResolver().openFileDescriptor(uri,"r")){
                                if(fd==null)continue;
                            }catch(FileNotFoundException ex){
                                // A transient access failure alone is insufficient evidence of deletion.
                                if(ex.getMessage()!=null&&ex.getMessage().contains("ENOENT"))missing=true;
                            }
                        }
                    }
                    if(missing){discard(c,j);changed=true;}
                }catch(Exception unavailable){/* Keep the item until a later successful query. */}
            }
            synchronized(Transfers.class){
                for(Entry e:entries)if(e.when==0){
                    int k=entries.indexOf(e);if(k<0)continue;
                    try{
                        long time=dates.getOrDefault(e.id,System.currentTimeMillis());
                        entries.set(k,new Entry(e.json().put("when",time).put("estimated",!dates.containsKey(e.id))));
                        changed=true;
                    }catch(JSONException ignored){}
                }
                if(changed)save(c);
            }
            prune(c);
        });
    }
    interface Result {void done(int ok,int failed);}
    static void edit(Context activity,List<Job> chosen,String destination,Result result){
        Context c=activity.getApplicationContext();
        disk.execute(()->{
            int ok=0;
            for(Job j:chosen){
                if(!jobs.contains(j)||!"done".equals(j.status)||j.uri.isEmpty())continue;
                try{
                    Uri uri=Uri.parse(j.uri);
                    if(destination==null){
                        if(c.getContentResolver().delete(uri,null,null)!=1)continue;
                        discard(c,j);
                    }else if(!destination.equals(j.path)){
                        ContentValues v=new ContentValues();
                        v.put(MediaStore.MediaColumns.RELATIVE_PATH,destination);
                        if(c.getContentResolver().update(uri,v,null,null)!=1)continue;
                        j.path=destination;
                    }
                    ok++;
                }catch(Exception failure){/* A failed item stays in the library. */}
            }
            save(c);int n=ok;
            new Handler(Looper.getMainLooper()).post(()->result.done(n,chosen.size()-n));
        });
    }
}
