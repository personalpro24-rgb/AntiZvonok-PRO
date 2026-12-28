package ru.personalpro24.antizvonok;
import android.Manifest;
import android.app.*;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.ContactsContract;
import android.telecom.*;
import java.util.Calendar;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ScreeningService extends CallScreeningService {
    private static final ExecutorService WORKERS=Executors.newFixedThreadPool(2);
    private final Handler main=new Handler(Looper.getMainLooper());
    @Override public void onScreenCall(Call.Details d){
        if(d.getCallDirection()!=Call.Details.DIRECTION_INCOMING)return;
        AtomicBoolean sent=new AtomicBoolean();
        Runnable timeout=()->answer(d,null,"",sent,"Тайм-аут: пропущен");
        main.postDelayed(timeout,2200);
        WORKERS.execute(()->{
            String n="",reason=null,outcome="Разрешён";
            try {
                Uri h=d.getHandle();
                if(h!=null && !"tel".equals(h.getScheme())){main.post(()->{main.removeCallbacks(timeout);answer(d,null,"",sent,"Не телефонный вызов: пропущен");});return;}
                String raw=h==null?"":h.getSchemeSpecificPart();
                n=Rules.normalize(raw);
                Rules.Config c=Store.config(this);
                Calendar now=Calendar.getInstance();
                Rules.Contact ct=Rules.Contact.UNAVAILABLE;
                if(c.enabled && !n.isEmpty() && (c.contactsFirst||c.unknown||c.repeat))ct=contact(this,raw);
                Rules.Decision result=Rules.evaluate(c,n,ct,now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE),raw!=null&&(raw.trim().startsWith("+")||raw.trim().startsWith("00")));
                reason=result.blocked?result.reason:null;outcome=(result.blocked?"Заблокирован: ":"Разрешён: ")+result.reason;
            }catch(Exception ignored){reason=null;outcome="Ошибка проверки: звонок пропущен";}
            final String number=n,why=reason,status=outcome;
            main.post(()->{main.removeCallbacks(timeout);answer(d,why,number,sent,status);});
        });
    }
    static Rules.Contact contact(Context context,String number){
        if(context.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return Rules.Contact.UNAVAILABLE;
        Uri uri=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(number));
        try(Cursor c=context.getContentResolver().query(uri,new String[]{ContactsContract.PhoneLookup._ID},null,null,null)){
            return c==null?Rules.Contact.UNAVAILABLE:c.moveToFirst()?Rules.Contact.YES:Rules.Contact.NO;
        }catch(Exception e){return Rules.Contact.UNAVAILABLE;}
    }
    private void answer(Call.Details d,String reason,String number,AtomicBoolean sent,String outcome){
        if(!sent.compareAndSet(false,true))return;
        boolean block=reason!=null;
        try{
            respondToCall(d,new CallResponse.Builder().setDisallowCall(block).setRejectCall(block)
                .setSkipCallLog(false).setSkipNotification(block).build());
            WORKERS.execute(()->{
                Store.diagnostic(this,outcome);
                if(block){Store.log(this,number,reason);notifyBlocked(number,reason);ProtectionWidget.refresh(this);}
                Uri handle=d.getHandle();
                String raw=handle!=null&&"tel".equals(handle.getScheme())?handle.getSchemeSpecificPart():"";
                if(!block&&Store.p(this).getBoolean("enabled",true)&&Store.p(this).getBoolean("allowedLog",true)&&Rules.validNumber(number)&&contact(this,"+"+number)==Rules.Contact.NO)Store.logAllowed(this,number,outcome);
                if(!block&&!number.isEmpty()&&Store.p(this).getBoolean("directoryNotify",true)){
                    DirectoryIndex.Entry entry=CallerDirectory.find(this,raw);
                    if(entry!=null)notifyDirectory(entry);
                }
                if(CallerLookup.available()&&Store.p(this).getBoolean("callerLookup",false)&&Rules.validNumber(number)&&contact(this,"+"+number)==Rules.Contact.NO)CallerLookup.request(this,number,label->notifyCaller(number,label));
            });
        }catch(Exception ignored){WORKERS.execute(()->Store.diagnostic(this,"Ошибка ответа Android: результат неизвестен"));}
    }
    private void notifyDirectory(DirectoryIndex.Entry entry){
        if(!Store.p(this).getBoolean("directoryNotify",true))return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        try{
            NotificationManager m=getSystemService(NotificationManager.class);if(m==null)return;
            m.createNotificationChannel(new NotificationChannel("directory","Справочник организаций",NotificationManager.IMPORTANCE_HIGH));
            String detail=entry.label()+". Номер может быть подменён.";
            PendingIntent pi=PendingIntent.getActivity(this,33033,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            m.notify(33033,new Notification.Builder(this,"directory").setSmallIcon(android.R.drawable.ic_menu_call).setContentTitle("Совпадение с публичным номером").setContentText(detail).setStyle(new Notification.BigTextStyle().bigText(detail)).setVisibility(Notification.VISIBILITY_PRIVATE).setTimeoutAfter(20000).setContentIntent(pi).setAutoCancel(true).build());
        }catch(Exception ignored){}
    }
    private void notifyCaller(String number,String label){
        if(!Store.p(this).getBoolean("callerLookup",false))return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        try{NotificationManager m=getSystemService(NotificationManager.class);if(m==null)return;m.createNotificationChannel(new NotificationChannel("caller_lookup","Определитель номера",NotificationManager.IMPORTANCE_HIGH));m.notify(248122,new Notification.Builder(this,"caller_lookup").setSmallIcon(android.R.drawable.ic_menu_call).setContentTitle("+"+number).setContentText(label).setStyle(new Notification.BigTextStyle().bigText(label)).setVisibility(Notification.VISIBILITY_PRIVATE).setTimeoutAfter(20000).setAutoCancel(true).build());}catch(Exception ignored){}
    }
    private void notifyBlocked(String number,String reason){
        if(!Store.p(this).getBoolean("notifications",false))return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        try{
            NotificationManager m=getSystemService(NotificationManager.class);
            if(m==null)return;
            m.createNotificationChannel(new NotificationChannel("blocked","Заблокированные звонки",NotificationManager.IMPORTANCE_LOW));
            PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            boolean summary=Store.p(this).getBoolean("summaryNotifications",false);
            m.notify(248121,new Notification.Builder(this,"blocked").setSmallIcon(android.R.drawable.ic_menu_call).setContentTitle(summary?"Защита от звонков":"Звонок заблокирован").setContentText(summary?new java.text.SimpleDateFormat("dd.MM",java.util.Locale.getDefault()).format(new java.util.Date())+": "+Store.todayCount(this)+" блокировок в журнале":reason).setOnlyAlertOnce(summary).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(pi).setAutoCancel(true).build());
        }catch(Exception ignored){}
    }
}
