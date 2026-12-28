package ru.personalpro24.antizvonok;
import android.Manifest;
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
        Runnable timeout=()->answer(d,null,"",sent);
        main.postDelayed(timeout,2200);
        WORKERS.execute(()->{
            String n="",reason=null;
            try {
                Uri h=d.getHandle();
                if(h!=null && !"tel".equals(h.getScheme())){main.post(timeout);return;}
                n=Rules.normalize(h==null?"":h.getSchemeSpecificPart());
                Rules.Config c=Store.config(this);
                Calendar now=Calendar.getInstance();
                Rules.Contact ct=Rules.Contact.UNAVAILABLE;
                if(c.enabled && !n.isEmpty() && (c.contactsFirst||c.unknown))ct=contact(h.getSchemeSpecificPart());
                reason=Rules.blockReason(c,n,ct,now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE));
            }catch(Exception ignored){}
            final String number=n,why=reason;
            main.post(()->{main.removeCallbacks(timeout);answer(d,why,number,sent);});
        });
    }
    private Rules.Contact contact(String number){
        if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return Rules.Contact.UNAVAILABLE;
        Uri uri=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(number));
        try(Cursor c=getContentResolver().query(uri,new String[]{ContactsContract.PhoneLookup._ID},null,null,null)){
            return c==null?Rules.Contact.UNAVAILABLE:c.moveToFirst()?Rules.Contact.YES:Rules.Contact.NO;
        }catch(Exception e){return Rules.Contact.UNAVAILABLE;}
    }
    private void answer(Call.Details d,String reason,String number,AtomicBoolean sent){
        if(!sent.compareAndSet(false,true))return;
        boolean block=reason!=null;
        try{
            respondToCall(d,new CallResponse.Builder().setDisallowCall(block).setRejectCall(block)
                .setSkipCallLog(false).setSkipNotification(block).build());
            if(block)WORKERS.execute(()->Store.log(this,number,reason));
        }catch(Exception ignored){}
    }
}
