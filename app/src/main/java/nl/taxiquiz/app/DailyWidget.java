package nl.taxiquiz.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.widget.RemoteViews;

/** Home-screen widget "my daily lesson": reminds the student every day and opens the app. */
public class DailyWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, views(context));
    }

    static void updateAll(Context context) {
        AppWidgetManager m = AppWidgetManager.getInstance(context);
        int[] ids = m.getAppWidgetIds(new ComponentName(context, DailyWidget.class));
        for (int id : ids) m.updateAppWidget(id, views(context));
    }

    private static RemoteViews views(Context context) {
        SharedPreferences p = context.getSharedPreferences("widget", Context.MODE_PRIVATE);
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_daily);
        v.setTextViewText(R.id.w_title, p.getString("title", "Taim Theorie"));
        String line = p.getString("line", "");
        v.setTextViewText(R.id.w_line, line.length() > 0 ? line : "Taim Theorie");
        v.setTextViewText(R.id.w_sub, p.getString("sub", ""));
        String todayStr = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        boolean done = p.getBoolean("done", false) && todayStr.equals(p.getString("doneDate", ""));
        v.setTextColor(R.id.w_line, done ? 0xFF7BE3A4 : 0xFFFFFFFF);
        // mood: "happy" (practiced today), "sad" (not yet, and day is ending), "neutral" (not yet, plenty of time left)
        // recompute live (not just from the last JS snapshot) so the mood still turns red near day's end even if the app wasn't reopened
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        String mood = done ? "happy" : (hour >= 18 ? "sad" : "neutral");
        if ("happy".equals(mood)) {
            v.setInt(R.id.w_root, "setBackgroundResource", R.drawable.widget_bg_green);
            v.setImageViewResource(R.id.w_icon, R.drawable.face_happy);
        } else if ("sad".equals(mood)) {
            v.setInt(R.id.w_root, "setBackgroundResource", R.drawable.widget_bg_red);
            v.setImageViewResource(R.id.w_icon, R.drawable.face_sad);
        } else {
            v.setInt(R.id.w_root, "setBackgroundResource", R.drawable.widget_bg);
            v.setImageViewResource(R.id.w_icon, R.mipmap.ic_launcher);
        }
        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(context, 0, open, flags));
        return v;
    }
}
