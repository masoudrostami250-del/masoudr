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
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private TextView status;
    private WebView map;
    private LocationManager locationManager;
    private double lat = 35.6892, lon = 51.3890;
    private static final int REQ_LOC = 11;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(12,12,12,12);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("رادار اسنپ  |  محدوده ۵ کیلومتری");
        title.setTextSize(20);
        title.setTextColor(Color.BLACK);
        title.setPadding(4,8,4,8);
        root.addView(title);

        status = new TextView(this);
        status.setText("در انتظار دریافت موقعیت GPS…");
        status.setTextSize(14);
        status.setTextColor(Color.DKGRAY);
        status.setPadding(4,4,4,8);
        root.addView(status);

        Button access = new Button(this);
        access.setText("فعال‌کردن دسترسی ثبت پیشنهادهای اسنپ");
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(access);

        Button refresh = new Button(this);
        refresh.setText("به‌روزرسانی نقشه و نقاط ثبت‌شده");
        refresh.setOnClickListener(v -> updateMap());
        root.addView(refresh);

        map = new WebView(this);
        map.getSettings().setJavaScriptEnabled(true);
        map.setWebViewClient(new WebViewClient());
        root.addView(map, new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);

        map.loadDataWithBaseURL("https://localhost/", html(), "text/html", "UTF-8", null);
        requestLocation();
    }

    private void saveLocation(double a, double b) {
        lat = a; lon = b;
        PreferenceManager.getDefaultSharedPreferences(this).edit()
            .putString("last_lat", String.valueOf(a))
            .putString("last_lon", String.valueOf(b)).apply();
    }

    private void requestLocation() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
            return;
        }
        try {
            locationManager = (LocationManager)getSystemService(LOCATION_SERVICE);
            Location last = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (last == null) last = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (last != null) { saveLocation(last.getLatitude(), last.getLongitude()); updateMap(); }
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000, 20, new LocationListener() {
                public void onLocationChanged(Location l) { saveLocation(l.getLatitude(), l.getLongitude()); updateMap(); }
                public void onStatusChanged(String p,int s,android.os.Bundle e){}
                public void onProviderEnabled(String p){}
                public void onProviderDisabled(String p){}
            });
        } catch (Exception e) {
            status.setText("دریافت GPS ممکن نشد؛ مجوز مکان و روشن‌بودن GPS را بررسی کن.");
        }
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        super.onRequestPermissionsResult(r,p,g);
        if(r==REQ_LOC && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) requestLocation();
    }

    private void updateMap() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        String log = prefs.getString("offer_log_v2", "");
        JSONArray points = new JSONArray();
        int count = 0;
        if (!log.isEmpty()) {
            String[] lines = log.split("\\n");
            for (String line : lines) {
                try {
                    String[] parts = line.split("\\|", 4);
                    if (parts.length < 3) continue;
                    double a = Double.parseDouble(parts[1]);
                    double b = Double.parseDouble(parts[2]);
                    JSONObject point = new JSONObject();
                    point.put("lat", a); point.put("lon", b);
                    point.put("time", parts[0]);
                    points.put(point);
                    count++;
                } catch (Exception ignored) {}
            }
        }
        status.setText(String.format(java.util.Locale.US,
            "GPS: %.5f, %.5f  |  نقاط پیشنهاد ثبت‌شده: %d",lat,lon,count));
        if (count == 0) status.append("\\nهنوز نقطه‌ای ثبت نشده؛ دسترسی را فعال کن و پس از دریافت پیشنهاد، نقشه را تازه کن.");
        if (map != null) {
            String js = "if(window.setCenter){setCenter(" + lat + "," + lon + ");renderOffers(" + points.toString() + ");}";
            map.evaluateJavascript(js, null);
        }
    }

    private String html() {
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'><style>html,body,#map{height:100%;margin:0}.note{position:absolute;z-index:999;bottom:8px;left:8px;right:8px;background:#fff;padding:9px;border-radius:8px;font:14px sans-serif;line-height:1.7;box-shadow:0 1px 5px #777}.legend{font-weight:bold}</style></head><body><div id='map'></div><div class='note' id='note'>دایره آبی: محدوده ۵ کیلومتر. نقاط و تراکم فقط بر اساس پیشنهادهایی است که همین گوشی ثبت کرده؛ آمار کل اسنپ نیست.</div><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script><script>var map=L.map('map').setView(["+lat+","+lon+"],12);L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'© OpenStreetMap'}).addTo(map);var me=L.marker(["+lat+","+lon+"]).addTo(map).bindPopup('موقعیت فعلی شما');var ring=L.circle(["+lat+","+lon+"],{radius:5000,color:'#2878c8',fillOpacity:0.04,weight:3}).addTo(map);var offerLayer=L.layerGroup().addTo(map);function setCenter(a,b){me.setLatLng([a,b]);ring.setLatLng([a,b]);}function renderOffers(items){offerLayer.clearLayers();var cells={};items.forEach(function(p){var y=Math.floor(p.lat/0.005),x=Math.floor(p.lon/0.006);var k=y+':'+x;if(!cells[k])cells[k]={n:0,lat:0,lon:0};cells[k].n++;cells[k].lat+=p.lat;cells[k].lon+=p.lon;});var arr=Object.keys(cells).map(function(k){var c=cells[k];c.lat/=c.n;c.lon/=c.n;return c;}).sort(function(a,b){return b.n-a.n;});arr.forEach(function(c,i){var color=c.n>=4?'#d7191c':(c.n>=2?'#f39c12':'#159447');L.circle([c.lat,c.lon],{radius:Math.min(450,130+c.n*55),color:color,fillColor:color,fillOpacity:0.28,weight:2}).addTo(offerLayer).bindPopup('تعداد پیشنهادهای ثبت‌شده در این محدوده: '+c.n+(i===0?'؛ بیشترین ثبت فعلی':'') );});var note=document.getElementById('note');if(arr.length){note.innerHTML='<span class=legend>تراکم پیشنهادهای ثبت‌شده</span><br>سبز: ۱ مورد | نارنجی: ۲ تا ۳ مورد | قرمز: ۴ مورد یا بیشتر<br>بیشترین ثبت فعلی: '+arr[0].n+' پیشنهاد در یک محدوده. این فقط داده‌های گوشی شماست و به معنی تقاضای واقعی یا تعداد رانندگان نیست.';}else{note.innerHTML='هنوز پیشنهاد ثبت‌شده‌ای برای ساخت نقشه تراکم وجود ندارد.';}}</script></body></html>";
    }
}
