package ir.radarsnapp.app;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

/** Locally records likely Snapp trip offers with the latest known GPS fix. */
public class SnappReaderService extends AccessibilityService {
    private long lastSaved = 0;
    private String lastOfferSignature = "";

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null ||
            !"cab.snapp.driver".contentEquals(event.getPackageName())) return;

        // Do not throttle incoming UI events before checking their content:
        // Snapp may first send a window event and then populate the offer text.
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        StringBuilder out = new StringBuilder();
        collect(root, out, 0);
        String text = out.toString().trim();
        if (text.length() < 12) return;

        // Accept Persian/Arabic/Latin distance labels and toman fare text.
        if (!hasDistance(text) || !containsFare(text)) return;

        long now = System.currentTimeMillis();
        if (now - lastSaved < 900) return;

        String signature = normalize(text);
        if (signature.equals(lastOfferSignature)) return;

        SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(this);
        String lat = p.getString("last_lat", "");
        String lon = p.getString("last_lon", "");
        if (lat.isEmpty() || lon.isEmpty()) return;

        String old = p.getString("offer_log_v2", "");
        String line = now + "|" + lat + "|" + lon + "|" +
            text.replace('\n', ' ').replace('|', '/') + "\n";
        String combined = old + line;
        if (combined.length() > 60000) combined = combined.substring(combined.length() - 45000);
        p.edit().putString("offer_log_v2", combined).apply();

        // Mark as seen only after the record has actually been saved.
        lastOfferSignature = signature;
        lastSaved = now;
    }

    private boolean hasDistance(String text) {
        String s = text.toLowerCase();
        return s.contains("کیلومتر") || s.contains("كيلومتر") ||
               s.contains("km") || s.contains(" کیلومتر");
    }

    private boolean containsFare(String text) {
        int toman = text.indexOf("تومان");
        if (toman < 0) toman = text.indexOf("تومن");
        if (toman < 0) return false;
        int start = Math.max(0, toman - 32);
        for (int i = start; i < toman; i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c) || "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩".indexOf(c) >= 0) return true;
        }
        return false;
    }

    private String normalize(String s) {
        return s.replace(" ", "").replace("\n", "").replace(",", "")
                .replace("،", "").replace("٬", "").replace(".", "");
    }

    private void collect(AccessibilityNodeInfo node, StringBuilder out, int depth) {
        if (node == null || depth > 30) return;
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        if (t != null && t.length() > 0) out.append(t).append(' ');
        if (d != null && d.length() > 0) out.append(d).append(' ');
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out, depth + 1);
    }

    @Override public void onInterrupt() {}
}
