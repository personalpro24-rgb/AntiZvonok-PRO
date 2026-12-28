package ru.personalpro24.antizvonok;
import android.app.job.*;
import android.content.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public final class SpamJob extends JobService {
    static final int ID=248120;
    private volatile Thread worker;
    static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(js==null)return;
        if(!Store.p(c).getBoolean("feedAuto",false)||Store.p(c).getString("feedUrl","").isEmpty()){js.cancel(ID);return;}
        js.schedule(new JobInfo.Builder(ID,new ComponentName(c,SpamJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(24L*60*60*1000).setPersisted(true).build());
    }
    static URL url(String s)throws Exception{
        URL u=new URL(s);
        if(!"https".equalsIgnoreCase(u.getProtocol())||u.getHost().isEmpty()||u.getUserInfo()!=null||u.getRef()!=null)throw new IOException("Нужна прямая HTTPS-ссылка без логина и фрагмента");
        return u;
    }
    static synchronized int refresh(Context c)throws Exception {
        String address=Store.p(c).getString("feedUrl","");
        HttpURLConnection h=(HttpURLConnection)url(address).openConnection();
        h.setInstanceFollowRedirects(false);h.setConnectTimeout(12000);h.setReadTimeout(20000);
        try{
            if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode());
            byte[] data;try(InputStream in=h.getInputStream()){data=NumberFile.read(in,4*1024*1024);}
            NumberFile.Result r=NumberFile.parse(new InputStreamReader(new ByteArrayInputStream(data),StandardCharsets.UTF_8),false);
            if(r.numbers.isEmpty()||r.invalid>1)throw new IOException("Пустая или некорректная база; прежние данные сохранены");
            if(Thread.currentThread().isInterrupted()||!address.equals(Store.p(c).getString("feedUrl","")))throw new IOException("Источник изменён");
            Store.p(c).edit().putStringSet("remoteSpam",r.numbers).putLong("feedUpdated",System.currentTimeMillis()).remove("feedError").apply();
            return r.numbers.size();
        } finally {h.disconnect();}
    }
    @Override public boolean onStartJob(JobParameters p){
        worker=new Thread(()->{try{refresh(this);}catch(Exception e){Store.p(this).edit().putString("feedError","Не удалось обновить базу").apply();}finally{if(!Thread.currentThread().isInterrupted())jobFinished(p,false);}});worker.start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){Thread t=worker;if(t!=null)t.interrupt();return true;}
}
