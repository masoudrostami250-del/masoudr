package com.floatrect.buttons;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 1001;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(28, 28, 28, 28);
        root.setBackgroundColor(0xFFF4F5F7);

        TextView title = new TextView(this);
        title.setText("دو دکمه شناور مستطیلی");
        title.setTextSize(22);
        title.setTextColor(0xFF202124);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView help = new TextView(this);
        help.setText("هر دکمه جداگانه کنترل می‌شود. یک لمس برای بازکردن قفل و کشیدن دکمه؛ دو لمس سریع برای قفل‌کردن.");
        help.setTextSize(16);
        help.setTextColor(0xFF444444);
        help.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = 24;
        root.addView(help, hp);

        Button start = new Button(this);
        start.setText("نمایش دو دکمه شناور");
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = 28;
        root.addView(start, bp);
        start.setOnClickListener(v -> enableAndStart());

        Button stop = new Button(this);
        stop.setText("بستن دکمه‌های شناور");
        root.addView(stop, new LinearLayout.LayoutParams(-1, -2));
        stop.setOnClickListener(v -> stopService(new Intent(this, FloatingButtonsService.class)));

        setContentView(root);
    }

    private void enableAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(i, REQUEST_OVERLAY);
        } else {
            startService(new Intent(this, FloatingButtonsService.class));
            finish();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY && Settings.canDrawOverlays(this)) {
            startService(new Intent(this, FloatingButtonsService.class));
            finish();
        }
    }
}
