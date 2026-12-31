package com.habbitstrick.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/**
 * Keeps reminders alive on phones that stop apps in the background (Oppo, Realme, Vivo, Xiaomi).
 * It re-arms the alarms and checks every 30 seconds whether a reminder is due, as a backup
 * for an alarm the system dropped. A reminder is never shown twice for the same time.
 */
public class ReminderService extends Service {

    static final String CH = "keepalive";
    static final int NID = 4343;
    static final int WINDOW_MIN = 20;

    private final Handler h = new Handler(Looper.getMainLooper());
    private long lastNotif = 0;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            try {
                check(ReminderService.this);
            } catch (Exception ignored) {
            }
            try {
                if (System.currentTimeMillis() - lastNotif > 60000) {
                    lastNotif = System.currentTimeMillis();
                    NotificationManagerCompat.from(ReminderService.this).notify(NID, build());
                }
            } catch (Exception ignored) {
            }
            h.postDelayed(this, 30000);
        }
    };

    static boolean enabled(Context c) {
        return Reminders.prefs(c).getBoolean("keep", true);
    }

    static boolean hasReminders(Context c) {
        try {
            return new JSONArray(Reminders.prefs(c).getString("rem", "[]")).length() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    static void start(Context c) {
        try {
            if (!enabled(c) || !hasReminders(c)) {
                stop(c);
                return;
            }
            Intent i = new Intent(c, ReminderService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) {
        }
    }

    static void stop(Context c) {
        try {
            c.stopService(new Intent(c, ReminderService.class));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            NotificationChannel ch = new NotificationChannel(CH, "Keep reminders on time", NotificationManager.IMPORTANCE_MIN);
            ch.setDescription("A quiet notification that stops the phone from closing Habbit Strick, so reminders arrive");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NID, build());
            }
        } catch (Exception ignored) {
        }
        try {
            Reminders.schedule(this);
        } catch (Exception ignored) {
        }
        h.post(tick);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!enabled(this) || !hasReminders(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        h.removeCallbacks(tick);
        h.post(tick);
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // The app was swiped away: re-arm everything in case the system clears the alarms.
        try {
            Reminders.schedule(this);
        } catch (Exception ignored) {
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        h.removeCallbacks(tick);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private Notification build() {
        String next = Reminders.nextText(this);
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent po = PendingIntent.getActivity(this, 3, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Reminders are on")
                .setContentText(next.isEmpty() ? "No more reminders today" : "Next: " + next)
                .setContentIntent(po)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build();
    }

    /** Shows any reminder whose time passed in the last few minutes and has not been shown yet. */
    static void check(Context c) {
        SharedPreferences p = Reminders.prefs(c);
        try {
            JSONArray arr = new JSONArray(p.getString("rem", "[]"));
            Calendar now = Calendar.getInstance();
            int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject t = arr.getJSONObject(i);
                String id = t.optString("id");
                JSONArray times = t.optJSONArray("times");
                if (times == null) continue;
                for (int j = 0; j < times.length(); j++) {
                    String time = times.optString(j);
                    String[] hm = time.split(":");
                    if (hm.length != 2) continue;
                    int m = Integer.parseInt(hm[0]) * 60 + Integer.parseInt(hm[1]);
                    if (nowMin >= m && nowMin - m <= WINDOW_MIN) {
                        Reminders.fire(c, id, time);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    static String hhmm(Calendar c) {
        return String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }
}
