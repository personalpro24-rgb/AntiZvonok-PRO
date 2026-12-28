package ru.personalpro24.antizvonok;
import android.content.*;

public final class ProtectionRestore extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){
        String action=intent.getAction();
        if(!Intent.ACTION_BOOT_COMPLETED.equals(action)&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(action))return;
        if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)){
            Updater.cleanupInstalled(c);
            Store.p(c).edit().remove("updateAttemptAt").putString("updateStatus","Обновление установлено").apply();
        }
        ProtectionWidget.refresh(c);
        UpdateJob.schedule(c);
        SpamJob.schedule(c);
        DirectoryJob.schedule(c);
    }
}
