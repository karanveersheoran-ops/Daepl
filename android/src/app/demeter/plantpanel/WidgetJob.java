package app.demeter.plantpanel;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

/**
 * Refreshes the Home screen widget: runs the panel page out of sight until it hands over its figures (or says that the
 * password is needed), then stops it. The page reads the plant exactly as it does in the app, with the password this
 * device already keeps, so the widget and the app always show the same thing. Read-only.
 */
public class WidgetJob extends JobService {
    private static final long WAIT = 45 * 1000L;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WebView web;
    private JobParameters params;
    private final Runnable giveUp = new Runnable() { @Override public void run() { finish(); } };

    public class Bridge {
        @JavascriptInterface public void widget(final String json) {
            ui.post(new Runnable() { @Override public void run() { if (web != null) { Widget.save(WidgetJob.this, json); finish(); } } });
        }
    }

    @Override public boolean onStartJob(JobParameters p) {
        if (web != null) return false;                                             // one at a time
        if (System.currentTimeMillis() - Widget.snapAt(this) < 60 * 1000L) {       // the open app has just handed its figures over
            Widget.setBusy(this, false); Widget.renderAll(this); return false;
        }
        params = p;
        try {
            web = new WebView(getApplicationContext());
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);                                        // where the page keeps the password it was given in the app
            s.setAllowFileAccess(false);
            s.setAllowContentAccess(false);
            s.setCacheMode(WebSettings.LOAD_NO_CACHE);
            web.addJavascriptInterface(new Bridge(), "Android");
            web.loadDataWithBaseURL(MainActivity.BASE, MainActivity.panelHtml(this), "text/html", "utf-8", null);
        } catch (Throwable e) {                                                    // no WebView on this device just now
            web = null; Widget.setBusy(this, false); Widget.renderAll(this); return false;
        }
        ui.postDelayed(giveUp, WAIT);
        return true;
    }

    private void finish() {
        ui.removeCallbacks(giveUp);
        if (web != null) { try { web.stopLoading(); web.destroy(); } catch (Throwable e) { } web = null; }
        Widget.setBusy(this, false);
        Widget.renderAll(this);                                                    // also when nothing came: marks an old reading as old
        if (params != null) { JobParameters p = params; params = null; jobFinished(p, false); }
    }

    @Override public boolean onStopJob(JobParameters p) {
        params = null; finish(); return false;
    }
}
