package com.javaris.jawrelax;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView web;
    private boolean pageReady = false;
    private boolean openCheckWhenReady = false;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(0xFF1F4FD1);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                pageReady = true;
                if (openCheckWhenReady) openCheck();
            }
        });
        setContentView(web);

        openCheckWhenReady = getIntent().getBooleanExtra("check", false);
        web.loadUrl("file:///android_asset/index.html");

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        Scheduler.ensureChannel(this);
        Scheduler.scheduleAll(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Scheduler.scheduleAll(this);
        if (pageReady) web.evaluateJavascript("window.refreshStatus&&window.refreshStatus()", null);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra("check", false)) {
            if (pageReady) openCheck(); else openCheckWhenReady = true;
        }
    }

    private void openCheck() {
        openCheckWhenReady = false;
        web.evaluateJavascript("window.openCheck&&window.openCheck()", null);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript(
                "(function(){var w=document.getElementById('wz');if(w&&w.classList.contains('on')){w.classList.remove('on');document.body.style.overflow='';return 1}return 0})()",
                r -> { if (!"1".equals(r)) MainActivity.super.onBackPressed(); });
    }

    /** Lets the page read and change the reminder settings. */
    class Bridge {
        @JavascriptInterface public int getInterval() { return Scheduler.interval(MainActivity.this); }
        @JavascriptInterface public int getStart() { return Scheduler.startHour(MainActivity.this); }
        @JavascriptInterface public int getEnd() { return Scheduler.endHour(MainActivity.this); }
        @JavascriptInterface public boolean getNight() { return Scheduler.night(MainActivity.this); }
        @JavascriptInterface public boolean getTips() { return Scheduler.tips(MainActivity.this); }

        @JavascriptInterface
        public void saveTips(boolean on) {
            Scheduler.prefs(MainActivity.this).edit().putBoolean("tips", on).apply();
            Scheduler.scheduleAll(MainActivity.this);
        }

        @JavascriptInterface
        public void save(int interval, int start, int end, boolean night) {
            if (start < 0 || start > 23 || end < 0 || end > 23 || end <= start) return;
            Scheduler.prefs(MainActivity.this).edit()
                    .putInt("interval", Math.max(0, interval))
                    .putInt("start", start).putInt("end", end)
                    .putBoolean("night", night).apply();
            Scheduler.scheduleAll(MainActivity.this);
        }

        /** One line the page shows: permission problems first, else when the next reminders ring. */
        @JavascriptInterface
        public String status() {
            MainActivity a = MainActivity.this;
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (!nm.areNotificationsEnabled()) return "NOTIF";
            PowerManager pm = getSystemService(PowerManager.class);
            boolean battery = Build.VERSION.SDK_INT >= 23 && !pm.isIgnoringBatteryOptimizations(getPackageName());
            SimpleDateFormat f = new SimpleDateFormat("EEE h:mm a", Locale.ENGLISH);
            long n1 = Scheduler.prefs(a).getLong("nextCheck", -1), n2 = Scheduler.prefs(a).getLong("nextNight", -1),
                    n3 = Scheduler.prefs(a).getLong("nextTip", -1);
            String t = (n1 > 0 ? f.format(new Date(n1)) : "-") + "|" + (n2 > 0 ? f.format(new Date(n2)) : "-")
                    + "|" + (n3 > 0 ? f.format(new Date(n3)) : "-");
            return (battery ? "BATTERY|" : "OK|") + t;
        }

        @JavascriptInterface
        public void openNotif() {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        }

        @JavascriptInterface
        public void openBattery() {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        }

        @JavascriptInterface
        public void test() { ReminderReceiver.show(MainActivity.this, Scheduler.TYPE_CHECK); }

        /** Today's thought and two food tips, same as the notifications. */
        @JavascriptInterface public String todayQuote() { return Tips.pick(Tips.QUOTES, 0); }
    }
}
