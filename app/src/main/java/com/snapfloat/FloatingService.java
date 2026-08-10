package com.snapfloat;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;

public class FloatingService extends Service {

    private WindowManager windowManager;
    private Button button;
    private WindowManager.LayoutParams params;
    private boolean isGreen = false;

    @Override
    public void onCreate() {
        super.onCreate();

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        button = new Button(this);
        button.setText("");
        button.setBackgroundColor(Color.RED);

        params = new WindowManager.LayoutParams(
                90,
                90,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 30;
        params.y = 300;

        button.setOnClickListener(v -> {
            isGreen = !isGreen;
            button.setBackgroundColor(isGreen ? Color.GREEN : Color.RED);
        });

        button.setOnTouchListener(new View.OnTouchListener() {

            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {

                switch (event.getAction()) {

                    case MotionEvent.ACTION_DOWN:
                        initialX = params.x;
                        initialY = params.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        moved = false;
                        return false;

                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - initialTouchX);
                        int dy = (int) (event.getRawY() - initialTouchY);

                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                            moved = true;
                        }

                        params.x = initialX + dx;
                        params.y = initialY + dy;

                        windowManager.updateViewLayout(button, params);
                        return true;

                    case MotionEvent.ACTION_UP:
                        return moved;

                }

                return false;
            }
        });

        windowManager.addView(button, params);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        if (button != null) {
            windowManager.removeView(button);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
