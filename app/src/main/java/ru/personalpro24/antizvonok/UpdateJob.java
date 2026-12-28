package ru.personalpro24.antizvonok;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.HashMap;
import java.util.Map;

public final class UpdateJob extends JobService {
    static final int ID=31031, IMMEDIATE=31032;
    private final Map<Integer,Thread> workers=new HashMap<>();
    static void cancelNotification(Context c){
        try{NotificationManager m=c.getSystemService(NotificationManager.class);if(m!=null)m.cancel(ID);}catch(RuntimeException ignored){}
    }
    static void schedule(Context c){
        try{
            JobScheduler j=c.getSystemService(JobScheduler.class);
            if(j==null)return;
            if(!Store.p(c).getBoolean("autoUpdate",true)){
                j.cancel(ID);j.cancel(IMMEDIATE);cancelNotification(c);return;
            }
            if(j.getPendingJob(ID)==null){
                int result=j.schedule(new JobInfo.Builder(ID,new ComponentName(c,UpdateJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(UpdatePolicy.INTERVAL).setPersisted(true).build());
                if(result!=JobScheduler.RESULT_SUCCESS)Store.p(c).edit().putString("updateStatus","Android отложил фоновую проверку").apply();
            }
            if(UpdatePolicy.due(System.currentTimeMillis(),Store.p(c).getLong("updateAttemptAt",0))&&j.getPendingJob(IMMEDIATE)==null)
                j.schedule(new JobInfo.Builder(IMMEDIATE,new ComponentName(c,UpdateJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
        }catch(RuntimeException e){android.util.Log.e("AntiZvonokUpdate","Schedule failed",e);}
    }
    static void notifyReady(Context c){
        if(!Store.p(c).getBoolean("autoUpdate",true)||!Updater.ready(c))return;
        String url=Store.p(c).getString("readyUrl","");
        if(url.isEmpty()||url.equals(Store.p(c).getString("notifiedUrl","")))return;
        try{
            NotificationManager m=c.getSystemService(NotificationManager.class);
            if(m==null||!m.areNotificationsEnabled()||(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED))return;
            m.createNotificationChannel(new NotificationChannel("updates","Обновления",NotificationManager.IMPORTANCE_DEFAULT));
            NotificationChannel channel=m.getNotificationChannel("updates");if(channel==null||channel.getImportance()==NotificationManager.IMPORTANCE_NONE)return;
            Intent i=new Intent(c,MainActivity.class).putExtra("showUpdates",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi=PendingIntent.getActivity(c,ID,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            m.notify(ID,new Notification.Builder(c,"updates").setSmallIcon(R.drawable.ic_shield).setContentTitle("АнтиЗвонок PRO: обновление готово").setContentText("Версия "+Store.p(c).getString("readyVersion","")+" — нажмите для установки").setContentIntent(pi).setAutoCancel(true).setOnlyAlertOnce(true).build());
            Store.p(c).edit().putString("notifiedUrl",url).apply();
        }catch(RuntimeException ignored){}
    }
    @Override public boolean onStartJob(JobParameters p){
        int id=p.getJobId();
        Thread previous=workers.remove(id);if(previous!=null)previous.interrupt();
        Thread worker=new Thread(()->{
            Thread self=Thread.currentThread();
            try{Updater.prepare(this,true);}catch(Exception e){android.util.Log.w("AntiZvonokUpdate","Background check unfinished",e);}
            finally{new Handler(Looper.getMainLooper()).post(()->{
                if(workers.get(id)!=self)return;
                workers.remove(id);
                if(!self.isInterrupted())notifyReady(this);
                jobFinished(p,false);
            });}
        },"AntiZvonok-update");
        workers.put(id,worker);worker.start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){
        Thread t=workers.remove(p.getJobId());if(t!=null)t.interrupt();
        return Store.p(this).getBoolean("autoUpdate",true);
    }
    @Override public void onDestroy(){for(Thread t:workers.values())t.interrupt();workers.clear();super.onDestroy();}
}
