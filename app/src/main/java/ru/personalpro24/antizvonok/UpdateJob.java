package ru.personalpro24.antizvonok;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
final public class UpdateJob extends JobService {
    static final int ID=31031;
    static void schedule(Context c){
        JobScheduler j=c.getSystemService(JobScheduler.class);
        if(j==null)return;
        if(!Store.p(c).getBoolean("autoUpdate",true)){j.cancel(ID);return;}
        try{if(j.getPendingJob(ID)==null)j.schedule(new JobInfo.Builder(ID,new ComponentName(c,UpdateJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6*60*60*1000L).setPersisted(true).build());}catch(RuntimeException e){android.util.Log.e("AntiZvonokUpdate","Schedule failed",e);}
    }
    @Override public boolean onStartJob(JobParameters p){
        new Thread(()->{try{
            if(!Store.p(this).getBoolean("autoUpdate",true))return;
            Updater.cleanupInstalled(this);
            Updater.Release r=Updater.check(this);
            if(r!=null&&Store.p(this).getBoolean("autoUpdate",true)){
                synchronized(Updater.class){if(!Updater.apk(this).isFile())Updater.download(this,r);else Updater.verify(this,Updater.apk(this));}
                if(Store.p(this).getBoolean("autoUpdate",true)){
                    Store.p(this).edit().putString("updateStatus","Обновление скачано. Готово к установке").putLong("updateCheckedAt",System.currentTimeMillis()).apply();
                    NotificationManager m=getSystemService(NotificationManager.class);
                    if(m!=null&&(Build.VERSION.SDK_INT<33||checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)){
                        m.createNotificationChannel(new NotificationChannel("updates","Обновления",NotificationManager.IMPORTANCE_DEFAULT));
                        Intent i=new Intent(this,MainActivity.class).putExtra("installReadyUpdate",true);
                        PendingIntent pi=PendingIntent.getActivity(this,31031,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                        m.notify(ID,new Notification.Builder(this,"updates").setSmallIcon(R.drawable.ic_shield).setContentTitle("АнтиЗвонок PRO: обновление готово").setContentText("Нажмите для установки").setContentIntent(pi).setAutoCancel(true).build());
                    }
                }
            }else if(r==null)Store.p(this).edit().putString("updateStatus","Установлена последняя версия").putLong("updateCheckedAt",System.currentTimeMillis()).apply();
        }catch(Exception e){Store.p(this).edit().putString("updateStatus","Не удалось проверить или скачать обновление").apply();}finally{jobFinished(p,false);}}).start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){return true;}
}
