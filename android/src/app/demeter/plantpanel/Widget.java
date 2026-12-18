package app.demeter.plantpanel;

import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The Home screen widget: CBG sold today and the gas quality, the same figures as the panel.
 * The figures come from the panel page itself: while the app is open it hands them over, and otherwise WidgetJob
 * runs the page out of sight about every 15 minutes (and when the refresh arrow is tapped).
 */
public class Widget extends AppWidgetProvider {
    static final String REFRESH = "app.demeter.plantpanel.REFRESH";
    static final int JOB_EVERY = 1, JOB_NOW = 2;
    static final long OLD = 40 * 60 * 1000L;                                     // a reading older than this is marked as old

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("widget", Context.MODE_PRIVATE); }

    private static int[] ids(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, Widget.class));
    }

    /** The page's figures (or its word that the password is needed): keep them and redraw. */
    static void save(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            SharedPreferences.Editor e = prefs(c).edit();
            if (o.optBoolean("locked")) e.putBoolean("locked", true);
            else if (o.optLong("t") > 0) e.putString("snap", json).putBoolean("locked", false);
            e.putBoolean("busy", false).apply();
            renderAll(c);
        } catch (Exception e) { /* not the page's figures: keep what there is */ }
    }

    static void setBusy(Context c, boolean busy) { prefs(c).edit().putBoolean("busy", busy).apply(); }

    static long snapAt(Context c) {
        try { return new JSONObject(prefs(c).getString("snap", "{}")).optLong("t"); } catch (Exception e) { return 0; }
    }

    /** Run the panel out of sight every 15 minutes or so while a widget is placed; now == true: also once right away. */
    static void schedule(Context c, boolean now) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        if (ids(c).length == 0) { js.cancel(JOB_EVERY); return; }
        ComponentName job = new ComponentName(c, WidgetJob.class);
        boolean has = false;
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB_EVERY) has = true;
        if (!has) js.schedule(new JobInfo.Builder(JOB_EVERY, job).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15 * 60 * 1000L).build());
        if (now) js.schedule(new JobInfo.Builder(JOB_NOW, job).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(0).setOverrideDeadline(5000).build());
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] appWidgetIds) { renderAll(c); schedule(c, true); }
    @Override public void onEnabled(Context c) { schedule(c, true); }
    @Override public void onDisabled(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js != null) { js.cancel(JOB_EVERY); js.cancel(JOB_NOW); }
    }

    @Override public void onReceive(Context c, Intent i) {
        if (REFRESH.equals(i.getAction())) { setBusy(c, true); renderAll(c); schedule(c, true); }
        else super.onReceive(c, i);
    }

    static void renderAll(Context c) {
        int[] all = ids(c);
        if (all.length == 0) return;
        AppWidgetManager.getInstance(c).updateAppWidget(all, views(c));
    }

    private static final int WHITE = Color.WHITE, SOFT = Color.rgb(205, 233, 214), WARN = Color.rgb(255, 213, 74), BAD = Color.rgb(255, 190, 176);

    private static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        SharedPreferences p = prefs(c);
        boolean locked = p.getBoolean("locked", false), busy = p.getBoolean("busy", false);
        JSONObject s = null;
        try { String j = p.getString("snap", null); if (j != null) s = new JSONObject(j); } catch (Exception e) { s = null; }
        long now = System.currentTimeMillis(), t = s == null ? 0 : s.optLong("t");
        boolean old = t > 0 && now - t > OLD;

        String kg = s == null || s.isNull("kg") ? "–" : s.optString("kg");
        v.setTextViewText(R.id.kg, (s != null && s.optBoolean("est") && !"–".equals(kg) ? "~" : "") + kg);
        v.setTextViewText(R.id.scm, s == null || s.isNull("sm3") ? "" : s.optString("sm3") + " SCM");
        String prev = locked ? "Open the app: password needed"
                : s == null ? "Open the app once to start"
                : s.isNull("kgPrev") ? "" : "Prev day " + s.optString("kgPrev") + " kg";
        v.setTextViewText(R.id.prev, prev);
        v.setTextColor(R.id.prev, locked ? WARN : SOFT);

        String when = busy ? "updating…" : t == 0 ? "" : (old ? "old · " : "") + clock(t, now);
        v.setTextViewText(R.id.when, when);
        v.setTextColor(R.id.when, old && !busy ? WARN : SOFT);

        int[] cells = { R.id.q1, R.id.q2, R.id.q3, R.id.q4 };
        String[] unit = { "%", "%", "%", "" };
        JSONArray q = s == null ? null : s.optJSONArray("q");
        for (int i = 0; i < 4; i++) {
            JSONObject o = q == null ? null : q.optJSONObject(i);
            String val = o == null || o.isNull("v") ? null : o.optString("v"), band = o == null ? "" : o.optString("b");
            boolean warn = "warn".equals(band), bad = "bad".equals(band);
            v.setTextViewText(cells[i], val == null ? "–" : val + unit[i] + (bad ? " !" : warn ? " ▲" : ""));   // near or past its limit: a mark as well as the colour
            v.setTextColor(cells[i], val == null ? SOFT : bad ? BAD : warn ? WARN : WHITE);
        }

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags));
        v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(c, 1, new Intent(c, Widget.class).setAction(REFRESH), flags));
        return v;
    }

    /** 17:26 for today (India time, as the plant counts), 17 Dec 17:26 for another day. */
    private static String clock(long t, long now) {
        TimeZone ist = TimeZone.getTimeZone("Asia/Kolkata");
        SimpleDateFormat day = new SimpleDateFormat("d MMM", Locale.ENGLISH), time = new SimpleDateFormat("HH:mm", Locale.ENGLISH);
        day.setTimeZone(ist); time.setTimeZone(ist);
        String d = day.format(new Date(t));
        return (d.equals(day.format(new Date(now))) ? "" : d + " ") + time.format(new Date(t));
    }
}
