package ir.gholakman.app;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;
import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.*;

public class DepositNotificationListener extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if(sbn==null || sbn.getPackageName().equals(getPackageName())) return;
        Notification n=sbn.getNotification();
        if(n==null || n.extras==null) return;
        CharSequence title=n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text=n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if(text==null) text=n.extras.getCharSequence(Notification.EXTRA_TEXT);
        String body=((title==null?"":title.toString())+" "+(text==null?"":text.toString())).trim();
        String normalized=digits(body);
        if(!(normalized.contains("واریز") || normalized.contains("واریزی") || normalized.contains("دریافت وجه"))) return;
        if(!sbn.getPackageName().toLowerCase(Locale.ROOT).contains("saman") &&
           !body.contains("بلو") && !body.contains("بلوبانک") && !body.contains("سامان")) return;
        long now=System.currentTimeMillis();
        String key=sbn.getPackageName()+":"+body+":"+ (now/120000);
        android.content.SharedPreferences p=getSharedPreferences("data",0);
        if(key.equals(p.getString("last",""))) return;
        p.edit().putString("last",key).apply();
        Matcher m=Pattern.compile("[0-9][0-9,٬.]*").matcher(normalized);
        String amount="مبلغ در اعلان مشخص نیست";
        while(m.find()){ String v=m.group(); if(v.length()>=3){ amount="مبلغ احتمالی: "+v+" تومان"; break; } }
        String row=new SimpleDateFormat("yyyy/MM/dd  HH:mm",new Locale("fa")).format(new Date(now))+"  |  "+amount;
        String old=p.getString("rows","");
        p.edit().putString("rows",row+(old.isEmpty()?"":"\n"+old)).apply();
        alert(amount);
    }
    String digits(String s){
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()){
            if(c>='۰'&&c<='۹') b.append((char)('0'+c-'۰'));
            else if(c>='٠'&&c<='٩') b.append((char)('0'+c-'٠'));
            else b.append(c);
        }
        return b.toString();
    }
    void alert(String amount){
        NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        String channel="deposit_alert";
        if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel(channel,"هشدار واریزی",NotificationManager.IMPORTANCE_HIGH));
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,channel):new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("واریزی جدید شناسایی شد").setContentText(amount+"؛ برای انتقال به باکس بلو اقدام کن").setAutoCancel(true);
        nm.notify((int)(System.currentTimeMillis()%100000),b.build());
    }
}