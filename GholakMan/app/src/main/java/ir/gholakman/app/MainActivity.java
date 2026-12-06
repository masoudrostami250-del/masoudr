package ir.gholakman.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import android.view.Gravity;
import android.graphics.Color;

public class MainActivity extends Activity {
    LinearLayout root, history;
    TextView status;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        root = new LinearLayout(this); root.setOrientation(1); root.setPadding(24,28,24,24); root.setBackgroundColor(Color.rgb(247,248,250));
        TextView title = new TextView(this); title.setText("قلک من"); title.setTextSize(28); title.setTextColor(Color.rgb(35,55,80)); title.setGravity(Gravity.CENTER); root.addView(title);
        TextView desc = new TextView(this); desc.setText("هشدار فوری برای واریزی‌های بلوبانک"); desc.setTextSize(16); desc.setGravity(Gravity.CENTER); desc.setPadding(0,12,0,20); root.addView(desc);
        status = new TextView(this); status.setTextSize(16); status.setPadding(12,18,12,18); root.addView(status);
        Button enable = new Button(this); enable.setText("فعال‌کردن دسترسی اعلان‌ها"); enable.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))); root.addView(enable);
        TextView note = new TextView(this); note.setText("قلک من فقط اعلان واریز را تشخیص می‌دهد و هشدار می‌دهد. انتقال پول به باکس بلو باید داخل اپ بلوبانک انجام شود. این برنامه رمز، شماره کارت یا کد پیامکی نمی‌خواهد."); note.setTextSize(14); note.setTextColor(Color.DKGRAY); note.setPadding(4,16,4,16); root.addView(note);
        TextView h = new TextView(this); h.setText("آخرین واریزی‌های شناسایی‌شده"); h.setTextSize(18); h.setPadding(0,12,0,8); root.addView(h);
        history = new LinearLayout(this); history.setOrientation(1); root.addView(history);
        setContentView(root);
    }
    @Override protected void onResume(){ super.onResume(); refresh(); }
    void refresh(){
        boolean enabled=false;
        String listeners=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
        if(listeners!=null) enabled=listeners.contains(getPackageName());
        status.setText(enabled ? "وضعیت: دسترسی اعلان فعال است" : "وضعیت: دسترسی اعلان هنوز فعال نشده است");
        history.removeAllViews();
        String[] rows=getSharedPreferences("data",0).getString("rows","").split("\\n");
        if(rows.length==0 || (rows.length==1 && rows[0].isEmpty())) { TextView empty=new TextView(this); empty.setText("هنوز واریزی ثبت نشده است."); history.addView(empty); }
        else for(int i=0;i<rows.length;i++){ if(!rows[i].isEmpty()){ TextView t=new TextView(this); t.setText(rows[i]); t.setTextSize(15); t.setPadding(8,10,8,10); history.addView(t); } }
    }
}