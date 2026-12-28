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
    private static final int BG=0xff101722,CARD=0xff1d2837,MINT=0xff52e0b0,TEXT=0xfff0f5fa,MUTED=0xffa8bacd;
    private LinearLayout body; private String tab="Защита"; private String listTab="black";
    private boolean updateBusy=false, autoChecked=false;
    @Override public void onCreate(Bundle b){super.onCreate(b);render();}
    @Override public void onResume(){super.onResume();render();if(!autoChecked && Store.p(this).getBoolean("autoUpdate",true)){autoChecked=true;checkUpdate(false);}}
    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    GradientDrawable rounded(int c,int radius){GradientDrawable b=new GradientDrawable();b.setColor(c);b.setCornerRadius(dp(radius));return b;}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);return v;}
    TextView title(String s,int size){TextView v=text(s,size,TEXT);v.setTypeface(null,Typeface.BOLD);return v;}
    void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    LinearLayout card(){LinearLayout c=vertical();c.setBackground(rounded(CARD,20));c.setPadding(dp(16),dp(15),dp(16),dp(15));add(body,c);gap(body,12);return c;}
    void heading(String s){add(body,title(s,19));gap(body,10);}
    void button(LinearLayout l,String s,boolean primary,Runnable run){
        TextView b=text(s,15,primary?BG:TEXT);b.setTypeface(null,Typeface.BOLD);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(48));b.setPadding(dp(10),dp(9),dp(10),dp(9));b.setBackground(rounded(primary?MINT:0xff304056,13));b.setOnClickListener(v->run.run());add(l,b);gap(l,8);
    }
    void toggle(LinearLayout p,String label,String desc,String key,boolean def){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout wording=vertical();add(wording,title(label,16));if(!desc.isEmpty())add(wording,text(desc,13,MUTED));
        row.addView(wording,new LinearLayout.LayoutParams(0,-2,1));Switch sw=new Switch(this);sw.setContentDescription(label);sw.setChecked(Store.p(this).getBoolean(key,def));sw.setOnCheckedChangeListener((b,on)->{Store.p(this).edit().putBoolean(key,on).apply();if(key.equals("enabled")||key.equals("scheduled"))render();});row.addView(sw);add(p,row);gap(p,14);
    }
    boolean role(){RoleManager r=getSystemService(RoleManager.class);return r!=null&&r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)&&r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);}
    boolean contacts(){return checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED;}
    void requestRole(){RoleManager r=getSystemService(RoleManager.class);if(r!=null&&r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING))startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),10);else toast("Фильтрация звонков недоступна на этом устройстве");}
    void render(){
        LinearLayout root=vertical();root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);}return i;});
        setContentView(root);root.requestApplyInsets();
        LinearLayout header=vertical();header.setPadding(dp(20),dp(16),dp(20),dp(14));add(header,title("АнтиЗвонок PRO",25));add(header,text("ЗАЩИТА ВХОДЯЩИХ  •  "+tab.toUpperCase(Locale.ROOT),11,MINT));add(root,header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);body=vertical();body.setPadding(dp(20),0,dp(20),dp(12));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        switch(tab){case "История":history();break;case "Списки":lists();break;case "Настройки":settings();break;default:home();}
        LinearLayout nav=new LinearLayout(this);nav.setPadding(dp(6),dp(7),dp(6),dp(7));nav.setBackgroundColor(CARD);
        String[] names={"Защита","История","Списки","Настройки"};String[] icons={"◈","◷","☷","⚙"};
        for(int i=0;i<names.length;i++){String name=names[i];LinearLayout item=vertical();item.setGravity(Gravity.CENTER);if(tab.equals(name))item.setBackground(rounded(0xff304056,12));TextView ico=text(icons[i],23,tab.equals(name)?MINT:MUTED);item.addView(ico);TextView lbl=text(name,12,tab.equals(name)?MINT:MUTED);item.addView(lbl);item.setPadding(0,dp(5),0,dp(5));item.setOnClickListener(v->{tab=name;render();});nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));}
        add(root,nav);
    }
    void home(){
        Rules.Config c=Store.config(this);LinearLayout status=card();boolean active=role()&&c.enabled;
        TextView s=title(active?"●  Защита включена":"○  Защита не активна",22);s.setTextColor(active?MINT:0xffffb778);add(status,s);gap(status,8);
        add(status,text(!role()?"Выбери приложение для фильтрации вызовов в Android.":c.enabled?"Правила применяются к вызовам, переданным Android.":"Фильтрация отключена.",14,MUTED));gap(status,12);
        if(!role())button(status,"Активировать защиту",true,this::requestRole);
        toggle(status,"Блокировка звонков","","enabled",true);
        if(!contacts()){add(status,text("Разреши доступ к контактам для корректной работы правил. Без доступа неизвестные звонки не блокируются по этому признаку.",13,MUTED));gap(status,8);button(status,"Разрешить контакты",true,()->requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},11));}
        LinearLayout stats=card();Calendar today=Calendar.getInstance();today.set(Calendar.HOUR_OF_DAY,0);today.set(Calendar.MINUTE,0);today.set(Calendar.SECOND,0);today.set(Calendar.MILLISECOND,0);int count=0;JSONArray h=Store.history(this);for(int i=0;i<h.length();i++){JSONObject o=h.optJSONObject(i);if(o!=null&&o.optLong("time")>=today.getTimeInMillis())count++;}
        LinearLayout r=new LinearLayout(this);LinearLayout a=vertical(),b=vertical();add(a,text("Сегодня (в журнале)",13,MUTED));add(a,title(""+count,30));add(b,text("Всего",13,MUTED));add(b,title(""+Store.p(this).getLong("total",0),30));r.addView(a,new LinearLayout.LayoutParams(0,-2,1));r.addView(b,new LinearLayout.LayoutParams(0,-2,1));add(stats,r);
        heading("Правила");LinearLayout rules=card();
        toggle(rules,"Только контакты","Отклонять номера, которых нет в контактах","unknown",false);
        toggle(rules,"Разрешать контакты","Кроме номеров в чёрном списке","contactsFirst",true);
        toggle(rules,"Локальная база спама",Store.list(this,"spamNumbers").size()+" номеров • импорт в списках","spam",true);
        toggle(rules,"Блокировка по префиксам","По начальным цифрам номера","prefix",true);
        toggle(rules,"Номер не передан","Только если Android передаст такой вызов","hidden",false);
        button(rules,"Скрытые номера — системная настройка",false,()->new AlertDialog.Builder(this).setTitle("Скрытые номера").setMessage("Android обычно не передаёт скрытые вызовы стороннему фильтру. На Samsung открой Телефон → ⋮ → Настройки → Блокировка номеров → Блокировать вызовы с неизвестных/скрытых номеров (название зависит от версии One UI).").setPositiveButton("Открыть Телефон",(d,w)->{try{startActivity(new Intent(Intent.ACTION_DIAL));}catch(Exception e){toast("Открой приложение Телефон");}}).setNegativeButton("Закрыть",null).show());
    }
    void lists(){
        String[][] options={{"black","Чёрный список"},{"white","Белый список"},{"prefixes","Префиксы"},{"spamNumbers","База спама"}};
        LinearLayout choose=card();for(String[] option:options){String k=option[0];button(choose,option[1]+"  ·  "+Store.list(this,k).size(),listTab.equals(k),()->{listTab=k;render();});}
        LinearLayout c=card();String key=listTab;Set<String> values=Store.list(this,key);add(c,title(key.equals("black")?"Чёрный список":key.equals("white")?"Белый список":key.equals("prefixes")?"Префиксы":"Локальная база спама",19));gap(c,8);
        if(key.equals("spamNumbers"))add(c,text("Проверяются только импортированные номера. Источник и актуальность определяет владелец списка.",14,MUTED));
        if(key.equals("prefixes"))add(c,text("Минимум 3 цифры. Например +7495. Это заблокирует весь указанный диапазон.",14,MUTED));
        gap(c,8);button(c,key.equals("prefixes")?"Добавить префикс":"Добавить номер",true,()->addNumber(key,""));
        if(key.equals("spamNumbers"))button(c,"Импортировать TXT / CSV",false,()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,12);});
        if(values.isEmpty())add(c,text("Список пуст",15,MUTED));
        ArrayList<String> sorted=new ArrayList<>(values);Collections.sort(sorted);int shown=0;for(String n:sorted){if(shown++>=200){add(c,text("Показано 200 записей из "+values.size(),13,MUTED));break;}LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.addView(text("+"+n,16,TEXT),new LinearLayout.LayoutParams(0,-2,1));TextView remove=text("Удалить",13,0xffffa69e);remove.setPadding(dp(8),dp(14),0,dp(14));remove.setOnClickListener(v->confirm("Удалить +"+n+"?",()->{Set<String>x=Store.list(this,key);x.remove(n);Store.set(this,key,x);render();}));row.addView(remove);add(c,row);}
        if(!values.isEmpty())button(c,"Очистить список",false,()->confirm("Очистить весь список?",()->{Store.set(this,key,new HashSet<>());render();}));
    }
    void addNumber(String key,String initial){
        EditText ed=new EditText(this);ed.setSingleLine();ed.setInputType(android.text.InputType.TYPE_CLASS_PHONE);ed.setText(initial);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(key.equals("prefixes")?"Добавить префикс":"Добавить номер").setView(ed).setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{String raw=ed.getText().toString().trim();String n=key.equals("prefixes")?Rules.normalizePrefix(raw):Rules.normalize(raw);if(!raw.matches("[+0-9() .-]+")||!(key.equals("prefixes")?Rules.validPrefix(n):Rules.validNumber(n))){ed.setError("Проверь номер");return;}Set<String>a=Store.list(this,key);if(a.size()>=50000&&!a.contains(n)){ed.setError("Лимит 50 000");return;}a.add(n);Store.set(this,key,a);d.dismiss();render();}));d.show();
    }
    void history(){
        JSONArray h=Store.history(this);heading("Заблокированные звонки");if(h.length()==0){LinearLayout c=card();add(c,text("Пока нет записей",17,MUTED));}
        SimpleDateFormat f=new SimpleDateFormat("dd.MM.yyyy  HH:mm",Locale.getDefault());
        for(int i=0;i<h.length();i++){JSONObject o=h.optJSONObject(i);if(o==null)continue;String n=o.optString("number");LinearLayout c=card();add(c,title(n.isEmpty()?"Номер не передан":"+"+n,19));add(c,text(o.optString("reason")+"  •  "+f.format(new Date(o.optLong("time"))),13,MUTED));if(Rules.validNumber(n)){gap(c,8);button(c,"В белый список",false,()->addNumber("white","+"+n));button(c,"В чёрный список",false,()->addNumber("black","+"+n));}}
        if(h.length()>0)button(body,"Очистить историю и счётчик",false,()->confirm("Удалить историю?",()->{Store.clear(this);render();}));
    }
    void settings(){
        LinearLayout c=card();add(c,title("Расписание",19));gap(c,12);toggle(c,"По расписанию","Все правила активны только в указанное время","scheduled",false);
        Rules.Config cfg=Store.config(this);button(c,"Начало: "+clock(cfg.start),false,()->pickTime("start",cfg.start));button(c,"Конец: "+clock(cfg.end),false,()->pickTime("end",cfg.end));add(c,text("Одинаковые начало и конец: круглосуточно.",13,MUTED));
        LinearLayout sim=card();add(sim,title("Две SIM-карты",19));add(sim,text("Общие правила для обеих SIM, если Android передаёт вызовы фильтру. Отдельная SIM в данных фильтра не гарантируется.",14,MUTED));
        LinearLayout u=card();add(u,title("Обновления",19));add(u,text("Версия 1.0 • GitHub personalpro24-rgb",14,MUTED));gap(u,10);toggle(u,"Проверять при запуске","","autoUpdate",true);button(u,"Проверить обновления",true,()->checkUpdate(true));button(u,"Установить скачанное обновление",false,this::installUpdate);
        LinearLayout privacy=card();add(privacy,title("Конфиденциальность",19));add(privacy,text("Номера, списки и история хранятся на телефоне. Интернет используется только для проверки и загрузки релизов. История содержит последние 500 заблокированных звонков.",14,MUTED));
        gap(privacy,8);button(privacy,"Системная роль фильтра",false,this::requestRole);
    }
    String clock(int m){return String.format(Locale.ROOT,"%02d:%02d",m/60,m%60);}
    void pickTime(String key,int m){new TimePickerDialog(this,(v,h,min)->{Store.p(this).edit().putInt(key,h*60+min).apply();render();},m/60,m%60,true).show();}
    void confirm(String msg,Runnable r){new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("Да",(d,w)->r.run()).setNegativeButton("Отмена",null).show();}
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==12&&result==RESULT_OK&&data!=null&&data.getData()!=null)importSpam(data.getData());render();}
    void importSpam(Uri uri){
        new Thread(()->{try(InputStream in=getContentResolver().openInputStream(uri);BufferedReader rd=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
            Set<String> imported=new HashSet<>();String line;int rows=0,invalid=0;while((line=rd.readLine())!=null){if(++rows>100000||line.length()>4096)throw new IOException("Слишком большой файл");String raw=line.replace("\uFEFF","").split("[;,\t]",2)[0].trim().replace("\"","");String n=Rules.normalize(raw);if(raw.matches("[+0-9() .-]+")&&Rules.validNumber(n))imported.add(n);else invalid++;if(imported.size()>50000)throw new IOException("Лимит 50 000 номеров");}
            final int skipped=invalid;runOnUiThread(()->{Set<String> all=Store.list(this,"spamNumbers");int before=all.size();all.addAll(imported);if(all.size()>50000){toast("Лимит 50 000 номеров");return;}Store.set(this,"spamNumbers",all);toast("Добавлено: "+(all.size()-before)+". Пропущено: "+skipped);render();});
        }catch(Exception e){runOnUiThread(()->toast("Ошибка импорта: "+e.getMessage()));}}).start();
    }
    void checkUpdate(boolean manual){
        if(updateBusy){if(manual)toast("Проверка уже выполняется");return;}updateBusy=true;
        new Thread(()->{try{Updater.Release r=Updater.check(this);runOnUiThread(()->{updateBusy=false;if(isFinishing()||isDestroyed())return;if(r==null){if(manual)toast("Установлена последняя версия");}else new AlertDialog.Builder(this).setTitle("Доступна версия "+r.version).setMessage("Скачать и проверить подпись APK?").setPositiveButton("Скачать",(d,w)->download(r)).setNegativeButton("Позже",null).show();});}catch(Exception e){runOnUiThread(()->{updateBusy=false;if(manual)toast("Не удалось проверить релиз: "+e.getMessage());});}}).start();
    }
    void download(Updater.Release r){
        if(updateBusy)return;updateBusy=true;ProgressDialog d=new ProgressDialog(this);d.setMessage("Скачивание и проверка подписи…");d.setCancelable(false);d.show();
        new Thread(()->{try{Updater.download(this,r);runOnUiThread(()->{updateBusy=false;d.dismiss();installUpdate();});}catch(Exception e){runOnUiThread(()->{updateBusy=false;d.dismiss();toast("Ошибка обновления: "+e.getMessage());});}}).start();
    }
    void installUpdate(){
        if(!Updater.apk(this).isFile()){toast("Сначала скачай обновление");return;}
        try{Updater.verify(this,Updater.apk(this));if(!getPackageManager().canRequestPackageInstalls()){startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));toast("Разреши установку и нажми кнопку ещё раз");return;}
        Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(Uri.parse("content://"+getPackageName()+".updates/update.apk"),"application/vnd.android.package-archive");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);
        }catch(Exception e){toast("Установка невозможна: "+e.getMessage());}
    }
}
