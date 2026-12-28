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
        r.foreign=p.getBoolean("foreign",false);r.paused=p.getLong("pauseUntil",0)>System.currentTimeMillis();r.remoteSpam=list(c,"remoteSpam");
        r.hidden=p.getBoolean("hidden",false); r.start=p.getInt("start",1320); r.end=p.getInt("end",420);
        r.repeat=p.getBoolean("repeat",false);if(r.repeat){Map<String,Integer> counts=new HashMap<>();JSONArray h=history(c);long cutoff=System.currentTimeMillis()-86400000L;for(int i=0;i<h.length();i++){JSONObject o=h.optJSONObject(i);if(o!=null&&o.optLong("time")>=cutoff){String n=o.optString("number");if(Rules.validNumber(n))counts.put(n,counts.getOrDefault(n,0)+1);}}Set<String> repeated=new HashSet<>();for(Map.Entry<String,Integer> e:counts.entrySet())if(e.getValue()>=2)repeated.add(e.getKey());r.repeated=repeated;}r.white=list(c,"white");r.black=list(c,"black");r.prefixes=list(c,"prefixes");r.spamNumbers=list(c,"spamNumbers");return r;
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
    static synchronized JSONArray allowedHistory(Context c){
        try{return new JSONArray(p(c).getString("allowedHistory","[]"));}catch(Exception e){return new JSONArray();}
    }
    static synchronized void logAllowed(Context c,String number,String reason){
        if(!p(c).getBoolean("allowedLog",true)||!Rules.validNumber(number))return;
        try{
            JSONArray old=allowedHistory(c),entries=new JSONArray();
            JSONObject event=new JSONObject();event.put("time",System.currentTimeMillis());event.put("number",number);event.put("reason",reason);entries.put(event);
            for(int i=0;i<Math.min(99,old.length());i++)entries.put(old.get(i));
            p(c).edit().putString("allowedHistory",entries.toString()).apply();
        }catch(Exception ignored){}
    }
    static synchronized void clearAllowed(Context c){p(c).edit().remove("allowedHistory").apply();}
    static long[] historyTimes(Context c){
        JSONArray h=history(c);long[] times=new long[h.length()];
        for(int i=0;i<h.length();i++){JSONObject o=h.optJSONObject(i);times[i]=o==null?0:o.optLong("time");}
        return times;
    }
    static int todayCount(Context c){
        Calendar now=Calendar.getInstance();
        return CallStats.counts(historyTimes(c),CallStats.dayStarts(now,1),now.getTimeInMillis())[0];
    }
    static synchronized void diagnostic(Context c,String status){
        p(c).edit().putLong("lastScreened",System.currentTimeMillis()).putString("lastOutcome",status).apply();
    }
    static final String[] BOOL={"enabled","unknown","contactsFirst","spam","prefix","scheduled","hidden","foreign","notifications","autoUpdate","light","repeat","summaryNotifications","allowedLog","directoryNotify"};
    static final String[] LIST={"white","black","prefixes","spamNumbers"};
    static JSONObject backup(Context c)throws JSONException {
        JSONObject o=new JSONObject();o.put("format",1);SharedPreferences p=p(c);
        for(String k:BOOL)o.put(k,p.getBoolean(k,Arrays.asList("enabled","contactsFirst","spam","prefix","autoUpdate","allowedLog","directoryNotify").contains(k)));
        o.put("start",p.getInt("start",1320));o.put("end",p.getInt("end",420));
        for(String k:LIST)o.put(k,new JSONArray(new TreeSet<>(list(c,k))));
        return o;
    }
    static void restore(Context c,JSONObject o)throws JSONException {
        if(o.getInt("format")!=1)throw new JSONException("Неизвестный формат");
        SharedPreferences.Editor e=p(c).edit();
        for(String k:BOOL){if(o.has(k)){if(!(o.get(k) instanceof Boolean))throw new JSONException("Некорректная настройка");e.putBoolean(k,o.getBoolean(k));}}
        for(String k:new String[]{"start","end"}){int n=o.getInt(k);if(n<0||n>=1440)throw new JSONException("Некорректное время");e.putInt(k,n);}
        for(String k:LIST){JSONArray a=o.getJSONArray(k);if(a.length()>NumberFile.LIMIT)throw new JSONException("Слишком большой список");Set<String> v=new HashSet<>();for(int i=0;i<a.length();i++){String n=a.getString(i);if(!n.matches("[0-9]+")||!(k.equals("prefixes")?Rules.validPrefix(n):Rules.validNumber(n)))throw new JSONException("Некорректный номер");v.add(n);}e.putStringSet(k,v);}
        e.apply();
        if(!p(c).getBoolean("allowedLog",true))clearAllowed(c);
    }
    static synchronized void clear(Context c){p(c).edit().remove("history").remove("total").apply();}
}
