package app.greenedge.batala;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Batala CBG: the Batala CBG plant's live panel (Gujarat Gas), on a phone, a tablet or a TV. Made by Greenedge Biogas Consulting.
 *
 * The panel is the page on the website (karanveersheoran-ops.github.io/Daepl/batala/). The app fetches it when it starts and every
 * few hours, keeps the last copy it got, and uses that copy (or the one built into the app) when the website can't be
 * reached. So a change made to the website reaches every phone and TV without installing the app again.
 *
 * The page runs as part of web.asean.v-iec.com, the plant's Automated SCADA (the V-Box's V-IEC cloud), so it may talk to
 * that cloud the way V-IEC's own page does. Read-only. The SCADA password is typed into the page once and kept on the device;
 * it is not in the app or on the website.
 */
public class MainActivity extends Activity {
    static final String SITE = "https://karanveersheoran-ops.github.io/Daepl/batala/index.html";
    static final String BASE = "https://web.asean.v-iec.com/plant-panel";
    static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    static final long EVERY = 6 * 3600 * 1000L;                                  // look for a newer panel this often

    private WebView web;
    private String shown;                                                         // the panel page on the screen now
    private volatile Uri lastSheet;                                               // the data-log sheet saved last, for Open and Share
    private long checkedAt;
    private boolean fetching;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable periodic = new Runnable() {
        @Override public void run() { fetchLatest(); ui.postDelayed(this, EVERY); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);      // a wall screen shouldn't go to sleep
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(12, 107, 51));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);                                            // the password, colours and figures kept on the device
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return true; }   // never navigate away
        });
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Phone(), "Android");                      // lets the page save a data-log sheet on the phone
        setContentView(web);
        immersive();
        show(panelHtml(this));
        Widget.schedule(this, false);
        ui.postDelayed(periodic, 1500);                                          // then the newest panel from the website, and again every few hours
    }

    private void show(String html) {
        shown = html;
        web.loadDataWithBaseURL(BASE, html, "text/html", "utf-8", null);
    }

    /** Fetch the panel from the website, and show it if it differs from the one on the screen. */
    private void fetchLatest() {
        if (fetching) return;
        fetching = true;
        checkedAt = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override public void run() {
                String got = null;
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(SITE + "?v=" + System.currentTimeMillis()).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setUseCaches(false);
                    c.setRequestProperty("Cache-Control", "no-cache");
                    if (c.getResponseCode() == 200) {
                        String body = slurp(c.getInputStream());
                        if (looksRight(body)) got = body;
                    }
                } catch (Exception e) {
                    // no internet, or the website is down: keep what is on the screen
                } finally {
                    if (c != null) c.disconnect();
                }
                final String page = got;
                ui.post(new Runnable() {
                    @Override public void run() {
                        fetching = false;
                        if (page != null && !page.equals(shown)) { write(cacheFile(MainActivity.this), page); show(page); }
                    }
                });
            }
        }).start();
    }

    /** The whole panel page: not an error page or a download cut short. */
    static boolean looksRight(String html) {
        return html != null && html.length() > 50000 && html.contains("Batala CBG") && html.contains("const VIEC")
                && html.trim().endsWith("</html>");
    }

    @Override protected void onResume() {
        super.onResume();
        immersive();
        if (checkedAt > 0 && System.currentTimeMillis() - checkedAt > EVERY) fetchLatest();
    }

    @Override protected void onDestroy() {
        ui.removeCallbacks(periodic);
        if (web != null) web.destroy();
        super.onDestroy();
    }

    private void immersive() {
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) immersive(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP)
                new AlertDialog.Builder(this).setMessage("Close Batala CBG?")
                        .setPositiveButton("Close", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) { finish(); }
                        })
                        .setNegativeButton("Stay", null)
                        .show();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** What the page may ask of the phone: keep a data-log sheet it has built, then open or share that sheet. Nothing else. */
    private class Phone {
        @JavascriptInterface public String saveFile(String name, String base64) {
            try {
                String safe = name.replaceAll("[\\\\/:*?\"<>|]", "-");
                byte[] data = Base64.decode(base64, Base64.DEFAULT);
                File dir = new File(getCacheDir(), LogFiles.DIR);                // the app's own copy, to hand to Sheets, Excel, WhatsApp
                dir.mkdirs();
                File[] old = dir.listFiles();
                if (old != null) for (File f : old) if (System.currentTimeMillis() - f.lastModified() > 24 * 3600 * 1000L) f.delete();
                FileOutputStream out = new FileOutputStream(new File(dir, safe));
                try { out.write(data); } finally { out.close(); }
                lastSheet = new Uri.Builder().scheme("content").authority(LogFiles.AUTHORITY).appendPath(safe).build();
                if (Build.VERSION.SDK_INT >= 29) {                                // and a copy in the phone's Downloads (Android 10 and later)
                    try {
                        ContentValues v = new ContentValues();
                        v.put("_display_name", safe);
                        v.put("mime_type", XLSX);
                        v.put("relative_path", "Download/");
                        v.put("is_pending", 1);
                        Uri row = getContentResolver().insert(Uri.parse("content://media/external/downloads"), v);
                        if (row != null) {
                            OutputStream o = getContentResolver().openOutputStream(row);
                            try { o.write(data); } finally { o.close(); }
                            ContentValues done = new ContentValues();
                            done.put("is_pending", 0);
                            getContentResolver().update(row, done, null, null);
                            return "ok:Saved in Downloads";
                        }
                    } catch (Throwable e) { /* the app's own copy is still there to open or share */ }
                }
                return "ok:Ready to open or share";
            } catch (Throwable e) {
                return "error:" + e.getMessage();
            }
        }
        /** The page's figures, for the Home screen widget. Kept on the phone. */
        @JavascriptInterface public void widget(String json) { Widget.save(MainActivity.this, json); }
        @JavascriptInterface public void openFile() { hand(Intent.ACTION_VIEW); }
        @JavascriptInterface public void shareFile() { hand(Intent.ACTION_SEND); }
    }

    private void hand(final String action) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                Uri sheet = lastSheet;
                if (sheet == null) return;
                try {
                    Intent i = new Intent(action).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if (Intent.ACTION_SEND.equals(action)) {
                        i.setType(XLSX);
                        i.putExtra(Intent.EXTRA_STREAM, sheet);
                        startActivity(Intent.createChooser(i, "Share the data log"));
                    } else {
                        i.setDataAndType(sheet, XLSX);
                        startActivity(i);
                    }
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "No app on this device opens Excel sheets. Google Sheets or Excel will.", Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    // ---- files
    static File cacheFile(Context c) { return new File(c.getFilesDir(), "panel.html"); }

    /** The newest panel page this device has: the last one fetched from the website, else the one built into the app. */
    static String panelHtml(Context c) {
        String html = read(cacheFile(c));
        return looksRight(html) ? html : asset(c, "panel.html");
    }

    private static String asset(Context c, String name) {
        try {
            return slurp(c.getAssets().open(name));
        } catch (Exception e) {
            return "<body style='background:#0C6B33;color:#fff;font:18px sans-serif;padding:24px'>Couldn't open the panel: " + e + "</body>";
        }
    }

    private static String read(File f) {
        try { return f.exists() ? slurp(new FileInputStream(f)) : null; } catch (Exception e) { return null; }
    }

    private static void write(File f, String text) {                           // whole or not at all
        try {
            File tmp = new File(f.getPath() + ".new");
            FileOutputStream out = new FileOutputStream(tmp);
            try { out.write(text.getBytes("UTF-8")); out.getFD().sync(); } finally { out.close(); }
            if (!tmp.renameTo(f)) tmp.delete();
        } catch (Exception e) { /* the panel on the screen still works; it is fetched again later */ }
    }

    static String slurp(InputStream in) throws java.io.IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return out.toString("UTF-8");
        } finally {
            in.close();
        }
    }
}
