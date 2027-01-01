package com.habbitstrick.app;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/** A hard alarm: full screen, loud even on silent, and it only stops after three sums are solved. */
public class AlarmActivity extends Activity {

    static final String CH = "alarms1";
    static final int NID = 5151;
    static final String ACTION_ALARM = "com.habbitstrick.app.ALARM";

    private static MediaPlayer player;
    private static Vibrator vib;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private String id;
    private String name;
    private int solved = 0;
    private int answer = 0;
    private TextView qv;
    private TextView prog;
    private EditText in;
    private TextView clock;
    private Button snoozeBtn;
    private int volStep = 0;

    /** Starts ringing and shows the alarm screen. */
    static void start(Context c, String id, String name) {
        ring(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "Hard alarms", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Wake-up and other hard alarms");
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setBypassDnd(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(c, AlarmActivity.class)
                .putExtra("id", id).putExtra("name", name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent fs = PendingIntent.getActivity(c, 77, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(c, CH)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(Reminders.ACCENT)
                .setContentTitle("Alarm: " + name)
                .setContentText("Tap to open and switch it off")
                .setSubText("Habbit Strick")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(fs)
                .setFullScreenIntent(fs, true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build();
        try {
            NotificationManagerCompat.from(c).notify(NID, n);
        } catch (SecurityException ignored) {
        }
        try {
            c.startActivity(open);
        } catch (Exception ignored) {
        }
    }

    static void ring(Context c) {
        try {
            stopRing();
            Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            player.setDataSource(c.getApplicationContext(), u);
            player.setLooping(true);
            player.prepare();
            player.start();
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                if (am.getStreamVolume(AudioManager.STREAM_ALARM) < max * 0.7) {
                    am.setStreamVolume(AudioManager.STREAM_ALARM, (int) Math.ceil(max * 0.7), 0);
                }
            }
        } catch (Exception ignored) {
        }
        try {
            vib = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null && vib.hasVibrator()) {
                vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 800, 500}, 0),
                        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            }
        } catch (Exception ignored) {
        }
    }

    static void stopRing() {
        try {
            if (player != null) {
                player.stop();
                player.release();
            }
        } catch (Exception ignored) {
        }
        player = null;
        try {
            if (vib != null) vib.cancel();
        } catch (Exception ignored) {
        }
    }

    static void schedule(Context c, String id, String name, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent in = new Intent(c, ReminderReceiver.class).setAction(ACTION_ALARM).putExtra("id", id).putExtra("name", name);
        PendingIntent pi = PendingIntent.getBroadcast(c, ("alarm" + id).hashCode(), in,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent show = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
        } catch (Exception e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (km != null) km.requestDismissKeyguard(this, null);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        id = getIntent().getStringExtra("id");
        name = getIntent().getStringExtra("name");
        if (name == null) name = "Alarm";
        if (player == null) ring(this);
        build();
        next();
        tick.run();
        // If ignored for 10 minutes, stop for now and ring again in 5 minutes, so ignoring it is not a way out.
        h.postDelayed(() -> {
            stopRing();
            schedule(this, id, name, System.currentTimeMillis() + 5 * 60000L);
            NotificationManagerCompat.from(this).cancel(NID);
            finish();
        }, 10 * 60000L);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Calendar c = Calendar.getInstance();
            if (clock != null) clock.setText(String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)));
            h.postDelayed(this, 5000);
        }
    };

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Color.parseColor("#0b0b0d"));
        root.setPadding(56, 140, 56, 80);

        TextView brand = text("HABBIT STRICK  ·  ALARM", 13, "#ff8fa3");
        brand.setLetterSpacing(0.14f);
        root.addView(brand);

        clock = text("", 76, "#ffffff");
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        root.addView(clock);

        TextView nv = text(name, 24, "#ffffff");
        nv.setTypeface(Typeface.DEFAULT_BOLD);
        nv.setPadding(0, 0, 0, 50);
        root.addView(nv);

        prog = text("", 15, "#9a9aa2");
        root.addView(prog);

        qv = text("", 44, "#ffffff");
        qv.setTypeface(Typeface.DEFAULT_BOLD);
        qv.setPadding(0, 20, 0, 20);
        root.addView(qv);

        in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        in.setTextColor(Color.WHITE);
        in.setHintTextColor(Color.parseColor("#6a6a72"));
        in.setHint("Answer");
        in.setTextSize(28);
        in.setGravity(Gravity.CENTER);
        in.setOnEditorActionListener((v, a, e) -> {
            check();
            return true;
        });
        root.addView(in, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        Button ok = button("Check", "#ff4f6d", "#ffffff");
        ok.setOnClickListener(v -> check());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 150);
        lp.topMargin = 30;
        root.addView(ok, lp);

        int left = 2 - Reminders.prefs(this).getInt("snz_" + id + "_" + Reminders.ymd(Calendar.getInstance()), 0);
        snoozeBtn = button(left > 0 ? "Snooze 5 min (" + left + " left)" : "No snoozes left", "#1b1b1f", "#c9c9cf");
        snoozeBtn.setEnabled(left > 0);
        snoozeBtn.setOnClickListener(v -> snooze());
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 140);
        lp2.topMargin = 24;
        root.addView(snoozeBtn, lp2);

        setContentView(root);
    }

    private TextView text(String s, int sp, String col) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.parseColor(col));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private Button button(String s, String bg, String fg) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(Color.parseColor(fg));
        b.setBackgroundColor(Color.parseColor(bg));
        return b;
    }

    private void next() {
        int a = 12 + rnd.nextInt(78), b2 = 12 + rnd.nextInt(78);
        if (rnd.nextBoolean()) {
            answer = a + b2;
            qv.setText(a + " + " + b2);
        } else {
            int x = Math.max(a, b2), y = Math.min(a, b2);
            answer = x - y;
            qv.setText(x + " − " + y);
        }
        prog.setText("Solve " + (3 - solved) + " more to switch it off");
        in.setText("");
        in.requestFocus();
    }

    private void check() {
        String s = in.getText().toString().trim();
        int v;
        try {
            v = Integer.parseInt(s);
        } catch (Exception e) {
            return;
        }
        if (v == answer) {
            solved++;
            if (solved >= 3) {
                done();
                return;
            }
        } else {
            in.setError("Not quite, try this one");
            solved = Math.max(0, solved - 1);
        }
        next();
    }

    private void done() {
        stopRing();
        NotificationManagerCompat.from(this).cancel(NID);
        h.removeCallbacksAndMessages(null);
        if (id != null && !"test".equals(id)) Reminders.markDone(this, id, 0);
        finish();
    }

    private void snooze() {
        String k = "snz_" + id + "_" + Reminders.ymd(Calendar.getInstance());
        int used = Reminders.prefs(this).getInt(k, 0);
        if (used >= 2) return;
        Reminders.prefs(this).edit().putInt(k, used + 1).apply();
        stopRing();
        NotificationManagerCompat.from(this).cancel(NID);
        h.removeCallbacksAndMessages(null);
        schedule(this, id, name, System.currentTimeMillis() + 5 * 60000L);
        finish();
    }

    @Override
    public void onBackPressed() {
        // The alarm only stops after the sums are solved.
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == KeyEvent.KEYCODE_BACK) return true;
        return super.onKeyDown(keyCode, e);
    }

    @Override
    protected void onUserLeaveHint() {
        // Leaving the screen does not stop the alarm: bring it back.
        if (player != null) {
            h.postDelayed(() -> {
                if (player != null) {
                    try {
                        startActivity(new Intent(this, AlarmActivity.class).putExtra("id", id).putExtra("name", name)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
                    } catch (Exception ignored) {
                    }
                }
            }, 1500);
        }
        super.onUserLeaveHint();
    }
}
