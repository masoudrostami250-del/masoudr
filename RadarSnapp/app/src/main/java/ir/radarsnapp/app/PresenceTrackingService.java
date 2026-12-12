package ir.radarsnapp.app;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.preference.PreferenceManager;

import org.json.JSONObject;

public class PresenceTrackingService extends Service {
    private static final String CHANNEL = "radar_presence";
    private LocationManager locationManager;
    private Location latest;
    private LocationListener listener;
    private long lastSample = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable sampler = new Runnable() {
        @Override public void run() {
            long now = System.currentTimeMillis();
            if (latest != null && now - latest.getTime() < 120000) {
                int seconds = lastSample == 0 ? 60 : (int)Math.min(90, Math.max(0, (now-lastSample)/1000));
                if (seconds > 0) savePresence(latest.getLatitude(), latest.getLongitude(), seconds);
                lastSample = now;
            } else {
                lastSample = now;
            }
            handler.postDelayed(this, 60000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ?
            new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification notification = nb.setContentTitle("رادار اسنپ فعال است")
            .setContentText("ثبت موقعیت و زمان حضور در پس‌زمینه")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true).build();
        startForeground(41, notification);
        try {
            locationManager = (LocationManager)getSystemService(LOCATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                stopSelf(); return;
            }
            Location gps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            Location net = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            latest = newer(gps, net);
            if (latest != null) saveLastLocation(latest);
            listener = new LocationListener() {
                @Override public void onLocationChanged(Location l) {
                    latest = l;
                    saveLastLocation(l);
                }
                @Override public void onStatusChanged(String p, int s, android.os.Bundle b) {}
                @Override public void onProviderEnabled(String p) {}
                @Override public void onProviderDisabled(String p) {}
            };
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 30000, 10, listener, Looper.getMainLooper());
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 30000, 10, listener, Looper.getMainLooper());
        } catch (Exception ignored) {}
        lastSample = System.currentTimeMillis();
        handler.postDelayed(sampler, 60000);
    }

    private Location newer(Location a, Location b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.getTime() >= b.getTime() ? a : b;
    }

    private void saveLastLocation(Location l) {
        PreferenceManager.getDefaultSharedPreferences(this).edit()
            .putString("last_lat", String.valueOf(l.getLatitude()))
            .putString("last_lon", String.valueOf(l.getLongitude())).apply();
    }

    private void savePresence(double lat, double lon, int seconds) {
        if (lat == 0 || lon == 0 || seconds <= 0) return;
        SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(this);
        try {
            JSONObject all = new JSONObject(p.getString("presence_time_v1", "{}"));
            String key = ((int)Math.floor(lat / 0.005)) + ":" + ((int)Math.floor(lon / 0.006));
            JSONObject cell = all.optJSONObject(key);
            if (cell == null) cell = new JSONObject();
            cell.put("lat", lat); cell.put("lon", lon);
            cell.put("seconds", cell.optInt("seconds", 0) + seconds);
            all.put(key, cell);
            p.edit().putString("presence_time_v1", all.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CHANNEL, "ثبت حضور رادار", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }
    @Override public void onDestroy() {
        handler.removeCallbacks(sampler);
        if (locationManager != null && listener != null) locationManager.removeUpdates(listener);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}