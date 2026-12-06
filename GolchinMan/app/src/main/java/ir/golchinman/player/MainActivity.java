package ir.golchinman.player;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private static final int REQ_ADD = 101, REQ_BACKUP = 102, REQ_RESTORE = 103;
    private static final String PREFS = "golchin_library", KEY_TRACKS = "tracks";
    private final ArrayList<Track> tracks = new ArrayList<>();
    private File musicDir;
    private MediaPlayer player;
    private int currentIndex = -1;
    private boolean prepared;
    private TextView nowPlaying, playbackState;
    private LinearLayout trackContainer;
    private Button playPause;

    private static class Track {
        String file, title;
        boolean favorite;
        Track(String file, String title, boolean favorite) {
            this.file = file; this.title = title; this.favorite = favorite;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        musicDir = new File(getFilesDir(), "music");
        if (!musicDir.exists()) musicDir.mkdirs();
        copyBundledSongs();
        loadTracks();
        buildUi();
        renderTracks();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.setBackgroundColor(Color.rgb(245, 244, 250));

        TextView title = new TextView(this);
        title.setText("گلچین من"); title.setTextSize(27); title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.rgb(34, 30, 65)); title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(52)));

        TextView subtitle = new TextView(this);
        subtitle.setText("پخش‌کنندهٔ موسیقی آفلاین"); subtitle.setTextSize(14);
        subtitle.setTextColor(Color.rgb(105, 101, 125)); subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle, new LinearLayout.LayoutParams(-1, dp(28)));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        Button add = makeButton("افزودن آهنگ"), backup = makeButton("پشتیبان‌گیری"), restore = makeButton("بازیابی");
        actions.addView(add, weighted()); actions.addView(backup, weighted()); actions.addView(restore, weighted());
        root.addView(actions, new LinearLayout.LayoutParams(-1, dp(54)));
        add.setOnClickListener(v -> chooseSongs());
        backup.setOnClickListener(v -> createBackup());
        restore.setOnClickListener(v -> chooseBackup());

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(10));
        card.setBackgroundColor(Color.WHITE);
        nowPlaying = new TextView(this); nowPlaying.setText("آهنگی انتخاب نشده");
        nowPlaying.setTextSize(17); nowPlaying.setTypeface(null, Typeface.BOLD);
        nowPlaying.setTextColor(Color.rgb(40, 35, 75)); nowPlaying.setGravity(Gravity.CENTER);
        playbackState = new TextView(this); playbackState.setText("آمادهٔ پخش");
        playbackState.setTextSize(12); playbackState.setTextColor(Color.GRAY); playbackState.setGravity(Gravity.CENTER);
        card.addView(nowPlaying, new LinearLayout.LayoutParams(-1, dp(32)));
        card.addView(playbackState, new LinearLayout.LayoutParams(-1, dp(24)));

        LinearLayout controls = new LinearLayout(this); controls.setGravity(Gravity.CENTER);
        Button previous = makeButton("قبلی"); playPause = makeButton("پخش"); Button next = makeButton("بعدی");
        controls.addView(previous, weighted()); controls.addView(playPause, weighted()); controls.addView(next, weighted());
        card.addView(controls, new LinearLayout.LayoutParams(-1, dp(48)));
        previous.setOnClickListener(v -> playRelative(-1));
        next.setOnClickListener(v -> playRelative(1));
        playPause.setOnClickListener(v -> togglePlayback());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = dp(12); root.addView(card, cp);

        TextView listTitle = new TextView(this);
        listTitle.setText("فهرست آهنگ‌ها"); listTitle.setTextSize(18);
        listTitle.setTypeface(null, Typeface.BOLD); listTitle.setTextColor(Color.rgb(34, 30, 65));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(40)); lp.topMargin = dp(10);
        root.addView(listTitle, lp);

        ScrollView scroll = new ScrollView(this);
        trackContainer = new LinearLayout(this); trackContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(trackContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView foot = new TextView(this);
        foot.setText("برای نگهداری آهنگ‌ها پس از حذف برنامه، نسخهٔ پشتیبان بگیرید.");
        foot.setTextSize(11); foot.setTextColor(Color.GRAY); foot.setGravity(Gravity.CENTER);
        root.addView(foot, new LinearLayout.LayoutParams(-1, dp(40)));
        setContentView(root);
    }

    private Button makeButton(String label) {
        Button b = new Button(this); b.setText(label); b.setTextSize(12);
        b.setAllCaps(false); b.setMinHeight(dp(42)); b.setPadding(dp(4), 0, dp(4), 0);
        return b;
    }
    private LinearLayout.LayoutParams weighted() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(46), 1f);
        p.setMargins(dp(2), dp(2), dp(2), dp(2)); return p;
    }
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private void copyBundledSongs() {
        try {
            String[] files = getAssets().list("music");
            if (files == null) return;
            for (String name : files) {
                if (!isAudio(name)) continue;
                File out = new File(musicDir, sanitizeName(name));
                if (out.exists()) continue;
                try (InputStream in = getAssets().open("music/" + name);
                     OutputStream os = new FileOutputStream(out)) { copy(in, os); }
            }
        } catch (Exception ignored) { }
    }

    private void loadTracks() {
        tracks.clear();
        String saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_TRACKS, "[]");
        try {
            JSONArray arr = new JSONArray(saved);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String file = sanitizeName(o.optString("file", ""));
                File f = new File(musicDir, file);
                if (f.isFile()) tracks.add(new Track(f.getName(), o.optString("title", f.getName()), o.optBoolean("favorite", false)));
            }
        } catch (Exception ignored) { }
        if (tracks.isEmpty()) {
            File[] files = musicDir.listFiles();
            if (files != null) for (File f : files)
                if (f.isFile() && isAudio(f.getName())) tracks.add(new Track(f.getName(), stripExtension(f.getName()), false));
            saveTracks();
        }
    }

    private void saveTracks() {
        JSONArray arr = new JSONArray();
        try {
            for (Track t : tracks) {
                JSONObject o = new JSONObject();
                o.put("file", t.file); o.put("title", t.title); o.put("favorite", t.favorite); arr.put(o);
            }
        } catch (Exception ignored) { }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_TRACKS, arr.toString()).apply();
    }

    private void renderTracks() {
        trackContainer.removeAllViews();
        if (tracks.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("هنوز آهنگی اضافه نشده است. از دکمهٔ «افزودن آهنگ» استفاده کنید.");
            empty.setTextSize(14); empty.setTextColor(Color.GRAY);
            empty.setPadding(dp(8), dp(20), dp(8), dp(20)); trackContainer.addView(empty); return;
        }
        for (int i = 0; i < tracks.size(); i++) {
            final int index = i; Track t = tracks.get(i);
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(4), dp(6), dp(4)); row.setBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(58));
            rp.setMargins(0, dp(3), 0, dp(3));
            TextView name = new TextView(this);
            name.setText((i + 1) + ".  " + t.title); name.setTextSize(14);
            name.setTextColor(Color.rgb(45, 40, 70)); name.setSingleLine(true); name.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(name, new LinearLayout.LayoutParams(0, -1, 1));
            Button fav = makeButton(t.favorite ? "★" : "☆");
            fav.setTextSize(20); fav.setMinWidth(dp(44));
            fav.setOnClickListener(v -> {
                tracks.get(index).favorite = !tracks.get(index).favorite;
                saveTracks(); renderTracks();
            });
            row.addView(fav, new LinearLayout.LayoutParams(dp(48), dp(46)));
            row.setOnClickListener(v -> startTrack(index));
            trackContainer.addView(row, rp);
        }
    }

    private void chooseSongs() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("audio/*");
        i.addCategory(Intent.CATEGORY_OPENABLE); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_ADD);
    }
    private void chooseBackup() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("application/zip");
        i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i, REQ_RESTORE);
    }
    private void createBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip"); i.putExtra(Intent.EXTRA_TITLE, "GolchinMan-Backup.zip");
        startActivityForResult(i, REQ_BACKUP);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        try {
            if (requestCode == REQ_ADD) {
                int added = 0;
                if (data.getClipData() != null) {
                    for (int i = 0; i < data.getClipData().getItemCount(); i++)
                        if (importUri(data.getClipData().getItemAt(i).getUri())) added++;
                } else if (data.getData() != null && importUri(data.getData())) added++;
                saveTracks(); renderTracks(); toast(added + " آهنگ اضافه شد");
            } else if (requestCode == REQ_BACKUP) writeBackup(data.getData());
            else if (requestCode == REQ_RESTORE) restoreBackup(data.getData());
        } catch (Exception e) { toast("عملیات انجام نشد: " + e.getMessage()); }
    }

    private boolean importUri(Uri uri) {
        try {
            String safe = sanitizeName(queryName(uri));
            if (!isAudio(safe)) safe += ".mp3";
            String base = stripExtension(safe), ext = extension(safe), unique = safe;
            int n = 2;
            while (new File(musicDir, unique).exists()) unique = base + " (" + n++ + ")" + ext;
            File dest = new File(musicDir, unique);
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(dest)) {
                if (in == null) return false; copy(in, out);
            }
            tracks.add(new Track(unique, stripExtension(unique), false)); return true;
        } catch (Exception e) { return false; }
    }

    private String queryName(Uri uri) {
        String name = "آهنگ";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Exception ignored) { }
        return name == null || name.trim().isEmpty() ? "آهنگ" : name;
    }

    private void startTrack(int index) {
        if (index < 0 || index >= tracks.size()) return;
        stopPlayer(); currentIndex = index; prepared = false;
        File f = new File(musicDir, tracks.get(index).file);
        nowPlaying.setText(tracks.get(index).title);
        playbackState.setText("در حال آماده‌سازی…"); playPause.setText("مکث");
        try {
            player = new MediaPlayer();
            player.setOnPreparedListener(mp -> { prepared = true; mp.start(); updatePlayingUi(); });
            player.setOnCompletionListener(mp -> playRelative(1));
            player.setOnErrorListener((mp, what, extra) -> {
                playbackState.setText("خطا در پخش فایل"); playPause.setText("پخش"); return true;
            });
            player.setDataSource(f.getAbsolutePath()); player.prepareAsync();
        } catch (Exception e) {
            playbackState.setText("پخش این فایل ممکن نیست"); playPause.setText("پخش");
        }
    }
    private void togglePlayback() {
        if (player == null) { if (!tracks.isEmpty()) startTrack(0); return; }
        if (!prepared) return;
        if (player.isPlaying()) {
            player.pause(); playPause.setText("ادامه"); playbackState.setText("متوقف شده");
        } else { player.start(); updatePlayingUi(); }
    }
    private void updatePlayingUi() {
        if (player != null && player.isPlaying()) {
            playPause.setText("مکث"); playbackState.setText("در حال پخش آفلاین");
        }
    }
    private void playRelative(int step) {
        if (tracks.isEmpty()) return;
        int base = currentIndex < 0 ? 0 : currentIndex;
        startTrack((base + step + tracks.size()) % tracks.size());
    }
    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            player.release(); player = null;
        }
        prepared = false;
    }

    private void writeBackup(Uri destination) throws Exception {
        if (destination == null) return;
        OutputStream raw = getContentResolver().openOutputStream(destination);
        if (raw == null) throw new IllegalStateException("مسیر ذخیره باز نشد");
        try (OutputStream out = raw; ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(out))) {
            zip.putNextEntry(new ZipEntry("library.json"));
            String json = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_TRACKS, "[]");
            zip.write(json.getBytes("UTF-8")); zip.closeEntry();
            byte[] buffer = new byte[8192];
            for (Track t : tracks) {
                File f = new File(musicDir, t.file); if (!f.isFile()) continue;
                zip.putNextEntry(new ZipEntry("music/" + sanitizeName(t.file)));
                try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
                    int n; while ((n = in.read(buffer)) > 0) zip.write(buffer, 0, n);
                }
                zip.closeEntry();
            }
            zip.finish();
        }
        toast("نسخهٔ پشتیبان شامل فایل‌های آهنگ و فهرست ذخیره شد؛ آن را در Google Drive نگه دارید.");
    }

    private void restoreBackup(Uri source) throws Exception {
        if (source == null) return;
        File stage = new File(getCacheDir(), "restore_stage"); deleteTree(stage); stage.mkdirs();
        JSONArray restoredList = null;
        InputStream raw = getContentResolver().openInputStream(source);
        if (raw == null) throw new IllegalStateException("فایل پشتیبان باز نشد");
        try (InputStream in = raw; ZipInputStream zip = new ZipInputStream(new BufferedInputStream(in))) {
            ZipEntry entry; byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("/") || name.contains("../") || name.equals("..") || entry.isDirectory()) {
                    zip.closeEntry(); continue;
                }
                if (name.equals("library.json")) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    int n; while ((n = zip.read(buffer)) > 0) bytes.write(buffer, 0, n);
                    restoredList = new JSONArray(bytes.toString("UTF-8"));
                } else if (name.startsWith("music/")) {
                    String safe = sanitizeName(name.substring(6));
                    if (isAudio(safe)) {
                        File out = new File(stage, safe);
                        try (OutputStream os = new FileOutputStream(out)) {
                            int n; while ((n = zip.read(buffer)) > 0) os.write(buffer, 0, n);
                        }
                    }
                }
                zip.closeEntry();
            }
        }
        if (restoredList == null) throw new IllegalArgumentException("فهرست آهنگ‌ها در پشتیبان پیدا نشد");
        deleteTree(musicDir); musicDir.mkdirs();
        File[] staged = stage.listFiles();
        if (staged != null) for (File f : staged) f.renameTo(new File(musicDir, f.getName()));
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_TRACKS, restoredList.toString()).apply();
        loadTracks(); renderTracks(); stopPlayer();
        nowPlaying.setText("آهنگ‌ها بازیابی شدند"); playbackState.setText("آمادهٔ پخش آفلاین");
        toast(tracks.size() + " آهنگ بازیابی شد"); deleteTree(stage);
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        out.flush();
    }
    private static String sanitizeName(String name) {
        if (name == null) return "track.mp3";
        String s = name.replace('\\', '_').replace('/', '_').replace("..", "_").trim();
        return s.isEmpty() ? "track.mp3" : s;
    }
    private static String extension(String name) { int i = name.lastIndexOf('.'); return i >= 0 ? name.substring(i) : ".mp3"; }
    private static String stripExtension(String name) { int i = name.lastIndexOf('.'); return i > 0 ? name.substring(0, i) : name; }
    private static boolean isAudio(String name) {
        String n = name.toLowerCase();
        return n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".wav") ||
               n.endsWith(".ogg") || n.endsWith(".aac") || n.endsWith(".flac");
    }
    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) { File[] c = f.listFiles(); if (c != null) for (File x : c) deleteTree(x); }
        f.delete();
    }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }
    @Override protected void onDestroy() { stopPlayer(); super.onDestroy(); }
}
