package ru.personalpro24.antizvonok;
import java.io.*;
import java.util.*;

final class NumberFile {
    static final int LIMIT=50000;
    static final class Result { final Set<String> numbers=new HashSet<>(); int invalid; }
    static Result parse(Reader reader, boolean prefix) throws IOException {
        Result r=new Result(); BufferedReader in=new BufferedReader(reader); String line; int rows=0;
        while((line=in.readLine())!=null){
            if(++rows>100000||line.length()>4096)throw new IOException("Слишком большой файл");
            String raw=line.replace("\uFEFF","").split("[;,\t]",2)[0].trim();
            if(raw.startsWith("\"")&&raw.endsWith("\"")&&raw.length()>1)raw=raw.substring(1,raw.length()-1).trim();
            if(raw.isEmpty())continue;
            String n=prefix?Rules.normalizePrefix(raw):Rules.normalize(raw);
            if(raw.matches("[+0-9() .-]+")&&(prefix?Rules.validPrefix(n):Rules.validNumber(n)))r.numbers.add(n);else r.invalid++;
            if(r.numbers.size()>LIMIT)throw new IOException("Лимит 50 000 номеров");
        }
        return r;
    }
    // Network feeds must contain full phone numbers, never prefixes or arbitrary text.
    static Result parseFeed(Reader reader) throws IOException {
        Result r=new Result();BufferedReader in=new BufferedReader(reader);String line;int rows=0;boolean first=true;
        while((line=in.readLine())!=null){
            if(++rows>100000||line.length()>4096)throw new IOException("Слишком большой файл");
            String raw=line.replace("\uFEFF","").split("[;,\t]",2)[0].trim();
            if(raw.startsWith("\"")&&raw.endsWith("\"")&&raw.length()>1)raw=raw.substring(1,raw.length()-1).trim();
            if(raw.isEmpty()||raw.startsWith("#"))continue;
            if(first && raw.matches("(?iu)phone|number|telephone|номер|телефон|phone_number")){first=false;continue;}
            first=false;
            String n=Rules.normalize(raw);
            if(!raw.matches("[+0-9() .-]+")||!n.matches("[1-9][0-9]{9,14}")||(n.startsWith("7")&&n.length()!=11)||(raw.replaceAll("[^0-9]","").length()==10&&!raw.trim().startsWith("+")&&!n.startsWith("7")))throw new IOException("Некорректный полный номер в строке "+rows);
            r.numbers.add(n);
            if(r.numbers.size()>LIMIT)throw new IOException("Лимит 50 000 номеров");
        }
        if(r.numbers.isEmpty())throw new IOException("Пустая база");
        return r;
    }
    static byte[] read(InputStream in,int max) throws IOException {
        if(in==null)throw new IOException("Файл недоступен");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Слишком большой файл");out.write(b,0,n);}return out.toByteArray();
    }
}
