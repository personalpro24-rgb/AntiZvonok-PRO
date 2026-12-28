package ru.personalpro24.antizvonok;

import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.*;

public final class DirectoryJob extends JobService {
    private static final int PERIODIC=33031,NOW=33032;
    private static final long DAY=86400000L;
    private final Map<Integer,Thread> running=new HashMap<>();
    static void schedule(Context c){
        try{
            JobScheduler j=c.getSystemService(JobScheduler.class);if(j==null)return;
            if(j.getPendingJob(PERIODIC)==null)j.schedule(new JobInfo.Builder(PERIODIC,new ComponentName(c,DirectoryJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(DAY).setPersisted(true).build());
            long last=Store.p(c).getLong("directoryAttempt",0),now=System.currentTimeMillis();
            if((last<=0||last>now||now-last>=DAY)&&j.getPendingJob(NOW)==null)j.schedule(new JobInfo.Builder(NOW,new ComponentName(c,DirectoryJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
        }catch(RuntimeException e){android.util.Log.w("AntiZvonokDirectory","Schedule failed",e);}
    }
    @Override public boolean onStartJob(JobParameters p){
        int id=p.getJobId();Thread old=running.remove(id);if(old!=null)old.interrupt();
        long last=Store.p(this).getLong("directoryAttempt",0),now=System.currentTimeMillis();
        if(last>0&&last<=now&&now-last<DAY)return false;
        Store.p(this).edit().putLong("directoryAttempt",now).apply();
        Thread t=new Thread(()->{
            Thread self=Thread.currentThread();
            try{CallerDirectory.refresh(this);}
            catch(Exception e){if(!self.isInterrupted())Store.p(this).edit().putString("directoryError","Не удалось обновить. Сохранена предыдущая версия.").apply();}
            finally{new Handler(Looper.getMainLooper()).post(()->{if(running.get(id)!=self)return;running.remove(id);jobFinished(p,false);});}
        },"AntiZvonok-directory");
        running.put(id,t);t.start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){Thread t=running.remove(p.getJobId());if(t!=null){t.interrupt();Store.p(this).edit().remove("directoryAttempt").apply();}return true;}
    @Override public void onDestroy(){for(Thread t:running.values())t.interrupt();running.clear();super.onDestroy();}
}
