package ir.radarsnapp.app;

import android.app.Activity;
import android.os.Bundle;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.provider.Settings;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.graphics.Color;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.os.Build;

public class MainActivity extends Activity {
    private TextView status;
    private WebView map;
    private LocationManager locationManager;
    private double lat = 35.6892, lon = 51.3890;
    private static final int REQ_LOC = 11;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(12,12,12,12); root.setBackgroundColor(Color.WHITE);
        TextView title = new TextView(this); title.setText("رادار اسنپ  |  محدوده ۳ کیلومتری"); title.setTextSize(20); title.setTextColor(Color.BLACK); title.setPadding(4,8,4,12); root.addView(title);
        status = new TextView(this); status.setText("در انتظار دریافت موقعیت GPS…"); status.setTextSize(14); root.addView(status);
        Button access = new Button(this); access.setText("فعال‌کردن دسترسی ثبت پیشنهادهای اسنپ"); access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); root.addView(access);
        Button refresh = new Button(this); refresh.setText("به‌روزرسانی نقشه و آمار محلی"); refresh.setOnClickListener(v -> updateMap()); root.addView(refresh);
        map = new WebView(this); map.getSettings().setJavaScriptEnabled(true); map.setWebViewClient(new WebViewClient()); root.addView(map, new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        map.loadDataWithBaseURL("https://localhost/", html(), "text/html", "UTF-8", null);
        requestLocation();
    }
    private void requestLocation() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC); return; }
        try {
            locationManager = (LocationManager)getSystemService(LOCATION_SERVICE);
            Location last = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (last == null) last = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (last != null) { lat = last.getLatitude(); lon = last.getLongitude(); updateMap(); }
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000, 20, new LocationListener() {
                public void onLocationChanged(Location l) { lat=l.getLatitude(); lon=l.getLongitude(); updateMap(); }
                public void onStatusChanged(String p,int s,android.os.Bundle e){} public void onProviderEnabled(String p){} public void onProviderDisabled(String p){}
            });
        } catch (Exception e) { status.setText("دریافت GPS ممکن نشد؛ مجوز مکان را بررسی کن."); }
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) { super.onRequestPermissionsResult(r,p,g); if(r==REQ_LOC && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) requestLocation(); }
    private void updateMap() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        String log = prefs.getString("offer_log", "");
        int count = log.isEmpty()?0:log.split("\\n").length;
        status.setText(String.format(java.util.Locale.US,"GPS: %.5f, %.5f  |  ثبت محلی پیشنهادها: %d",lat,lon,count));
        if (map != null) map.evaluateJavascript("if(window.setCenter){setCenter("+lat+","+lon+");}", null);
    }
    private String html() {
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'><style>html,body,#map{height:100%;margin:0} .note{position:absolute;z-index:999;bottom:8px;left:8px;right:8px;background:#fff;padding:8px;border-radius:8px;font:13px sans-serif}</style></head><body><div id='map'></div><div class='note'>نقشه و شعاع ۳ کیلومتر. رنگ‌بندی تقاضا تا زمان جمع‌آوری داده کافی، تخمینی/ناموجود است.</div><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script><script>var map=L.map('map').setView(["+lat+","+lon+"],13);L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'© OpenStreetMap'}).addTo(map);var me=L.marker(["+lat+","+lon+"]).addTo(map).bindPopup('موقعیت فعلی');var ring=L.circle(["+lat+","+lon+"],{radius:3000,color:'#2878c8',fillOpacity:0.05}).addTo(map);function setCenter(a,b){me.setLatLng([a,b]);ring.setLatLng([a,b]);map.setView([a,b],13);}</script></body></html>";
    }
}
