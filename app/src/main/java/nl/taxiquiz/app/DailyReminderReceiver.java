package nl.taxiquiz.app;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Reminds the student once a day (around 8pm) to do at least one lesson if they
 * have not practiced yet that day. Fires a notification with a short car-horn sound.
 */
public class DailyReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "daily_reminder";
    private static final int REQ_CODE = 9001;

    // same wording and same days-since-epoch rotation as REMINDER_MSGS in template.html's updateWidget(),
    // so the notification and the home-screen widget show the same message on the same day. Keep both lists in sync.
    private static final String[] REMINDER_MSGS = {
            "لا تفوّت درس اليوم — اكسب نقاط الدرس بخمس دقائق بس",
            "خمس دقائق اليوم بتقرّبك أكتر من رخصة التاكسي",
            "طلاب كتير زيك بلشوا بخمس دقائق باليوم. جرّب هلق",
            "رصيدك ناقص درس اليوم — عبّيه بسؤال أو سؤالين",
            "ما تضيّع حماستك! رجّع لدرس اليوم وخليك مكمّل",
            "الامتحان قرّب، وكل تمرين يوم بيفرق",
            "جواهرك بالانتظار — اكسبها بخمس دقائق تمرين اليوم",
            "يوم بلا تمرين؟ خلّيه يوم فيه سؤال واحد عالأقل",
            "استمر، النجاح بسيط: سؤال اليوم، خطوة أقرب بكرا",
            "ما ضل إلا شوي — افتح البرنامج واكسب نقاط اليوم",
            "الطريق لرخصة التاكسي بيبلش بخطوة صغيرة اليوم",
            "ذاكر شوي اليوم أحسن من تذاكر كتير بكرا",
            "حافظ على حماستك اليومية",
            "ما تخلي شعلة حماستك تنطفي — سؤال واحد بيحافظ عليها",
            "دقايق قليلة اليوم بتقرّبك خطوة لنجاحك",
            "كل سؤال بتحله اليوم خطوة أقرب لرخصتك",
    };
    private static String todayReminderMsg() {
        long days = System.currentTimeMillis() / 86400000L;
        int idx = (int) (((days % REMINDER_MSGS.length) + REMINDER_MSGS.length) % REMINDER_MSGS.length);
        return REMINDER_MSGS[idx];
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        SharedPreferences p = context.getSharedPreferences("widget", Context.MODE_PRIVATE);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        boolean doneToday = p.getBoolean("done", false) && today.equals(p.getString("doneDate", ""));
        if (!doneToday) notify(context);
        // re-arm for the next day (in case the OS dropped the repeating alarm, e.g. after reboot)
        scheduleDaily(context);
    }

    private void notify(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Uri sound = Uri.parse("android.resource://" + context.getPackageName() + "/" + R.raw.horn);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = nm.getNotificationChannel(CHANNEL_ID);
            if (ch == null) {
                ch = new NotificationChannel(CHANNEL_ID, "تذكير التدريب اليومي", NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("تذكير يومي لإكمال درس واحد على الأقل");
                android.media.AudioAttributes attrs = new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                ch.setSound(sound, attrs);
                nm.createNotificationChannel(ch);
            }
        }
        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(context, 0, open, flags);

        String msg = todayReminderMsg();
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("حافظ على حماستك اليومية")
                .setContentText(msg)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(msg))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi);
        if (Build.VERSION.SDK_INT < 26) b.setSound(sound); // pre-O: channel sound is ignored, set it directly
        try { nm.notify(REQ_CODE, b.build()); } catch (Exception ignored) { }
    }

    /** Schedules (or re-schedules) a daily alarm around 20:00 local time. Safe to call repeatedly. */
    static void scheduleDaily(Context context) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent intent = new Intent(context, DailyReminderReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(context, REQ_CODE, intent, flags);
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 20);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1);
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
        } catch (Exception ignored) { }
    }
}
