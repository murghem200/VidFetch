package app.marsa;

import android.app.job.*;
import android.content.*;

public class Cleanup extends JobService {
    static final int ID=3104;
    static void schedule(Context c){
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        if(Transfers.prefs(c).getInt("retention",0)==0){
            if(scheduler.getPendingJob(ID)!=null)scheduler.cancel(ID);
        }else if(scheduler.getPendingJob(ID)==null){
            scheduler.schedule(new JobInfo.Builder(ID,new ComponentName(c,Cleanup.class))
                .setPeriodic(6*3600000L).setPersisted(true).build());
        }
    }
    public boolean onStartJob(JobParameters params){
        Library.disk.execute(()->{
            Transfers.load(this);Library.prune(this);jobFinished(params,false);
        });
        return true;
    }
    public boolean onStopJob(JobParameters params){return false;}
}
