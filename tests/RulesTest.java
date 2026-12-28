package ru.personalpro24.antizvonok;
import java.util.*;
public class RulesTest {
    static int count=0;
    static void eq(Object expected,Object actual){count++;if(!Objects.equals(expected,actual))throw new AssertionError("Expected "+expected+" got "+actual);}
    public static void main(String[] args){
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
        System.out.println("PASS: "+count+" rule checks");
    }
}
