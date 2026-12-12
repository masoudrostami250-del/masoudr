package ir.radarsnapp.app;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.os.Handler;
import android.os.Looper;

/** Records every fare card found on one stable offer-screen appearance. */
public class SnappReaderService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String pendingText = "";
    private String pendingSignature = "";
    private int pendingOfferCount = 1;
    private boolean offerSavedForCurrentScreen = false;
    private String lastSavedSignature = "";
    private long lastSavedAt = 0L;
    private Runnable pendingSave;

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null ||
            !"cab.snapp.driver".contentEquals(event.getPackageName())) return;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        StringBuilder out = new StringBuilder();
        collect(root, out, 0);
        String text = out.toString().trim();

        // Leaving the offer UI re-arms the recorder for the next trip.
        if (text.length() < 12 || !hasDistance(text) || !containsFare(text)) {
            cancelPending();
            offerSavedForCurrentScreen = false;
            pendingSignature = "";
            return;
        }

        // Ignore repeated accessibility events while this offer is already recorded.
        if (offerSavedForCurrentScreen) return;

        String signature = normalize(text);
        pendingText = text;
        pendingSignature = signature;
        pendingOfferCount = countOfferCards(root, text);

        // Wait until the offer content settles; changing UI events restart the debounce.
        cancelPending();
        pendingSave = () -> {
            String stableText = pendingText;
            String stableSignature = pendingSignature;
            if (stableText.isEmpty() || stableSignature.isEmpty()) return;
            long now = System.currentTimeMillis();
            // Some Snapp UI updates briefly hide/rebuild the offer tree. Do not
            // record the same complete screen twice during that redraw cycle.
            if (stableSignature.equals(lastSavedSignature) && now - lastSavedAt < 12000L) {
                offerSavedForCurrentScreen = true;
                return;
            }
            int offerCount = pendingOfferCount;
            if (saveOffers(stableText, offerCount)) {
                offerSavedForCurrentScreen = true;
                lastSavedSignature = stableSignature;
                lastSavedAt = now;
            }
        };
        handler.postDelayed(pendingSave, 1100);
    }

    private boolean saveOffers(String text, int offerCount) {
        SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(this);
        String lat = p.getString("last_lat", "");
        String lon = p.getString("last_lon", "");
        if (lat.isEmpty() || lon.isEmpty()) return false;

        long now = System.currentTimeMillis();
        String old = p.getString("offer_log_v2", "");
        String safeText = text.replace('\n', ' ').replace('|', '/');
        StringBuilder added = new StringBuilder();
        int copies = Math.max(1, Math.min(offerCount, 10));
        for (int i = 0; i < copies; i++) {
            added.append(now).append("|").append(lat).append("|").append(lon)
                .append("|").append(safeText).append("\n");
        }
        String combined = old + added.toString();
        if (combined.length() > 60000) combined = combined.substring(combined.length() - 45000);
        p.edit().putString("offer_log_v2", combined).apply();
        return true;
    }



    // Prefer the actual Snapp offer RecyclerView items. Counting currency strings
    // in the whole accessibility tree can count price labels more than once.
    private int countOfferCards(AccessibilityNodeInfo root, String text) {
        AccessibilityNodeInfo list = findOfferRecycler(root, 0);
        if (list != null) {
            int cards = 0;
            for (int i = 0; i < list.getChildCount(); i++) {
                AccessibilityNodeInfo child = list.getChild(i);
                if (child != null && subtreeHasFareAndDistance(child, 0)) cards++;
            }
            if (cards > 0) return Math.min(cards, 10);
        }
        return countFareCards(text);
    }

    private AccessibilityNodeInfo findOfferRecycler(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 30) return null;
        String id = node.getViewIdResourceName();
        if (id != null && id.toLowerCase().contains("offerrecyclerview")) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = findOfferRecycler(node.getChild(i), depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    private boolean subtreeHasFareAndDistance(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 20) return false;
        StringBuilder value = new StringBuilder();
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        if (t != null) value.append(t).append(' ');
        if (d != null) value.append(d).append(' ');
        if (containsFare(value.toString()) && hasDistance(value.toString())) return true;
        for (int i = 0; i < node.getChildCount(); i++) {
            if (subtreeHasFareAndDistance(node.getChild(i), depth + 1)) return true;
        }
        return false;
    }

    private int countFareCards(String text) {
        // Accessibility may expose the same fare in both text and contentDescription.
        // Count distinct normalized fare amounts so one offer is not duplicated.
        java.util.HashSet<String> fares = new java.util.HashSet<>();
        for (int i = 0; i < text.length();) {
            int toman = text.indexOf("تومان", i);
            int tomanShort = text.indexOf("تومن", i);
            if (toman < 0 || (tomanShort >= 0 && tomanShort < toman)) toman = tomanShort;
            if (toman < 0) break;

            int start = toman - 1;
            while (start >= 0) {
                char c = text.charAt(start);
                if (Character.isDigit(c) || "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩٬,.، ".indexOf(c) >= 0) start--;
                else break;
            }
            String raw = text.substring(start + 1, toman);
            StringBuilder digits = new StringBuilder();
            for (int k = 0; k < raw.length(); k++) {
                char c = raw.charAt(k);
                if (c >= '0' && c <= '9') digits.append(c);
                else if (c >= '۰' && c <= '۹') digits.append((char)('0' + c - '۰'));
                else if (c >= '٠' && c <= '٩') digits.append((char)('0' + c - '٠'));
            }
            if (digits.length() > 0) fares.add(digits.toString());
            i = toman + (text.startsWith("تومان", toman) ? 5 : 4);
        }
        return Math.max(1, Math.min(fares.size(), 10));
    }

    private void cancelPending() {
        if (pendingSave != null) {
            handler.removeCallbacks(pendingSave);
            pendingSave = null;
        }
    }

    private boolean hasDistance(String text) {
        String s = text.toLowerCase();
        return s.contains("کیلومتر") || s.contains("كيلومتر") || s.contains("km");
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

    @Override public void onInterrupt() { cancelPending(); }
}
