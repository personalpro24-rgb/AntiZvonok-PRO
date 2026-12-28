package ru.personalpro24.antizvonok;

import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public final class MainActivity extends Activity {
    private int BG,CARD,MINT,TEXT,MUTED,SECONDARY;
    private String historyQuery="",listQuery="",ioList="spamNumbers"; private boolean feedBusy=false;
    private ScrollView currentScroll; private LinearLayout body; private String tab="Защита"; private String listTab="black";
    private boolean updateBusy=false;
    private final SharedPreferences.OnSharedPreferenceChangeListener updatesListener=(prefs,key)->{
        if(("updateStatus".equals(key)||"directoryChecked".equals(key)||"directoryError".equals(key))&&!updateBusy)new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(!isFinishing()&&!isDestroyed()&&("Настройки".equals(tab)||"Защита".equals(tab)))render();});
    };
    @Override public void onCreate(Bundle b){if(Store.p(this).getBoolean("light",false))setTheme(R.style.LightTheme);super.onCreate(b);Updater.cleanupInstalled(this);if(!Store.p(this).getBoolean("callerMigration30",false)){Store.p(this).edit().remove("callerEndpoint").putBoolean("callerLookup",false).putBoolean("callerMigration30",true).apply();getSharedPreferences("caller_cache",0).edit().clear().apply();}SpamJob.schedule(this);if(b!=null){tab=b.getString("tab","Защита");listTab=b.getString("listTab","black");}handleUpdateIntent(getIntent());render();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("tab",tab);b.putString("listTab",listTab);}
    @Override protected void onStart(){super.onStart();Store.p(this).registerOnSharedPreferenceChangeListener(updatesListener);}
    @Override protected void onStop(){Store.p(this).unregisterOnSharedPreferenceChangeListener(updatesListener);super.onStop();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleUpdateIntent(i);render();}
    private void handleUpdateIntent(Intent i){if(i!=null&&(i.getBooleanExtra("showUpdates",false)||i.getBooleanExtra("installReadyUpdate",false))){i.removeExtra("showUpdates");i.removeExtra("installReadyUpdate");tab="Защита";currentScroll=null;}}
    @Override public void onResume(){super.onResume();UpdateJob.schedule(this);DirectoryJob.schedule(this);UpdateJob.notifyReady(this);render();}
    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    GradientDrawable rounded(int c,int radius){GradientDrawable b=new GradientDrawable();b.setColor(c);b.setCornerRadius(dp(radius));return b;}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);return v;}
    TextView title(String s,int size){TextView v=text(s,size,TEXT);v.setTypeface(null,Typeface.BOLD);return v;}
    void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    LinearLayout card(){LinearLayout c=vertical();c.setBackground(rounded(CARD,20));c.setPadding(dp(13),dp(12),dp(13),dp(12));add(body,c);gap(body,10);return c;}
    void heading(String s){add(body,title(s,19));gap(body,10);}
    void button(LinearLayout l,String s,boolean primary,Runnable run){
        TextView b=text(s,15,primary?0xff082f26:TEXT);b.setTypeface(null,Typeface.BOLD);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(44));b.setPadding(dp(10),dp(9),dp(10),dp(9));b.setBackground(rounded(primary?MINT:SECONDARY,13));b.setOnClickListener(v->run.run());add(l,b);gap(l,8);
    }
    void toggle(LinearLayout p,String label,String desc,String key,boolean def){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout wording=vertical();add(wording,title(label,16));if(!desc.isEmpty())add(wording,text(desc,13,MUTED));
        row.addView(wording,new LinearLayout.LayoutParams(0,-2,1));Switch sw=new Switch(this);sw.setContentDescription(label);sw.setChecked(Store.p(this).getBoolean(key,def));sw.setOnCheckedChangeListener((b,on)->{Store.p(this).edit().putBoolean(key,on).apply();if((key.equals("notifications")||key.equals("callerLookup")||key.equals("directoryNotify"))&&on&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},13);if(key.equals("allowedLog")&&!on)Store.clearAllowed(this);if(key.equals("feedAuto"))SpamJob.schedule(this);if(key.equals("autoUpdate")){if(on)Store.p(this).edit().remove("updateAttemptAt").apply();else if(!Updater.ready(this))Store.p(this).edit().putString("updateStatus","Автоматическая проверка выключена").apply();UpdateJob.schedule(this);if(on&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},13);render();}if(key.equals("light"))recreate();else if(key.equals("enabled")||key.equals("scheduled")||key.equals("notifications"))render();});row.addView(sw);add(p,row);gap(p,14);
    }
    boolean role(){RoleManager r=getSystemService(RoleManager.class);return r!=null&&r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)&&r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);}
    boolean contacts(){return checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED;}
    void requestRole(){RoleManager r=getSystemService(RoleManager.class);if(r!=null&&r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING))startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),10);else toast("Фильтрация звонков недоступна на этом устройстве");}
    void render(){
        int previousScroll=currentScroll==null?0:currentScroll.getScrollY();
        boolean light=Store.p(this).getBoolean("light",false);
        BG=light?0xffedf2f5:0xff101722;CARD=light?0xffffffff:0xff1d2837;MINT=light?0xff26ba8d:0xff52e0b0;TEXT=light?0xff152638:0xfff0f5fa;MUTED=light?0xff526575:0xffa8bacd;SECONDARY=light?0xffe1e9ed:0xff304056;
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(CARD);
        getWindow().getDecorView().setSystemUiVisibility(light?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0);
        if(android.os.Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        LinearLayout root=vertical();root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(a.left,a.top,a.right,a.bottom);}return i;});
        setContentView(root);root.requestApplyInsets();
        LinearLayout header=vertical();header.setPadding(dp(16),dp(10),dp(16),dp(9));add(header,title("АнтиЗвонок PRO",22));add(root,header);
        ScrollView scroll=new ScrollView(this);currentScroll=scroll;scroll.setFillViewport(true);body=vertical();body.setPadding(dp(14),0,dp(14),dp(12));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        switch(tab){case "История":history();break;case "Списки":lists();break;case "Настройки":settings();break;default:home();}
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);nav.setGravity(Gravity.CENTER);nav.setPadding(dp(4),dp(4),dp(4),dp(4));nav.setBackgroundColor(CARD);
        String[] names={"Защита","История","Списки","Настройки"};
        int[] icons={android.R.drawable.ic_lock_lock,android.R.drawable.ic_menu_recent_history,android.R.drawable.ic_menu_agenda,android.R.drawable.ic_menu_preferences};
        for(int i=0;i<names.length;i++){String name=names[i];boolean selected=tab.equals(name);LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setContentDescription(name);item.setSelected(selected);
            ImageView ico=new ImageView(this);ico.setImageResource(icons[i]);ico.setColorFilter(selected?MINT:MUTED);ico.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(48),dp(28));ip.gravity=Gravity.CENTER_HORIZONTAL;if(selected)ico.setBackground(rounded(SECONDARY,14));item.addView(ico,ip);
            TextView lbl=text(name,11,selected?MINT:MUTED);lbl.setGravity(Gravity.CENTER);lbl.setSingleLine(true);item.addView(lbl,new LinearLayout.LayoutParams(-1,-2));item.setOnClickListener(v->{if(!tab.equals(name)){currentScroll=null;tab=name;render();}});nav.addView(item,new LinearLayout.LayoutParams(0,dp(54),1));}
        add(root,nav);scroll.post(()->scroll.scrollTo(0,previousScroll));ProtectionWidget.refresh(this);
    }
    void home(){
        if(Updater.ready(this)){LinearLayout update=card();add(update,title("Обновление готово",19));add(update,text("Версия "+Store.p(this).getString("readyVersion",""),14,MUTED));button(update,"Установить обновление",true,this::installUpdate);}
        Rules.Config c=Store.config(this);LinearLayout status=card();Calendar now=Calendar.getInstance();boolean active=role()&&c.enabled&&!c.paused&&(!c.scheduled||Rules.inWindow(now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE),c.start,c.end));
        TextView s=title(active?"●  Защита включена":c.paused?"Защита на паузе":"○  Защита не активна",20);s.setTextColor(active?MINT:0xffffb778);add(status,s);gap(status,8);
        add(status,text(!role()?"Выбери приложение для фильтрации вызовов в Android.":c.paused?"Пауза до "+new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(Store.p(this).getLong("pauseUntil",0))):active?"Фильтр готов к входящим звонкам.":"Фильтрация отключена или вне расписания.",14,MUTED));gap(status,12);
        if(!role())button(status,"Активировать защиту",true,this::requestRole);
        toggle(status,"Блокировка звонков","","enabled",true);
        button(status,c.paused?"Возобновить защиту":"Приостановить защиту",false,()->{if(c.paused){Store.p(this).edit().remove("pauseUntil").apply();render();}else pauseDialog();});
        if(!contacts()){add(status,text("Разреши доступ к контактам для корректной работы правил. Без доступа неизвестные звонки не блокируются по этому признаку.",13,MUTED));gap(status,8);button(status,"Разрешить контакты",true,()->requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},11));}
        LinearLayout stats=card();Calendar today=Calendar.getInstance();today.set(Calendar.HOUR_OF_DAY,0);today.set(Calendar.MINUTE,0);today.set(Calendar.SECOND,0);today.set(Calendar.MILLISECOND,0);int count=0;JSONArray h=Store.history(this);for(int i=0;i<h.length();i++){JSONObject o=h.optJSONObject(i);if(o!=null&&o.optLong("time")>=today.getTimeInMillis())count++;}
        LinearLayout r=new LinearLayout(this);LinearLayout a=vertical(),b=vertical();add(a,text("Сегодня (в журнале)",13,MUTED));add(a,title(""+count,30));add(b,text("Всего",13,MUTED));add(b,title(""+Store.p(this).getLong("total",0),30));r.addView(a,new LinearLayout.LayoutParams(0,-2,1));r.addView(b,new LinearLayout.LayoutParams(0,-2,1));add(stats,r);gap(stats,10);Calendar week=Calendar.getInstance(),month=Calendar.getInstance();week.add(Calendar.DAY_OF_YEAR,-6);month.add(Calendar.DAY_OF_YEAR,-29);for(Calendar day:new Calendar[]{week,month}){day.set(Calendar.HOUR_OF_DAY,0);day.set(Calendar.MINUTE,0);day.set(Calendar.SECOND,0);day.set(Calendar.MILLISECOND,0);}int weekCount=0,monthCount=0;for(int i=0;i<h.length();i++){JSONObject o=h.optJSONObject(i);if(o==null)continue;long t=o.optLong("time");if(t>=week.getTimeInMillis())weekCount++;if(t>=month.getTimeInMillis())monthCount++;}add(stats,text("7 дней: "+weekCount+"  •  30 дней: "+monthCount+" (в журнале)",14,MUTED));
        heading("Правила");LinearLayout rules=card();
        toggle(rules,"Только контакты","Отклонять номера, которых нет в контактах","unknown",false);
        toggle(rules,"Разрешать контакты","Кроме номеров в чёрном списке","contactsFirst",true);
        toggle(rules,"Личная база спама",Store.list(this,"spamNumbers").size()+" личных номеров"+(Store.list(this,"remoteSpam").isEmpty()?"":" • "+Store.list(this,"remoteSpam").size()+" из общей базы"),"spam",true);
        toggle(rules,"Блокировка по префиксам","По начальным цифрам номера","prefix",true);
        toggle(rules,"Номера вне +7","Только явный международный префикс; зона +7 включает РФ и Казахстан","foreign",false);
        toggle(rules,"Номер не передан","Только если Android передаст такой вызов","hidden",false);
        toggle(rules,"Повторные нежелательные звонки","Блокировать неизвестный номер после двух блокировок за последние 24 часа","repeat",false);
        button(rules,"Проверить номер",false,this::testNumber);
        button(rules,"Скрытые номера — системная настройка",false,()->new AlertDialog.Builder(this).setTitle("Скрытые номера").setMessage("Android обычно не передаёт скрытые вызовы стороннему фильтру. На Samsung открой Телефон → ⋮ → Настройки → Блокировка номеров → Блокировать вызовы с неизвестных/скрытых номеров (название зависит от версии One UI).").setPositiveButton("Открыть Телефон",(d,w)->{try{startActivity(new Intent(Intent.ACTION_DIAL));}catch(Exception e){toast("Открой приложение Телефон");}}).setNegativeButton("Закрыть",null).show());
    }
    void lists(){
        String[][] options={{"black","Чёрный список"},{"white","Белый список"},{"prefixes","Префиксы"},{"spamNumbers","База спама"}};
        LinearLayout choose=card();for(String[] option:options){String k=option[0];button(choose,option[1]+"  ·  "+Store.list(this,k).size(),listTab.equals(k),()->{listTab=k;listQuery="";render();});}
        LinearLayout c=card();String key=listTab;Set<String> values=Store.list(this,key);add(c,title(key.equals("black")?"Чёрный список":key.equals("white")?"Белый список":key.equals("prefixes")?"Префиксы":"Локальная база спама",19));gap(c,8);
        if(key.equals("spamNumbers"))add(c,text("Отмеченные вами нежелательные номера. Можно добавить номер или импортировать список.",14,MUTED));
        if(key.equals("prefixes"))add(c,text("Минимум 3 цифры. Например +7495. Это заблокирует весь указанный диапазон.",14,MUTED));
        gap(c,8);button(c,key.equals("prefixes")?"Добавить префикс":"Добавить номер",true,()->addNumber(key,""));
        button(c,"Импорт TXT / CSV",false,()->{ioList=key;openFile(12);});
        button(c,"Экспорт списка",false,()->{ioList=key;createFile(14,"text/plain",key+".txt");});
        button(c,listQuery.isEmpty()?"Поиск в списке":"Поиск: "+listQuery,false,()->search(false));
        if(key.equals("spamNumbers")&&!Store.p(this).getString("feedUrl","").isEmpty())feedCard();
        if(values.isEmpty())add(c,text("Список пуст",15,MUTED));
        ArrayList<String> sorted=new ArrayList<>(values);Collections.sort(sorted);int shown=0;for(String n:sorted){if(!listQuery.isEmpty()&&!n.contains(listQuery))continue;if(shown++>=200){add(c,text("Показано 200 записей из "+values.size(),13,MUTED));break;}LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.addView(text("+"+n,16,TEXT),new LinearLayout.LayoutParams(0,-2,1));TextView remove=text("Удалить",13,Store.p(this).getBoolean("light",false)?0xff9d2b25:0xffffa69e);remove.setPadding(dp(8),dp(14),0,dp(14));remove.setOnClickListener(v->confirm("Удалить +"+n+"?",()->{Set<String>x=Store.list(this,key);x.remove(n);Store.set(this,key,x);render();}));row.addView(remove);add(c,row);}
        if(!values.isEmpty())button(c,"Очистить список",false,()->confirm("Очистить весь список?",()->{Store.set(this,key,new HashSet<>());render();}));
    }
    void addNumber(String key,String initial){
        EditText ed=new EditText(this);ed.setSingleLine();ed.setInputType(android.text.InputType.TYPE_CLASS_PHONE);ed.setText(initial);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(key.equals("prefixes")?"Добавить префикс":"Добавить номер").setView(ed).setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{String raw=ed.getText().toString().trim();String n=key.equals("prefixes")?Rules.normalizePrefix(raw):Rules.normalize(raw);if(!raw.matches("[+0-9() .-]+")||!(key.equals("prefixes")?Rules.validPrefix(n):Rules.validNumber(n))){ed.setError("Проверь номер");return;}Set<String>a=Store.list(this,key);if(a.size()>=50000&&!a.contains(n)){ed.setError("Лимит 50 000");return;}a.add(n);Store.set(this,key,a);d.dismiss();render();}));d.show();
    }
    void history(){
        JSONArray h=Store.history(this);if(Store.p(this).getBoolean("allowedLog",true)&&Store.allowedHistory(this).length()>0)button(body,"Проверенные незнакомые номера",true,this::allowedCalls);heading("Заблокированные звонки");
        if(h.length()>0)button(body,"Статистика",false,this::statisticsDialog);
        button(body,historyQuery.isEmpty()?"Поиск по номеру или причине":"Поиск: "+historyQuery,false,()->search(true));
        Map<String,ArrayList<JSONObject>> groups=new LinkedHashMap<>();
        for(int i=0;i<h.length();i++){JSONObject o=h.optJSONObject(i);if(o==null)continue;String n=o.optString("number");groups.computeIfAbsent(n,k->new ArrayList<>()).add(o);}
        int shown=0;
        for(Map.Entry<String,ArrayList<JSONObject>> entry:groups.entrySet()){
            String n=entry.getKey();ArrayList<JSONObject> calls=entry.getValue();
            calls.sort((a,b)->Long.compare(b.optLong("time"),a.optLong("time")));
            boolean match=historyQuery.isEmpty()||n.contains(historyQuery);
            for(JSONObject o:calls)if(o.optString("reason").toLowerCase(Locale.ROOT).contains(historyQuery.toLowerCase(Locale.ROOT)))match=true;
            if(!match)continue;shown++;JSONObject latest=calls.get(0);LinearLayout c=card();
            add(c,title(n.isEmpty()?"Номер не передан":"+"+n,19));DirectoryIndex.Entry company=CallerDirectory.find(this,n);if(company!=null)add(c,text("Публичный номер: "+company.label()+" (возможна подмена)",13,MUTED));
            add(c,text(latest.optString("reason")+" • "+dateLabel(latest.optLong("time")),13,MUTED));
            add(c,text("Попыток в журнале: "+calls.size(),15,MINT));gap(c,8);
            button(c,"Все попытки",false,()->{StringBuilder details=new StringBuilder();for(JSONObject o:calls)details.append(dateLabel(o.optLong("time"))).append(" — ").append(o.optString("reason")).append("\n");showInfo("История номера",details.toString());});
            if(Rules.validNumber(n)){button(c,"В белый список",false,()->quickList("white",n));button(c,"В чёрный список",false,()->quickList("black",n));button(c,"Отметить спамом",false,()->markSpam(n));}
        }
        if(shown==0)add(body,text(h.length()==0?"Пока нет записей":"Ничего не найдено",15,MUTED));
        if(h.length()>0)button(body,"Очистить историю и счётчик",false,()->confirm("Удалить историю?",()->{Store.clear(this);render();}));
    }
    void allowedCalls(){
        JSONArray log=Store.allowedHistory(this);
        Map<String,JSONObject> unique=new LinkedHashMap<>();
        for(int i=0;i<log.length();i++){JSONObject o=log.optJSONObject(i);if(o!=null&&Rules.validNumber(o.optString("number")))unique.putIfAbsent(o.optString("number"),o);}
        if(unique.isEmpty()){toast("Пока нет проверенных незнакомых номеров");return;}
        String[] numbers=unique.keySet().toArray(new String[0]);String[] items=new String[numbers.length];
        for(int i=0;i<numbers.length;i++){DirectoryIndex.Entry company=CallerDirectory.find(this,numbers[i]);items[i]="+"+numbers[i]+(company==null?"":" • "+company.name+" (справочник)")+" • "+dateLabel(unique.get(numbers[i]).optLong("time"));}
        new AlertDialog.Builder(this).setTitle("Проверенные незнакомые номера").setItems(items,(d,i)->{
            String n=numbers[i];
            new AlertDialog.Builder(this).setTitle("+"+n+" — "+unique.get(n).optString("reason"))
                .setItems(new String[]{"Отметить спамом","В чёрный список","В белый список"},(dialog,choice)->{if(choice==0)markSpam(n);else quickList(choice==1?"black":"white",n);}).setNegativeButton("Закрыть",null).show();
        }).setNeutralButton("Очистить",(d,w)->confirm("Очистить проверенные незнакомые номера?",()->{Store.clearAllowed(this);render();})).setNegativeButton("Закрыть",null).show();
    }
    void markSpam(String number){
        if(!Rules.validNumber(number))return;
        confirm("Добавить +"+number+" в личную базу спама? Отметка останется только на вашем телефоне.",()->{
            Set<String> numbers=Store.list(this,"spamNumbers");
            if(numbers.size()>=NumberFile.LIMIT&&!numbers.contains(number)){toast("Лимит списка");return;}
            numbers.add(number);Store.set(this,"spamNumbers",numbers);
            toast("Номер добавлен в личную базу спама");render();
        });
    }
    void statisticsDialog(){
        Calendar now=Calendar.getInstance();long[] starts=CallStats.dayStarts(now,30);
        int[] counts=CallStats.counts(Store.historyTimes(this),starts,now.getTimeInMillis());
        int peak=1,monthTotal=0,weekTotal=0;
        for(int i=0;i<counts.length;i++){peak=Math.max(peak,counts[i]);monthTotal+=counts[i];if(i>=23)weekTotal+=counts[i];}
        LinearLayout panel=vertical();panel.setPadding(dp(18),dp(12),dp(18),dp(12));
        add(panel,title("За 7 дней: "+weekTotal+"  •  За 30 дней: "+monthTotal,16));gap(panel,8);add(panel,text("По последним 500 записям журнала",13,MUTED));gap(panel,10);
        SimpleDateFormat dayFormat=new SimpleDateFormat("dd.MM",Locale.getDefault());
        for(int i=counts.length-1;i>=0;i--){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView day=text(dayFormat.format(new Date(starts[i])),13,TEXT);row.addView(day,new LinearLayout.LayoutParams(dp(54),-2));
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(peak);bar.setProgress(counts[i]);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));row.addView(bar,new LinearLayout.LayoutParams(0,dp(14),1));
            TextView value=text(""+counts[i],14,TEXT);value.setGravity(Gravity.END);row.addView(value,new LinearLayout.LayoutParams(dp(40),-2));add(panel,row);gap(panel,7);
        }
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        new AlertDialog.Builder(this).setTitle("Статистика блокировок").setView(scroll).setPositiveButton("Закрыть",null).show();
    }
    void showInfo(String name,String message){
        Dialog d=new Dialog(this);LinearLayout panel=vertical();panel.setPadding(dp(20),dp(20),dp(20),dp(12));panel.setBackground(rounded(CARD,22));add(panel,title(name,20));gap(panel,12);
        ScrollView scroll=new ScrollView(this);TextView content=text(message,15,TEXT);scroll.addView(content);panel.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(dp(320),getResources().getDisplayMetrics().heightPixels/2)));gap(panel,12);button(panel,"Закрыть",true,d::dismiss);d.setContentView(panel);d.show();if(d.getWindow()!=null){d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);d.getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels*.9),-2);}
    }
    void settings(){
        LinearLayout general=card();add(general,title("Приложение",19));toggle(general,"Светлая тема","","light",false);toggle(general,"Журнал незнакомых номеров","До 100 разрешённых проверенных звонков, только на телефоне","allowedLog",true);toggle(general,"Уведомления о блокировках","Без номера на экране блокировки","notifications",false);if(Store.p(this).getBoolean("notifications",false))toggle(general,"Сводка вместо отдельных уведомлений","Одно обновляемое уведомление с количеством блокировок за сегодня","summaryNotifications",false);
        add(general,text("Фильтр: "+(role()?"назначен":"не назначен")+" • Контакты: "+(contacts()?"разрешены":"нет доступа"),13,MUTED));gap(general,8);button(general,"Диагностика защиты",false,this::diagnostics);if(!role())button(general,"Активировать защиту",true,this::requestRole);if(!contacts())button(general,"Разрешить контакты",true,()->requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},11));button(general,"Проверить номер",false,this::testNumber);
        button(general,"Сохранить резервную копию",false,()->createFile(15,"application/json","AntiZvonok-backup.json"));
        button(general,"Восстановить списки и настройки",false,()->openFile(16));
        LinearLayout directory=card();add(directory,title("Справочник организаций",19));add(directory,text("Публичных номеров: "+CallerDirectory.count(this)+" • Автоматическое обновление",14,MUTED));add(directory,text("Проверен: "+dateLabel(Store.p(this).getLong("directoryChecked",0)),13,MUTED));
        String dirError=Store.p(this).getString("directoryError","");if(!dirError.isEmpty())add(directory,text(dirError,13,MUTED));
        toggle(directory,"Подсказки при звонке","Название и категория при совпадении с публичным номером. Не подтверждает личность звонящего.","directoryNotify",true);
        if(Store.p(this).getBoolean("directoryNotify",true)&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)button(directory,"Разрешить уведомления",false,()->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},13));
        button(directory,"Проверить номер организации",true,this::testNumber);
        if(CallerLookup.available()){LinearLayout lookup=card();add(lookup,title("Онлайн-определитель",19));toggle(lookup,"Определять звонящего","Проверять незнакомые номера через интернет. Не влияет на блокировку.","callerLookup",false);}
        LinearLayout c=card();add(c,title("Расписание",19));gap(c,12);toggle(c,"По расписанию","Все правила активны только в указанное время","scheduled",false);
        Rules.Config cfg=Store.config(this);button(c,"Начало: "+clock(cfg.start),false,()->pickTime("start",cfg.start));button(c,"Конец: "+clock(cfg.end),false,()->pickTime("end",cfg.end));add(c,text("Одинаковые начало и конец: круглосуточно.",13,MUTED));
        LinearLayout u=card();add(u,title("Обновления",19));add(u,text("Версия "+installedVersion(),14,MUTED));TextView developer=text("Разработчик: AlexProApps",14,MINT);developer.setPadding(0,dp(8),0,dp(8));developer.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/AlexProApps")));}catch(ActivityNotFoundException e){Toast.makeText(this,"Не удалось открыть ссылку",Toast.LENGTH_SHORT).show();}});add(u,developer);gap(u,10);toggle(u,"Автоматические обновления","Проверка и скачивание в фоне. Android может запросить подтверждение установки.","autoUpdate",true);add(u,text("Последняя проверка: "+dateLabel(Store.p(this).getLong("updateCheckedAt",0)),13,MUTED));add(u,text(Store.p(this).getString("updateStatus","Проверка ещё не выполнена"),13,MUTED));gap(u,8);button(u,updateBusy?"Проверка или загрузка…":"Проверить обновления",true,()->checkUpdate(true));if(Updater.ready(this)){button(u,"Установить скачанное обновление",true,this::installUpdate);button(u,"Удалить скачанный APK",false,()->{if(!updateBusy)confirm("Удалить скачанное обновление?",()->{updateBusy=true;new Thread(()->{Updater.clearReady(this);Store.p(this).edit().putString("updateStatus","Скачанное обновление удалено").apply();runOnUiThread(()->{updateBusy=false;if(!isFinishing()&&!isDestroyed())render();});}).start();});});}
        if(Store.p(this).getBoolean("autoUpdate",true)&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)button(u,"Разрешить уведомления об обновлениях",false,()->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},13));

        LinearLayout privacy=card();add(privacy,title("Конфиденциальность",19));add(privacy,text("Номера, списки и история хранятся на телефоне. Интернет используется для обновлений приложения и справочника организаций. Номера звонящих не отправляются при проверке справочника. История содержит до 100 разрешённых проверенных незнакомых вызовов (можно отключить) и последние 500 заблокированных звонков. Личные отметки спама не отправляются в интернет."+(CallerLookup.available()?" При включении онлайн-определителя незнакомые номера отправляются сервису определения.":""),14,MUTED));
        gap(privacy,8);button(privacy,"Системная роль фильтра",false,this::requestRole);
    }
    String installedVersion(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "неизвестна";}}
    String dateLabel(long time){return time==0?"нет данных":new SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.getDefault()).format(new Date(time));}
    String clock(int m){return String.format(Locale.ROOT,"%02d:%02d",m/60,m%60);}
    void pickTime(String key,int m){new TimePickerDialog(this,(v,h,min)->{Store.p(this).edit().putInt(key,h*60+min).apply();render();},m/60,m%60,true).show();}
    void confirm(String msg,Runnable r){new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("Да",(d,w)->r.run()).setNegativeButton("Отмена",null).show();}
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    void pauseDialog(){String[] names={"15 минут","1 час","До завтра (00:00)"};new AlertDialog.Builder(this).setTitle("Пауза защиты").setItems(names,(d,i)->{Calendar end=Calendar.getInstance();if(i==2){end.add(Calendar.DAY_OF_YEAR,1);end.set(Calendar.HOUR_OF_DAY,0);end.set(Calendar.MINUTE,0);end.set(Calendar.SECOND,0);end.set(Calendar.MILLISECOND,0);}else end.add(Calendar.MINUTE,i==0?15:60);Store.p(this).edit().putLong("pauseUntil",end.getTimeInMillis()).apply();render();}).show();}
    void quickList(String k,String n){Set<String> v=Store.list(this,k);if(v.size()>=NumberFile.LIMIT&&!v.contains(n)){toast("Лимит списка");return;}v.add(n);Store.set(this,k,v);String opposite=k.equals("white")?"black":"white";Set<String> other=Store.list(this,opposite);other.remove(n);Store.set(this,opposite,other);toast("Номер добавлен");render();}
    void search(boolean history){EditText e=new EditText(this);e.setSingleLine();e.setText(history?historyQuery:listQuery);new AlertDialog.Builder(this).setTitle("Поиск").setView(e).setPositiveButton("Найти",(d,w)->{String q=e.getText().toString().trim();if(history)historyQuery=q;else listQuery=q.replaceAll("[^0-9]","");render();}).setNeutralButton("Сброс",(d,w)->{if(history)historyQuery="";else listQuery="";render();}).setNegativeButton("Отмена",null).show();}
    void diagnostics(){
        long time=Store.p(this).getLong("lastScreened",0);String last=time==0?"Пока нет данных":dateLabel(time)+" — "+Store.p(this).getString("lastOutcome","");
        Rules.Config c=Store.config(this);
        showInfo("Диагностика","Роль фильтра: "+(role()?"выдана":"не выдана")+"\nКонтакты: "+(contacts()?"разрешены":"нет доступа")+"\nЗащита: "+(c.enabled?"включена":"выключена")+(c.paused?" (пауза)":"")+"\nЛокальная база: "+c.spamNumbers.size()+(c.remoteSpam.isEmpty()?"":"\nЗагруженная база: "+c.remoteSpam.size())+"\nПоследняя обработка: "+last+"\nУведомления: "+(android.os.Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED?"разрешены":"нет доступа")+(CallerLookup.available()?"\nОнлайн-определитель: "+(Store.p(this).getBoolean("callerLookup",false)?"включен":"выключен"):"")+"\nАвтообновления: "+(Store.p(this).getBoolean("autoUpdate",true)?"включены":"выключены")+"\nПоследняя проверка обновлений: "+dateLabel(Store.p(this).getLong("updateCheckedAt",0))+"\n"+Store.p(this).getString("updateStatus","Проверка ещё не выполнена")+"\nПроверка реального входящего звонка выполняется отдельно.");
    }
    void testNumber(){
        EditText e=new EditText(this);e.setSingleLine();e.setInputType(android.text.InputType.TYPE_CLASS_PHONE);e.setHint("+7 …");
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Проверка номера").setMessage("Проверка действующих правил без звонка. Номер никуда не отправляется.").setView(e).setPositiveButton("Проверить",null).setNegativeButton("Отмена",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(b->{
            String raw=e.getText().toString().trim();String number=Rules.normalize(raw);
            if(!raw.matches("[+0-9() .-]+")||(!Rules.validNumber(number)&&CallerDirectory.find(this,raw)==null)){e.setError("Укажи корректный номер");return;}
            d.dismiss();
            new Thread(()->{
                Rules.Config c=Store.config(this);
                Calendar now=Calendar.getInstance();Rules.Contact ct=ScreeningService.contact(this,raw);
                Rules.Decision decision=Rules.evaluate(c,number,ct,now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE),raw.startsWith("+")||raw.startsWith("00"));
                String message=(number.length()<=4?number:"+"+number)+"\n"+CallerDirectory.description(this,raw)+"\n\n"+(decision.blocked?"Будет заблокирован: ":"Будет разрешён: ")+decision.reason+"\n\nКонтакты: "+(ct==Rules.Contact.YES?"найден":ct==Rules.Contact.NO?"не найден":"недоступны")+"\nБелый список: "+(c.white.contains(number)?"найден":"нет")+"\nЧёрный список: "+(c.black.contains(number)?"найден":"нет")+"\nЛокальная база: "+(c.spamNumbers.contains(number)?"найден":"не найден")+(c.remoteSpam.isEmpty()?"":"\nОбновляемая база: "+(c.remoteSpam.contains(number)?"найден":"не найден"));
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){AlertDialog.Builder result=new AlertDialog.Builder(this).setTitle("Результат проверки").setMessage(message+(!role()?"\n\nВнимание: роль фильтра не назначена. Реальные звонки не блокируются.":"")).setPositiveButton("Закрыть",null);if(Rules.validNumber(number))result.setNeutralButton("Отметить спамом",(dialog,which)->markSpam(number));result.show();}});
            }).start();
        }));d.show();
    }
    void feedCard(){
        LinearLayout f=card();add(f,title("Обновляемая база",18));
        String url=Store.p(this).getString("feedUrl","");long when=Store.p(this).getLong("feedUpdated",0),attempt=Store.p(this).getLong("feedAttempt",0);
        add(f,text("Номеров: "+Store.list(this,"remoteSpam").size()+" • Проверена: "+dateLabel(when),13,MUTED));
        add(f,text("Последняя попытка: "+dateLabel(attempt),13,MUTED));
        String error=Store.p(this).getString("feedError","");
        if(!error.isEmpty())add(f,text("Не удалось обновить базу. Сохранены предыдущие данные.",13,MUTED));
        if(!url.isEmpty()){
            toggle(f,"Обновлять ежедневно","При доступе к сети; время выбирает Android","feedAuto",false);
            button(f,feedBusy?"Обновление базы…":"Обновить сейчас",true,this::refreshFeed);
            button(f,"Отключить внешний источник",false,()->confirm("Отключить источник и удалить только загруженную базу?",()->{SpamJob.setSource(this,"");render();}));
        }
    }
    void refreshFeed(){
        if(feedBusy)return;if(Store.p(this).getString("feedUrl","").isEmpty()){toast("Обновление базы недоступно");return;}
        feedBusy=true;render();new Thread(()->{
            try{int n=SpamJob.refresh(this);runOnUiThread(()->{feedBusy=false;if(!isFinishing()&&!isDestroyed()){toast("База проверена: "+n+" номеров");render();}});}
            catch(Exception e){runOnUiThread(()->{feedBusy=false;if(!isFinishing()&&!isDestroyed()){toast("Не удалось обновить базу. Попробуйте позже.");render();}});}
        }).start();
    }
    void openFile(int code){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,code);}
    void createFile(int code,String type,String name){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(type);i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,code);}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result==RESULT_OK&&data!=null&&data.getData()!=null){Uri uri=data.getData();if(req==12)transfer(uri,req,ioList);if(req==14||req==15)transfer(uri,req,ioList);if(req==16)confirm("Заменить текущие настройки и списки из файла? История останется.",()->transfer(uri,req,ioList));}render();}
    void transfer(Uri uri,int req,String key){
        new Thread(()->{try{
            String message;
            if(req==14||req==15){String content=req==15?Store.backup(this).toString(2):String.join("\n",new TreeSet<>(Store.list(this,key)));try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Файл недоступен");out.write(content.getBytes(StandardCharsets.UTF_8));}message="Файл сохранён";}
            else{byte[] bytes;try(InputStream in=getContentResolver().openInputStream(uri)){bytes=NumberFile.read(in,8*1024*1024);}String raw=new String(bytes,StandardCharsets.UTF_8);if(req==16){Store.restore(this,new JSONObject(raw));message="Настройки и списки восстановлены";}else{NumberFile.Result imported=NumberFile.parse(new StringReader(raw),key.equals("prefixes"));Set<String> all=Store.list(this,key);int before=all.size();all.addAll(imported.numbers);if(all.size()>NumberFile.LIMIT)throw new IOException("Лимит 50 000");Store.set(this,key,all);message="Добавлено: "+(all.size()-before)+". Пропущено: "+imported.invalid;}}
            String result=message;runOnUiThread(()->{toast(result);if(req==16)recreate();else render();});
        }catch(Exception e){runOnUiThread(()->toast("Ошибка файла: "+e.getMessage()));}}).start();
    }
    void checkUpdate(boolean manual){
        if(updateBusy){toast("Проверка уже выполняется");return;}
        updateBusy=true;render();
        new Thread(()->{try{
            Updater.Release r=Updater.prepare(this,false);
            runOnUiThread(()->{updateBusy=false;if(isFinishing()||isDestroyed())return;render();toast(r==null?"Установлена последняя опубликованная версия или новее":"Обновление готово к установке");});
        }catch(Exception e){runOnUiThread(()->{updateBusy=false;if(isFinishing()||isDestroyed())return;render();toast("Не удалось проверить обновление. Попробуйте позже.");});}},"AntiZvonok-manual-update").start();
    }
    void installUpdate(){
        if(updateBusy||!Updater.ready(this)){toast("Сначала скачайте обновление");return;}
        updateBusy=true;
        new Thread(()->{
            try{Updater.verify(this,Updater.apk(this));
                runOnUiThread(()->{updateBusy=false;if(isFinishing()||isDestroyed())return;
                    try{
                        if(!getPackageManager().canRequestPackageInstalls()){startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));toast("Разрешите установку и нажмите кнопку ещё раз");return;}
                        Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(Uri.parse("content://"+getPackageName()+".updates/update.apk"),"application/vnd.android.package-archive");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);
                    }catch(Exception e){toast("Не удалось открыть установщик Android");}
                });
            }catch(Exception e){runOnUiThread(()->{updateBusy=false;if(!isFinishing()&&!isDestroyed()){toast("APK не прошёл проверку. Скачайте обновление повторно.");render();}});}
        },"AntiZvonok-verify").start();
    }
}
