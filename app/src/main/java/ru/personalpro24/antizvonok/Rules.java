package ru.personalpro24.antizvonok;

import java.util.*;

public final class Rules {
    private Rules() {}
    public enum Contact { YES, NO, UNAVAILABLE }
    public static final class Config {
        public boolean enabled=true, unknown=false, contactsFirst=true, spam=true, prefix=true, scheduled=false, hidden=false, foreign=false, paused=false;
        public int start=1320,end=420;
        public Set<String> white=Collections.emptySet(), black=Collections.emptySet(), prefixes=Collections.emptySet(), spamNumbers=Collections.emptySet(), remoteSpam=Collections.emptySet();
    }
    public static String normalize(String s) {
        if(s==null)return "";
        String n=s.replaceAll("[^0-9]","");
        if(n.startsWith("00") && n.length()>4)n=n.substring(2);
        if(n.length()==11 && n.startsWith("8") && !s.trim().startsWith("+") && !s.trim().startsWith("00"))n="7"+n.substring(1);
        if(n.length()==10 && s.trim().matches("[0-9() .-]+") && n.startsWith("9"))n="7"+n;
        return n;
    }
    public static String normalizePrefix(String s) {
        String n=s.replaceAll("[^0-9]","");
        if(n.startsWith("00"))n=n.substring(2);
        if(n.length()>=2 && n.startsWith("89") && !s.trim().startsWith("+") && !s.trim().startsWith("00"))n="7"+n.substring(1);
        return n;
    }
    public static boolean validNumber(String n){return n.length()>=5 && n.length()<=15;}
    public static boolean validPrefix(String n){return n.length()>=3 && n.length()<=15;}
    public static boolean inWindow(int minute,int start,int end){
        if(start==end)return true;
        return start<end ? minute>=start && minute<end : minute>=start || minute<end;
    }
    // null means allow. Explicit white always wins; explicit black overrides contacts.
    public static String blockReason(Config c,String number, Contact contact,int minute){return blockReason(c,number,contact,minute,true);}
    public static String blockReason(Config c,String number, Contact contact,int minute,boolean internationalKnown){
        if(!c.enabled || c.paused || c.scheduled && !inWindow(minute,c.start,c.end))return null;
        if(number.isEmpty())return c.hidden ? "Номер не передан" : null;
        if(c.white.contains(number))return null;
        // Never block short numbers via general rules; explicit lists accept >=5 digits.
        if(!validNumber(number))return null;
        if(c.black.contains(number))return "Чёрный список";
        if(c.contactsFirst && contact!=Contact.NO)return null;
        if(c.spam && (c.spamNumbers.contains(number)||c.remoteSpam.contains(number)))return "Локальная база спама";
        if(c.foreign && internationalKnown && number.length()>=10 && !number.startsWith("7"))return "Номер вне зоны +7";
        if(c.prefix){String longest="";for(String p:c.prefixes)if(number.startsWith(p)&&p.length()>longest.length())longest=p;if(!longest.isEmpty())return "Префикс +"+longest;}
        if(c.unknown && contact==Contact.NO)return "Не в контактах";
        return null;
    }
}
