package ru.personalpro24.antizvonok;
import java.util.*;
public class RulesTest {
    static int count=0;
    static void eq(Object expected,Object actual){count++;if(!Objects.equals(expected,actual))throw new AssertionError("Expected "+expected+" got "+actual);}
    public static void main(String[] args) throws Exception {
        Rules.Config c=new Rules.Config();String n="79991234567";
        eq(n,Rules.normalize("8 (999) 123-45-67"));eq(n,Rules.normalize("+7 999 123 45 67"));
        eq(n,Rules.normalize("9991234567"));eq(n,Rules.normalize("0079991234567"));
        eq("7999",Rules.normalizePrefix("8999"));
        eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));
        c.unknown=true;eq("Не в контактах",Rules.blockReason(c,n,Rules.Contact.NO,0));
        eq(null,Rules.blockReason(c,n,Rules.Contact.YES,0));eq(null,Rules.blockReason(c,n,Rules.Contact.UNAVAILABLE,0));
        c.black=Set.of(n);eq("Чёрный список",Rules.blockReason(c,n,Rules.Contact.YES,0));
        c.white=Set.of(n);eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));c.white=Set.of();c.black=Set.of();c.unknown=false;
        c.spamNumbers=Set.of(n);eq("Локальная база спама",Rules.blockReason(c,n,Rules.Contact.NO,0));
        c.spam=false;c.prefixes=Set.of("7999");eq("Префикс +7999",Rules.blockReason(c,n,Rules.Contact.NO,0));
        c.scheduled=true;c.start=1320;c.end=420;eq(null,Rules.blockReason(c,n,Rules.Contact.NO,700));eq("Префикс +7999",Rules.blockReason(c,n,Rules.Contact.NO,0));
        eq(true,Rules.inWindow(1320,1320,420));eq(false,Rules.inWindow(420,1320,420));eq(true,Rules.inWindow(300,300,300));eq(false,Rules.inWindow(800,600,800));
        c.enabled=false;eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));c.enabled=true;c.unknown=true;eq(null,Rules.blockReason(c,"112",Rules.Contact.NO,0));
        c.hidden=true;eq("Номер не передан",Rules.blockReason(c,"",Rules.Contact.NO,0));c.hidden=false;eq(null,Rules.blockReason(c,"",Rules.Contact.NO,0));
        eq(false,Rules.validPrefix("7"));eq(false,Rules.validNumber("123"));
        c=new Rules.Config();c.paused=true;c.black=Set.of(n);eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));c.paused=false;
        c.foreign=true;eq("Номер вне зоны +7",Rules.blockReason(c,"442012345678",Rules.Contact.NO,0));eq(null,Rules.blockReason(c,"442012345678",Rules.Contact.YES,0));eq(null,Rules.blockReason(c,"77001234567",Rules.Contact.NO,0));
        eq("86123456789",Rules.normalize("+86 123456789"));eq("86123456789",Rules.normalize("0086123456789"));
        eq(null,Rules.blockReason(c,"442012345678",Rules.Contact.NO,0,false));
        c.foreign=false;c.remoteSpam=Set.of("442012345678");eq("Обновляемая база спама",Rules.blockReason(c,"442012345678",Rules.Contact.NO,0));
        c.prefixes=Set.of("442","44201");c.spam=false;eq("Префикс +44201",Rules.blockReason(c,"442012345678",Rules.Contact.NO,0));
        NumberFile.Result r=NumberFile.parse(new java.io.StringReader("phone;type\n+7 999 123 45 67;spam\n89991234567\nwrong\n"),false);
        eq(Set.of(n),r.numbers);eq(2,r.invalid);
        r=NumberFile.parse(new java.io.StringReader("+7495\n+7\n"),true);eq(Set.of("7495"),r.numbers);eq(1,r.invalid);
        try{NumberFile.read(new java.io.ByteArrayInputStream(new byte[11]),10);throw new AssertionError("Expected limit");}catch(java.io.IOException expected){count++;}
        c=new Rules.Config();c.remoteSpam=Set.of(n);
        eq("Обновляемая база спама",Rules.evaluate(c,n,Rules.Contact.NO,0,true).reason);
        eq(true,Rules.evaluate(c,n,Rules.Contact.NO,0,true).blocked);
        eq("Номер в контактах",Rules.evaluate(c,n,Rules.Contact.YES,0,true).reason);
        eq("Контакты недоступны: безопасный пропуск",Rules.evaluate(c,n,Rules.Contact.UNAVAILABLE,0,true).reason);
        c.white=Set.of(n);c.black=Set.of(n);eq("Белый список",Rules.evaluate(c,n,Rules.Contact.NO,0,true).reason);
        c.paused=true;eq("Защита на паузе",Rules.evaluate(c,n,Rules.Contact.NO,0,true).reason);c.paused=false;
        c.enabled=false;eq("Защита выключена",Rules.evaluate(c,n,Rules.Contact.NO,0,true).reason);
        c.enabled=true;c.scheduled=true;eq("Вне расписания",Rules.evaluate(c,n,Rules.Contact.NO,700,true).reason);
        r=NumberFile.parseFeed(new java.io.StringReader("# test fixture only\nphone;category\n+7 999 123 45 67;spam\n89991234567\n+442012345678\n"));
        eq(Set.of(n,"442012345678"),r.numbers);
        for(String bad:new String[]{"", "phone\n", "prefix\n+7495", "phone\n<html>", "phone\n+79991234567\ninvalid", "7123456789", "+7123456789"}){
            try{NumberFile.parseFeed(new java.io.StringReader(bad));throw new AssertionError("Invalid feed accepted");}catch(java.io.IOException expected){count++;}
        }
        c=new Rules.Config();c.repeat=true;c.repeated=Set.of(n);
        eq("Повторный нежелательный звонок",Rules.blockReason(c,n,Rules.Contact.NO,0));
        eq(null,Rules.blockReason(c,n,Rules.Contact.YES,0));
        eq(null,Rules.blockReason(c,n,Rules.Contact.UNAVAILABLE,0));
        c.white=Set.of(n);eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));c.white=Set.of();
        c.repeat=false;eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));
        c.repeat=true;c.paused=true;eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));c.paused=false;
        c.repeated=Set.of();eq(null,Rules.blockReason(c,n,Rules.Contact.NO,0));
        Calendar now=Calendar.getInstance(TimeZone.getTimeZone("Europe/Berlin"));
        now.clear();now.set(2026,Calendar.MARCH,30,12,0,0);
        long[] days=CallStats.dayStarts(now,3);
        eq(4,days.length);eq(23L*3600000,days[2]-days[1]);
        int[] daily=CallStats.counts(new long[]{days[0]-1,days[0],days[1]-1,days[1],days[2],now.getTimeInMillis(),now.getTimeInMillis()+1,days[3]},days,now.getTimeInMillis());
        eq(2,daily[0]);eq(1,daily[1]);eq(2,daily[2]);
        eq(30,CallStats.counts(new long[0],CallStats.dayStarts(now,30),now.getTimeInMillis()).length);
        eq(true,UpdatePolicy.due(100,0));eq(false,UpdatePolicy.due(100,99));eq(true,UpdatePolicy.due(100,101));
        eq(true,UpdatePolicy.due(UpdatePolicy.INTERVAL+100,100));eq(false,UpdatePolicy.due(UpdatePolicy.INTERVAL+99,100));
        eq(12L,UpdatePolicy.buildCode("build-12"));eq(-1L,UpdatePolicy.buildCode("3.2"));
        eq(0,UpdatePolicy.compare("3.2","3.2.0"));eq(1,UpdatePolicy.compare("3.10","3.2"));eq(-1,UpdatePolicy.compare("3.1.1","3.2"));
        eq(true,UpdatePolicy.matches(12,"name",12,"3.2"));eq(false,UpdatePolicy.matches(12,"name",11,"3.1.1"));
        eq(true,UpdatePolicy.matches(-1,"3.2",12,"3.2.0"));eq(false,UpdatePolicy.matches(-1,"3.2",13,"3.3"));
        for(String bad:new String[]{"build-0","build-no","build-99999999999999999999999"}){try{UpdatePolicy.buildCode(bad);throw new AssertionError("Invalid build tag");}catch(java.io.IOException expected){count++;}}
        String directory="AZDIR\t1\n78001112233\tExample\tCategory\thttps://example.org/contact\n900\tExample short\tCategory\thttps://example.org/short\n";
        DirectoryIndex idx=DirectoryIndex.parse(new java.io.StringReader(directory));
        eq(1L,idx.revision);eq(2,idx.entries.size());eq("Example",idx.find("+7 (800) 111-22-33").name);
        eq("Example",idx.find("8 800 111-22-33").name);eq("Example",idx.find("0078001112233").name);
        eq("Example short",idx.find("900").name);eq(null,idx.find("+900"));eq(null,idx.find("18001112233"));eq(null,idx.find("abc78001112233"));eq(null,idx.find("78001112234"));eq(null,idx.find(null));
        for(String bad:new String[]{"", "AZDIR\t0\n", "AZDIR\t1\n", directory+"900\tDuplicate\tCategory\thttps://example.org\n",directory+"7\tPrefix\tCategory\thttps://example.org\n",directory+"78001234567\tName\tCategory\thttp://example.org\n",directory+"78001234567\tName\tCategory\thttps://user@example.org\n"}){
            try{DirectoryIndex.parse(new java.io.StringReader(bad));throw new AssertionError("Invalid directory accepted");}catch(java.io.IOException expected){count++;}
        }
        // Directory data must never bypass the local blocking rules.
        c=new Rules.Config();c.black=Set.of("78001112233");eq(true,Rules.evaluate(c,"78001112233",Rules.Contact.NO,0,true).blocked);
        System.out.println("PASS: "+count+" rule and file checks");
        if(args.length>0){java.nio.file.Path report=java.nio.file.Path.of(args[0]);java.nio.file.Files.createDirectories(report.getParent());java.nio.file.Files.writeString(report,"<testsuite name=\"RulesTest\" tests=\""+count+"\" failures=\"0\" errors=\"0\" skipped=\"0\"></testsuite>");}
    }
}
