package ru.personalpro24.antizvonok;
import java.io.IOException;

final class UpdatePolicy {
    static final long INTERVAL=6*60*60*1000L;
    static boolean due(long now,long last){return last<=0||last>now||now-last>=INTERVAL;}
    static long buildCode(String tag)throws IOException{
        if(!tag.startsWith("build-"))return -1;
        try{long n=Long.parseLong(tag.substring(6));if(n<=0)throw new NumberFormatException();return n;}
        catch(NumberFormatException e){throw new IOException("Некорректный номер сборки");}
    }
    static int compare(String a,String b)throws IOException{
        if(!a.matches("[0-9]+(\\.[0-9]+){0,3}")||!b.matches("[0-9]+(\\.[0-9]+){0,3}"))throw new IOException("Некорректная версия");
        String[] x=a.split("\\."),y=b.split("\\.");
        try{for(int i=0;i<Math.max(x.length,y.length);i++){long p=i<x.length?Long.parseLong(x[i]):0,q=i<y.length?Long.parseLong(y[i]):0;if(p!=q)return Long.compare(p,q);}return 0;}
        catch(NumberFormatException e){throw new IOException("Некорректная версия");}
    }
    static boolean matches(long expectedCode,String expectedVersion,long actualCode,String actualVersion)throws IOException{
        return expectedCode>0?actualCode==expectedCode:compare(expectedVersion,actualVersion)==0;
    }
}
