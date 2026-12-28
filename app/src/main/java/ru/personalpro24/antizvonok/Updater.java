package ru.personalpro24.antizvonok;
import android.content.Context;
import android.content.pm.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Updater {
    static final String REPO="personalpro24-rgb/AntiZvonok-PRO";
    static final class Release {final String version,url;Release(String v,String u){version=v;url=u;}}
    static File apk(Context c){return new File(c.getCacheDir(),"update.apk");}
    static void cleanupInstalled(Context c){
        File f=apk(c);if(!f.isFile())return;
        try{PackageManager pm=c.getPackageManager();PackageInfo a=pm.getPackageArchiveInfo(f.getAbsolutePath(),0),b=pm.getPackageInfo(c.getPackageName(),0);
            if(a!=null&&c.getPackageName().equals(a.packageName)&&a.getLongVersionCode()<=b.getLongVersionCode())f.delete();
        }catch(Exception ignored){}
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
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>1000000)throw new IOException("Большой ответ");out.write(buf,0,n);}
            JSONObject j=new JSONObject(out.toString(StandardCharsets.UTF_8.name()));
            String v=j.getString("tag_name").replaceFirst("^[vV]","");
            PackageInfo installed=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
            String local=installed.versionName;
            if(v.matches("build-[0-9]+")){if(Long.parseLong(v.substring(6))<=installed.getLongVersionCode())return null;v=j.optString("name",v);}
            else if(compare(v,local)<=0)return null;
            JSONArray a=j.getJSONArray("assets");Release single=null;int candidates=0;for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);String name=o.optString("name");String url=o.optString("browser_download_url");
                if(name.toLowerCase(Locale.ROOT).endsWith(".apk")&&url.startsWith("https://github.com/"+REPO+"/releases/download/")){if(name.equals("AntiZvonok-PRO.apk"))return new Release(v,url);single=new Release(v,url);candidates++;}
            }if(candidates==1)return single;throw new IOException("APK не найден или в релизе несколько вариантов");
        }finally{h.disconnect();}
    }
    static int compare(String a,String b)throws IOException{
        if(!a.matches("[0-9]+(\\.[0-9]+){0,3}")||!b.matches("[0-9]+(\\.[0-9]+){0,3}"))throw new IOException("Некорректная версия");
        String[] x=a.split("\\."),y=b.split("\\.");for(int i=0;i<Math.max(x.length,y.length);i++){int p=i<x.length?Integer.parseInt(x[i]):0,q=i<y.length?Integer.parseInt(y[i]):0;if(p!=q)return Integer.compare(p,q);}return 0;
    }
    static synchronized void download(Context c,Release r)throws Exception{
        File tmp=new File(c.getCacheDir(),"update-temp.apk");if(tmp.exists())tmp.delete();
        HttpURLConnection h=open(r.url);
        try {
            try(InputStream in=h.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>100L*1024*1024)throw new IOException("Слишком большой APK");out.write(b,0,n);}
            }
            verify(c,tmp);
            File dest=apk(c);if(dest.exists()&&!dest.delete())throw new IOException("Не удалось заменить APK");
            if(!tmp.renameTo(dest))throw new IOException("Не удалось сохранить APK");
        }finally{h.disconnect();tmp.delete();}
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
