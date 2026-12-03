package com.saraconnor.assistant;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_AUDIO = 41;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private TextView status;
    private boolean ttsReady = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        sayStatus("جان کانر آماده است. برای شروع، دکمهٔ صحبت را بزنید.");
        // TTS is initialized only when speech is first requested. This prevents
        // a third-party TTS engine from crashing the app during Activity startup.
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
    }

    private boolean ttsInitializing = false;
    private String pendingSpeech;

    private void initializeTts(String firstText) {
        if (ttsReady && tts != null) { speakNow(firstText); return; }
        if (ttsInitializing) { pendingSpeech = firstText; return; }
        ttsInitializing = true;
        pendingSpeech = firstText;
        sayStatus("در حال آماده‌سازی صدای فارسی...");
        try {
            tts = new TextToSpeech(this, result -> runOnUiThread(() -> {
                ttsInitializing = false;
                if (result != TextToSpeech.SUCCESS || tts == null) {
                    ttsReady = false;
                    sayStatus("موتور صدا پاسخ نداد. برنامه باز می‌ماند؛ موتور گوگل یا سامسونگ را انتخاب کنید.");
                    pendingSpeech = null;
                    return;
                }
                try {
                    Locale fa = new Locale("fa", "IR");
                    int availability = tts.isLanguageAvailable(fa);
                    if (availability < TextToSpeech.LANG_AVAILABLE || tts.setLanguage(fa) < TextToSpeech.LANG_AVAILABLE) {
                        ttsReady = false;
                        sayStatus("صدای فارسی در موتور انتخاب‌شده موجود نیست.");
                        pendingSpeech = null;
                        return;
                    }
                    tts.setSpeechRate(0.92f);
                    tts.setPitch(1.0f);
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String id) { runOnUiThread(() -> sayStatus("جان کانر در حال صحبت است...")); }
                        @Override public void onDone(String id) { runOnUiThread(() -> sayStatus("جان کانر آماده است. برای صحبت، دکمه را بزنید.")); }
                        @Override public void onError(String id) { runOnUiThread(() -> sayStatus("پخش صدا ناموفق بود. تنظیمات موتور صدا را بررسی کنید.")); }
                    });
                    ttsReady = true;
                    String text = pendingSpeech;
                    pendingSpeech = null;
                    if (text != null) speakNow(text);
                } catch (Exception ex) {
                    ttsReady = false;
                    pendingSpeech = null;
                    sayStatus("موتور صدا با این گوشی سازگار نیست؛ برنامه باز می‌ماند.");
                }
            }));
        } catch (Exception ex) {
            ttsInitializing = false;
            ttsReady = false;
            pendingSpeech = null;
            sayStatus("راه‌اندازی موتور صدا ناموفق بود؛ برنامه باز می‌ماند.");
        }
    }

    private void showTtsHelp() {
        runOnUiThread(() -> new AlertDialog.Builder(this)
            .setTitle("صدای فارسی در دسترس نیست")
            .setMessage("برای شنیدن صدای جان کانر، باید موتور تبدیل متن به گفتار گوشی صدای فارسی داشته باشد. از تنظیمات تبدیل متن به گفتار، صدای فارسی را نصب یا موتور دیگری را انتخاب کنید.")
            .setPositiveButton("نصب داده‌های صوتی", (d, w) -> {
                try { startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)); }
                catch (Exception e) { sayStatus("از تنظیمات گوشی، خروجی تبدیل متن به گفتار را باز کنید."); }
            })
            .setNegativeButton("باشه", null)
            .show());
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(28, 32, 28, 32);
        root.setBackgroundColor(0xFF101820);
        TextView title = new TextView(this);
        title.setText("جان کانر"); title.setTextSize(32); title.setTextColor(0xFFFFFFFF); title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));
        status = new TextView(this);
        status.setText("دستیار در حال راه‌اندازی است."); status.setTextSize(18); status.setTextColor(0xFFE0E6ED); status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.setMargins(0, 32, 0, 32); root.addView(status, sp);
        Button listen = new Button(this); listen.setText("صحبت با جان کانر"); listen.setTextSize(20); listen.setOnClickListener(v -> listen());
        root.addView(listen, new LinearLayout.LayoutParams(-1, -2));
        Button news = new Button(this); news.setText("خبرهای مهم جهان"); news.setOnClickListener(v -> openSearch("خبرهای مهم جهان امروز"));
        root.addView(news, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private void listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO); return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { sayStatus("تشخیص گفتار در این گوشی در دسترس نیست."); return; }
        if (recognizer != null) recognizer.destroy();
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new android.speech.RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { sayStatus("گوش می‌دهم..."); }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float r) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() { sayStatus("در حال بررسی فرمان..."); }
            public void onError(int e) {
                String message;
                switch (e) {
                    case SpeechRecognizer.ERROR_NETWORK:
                    case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                        message = "اتصال اینترنت یا سرویس تشخیص گفتار در دسترس نیست.";
                        break;
                    case SpeechRecognizer.ERROR_NO_MATCH:
                        message = "گفتار فارسی تشخیص داده نشد؛ واضح‌تر و نزدیک‌تر صحبت کنید.";
                        break;
                    case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                        message = "دسترسی میکروفون داده نشده است.";
                        break;
                    case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                        message = "موتور تشخیص گفتار مشغول است؛ دوباره بزنید.";
                        break;
                    default:
                        message = "تشخیص گفتار خطا داد (کد " + e + ").";
                        break;
                }
                sayStatus(message);
            }
            public void onResults(Bundle b) { ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); if(a!=null&&!a.isEmpty()) handle(a.get(0)); }
            public void onPartialResults(Bundle b) {}
            public void onEvent(int t, Bundle p) {}
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR");
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        recognizer.startListening(i);
    }

    private void handle(String raw) {
        String s = raw.trim();
        sayStatus("شنیدم: " + s);
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.contains("جستجو") || lower.contains("گوگل") || lower.contains("بگرد")) {
            String q = s.replace("در گوگل جستجو کن", "").replace("جستجو کن", "").replace("جستجو", "").trim();
            openSearch(q.isEmpty() ? s : q);
        } else if (lower.contains("خبر")) {
            openSearch("خبرهای مهم جهان امروز");
        } else if (lower.contains("ساعت" ) && lower.contains("زنگ")) {
            new AlertDialog.Builder(this).setTitle("تأیید تنظیم زنگ").setMessage("برنامه ساعت گوشی باز شود؟").setNegativeButton("لغو", (d,w)->{}).setPositiveButton("بله", (d,w)->{
                try { startActivity(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)); } catch(Exception ex) { sayStatus("برنامه ساعت پیدا نشد."); }
            }).show();
        } else if (lower.startsWith("تماس با") || lower.startsWith("به ")) {
            String number = s.replace("تماس با", "").trim();
            new AlertDialog.Builder(this).setTitle("تأیید تماس").setMessage("صفحه شماره‌گیری باز شود؟ " + number).setNegativeButton("لغو", (d,w)->{}).setPositiveButton("بله", (d,w)->{
                Intent call = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)));
                startActivity(call);
            }).show();
        } else {
            speak("این فرمان در نسخه فعلی هنوز تعریف نشده است.");
        }
    }

    private void openSearch(String query) {
        try { String url="https://www.google.com/search?q="+URLEncoder.encode(query,"UTF-8"); startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch(Exception e) { sayStatus("باز کردن جست‌وجو ممکن نشد."); }
    }
    private void sayStatus(String s) { if (status != null) status.setText(s); }
    private void speak(String s) {
        if (!ttsReady || tts == null) {
            initializeTts(s);
            return;
        }
        speakNow(s);
    }

    private void speakNow(String s) {
        try {
            int result = tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "john-utterance");
            if (result == TextToSpeech.ERROR) sayStatus("موتور صدای فارسی نتوانست صحبت کند.");
        } catch (Exception ex) {
            sayStatus("خطا در پخش صدا؛ برنامه باز می‌ماند.");
        }
    }
    @Override protected void onDestroy() { if (recognizer != null) recognizer.destroy(); if (tts != null) { tts.stop(); tts.shutdown(); } super.onDestroy(); }
}
