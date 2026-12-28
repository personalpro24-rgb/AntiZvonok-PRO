package ru.personalpro24.antizvonok;

import android.app.PendingIntent;
import android.app.role.RoleManager;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import java.util.Calendar;

public final class ProtectionWidget extends AppWidgetProvider {
    private static final String TOGGLE="ru.personalpro24.antizvonok.WIDGET_TOGGLE";
    private static boolean role(Context c){
        RoleManager r=c.getSystemService(RoleManager.class);
        return r!=null&&r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)&&r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
    }
    static void refresh(Context c){
        try{
            AppWidgetManager manager=AppWidgetManager.getInstance(c);
            if(manager==null)return;
            int[] ids=manager.getAppWidgetIds(new ComponentName(c,ProtectionWidget.class));
            if(ids.length!=0)update(c,manager,ids);
        }catch(RuntimeException ignored){}
    }
    private static void update(Context c,AppWidgetManager manager,int[] ids){
        SharedPreferences p=Store.p(c);
        boolean hasRole=role(c),enabled=p.getBoolean("enabled",true),paused=p.getLong("pauseUntil",0)>System.currentTimeMillis();
        Calendar now=Calendar.getInstance();
        boolean outside=p.getBoolean("scheduled",false)&&!Rules.inWindow(now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE),p.getInt("start",1320),p.getInt("end",420));
        String status=!hasRole?"Нужно разрешение":!enabled?"Защита выключена":paused?"Защита на паузе":outside?"Вне расписания":"Защита включена";
        for(int id:ids){
            RemoteViews view=new RemoteViews(c.getPackageName(),R.layout.protection_widget);
            view.setTextViewText(R.id.widget_status,status);
            view.setTextViewText(R.id.widget_total,"Блокировок: "+p.getLong("total",0));
            view.setTextViewText(R.id.widget_toggle,!hasRole?"Открыть":enabled?"Выключить":"Включить");
            PendingIntent open=PendingIntent.getActivity(c,id,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            PendingIntent toggle=PendingIntent.getBroadcast(c,id,new Intent(c,ProtectionWidget.class).setAction(TOGGLE),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            view.setOnClickPendingIntent(R.id.widget_status,open);
            view.setOnClickPendingIntent(R.id.widget_toggle,hasRole?toggle:open);
            manager.updateAppWidget(id,view);
        }
    }
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){update(c,manager,ids);}
    @Override public void onReceive(Context c,Intent intent){
        if(TOGGLE.equals(intent.getAction())){
            if(role(c)){SharedPreferences p=Store.p(c);p.edit().putBoolean("enabled",!p.getBoolean("enabled",true)).apply();}
            refresh(c);return;
        }
        super.onReceive(c,intent);
    }
}
