package ru.personalpro24.antizvonok;
import android.content.Context;
import android.net.Uri;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

final class CallerLookup {
    private static final String PROVIDER = ""; // Developer-managed licensed endpoint only.
    static boolean available(){return !PROVIDER.isEmpty();}
    private static final ExecutorService worker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(8),new ThreadPoolExecutor.DiscardPolicy());
    static void request(Context c,String n,java.util.function.Consumer<String> result){
        if(!Rules.validNumber(n)||!Store.p(c).getBoolean("callerLookup",false))return;
        String endpoint=PROVIDER;
        if(endpoint.isEmpty())return;
        Context app=c.getApplicationContext();
        worker.execute(()->{
            try{
                if(!enabled(app,endpoint))return;
                String key=endpoint+"|"+n;
                android.content.SharedPreferences cache=app.getSharedPreferences("caller_cache",0);
                JSONObject saved=new JSONObject(cache.getString(key,"{}"));
                String label=saved.optString("label");
                if(System.currentTimeMillis()-saved.optLong("time")>=86400000L||label.isEmpty()){
                    URL url=new URL(Uri.parse(endpoint).buildUpon().appendQueryParameter("number","+"+n).build().toString());
                    if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null)return;
                    HttpURLConnection h=(HttpURLConnection)url.openConnection();
                    h.setConnectTimeout(1800);h.setReadTimeout(1800);h.setInstanceFollowRedirects(false);
                    try{
                        if(h.getResponseCode()!=200)return;
                        JSONObject j;
                        try(InputStream in=h.getInputStream()){j=new JSONObject(new String(NumberFile.read(in,16384),StandardCharsets.UTF_8));}
                        String name=j.optString("name","").trim(),category=j.optString("category","").trim();
                        if(name.isEmpty()||name.length()>120||category.length()>80)return;
                        label=name+(category.isEmpty()?"":" • "+category);
                        if(!enabled(app,endpoint))return;
                        if(cache.getAll().size()>=500)cache.edit().clear().apply();
                        cache.edit().putString(key,new JSONObject().put("label",label).put("time",System.currentTimeMillis()).toString()).apply();
                    }finally{h.disconnect();}
                }
                if(enabled(app,endpoint))result.accept(label);
            }catch(Exception ignored){}
        });
    }
    static boolean enabled(Context c,String endpoint){return Store.p(c).getBoolean("callerLookup",false)&&endpoint.equals(Store.p(c).getString("callerEndpoint",""));}
}
