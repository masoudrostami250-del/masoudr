package ir.speechcounter.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

public class MainActivity extends Activity {
    private SharedPreferences storage;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        storage = getSharedPreferences("speech_counter_data", MODE_PRIVATE);
        WebView webView = new WebView(this);
        webView.setBackgroundColor(0xFFF5F6FA);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        webView.addJavascriptInterface(new StorageBridge(), "SpeechStore");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private final class StorageBridge {
        @JavascriptInterface
        public String load() {
            return storage.getString("speechDays", "{}");
        }

        @JavascriptInterface
        public boolean save(String json) {
            if (json == null) return false;
            return storage.edit().putString("speechDays", json).commit();
        }
    }
}