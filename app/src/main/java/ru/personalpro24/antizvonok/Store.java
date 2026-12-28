package ru.personalpro24.antizvonok;
import android.content.*;
import org.json.*;
import java.util.*;

final class Store {
    static SharedPreferences p(Context c){return c.getSharedPreferences("anti_rules_v1",Context.MODE_PRIVATE);}
    static Set<String> list(Context c,String key){return new HashSet<>(p(c).getStringSet(key,Collections.emptySet()));}
    static void set(Context c,String key,Set<String> value){p(c).edit().putStringSet(key,new HashSet<>(value)).apply();}
    static Rules.Config config(Context c){
        SharedPreferences p=p(c); Rules.Config r=new Rules.Config();
        r.enabled=p.getBoolean("enabled",true); r.unknown=p.getBoolean("unknown",false);
        r.contactsFirst=p.getBoolean("contactsFirst",true); r.spam=p.getBoolean("spam",true);
        r.prefix=p.getBoolean("prefix",true); r.scheduled=p.getBoolean("scheduled",false);
        r.hidden=p.getBoolean("hidden",false); r.start=p.getInt("start",1320); r.end=p.getInt("end",420);
        r.white=list(c,"white");r.black=list(c,"black");r.prefixes=list(c,"prefixes");r.spamNumbers=list(c,"spamNumbers");return r;
    }
    static synchronized JSONArray history(Context c){
        try{return new JSONArray(p(c).getString("history","[]"));}catch(Exception e){return new JSONArray();}
    }
    static synchronized void log(Context c,String number,String reason){
        try {
            JSONArray old=history(c), arr=new JSONArray();
            JSONObject o=new JSONObject();o.put("time",System.currentTimeMillis());o.put("number",number);o.put("reason",reason);
            arr.put(o);for(int i=0;i<Math.min(499,old.length());i++)arr.put(old.get(i));
            p(c).edit().putString("history",arr.toString()).putLong("total",p(c).getLong("total",0)+1).apply();
        }catch(Exception ignored){}
    }
    static synchronized void clear(Context c){p(c).edit().remove("history").remove("total").apply();}
}
