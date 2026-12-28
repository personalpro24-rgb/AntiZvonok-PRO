package ru.personalpro24.antizvonok;
import android.content.Context;
import android.content.SharedPreferences;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import android.content.pm.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Updater {
    static final String REPO="personalpro24-rgb/AntiZvonok-PRO";
    static final class Release {final String version,url;final long code;Release(String v,String u,long c){version=v;url=u;code=c;}}
    static File apk(Context c){return new File(c.getCacheDir(),"update.apk");}
    static boolean ready(Context c){
        long code=Store.p(c).getLong("readyCode",0);
        try{return apk(c).isFile()&&code>c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode();}catch(Exception e){return false;}
    }
    static synchronized void clearReady(Context c){
        Store.p(c).edit().remove("readyCode").remove("readyUrl").remove("readyVersion").remove("notifiedUrl").apply();
        apk(c).delete();
        UpdateJob.cancelNotification(c);
    }
    static void cleanupInstalled(Context c){
        // No APK parsing or network on the main thread.
        if(!ready(c)){Store.p(c).edit().remove("readyCode").remove("readyUrl").remove("readyVersion").remove("notifiedUrl").apply();UpdateJob.cancelNotification(c);}
    }
    static void checkInterrupted()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Проверка остановлена");
    }
    static HttpURLConnection connect(String address)throws IOException{
        URL u=new URL(address);if(!"https".equals(u.getProtocol()))throw new IOException("HTTPS required");
        HttpURLConnection h=(HttpURLConnection)u.openConnection();h.setConnectTimeout(12000);h.setReadTimeout(20000);h.setRequestProperty("User-Agent","AntiZvonok-PRO");h.setInstanceFollowRedirects(false);return h;
    }
    static boolean trustedHost(String host){
        return host.equals("github.com")||host.equals("api.github.com")||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com");
    }
    static HttpURLConnection open(String address)throws IOException{
        for(int i=0;i<6;i++){
            URL url=new URL(address);if(!trustedHost(url.getHost().toLowerCase(Locale.ROOT)))throw new IOException("Недоверенный адрес");
            HttpURLConnection h=connect(address);int code=h.getResponseCode();
            if(code>=300&&code<400){String loc=h.getHeaderField("Location");h.disconnect();if(loc==null)throw new IOException("Нет адреса перенаправления");address=new URL(url,loc).toString();continue;}
            if(code!=200){h.disconnect();if(code==404)throw new IOException("Нет опубликованного релиза (GitHub 404)");if(code==403||code==429)throw new IOException("GitHub ограничил запросы. Повтори позже ("+code+")");throw new IOException("GitHub HTTP "+code);}return h;
        }throw new IOException("Слишком много перенаправлений");
    }
    static Release check(Context c)throws Exception{
        HttpURLConnection h=open("https://api.github.com/repos/"+REPO+"/releases/latest");
        try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){checkInterrupted();if(out.size()+n>1000000)throw new IOException("Большой ответ");out.write(buf,0,n);}
            JSONObject j=new JSONObject(out.toString(StandardCharsets.UTF_8.name()));
            String v=j.getString("tag_name").replaceFirst("^[vV]","");
            PackageInfo installed=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
            String local=installed.versionName;
            long code=UpdatePolicy.buildCode(v);
            if(code>0){if(code<=installed.getLongVersionCode())return null;v=j.optString("name",v);}
            else if(UpdatePolicy.compare(v,local)<=0)return null;
            JSONArray a=j.getJSONArray("assets");Release single=null;int candidates=0;for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);String name=o.optString("name");String url=o.optString("browser_download_url");
                if(name.toLowerCase(Locale.ROOT).endsWith(".apk")&&url.startsWith("https://github.com/"+REPO+"/releases/download/")){if(name.equals("AntiZvonok-PRO.apk"))return new Release(v,url,code);single=new Release(v,url,code);candidates++;}
            }if(candidates==1)return single;throw new IOException("APK не найден или в релизе несколько вариантов");
        }finally{h.disconnect();}
    }
    static synchronized Release prepare(Context c,boolean automatic)throws Exception{
        SharedPreferences p=Store.p(c);
        checkInterrupted();
        if(automatic&&(!p.getBoolean("autoUpdate",true)||!UpdatePolicy.due(System.currentTimeMillis(),p.getLong("updateAttemptAt",0))))return null;
        p.edit().putLong("updateAttemptAt",System.currentTimeMillis()).putString("updateStatus","Проверка обновлений…").apply();
        try{
            Release r=check(c);
            checkInterrupted();
            if(automatic&&!p.getBoolean("autoUpdate",true))throw new InterruptedIOException("Автообновление выключено");
            if(r==null){
                clearReady(c);
                p.edit().putString("updateStatus","Установлена последняя опубликованная версия или новее").putLong("updateCheckedAt",System.currentTimeMillis()).apply();
                return null;
            }
            boolean cached=false;
            if(ready(c)&&r.url.equals(p.getString("readyUrl",""))){
                try{verifyRelease(c,apk(c),r);cached=true;}catch(Exception invalid){checkInterrupted();clearReady(c);}
            }
            if(!cached){
                p.edit().putString("updateStatus","Скачивание и проверка подписи…").apply();
                download(c,r);
            }
            PackageInfo info=c.getPackageManager().getPackageArchiveInfo(apk(c).getAbsolutePath(),0);
            if(info==null)throw new IOException("APK не читается");
            p.edit().putLong("readyCode",info.getLongVersionCode()).putString("readyUrl",r.url).putString("readyVersion",info.versionName)
                .putString("updateStatus","Версия "+info.versionName+" скачана. Готово к установке").putLong("updateCheckedAt",System.currentTimeMillis()).apply();
            return r;
        }catch(Exception e){
            if(Thread.currentThread().isInterrupted()&&automatic&&p.getBoolean("autoUpdate",true))p.edit().remove("updateAttemptAt").putString("updateStatus","Проверка отложена Android").apply();
            else if(!Thread.currentThread().isInterrupted()&&(!automatic||p.getBoolean("autoUpdate",true)))
                p.edit().putString("updateStatus",ready(c)?"Скачанное обновление сохранено. Проверка не удалась":"Не удалось проверить или скачать обновление").apply();
            throw e;
        }
    }
    static synchronized void download(Context c,Release r)throws Exception{
        File tmp=new File(c.getCacheDir(),"update-temp.apk");if(tmp.exists())tmp.delete();
        HttpURLConnection h=open(r.url);
        try {
            try(InputStream in=h.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){checkInterrupted();total+=n;if(total>100L*1024*1024)throw new IOException("Слишком большой APK");out.write(b,0,n);}
            }
            verifyRelease(c,tmp,r);
            checkInterrupted();
            Files.move(tmp.toPath(),apk(c).toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }finally{h.disconnect();tmp.delete();}
    }
    static void verifyRelease(Context c,File f,Release r)throws Exception{
        verify(c,f);
        PackageInfo info=c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(),0);
        if(info==null||!UpdatePolicy.matches(r.code,r.version,info.getLongVersionCode(),info.versionName))throw new IOException("APK не соответствует опубликованной версии");
    }
    static void verify(Context c,File f)throws Exception{
        PackageManager pm=c.getPackageManager();PackageInfo installed=pm.getPackageInfo(c.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo candidate=pm.getPackageArchiveInfo(f.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(candidate==null||!c.getPackageName().equals(candidate.packageName)||candidate.getLongVersionCode()<=installed.getLongVersionCode())throw new IOException("Неверный пакет или версия");
        if(installed.signingInfo==null||candidate.signingInfo==null)throw new IOException("Подпись не найдена");
        Set<Signature> x=new HashSet<>(Arrays.asList(installed.signingInfo.getApkContentsSigners())),y=new HashSet<>(Arrays.asList(candidate.signingInfo.getApkContentsSigners()));
        if(x.isEmpty()||!x.equals(y))throw new IOException("Подпись обновления не совпадает");
    }
}
