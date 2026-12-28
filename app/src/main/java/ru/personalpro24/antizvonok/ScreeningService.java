package ru.personalpro24.antizvonok;
import android.Manifest;
import android.app.*;
import android.content.Intent;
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
            String n="",reason=null;
            try {
                Uri h=d.getHandle();
                if(h!=null && !"tel".equals(h.getScheme())){main.post(timeout);return;}
                String raw=h==null?"":h.getSchemeSpecificPart();
                n=Rules.normalize(raw);
                Rules.Config c=Store.config(this);
                Calendar now=Calendar.getInstance();
                Rules.Contact ct=Rules.Contact.UNAVAILABLE;
                if(c.enabled && !n.isEmpty() && (c.contactsFirst||c.unknown))ct=contact(h.getSchemeSpecificPart());
                reason=Rules.blockReason(c,n,ct,now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE),raw!=null&&(raw.trim().startsWith("+")||raw.trim().startsWith("00")));
            }catch(Exception ignored){}
            final String number=n,why=reason;
            main.post(()->{main.removeCallbacks(timeout);answer(d,why,number,sent,why==null?"Разрешён":why);});
        });
    }
    private Rules.Contact contact(String number){
        if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return Rules.Contact.UNAVAILABLE;
        Uri uri=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(number));
        try(Cursor c=getContentResolver().query(uri,new String[]{ContactsContract.PhoneLookup._ID},null,null,null)){
            return c==null?Rules.Contact.UNAVAILABLE:c.moveToFirst()?Rules.Contact.YES:Rules.Contact.NO;
        }catch(Exception e){return Rules.Contact.UNAVAILABLE;}
    }
    private void answer(Call.Details d,String reason,String number,AtomicBoolean sent,String outcome){
        if(!sent.compareAndSet(false,true))return;
        boolean block=reason!=null;
        try{
            respondToCall(d,new CallResponse.Builder().setDisallowCall(block).setRejectCall(block)
                .setSkipCallLog(false).setSkipNotification(block).build());
            WORKERS.execute(()->{Store.diagnostic(this,outcome);if(block){Store.log(this,number,reason);notifyBlocked(number,reason);}});
        }catch(Exception ignored){}
    }
    private void notifyBlocked(String number,String reason){
        if(!Store.p(this).getBoolean("notifications",false))return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        try{
            NotificationManager m=getSystemService(NotificationManager.class);
            if(m==null)return;
            m.createNotificationChannel(new NotificationChannel("blocked","Заблокированные звонки",NotificationManager.IMPORTANCE_LOW));
            PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            m.notify(248121,new Notification.Builder(this,"blocked").setSmallIcon(android.R.drawable.ic_menu_call).setContentTitle("Звонок заблокирован").setContentText(reason).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(pi).setAutoCancel(true).build());
        }catch(Exception ignored){}
    }
}
