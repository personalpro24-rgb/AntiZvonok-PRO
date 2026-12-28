package ru.personalpro24.antizvonok;

import android.app.job.*;
import android.content.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public final class SpamJob extends JobService {
    static final int ID=248120;
    private static final Object STATE=new Object();
    private volatile Thread worker;
    static void schedule(Context c){
        try{
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(js==null)return;
        if(!Store.p(c).getBoolean("feedAuto",false)||Store.p(c).getString("feedUrl","").isEmpty()){js.cancel(ID);return;}
        if(js.getPendingJob(ID)!=null)return;
        int result=js.schedule(new JobInfo.Builder(ID,new ComponentName(c,SpamJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(24L*60*60*1000).setPersisted(true).build());
        if(result!=JobScheduler.RESULT_SUCCESS)Store.p(c).edit().putString("feedError","Android не запланировал обновление").apply();
        }catch(RuntimeException e){android.util.Log.w("AntiZvonokSpam","Schedule failed",e);}
    }
    static URL url(String s)throws Exception{
        URL u=new URL(s);
        if(!"https".equalsIgnoreCase(u.getProtocol())||u.getHost().isEmpty()||u.getUserInfo()!=null||u.getRef()!=null)throw new IOException("Нужна прямая HTTPS-ссылка без логина и фрагмента");
        return u;
    }
    static void setSource(Context c,String address){
        synchronized(STATE){
            SharedPreferences p=Store.p(c);
            if(!address.equals(p.getString("feedUrl",""))||address.isEmpty()){
                SharedPreferences.Editor e=p.edit().putString("feedUrl",address).putLong("feedGeneration",p.getLong("feedGeneration",0)+1)
                    .remove("remoteSpam").remove("feedUpdated").remove("feedAttempt").remove("feedError").remove("feedEtag");
                if(address.isEmpty())e.putBoolean("feedAuto",false);
                e.apply();
            }
        }
        schedule(c);
    }
    static String errorText(Exception e){
        if(e instanceof SocketTimeoutException)return "Сервер не ответил вовремя";
        if(e instanceof UnknownHostException)return "Источник недоступен: проверь интернет и адрес";
        if(e instanceof javax.net.ssl.SSLException)return "Ошибка защищённого соединения";
        String message=e.getMessage();
        return message!=null&&!message.isEmpty()?message:"Не удалось обновить базу";
    }
    static synchronized int refresh(Context c)throws Exception {
        SharedPreferences p=Store.p(c);String address,etag;long generation;
        synchronized(STATE){
            address=p.getString("feedUrl","");generation=p.getLong("feedGeneration",0);etag=p.getString("feedEtag","");
            if(address.isEmpty())throw new IOException("Сначала укажи источник");
            p.edit().putLong("feedAttempt",System.currentTimeMillis()).apply();
        }
        HttpURLConnection h=null;
        try{
            h=(HttpURLConnection)url(address).openConnection();
            h.setInstanceFollowRedirects(false);h.setConnectTimeout(12000);h.setReadTimeout(20000);
            h.setRequestProperty("User-Agent","AntiZvonok-PRO");h.setRequestProperty("Accept","text/plain, text/csv, application/octet-stream");
            if(!etag.isEmpty()&&!Store.list(c,"remoteSpam").isEmpty())h.setRequestProperty("If-None-Match",etag);
            int code=h.getResponseCode();
            if(code==304){
                synchronized(STATE){
                    ensureCurrent(p,address,generation);
                    if(Store.list(c,"remoteSpam").isEmpty())throw new IOException("Сервер не вернул базу");
                    p.edit().putLong("feedUpdated",System.currentTimeMillis()).remove("feedError").apply();
                    return Store.list(c,"remoteSpam").size();
                }
            }
            if(code!=200)throw new IOException(code>=300&&code<400?"Нужна прямая ссылка, без перенаправлений":"HTTP "+code);
            byte[] data;try(InputStream in=h.getInputStream()){data=NumberFile.read(in,4*1024*1024);}
            NumberFile.Result r=NumberFile.parseFeed(new InputStreamReader(new ByteArrayInputStream(data),StandardCharsets.UTF_8));
            synchronized(STATE){
                ensureCurrent(p,address,generation);
                String tag=h.getHeaderField("ETag");
                p.edit().putStringSet("remoteSpam",r.numbers).putLong("feedUpdated",System.currentTimeMillis()).putString("feedEtag",tag==null||tag.length()>512?"":tag).remove("feedError").apply();
                return r.numbers.size();
            }
        } catch(Exception e){
            synchronized(STATE){if(!Thread.currentThread().isInterrupted()&&generation==p.getLong("feedGeneration",0)&&address.equals(p.getString("feedUrl","")))p.edit().putString("feedError",errorText(e)+"; прежняя база сохранена").apply();}
            throw e;
        } finally {if(h!=null)h.disconnect();}
    }
    private static void ensureCurrent(SharedPreferences p,String address,long generation)throws IOException{
        if(Thread.currentThread().isInterrupted()||generation!=p.getLong("feedGeneration",0)||!address.equals(p.getString("feedUrl","")))throw new IOException("Источник изменён");
    }
    @Override public boolean onStartJob(JobParameters p){
        worker=new Thread(()->{try{if(Store.p(this).getBoolean("feedAuto",false))refresh(this);}catch(Exception ignored){}finally{if(!Thread.currentThread().isInterrupted())jobFinished(p,false);}});worker.start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){Thread t=worker;if(t!=null)t.interrupt();return true;}
}
