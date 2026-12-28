package ru.personalpro24.antizvonok;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

final class CallerDirectory {
    // Public, developer-maintained directory. No caller's number is sent to this server.
    static final String URL="https://raw.githubusercontent.com/personalpro24-rgb/AntiZvonok-PRO/directory-v1/app/src/main/assets/organizations.tsv";
    private static volatile DirectoryIndex index;
    private static AtomicFile cache(Context c){return new AtomicFile(new File(c.getFilesDir(),"organizations.tsv"));}
    private static DirectoryIndex parse(InputStream in)throws IOException{
        return DirectoryIndex.parse(new InputStreamReader(new ByteArrayInputStream(NumberFile.read(in,DirectoryIndex.MAX_BYTES)),StandardCharsets.UTF_8));
    }
    static synchronized DirectoryIndex get(Context c){
        if(index!=null)return index;
        DirectoryIndex bundled=null,cached=null;
        try(InputStream in=c.getAssets().open("organizations.tsv")){bundled=parse(in);}catch(Exception ignored){}
        try(InputStream in=cache(c).openRead()){cached=parse(in);}catch(Exception ignored){}
        index=cached!=null&&(bundled==null||cached.revision>=bundled.revision)?cached:bundled;
        return index;
    }
    static DirectoryIndex.Entry find(Context c,String raw){DirectoryIndex d=get(c);return d==null?null:d.find(raw);}
    static int count(Context c){DirectoryIndex d=get(c);return d==null?0:d.entries.size();}
    static String description(Context c,String raw){
        DirectoryIndex.Entry e=find(c,raw);
        return e==null?"В справочнике организаций не найден":"Публичный номер: "+e.label()+"\nИсточник: "+e.source+"\nНомер может быть подменён. Личность звонящего не подтверждена.";
    }
    static void refresh(Context c)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        HttpURLConnection h=(HttpURLConnection)new java.net.URL(URL).openConnection();
        h.setInstanceFollowRedirects(false);h.setConnectTimeout(12000);h.setReadTimeout(15000);h.setRequestProperty("User-Agent","AntiZvonok-PRO");
        byte[] bytes;
        try{if(h.getResponseCode()!=200)throw new IOException("Directory unavailable");try(InputStream in=h.getInputStream()){bytes=NumberFile.read(in,DirectoryIndex.MAX_BYTES);}}
        finally{h.disconnect();}
        DirectoryIndex candidate=parse(new ByteArrayInputStream(bytes));
        synchronized(CallerDirectory.class){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            DirectoryIndex old=get(c);
            if(old!=null&&candidate.revision<old.revision)throw new IOException("Old directory revision");
            if(old==null||candidate.revision>old.revision){
                AtomicFile file=cache(c);FileOutputStream out=null;
                try{out=file.startWrite();out.write(bytes);file.finishWrite(out);index=candidate;}
                catch(IOException ex){if(out!=null)file.failWrite(out);throw ex;}
            }
            Store.p(c).edit().putLong("directoryChecked",System.currentTimeMillis()).remove("directoryError").apply();
        }
    }
}
