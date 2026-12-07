package com.javaris.jawrelax;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

import java.util.Calendar;

/** Works out when the next jaw check and the night routine should ring, and sets them. */
public final class Scheduler {
    public static final String CHANNEL = "jaw_reminders_v2";
    public static final String TYPE = "type";
    public static final int TYPE_CHECK = 1;
    public static final int TYPE_NIGHT = 2;
    public static final int TYPE_TIP = 3;
    /** Morning thought, noon and evening food tips (minutes after midnight). */
    static final int[] TIP_SLOTS = {8 * 60 + 30, 12 * 60 + 30, 19 * 60 + 30};

    private Scheduler() {}

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("jaw", Context.MODE_PRIVATE);
    }

    /** Minutes between day checks; 0 = off. Default every 2 hours. */
    public static int interval(Context c) { return prefs(c).getInt("interval", 120); }
    public static int startHour(Context c) { return prefs(c).getInt("start", 9); }
    public static int endHour(Context c) { return prefs(c).getInt("end", 21); }
    public static boolean night(Context c) { return prefs(c).getBoolean("night", true); }
    public static boolean tips(Context c) { return prefs(c).getBoolean("tips", true); }

    public static Uri sound(Context c) {
        return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.chime);
    }

    public static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.deleteNotificationChannel("jaw_checks"); // old channel had no sound of its own
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Jaw reminders",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("താടി ചെക്ക്, ഭക്ഷണ ടിപ്പുകൾ, ഉറക്ക റൂട്ടീൻ");
            ch.setSound(sound(c), new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 300, 150, 300});
            nm.createNotificationChannel(ch);
        }
    }

    public static void scheduleAll(Context c) {
        long a = nextCheck(c), b = night(c) ? nextNight() : -1, t = tips(c) ? nextTip() : -1;
        set(c, TYPE_CHECK, a);
        set(c, TYPE_NIGHT, b);
        set(c, TYPE_TIP, t);
        prefs(c).edit().putLong("nextCheck", a).putLong("nextNight", b).putLong("nextTip", t).apply();
    }

    public static boolean exactAllowed(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    static long nextCheck(Context c) {
        int iv = interval(c);
        if (iv <= 0) return -1;
        int start = startHour(c), end = endHour(c);
        Calendar now = Calendar.getInstance();
        Calendar t = (Calendar) now.clone();
        t.set(Calendar.HOUR_OF_DAY, start);
        t.set(Calendar.MINUTE, 0);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        // walk forward through today's slots, then tomorrow's first slot
        for (int i = 0; i < 2 * 24 * 60 / iv + 2; i++) {
            int h = t.get(Calendar.HOUR_OF_DAY);
            boolean inWindow = h >= start && (h < end || (h == end && t.get(Calendar.MINUTE) == 0));
            if (t.after(now) && inWindow) return t.getTimeInMillis();
            if (!inWindow && h > end) {
                t.add(Calendar.DAY_OF_YEAR, 1);
                t.set(Calendar.HOUR_OF_DAY, start);
                t.set(Calendar.MINUTE, 0);
                continue;
            }
            t.add(Calendar.MINUTE, iv);
        }
        return -1;
    }

    static long nextTip() {
        Calendar now = Calendar.getInstance();
        for (int day = 0; day < 2; day++) {
            for (int m : TIP_SLOTS) {
                Calendar t = (Calendar) now.clone();
                t.add(Calendar.DAY_OF_YEAR, day);
                t.set(Calendar.HOUR_OF_DAY, m / 60);
                t.set(Calendar.MINUTE, m % 60);
                t.set(Calendar.SECOND, 0);
                t.set(Calendar.MILLISECOND, 0);
                if (t.after(now)) return t.getTimeInMillis();
            }
        }
        return -1;
    }

    static long nextNight() {
        Calendar now = Calendar.getInstance();
        Calendar t = (Calendar) now.clone();
        t.set(Calendar.HOUR_OF_DAY, 22);
        t.set(Calendar.MINUTE, 0);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (!t.after(now)) t.add(Calendar.DAY_OF_YEAR, 1);
        return t.getTimeInMillis();
    }

    private static void set(Context c, int type, long when) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Intent i = new Intent(c, ReminderReceiver.class).putExtra(TYPE, type);
        PendingIntent pi = PendingIntent.getBroadcast(c, type, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (when <= 0) return;
        // exact + allowed while the phone sleeps, so Doze does not hold the reminder back
        if (exactAllowed(c)) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
                return;
            } catch (SecurityException ignored) { }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
    }
}
