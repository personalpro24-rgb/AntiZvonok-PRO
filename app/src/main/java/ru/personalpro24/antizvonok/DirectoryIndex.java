package ru.personalpro24.antizvonok;

import java.io.*;
import java.util.*;
import java.net.URI;

final class DirectoryIndex {
    static final int LIMIT=20000, MAX_BYTES=2*1024*1024;
    static final class Entry {
        final String number,name,category,source;
        Entry(String n,String a,String b,String s){number=n;name=a;category=b;source=s;}
        String label(){return name+" • "+category;}
    }
    final long revision;
    final Map<String,Entry> entries;
    private DirectoryIndex(long revision,Map<String,Entry> entries){this.revision=revision;this.entries=Collections.unmodifiableMap(entries);}
    static String key(String raw){
        if(raw==null)return "";
        String s=raw.trim();
        if(s.matches("[0-9]{3,4}"))return s;
        if(!s.matches("[+0-9() .-]+"))return "";
        String n=Rules.normalize(s);
        if(n.matches("7[0-9]{10}"))return n;
        return "";
    }
    Entry find(String raw){return entries.get(key(raw));}
    static boolean clean(String s,int max){return !s.trim().isEmpty()&&s.length()<=max&&!s.matches(".*[\\p{Cntrl}\\p{Cf}].*");}
    static DirectoryIndex parse(Reader reader)throws IOException{
        BufferedReader br=new BufferedReader(reader);String header=br.readLine();
        if(header==null||!header.matches("AZDIR\\t[1-9][0-9]{0,8}"))throw new IOException("Invalid directory header");
        long rev=Long.parseLong(header.substring(6));
        Map<String,Entry> map=new LinkedHashMap<>();
        String line;while((line=br.readLine())!=null){
            if(line.isEmpty())continue;
            String[] p=line.split("\\t",-1);
            if(p.length!=4||!p[0].matches("7[0-9]{10}|[0-9]{3,4}")||!clean(p[1],100)||!clean(p[2],60)||!clean(p[3],500))throw new IOException("Invalid directory entry");
            try{URI u=URI.create(p[3]);if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null)throw new IllegalArgumentException();}catch(IllegalArgumentException ex){throw new IOException("Invalid source URL",ex);}
            if(map.size()>=LIMIT||map.putIfAbsent(p[0],new Entry(p[0],p[1],p[2],p[3]))!=null)throw new IOException("Duplicate or too many entries");
        }
        if(map.isEmpty())throw new IOException("Empty directory");
        return new DirectoryIndex(rev,map);
    }
}
