package ru.personalpro24.antizvonok;

import java.util.*;

public final class Rules {
    private Rules() {}
    public enum Contact { YES, NO, UNAVAILABLE }
    public static final class Config {
        public boolean enabled=true, unknown=false, contactsFirst=true, spam=true, prefix=true, scheduled=false, hidden=false, foreign=false, paused=false;
        public int start=1320,end=420; public boolean repeat=false; public Set<String> repeated=Collections.emptySet();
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
    public static final class Decision {
        public final boolean blocked; public final String reason;
        Decision(boolean blocked,String reason){this.blocked=blocked;this.reason=reason;}
    }
    private static Decision allow(String reason){return new Decision(false,reason);}
    private static Decision block(String reason){return new Decision(true,reason);}
    public static String blockReason(Config c,String number, Contact contact,int minute){return blockReason(c,number,contact,minute,true);}
    public static String blockReason(Config c,String number, Contact contact,int minute,boolean internationalKnown){
        Decision d=evaluate(c,number,contact,minute,internationalKnown);
        return d.blocked?d.reason:null;
    }
    public static Decision evaluate(Config c,String number,Contact contact,int minute,boolean internationalKnown){
        if(!c.enabled)return allow("Защита выключена");
        if(c.paused)return allow("Защита на паузе");
        if(c.scheduled && !inWindow(minute,c.start,c.end))return allow("Вне расписания");
        if(number.isEmpty())return c.hidden ? block("Номер не передан") : allow("Правило скрытых номеров выключено");
        if(c.white.contains(number))return allow("Белый список");
        if(!validNumber(number))return allow("Короткий или некорректный номер");
        if(c.black.contains(number))return block("Чёрный список");
        if(c.contactsFirst && contact!=Contact.NO)return allow(contact==Contact.YES?"Номер в контактах":"Контакты недоступны: безопасный пропуск");
        if(c.spam && c.spamNumbers.contains(number))return block("Локальная база спама");
        if(c.spam && c.remoteSpam.contains(number))return block("Обновляемая база спама");
        if(c.foreign && internationalKnown && number.length()>=10 && !number.startsWith("7"))return block("Номер вне зоны +7");
        if(c.prefix){String longest="";for(String p:c.prefixes)if(number.startsWith(p)&&p.length()>longest.length())longest=p;if(!longest.isEmpty())return block("Префикс +"+longest);}
        if(c.unknown && contact==Contact.NO)return block("Не в контактах");
        if(c.repeat && contact==Contact.NO && c.repeated.contains(number))return block("Повторный нежелательный звонок");
        return allow(c.unknown&&contact==Contact.UNAVAILABLE?"Контакты недоступны: правило не применено":"Нет совпадения с активными правилами");
    }
}
