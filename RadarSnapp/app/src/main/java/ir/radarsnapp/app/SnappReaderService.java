package ir.radarsnapp.app;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

/** Records only likely trip-offer screens locally, with the latest GPS fix. */
public class SnappReaderService extends AccessibilityService {
    private long lastSaved = 0;
    private String lastText = "";
    private String lastOfferSignature = "";

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null ||
            !"cab.snapp.driver".contentEquals(event.getPackageName())) return;

        long now = System.currentTimeMillis();
        if (now - lastSaved < 1200) return;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        StringBuilder out = new StringBuilder();
        collect(root, out, 0);
        String text = out.toString().trim();
        if (text.length() < 12 || text.equals(lastText)) return;
        lastText = text;
        lastSaved = now;

        // A trip offer must contain both a fare in toman and a distance in km.
        // Ordinary map/navigation screen changes are deliberately ignored.
        if (!text.contains("تومان") || !text.contains("کیلومتر")) return;
        if (!containsFare(text)) return;

        String signature = normalize(text);
        if (signature.equals(lastOfferSignature)) return;
        lastOfferSignature = signature;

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
    }

    private boolean containsFare(String text) {
        String digits = "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩";
        boolean hasDigit = false;
        int toman = text.indexOf("تومان");
        if (toman < 0) return false;
        for (int i = Math.max(0, toman - 20); i < toman; i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c) || digits.indexOf(c) >= 0) {
                hasDigit = true;
                break;
            }
        }
        return hasDigit;
    }

    private String normalize(String s) {
        return s.replace(" ", "").replace("\n", "").replace(",", "").replace("،", "");
    }

    private void collect(AccessibilityNodeInfo node, StringBuilder out, int depth) {
        if (node == null || depth > 25) return;
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        if (t != null && t.length() > 0) out.append(t).append(' ');
        if (d != null && d.length() > 0) out.append(d).append(' ');
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out, depth + 1);
    }

    @Override public void onInterrupt() {}
}
