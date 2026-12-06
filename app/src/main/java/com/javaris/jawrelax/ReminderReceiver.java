package com.javaris.jawrelax;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Shows the reminder, then sets the next one. Tapping it opens the step-by-step check. */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        int type = intent.getIntExtra(Scheduler.TYPE, Scheduler.TYPE_CHECK);
        show(c, type);
        Scheduler.scheduleAll(c);
    }

    public static void show(Context c, int type) {
        Scheduler.ensureChannel(c);
        boolean nightType = type == Scheduler.TYPE_NIGHT;
        String title = nightType ? "🌙 ഉറങ്ങുന്നതിന് മുൻപുള്ള റൂട്ടീൻ" : "😬 താടി ചെക്ക് സമയം";
        String text = nightType
                ? "താടിയിൽ 10 മിനിറ്റ് ചൂട് പിടിക്കുക, ഫോൺ മാറ്റിവെക്കുക, night guard ധരിക്കുക (ഉണ്ടെങ്കിൽ)."
                : "പല്ല് ഞെരിക്കുന്നുണ്ടോ? ടാപ്പ് ചെയ്ത് സ്റ്റെപ്പ് ബൈ സ്റ്റെപ്പ് ചെക്ക് ചെയ്യൂ.";

        Intent open = new Intent(c, MainActivity.class)
                .putExtra("check", !nightType)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 100 + type, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, Scheduler.CHANNEL)
                : new Notification.Builder(c).setPriority(Notification.PRIORITY_HIGH)
                        .setDefaults(Notification.DEFAULT_ALL);
        b.setSmallIcon(R.drawable.ic_notify)
                .setColor(0xFF1F4FD1)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(pi);

        try {
            c.getSystemService(NotificationManager.class).notify(type, b.build());
        } catch (SecurityException ignored) {
            // notification permission not granted yet
        }
    }
}
