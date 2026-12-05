package ir.varamin.navigator;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 32, 24, 24);
        root.setBackgroundColor(Color.rgb(248, 249, 250));

        TextView title = new TextView(this);
        title.setText("مسیریاب آفلاین ورامین");
        title.setTextSize(24);
        title.setTextColor(Color.rgb(25, 55, 85));
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, 72));

        EditText destination = new EditText(this);
        destination.setSingleLine(true);
        destination.setTextSize(17);
        destination.setHint("نام خیابان یا مقصد را وارد کنید");
        destination.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        root.addView(destination, new LinearLayout.LayoutParams(-1, 64));

        TextView status = new TextView(this);
        status.setText("نسخه آزمایشی؛ داده نقشه و موتور مسیر‌یابی هنوز اضافه نشده است.");
        status.setTextSize(15);
        status.setTextColor(Color.DKGRAY);
        status.setGravity(Gravity.CENTER);
        root.addView(status, new LinearLayout.LayoutParams(-1, 120));
        setContentView(root);
    }
}
