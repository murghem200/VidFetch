package app.marsa;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import android.view.View;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import static app.marsa.Lang.t;
import static app.marsa.Transfers.prefs;

/** Separate APK notifications and atomic Python module activation. */
public final class Updates extends JobService {
    static final String RELEASES="https://github.com/murghem200/VidFetch/releases/";
    static final String BASE="{\"yt_dlp\":\"2026.12.12\",\"yt_dlp_ejs\":\"0.9.0\",\"certifi\":\"2026.11.20\",\"idna\":\"3.22\",\"mutagen\":\"1.48.1\"}";
    static final long DAY=86400000L;
    static final int JOB=3501;
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static volatile boolean busy;
    Engine.Run scheduled;

    static File root(Context c){return new File(c.getNoBackupFilesDir(),"components-8");}
    static File active(Context c){
        String name=prefs(c).getString("moduleSet8","");
        if(!name.matches("set-[a-z0-9_]{8,32}"))return null;
        File dir=new File(root(c),name);
        return new File(dir,"ready").isFile()&&new File(dir,"yt_dlp/__init__.py").isFile()
            &&new File(dir,"certifi/cacert.pem").isFile()?dir:null;
    }
    static String manifest(Context c){return active(c)==null?BASE:prefs(c).getString("versions8",BASE);}
    static String version(Context c){
        try{return new JSONObject(manifest(c)).getString("yt_dlp");}catch(Exception ignored){return "2026.12.12";}
    }
    // Only at cold start, before any process can have selected an old set.
    static void clean(Context c){
        File current=active(c);
        File[] dirs=root(c).listFiles();
        if(dirs!=null)for(File d:dirs)if(!d.equals(current)&&d.getName().matches("set-[a-z0-9_]{8,32}"))Engine.erase(d);
    }
    static boolean newer(String remote,String local){
        if(!remote.matches("[0-9]{1,5}(\\.[0-9]{1,5}){1,3}")||!local.matches("[0-9]{1,5}(\\.[0-9]{1,5}){1,3}"))return false;
        String[] a=remote.split("\\."),b=local.split("\\.");
        for(int i=0;i<Math.max(a.length,b.length);i++){
            int d=(i<a.length?Integer.parseInt(a[i]):0)-(i<b.length?Integer.parseInt(b[i]):0);
            if(d!=0)return d>0;
        }
        return false;
    }
    static String installed(Context c){
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}
        catch(Exception ignored){return "3.6";}
    }
    static String available(Context c){
        String remote=prefs(c).getString("latestApp","");
        return newer(remote,installed(c))?remote:"";
    }
    static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        SharedPreferences p=prefs(c);
        if(!p.getBoolean("appChecks",true)&&!p.getBoolean("moduleChecks",true)){js.cancel(JOB);return;}
        if(js.getPendingJob(JOB)==null)js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Updates.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(DAY).setPersisted(true).build());
    }
    static void start(Main a){
        schedule(a);
        SharedPreferences p=prefs(a);
        long age=System.currentTimeMillis()-p.getLong("lastAuto",0);
        if((age>=DAY||age<0)&&(p.getBoolean("appChecks",true)||p.getBoolean("moduleChecks",true)))
            run(a.getApplicationContext(),new Engine.Run(),false,false,()->a.runOnUiThread(()->{
                if(!a.isDestroyed()&&!a.isFinishing()&&p.getBoolean("appChecks",true)&&!available(a).isEmpty())a.toast(t(R.string.update_available)+" "+available(a));
            }));
    }
    public boolean onStartJob(JobParameters params){
        scheduled=new Engine.Run();
        return run(this,scheduled,false,false,()->jobFinished(params,false));
    }
    public boolean onStopJob(JobParameters params){if(scheduled!=null)scheduled.cancel();return false;}

    static void checkApp(Context c,Engine.Run run)throws Exception{
        HttpURLConnection h=(HttpURLConnection)new URL(RELEASES+"latest").openConnection();
        run.http=h;
        try{
            h.setInstanceFollowRedirects(false);h.setUseCaches(false);
            h.setConnectTimeout(10000);h.setReadTimeout(12000);
            int status=h.getResponseCode();
            String location=h.getHeaderField("Location");
            if(status<300||status>=400||location==null)throw new IOException();
            String link=new URL(h.getURL(),location).toString();
            Matcher m=Pattern.compile(Pattern.quote(RELEASES+"tag/")+"v?([0-9]{1,5}(?:\\.[0-9]{1,5}){1,3})").matcher(link);
            if(!m.matches())throw new IOException();
            run.check();
            SharedPreferences p=prefs(c);
            p.edit().putString("latestApp",m.group(1)).putLong("lastApp",System.currentTimeMillis()).apply();
            String value=available(c);
            if(value.isEmpty()||value.equals(p.getString("notified",""))||!p.getBoolean("appChecks",true))return;
            NotificationManager manager=c.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel("updates",t(R.string.updates),NotificationManager.IMPORTANCE_DEFAULT));
            if(!manager.areNotificationsEnabled())return;
            PendingIntent pi=PendingIntent.getActivity(c,JOB,new Intent(Intent.ACTION_VIEW,Uri.parse(RELEASES+"latest")),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            manager.notify(JOB,new Notification.Builder(c,"updates").setSmallIcon(R.drawable.status)
                .setContentTitle("VidFetch "+value).setContentText(t(R.string.update_available))
                .setContentIntent(pi).setAutoCancel(true).build());
            p.edit().putString("notified",value).apply();
        }finally{h.disconnect();run.http=null;}
    }
    static boolean components(Context c,Engine.Run run,boolean repair,boolean manual)throws Exception{
        File base=root(c);base.mkdirs();
        String result=Engine.exec(c,run,base,false,165,"update-components",base.toString(),manifest(c),repair?"repair":"normal");
        run.check();
        JSONObject report=new JSONObject(result);
        if(!report.optBoolean("ok"))throw new IOException();
        SharedPreferences p=prefs(c);
        if(!manual&&!p.getBoolean("moduleChecks",true))return false;
        SharedPreferences.Editor edit=p.edit().putLong("lastComponents",System.currentTimeMillis());
        String dir=report.optString("directory","");
        if(!dir.isEmpty()){
            if(!dir.matches("set-[a-z0-9_]{8,32}")||!new File(new File(base,dir),"ready").isFile())throw new IOException();
            edit.putString("moduleSet8",dir).putString("versions8",report.getJSONObject("versions").toString());
        }
        if(!edit.commit())throw new IOException();
        return !dir.isEmpty();
    }
    static synchronized boolean run(Context c,Engine.Run token,boolean manual,boolean repair,Runnable done){
        if(busy)return false;
        busy=true;
        worker.execute(()->{
            SharedPreferences p=prefs(c);
            boolean appFail=false,moduleFail=false,changed=false;
            try{
                if(!repair&&(manual||p.getBoolean("appChecks",true))){
                    try{checkApp(c,token);}catch(Exception e){appFail=true;}
                }
                if(!token.stopped&&(manual||p.getBoolean("moduleChecks",true))){
                    try{changed=components(c,token,repair,manual);}catch(Exception e){moduleFail=true;}
                }
                if(!token.stopped){
                    long now=System.currentTimeMillis();
                    p.edit().putBoolean("appFail",repair?p.getBoolean("appFail",false):appFail)
                        .putBoolean("moduleFail",moduleFail).putBoolean("changed",changed)
                        .putLong("lastAuto",appFail||moduleFail?now-DAY+3600000L:now).apply();
                }
            }finally{busy=false;done.run();}
        });
        return true;
    }

    static void open(Main a){
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(RELEASES+"latest")));}
        catch(Exception e){a.toast(t(R.string.could_not_open_file));}
    }
    static void banner(Main a){
        String v=available(a);
        if(!v.isEmpty())a.add(a.body,a.btn(t(R.string.update_available)+" · "+v,a.navy,a.mint,()->open(a)),-1,-2,12);
    }
    static String status(Main a){
        SharedPreferences p=prefs(a);
        StringBuilder s=new StringBuilder("VidFetch "+installed(a));
        if(!available(a).isEmpty())s.append(" → ").append(available(a));
        try{
            JSONObject d=new JSONObject(manifest(a));
            for(String k:new String[]{"yt_dlp","yt_dlp_ejs","certifi","idna","mutagen"})
                s.append("\n").append(k.replace('_','-')).append("  ").append(d.getString(k));
        }catch(Exception ignored){}
        if(busy)return s+"\n"+t(R.string.checking_updates);
        if(p.getBoolean("appFail",false))s.append("\n").append(t(R.string.release_error));
        else if(p.getLong("lastApp",0)>0&&available(a).isEmpty())s.append("\n").append(t(R.string.no_app_update));
        if(p.getBoolean("moduleFail",false))s.append("\n").append(t(R.string.module_error));
        else if(p.getBoolean("changed",false))s.append("\n").append(t(R.string.modules_ready));
        long when=p.getLong("lastComponents",0);
        if(when>0)s.append("\n").append(t(R.string.last_checked)).append(" ").append(java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(when)));
        return s.toString();
    }
    static void settings(Main a){
        a.title(a.body,t(R.string.updates));
        LinearLayout card=a.card(a.body);
        toggle(a,card,"appChecks",R.string.app_checks);
        toggle(a,card,"moduleChecks",R.string.module_checks);
        a.add(card,a.text(t(R.string.update_info),13,a.muted,false),-1,-2,6);
        a.add(card,a.btn(t(R.string.manage_updates),a.tint,a.accent,()->panel(a)),-1,-2,10);
        banner(a);
    }
    static void toggle(Main a,LinearLayout card,String key,int label){
        Switch sw=new Switch(a);sw.setText(t(label));sw.setTextColor(a.ink);sw.setChecked(prefs(a).getBoolean(key,true));
        sw.setOnCheckedChangeListener((v,on)->{
            prefs(a).edit().putBoolean(key,on).putLong("lastAuto",0).apply();schedule(a);
        });
        a.add(card,sw,-1,-2,10);
    }
    static void panel(Main a){
        LinearLayout p=a.sheet(t(R.string.updates));
        TextView info=a.text(status(a),14,a.ink,false);a.add(p,info,-1,-2,8);
        TextView link=a.btn(t(R.string.open_release),a.navy,a.mint,()->open(a));a.add(p,link,-1,-2,8);
        Runnable refresh=new Runnable(){public void run(){
            if(!p.isAttachedToWindow())return;
            info.setText(status(a));link.setVisibility(available(a).isEmpty()?View.GONE:View.VISIBLE);
            if(busy)info.postDelayed(this,600);
        }};
        p.post(refresh);
        for(boolean repair:new boolean[]{false,true}){
            a.add(p,a.btn(t(repair?R.string.repair_modules:R.string.check_now),a.tint,a.accent,()->{
                if(run(a.getApplicationContext(),new Engine.Run(),true,repair,()->{}))refresh.run();
                else a.toast(t(R.string.checking_updates));
            }),-1,-2,10);
        }
        a.add(p,a.btn(t(R.string.restore_modules),a.paper,a.accent,()->{
            if(busy){a.toast(t(R.string.checking_updates));return;}
            prefs(a).edit().remove("moduleSet8").remove("versions8").remove("lastComponents")
                .remove("moduleFail").remove("changed").putBoolean("moduleChecks",false).apply();
            schedule(a);a.modal.dismiss();a.page(2);a.toast(t(R.string.restored));
        }),-1,-2,8);
    }
}
