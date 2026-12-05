package com.floatrect.buttons;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

public class FloatingButtonsService extends Service {
    private WindowManager wm;
    private final WindowManager.LayoutParams[] params = new WindowManager.LayoutParams[2];
    private final TextView[] buttons = new TextView[2];
    private final boolean[] locked = new boolean[]{true, true};
    private final boolean[] moved = new boolean[2];
    private final float[] downRawX = new float[2], downRawY = new float[2];
    private final int[] startX = new int[2], startY = new int[2];
    private final int[] tapCount = new int[2];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable[] pendingTap = new Runnable[2];

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        createButton(0, "١", 24, 220);
        createButton(1, "٢", 24, 310);
    }

    private void createButton(int index, String label, int x, int y) {
        TextView b = new TextView(this);
        buttons[index] = b;
        b.setText(label);
        b.setTextSize(18);
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setElevation(10f);
        b.setBackground(background(0xFF616A75));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                dp(index == 1 ? 180 : 112), dp(54), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = dp(x);
        p.y = dp(y);
        params[index] = p;
        b.setOnTouchListener((v, event) -> onTouch(index, event));
        wm.addView(b, p);
    }

    private boolean onTouch(int i, MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                moved[i] = false;
                downRawX[i] = e.getRawX();
                downRawY[i] = e.getRawY();
                startX[i] = params[i].x;
                startY[i] = params[i].y;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!locked[i]) {
                    float dx = e.getRawX() - downRawX[i];
                    float dy = e.getRawY() - downRawY[i];
                    if (Math.abs(dx) > dp(4) || Math.abs(dy) > dp(4)) moved[i] = true;
                    if (moved[i]) {
                        params[i].x = startX[i] + Math.round(dx);
                        params[i].y = startY[i] + Math.round(dy);
                        try { wm.updateViewLayout(buttons[i], params[i]); } catch (Exception ignored) {}
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!moved[i]) handleTap(i);
                return true;
        }
        return true;
    }

    private void handleTap(int i) {
        tapCount[i]++;
        if (pendingTap[i] != null) handler.removeCallbacks(pendingTap[i]);
        pendingTap[i] = () -> {
            int taps = tapCount[i];
            tapCount[i] = 0;
            pendingTap[i] = null;

            // While locked: three taps unlock. While unlocked: two taps lock.
            if (locked[i] && taps >= 3) {
                setLocked(i, false);
            } else if (!locked[i] && taps >= 2) {
                setLocked(i, true);
            }
        };
        handler.postDelayed(pendingTap[i], 550);
    }


    private void setLocked(int i, boolean value) {
        locked[i] = value;
        buttons[i].setBackground(background(value ? 0xFF616A75 : 0xFF1677D2));
        buttons[i].setText(value ? (i == 0 ? "١ 🔒" : "٢ 🔒") : (i == 0 ? "١" : "٢"));
    }

    private GradientDrawable background(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(9));
        d.setStroke(dp(1), 0x55FFFFFF);
        return d;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override public void onDestroy() {
        for (TextView b : buttons) if (b != null) {
            try { wm.removeView(b); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
