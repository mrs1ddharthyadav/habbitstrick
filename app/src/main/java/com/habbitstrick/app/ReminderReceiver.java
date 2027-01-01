package com.habbitstrick.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (action == null) return;
        String id = intent.getStringExtra("id");
        if (AlarmActivity.ACTION_ALARM.equals(action)) {
            String nm = intent.getStringExtra("name");
            AlarmActivity.start(context, id, nm == null ? "Alarm" : nm);
            return;
        }
        if (Reminders.ACTION_SNOOZE.equals(action)) {
            Reminders.snooze(context, id, intent.getIntExtra("nid", 0));
        } else if (Reminders.ACTION_ONCE.equals(action)) {
            Reminders.maybeNotify(context, id, false);
        } else if (Reminders.ACTION_DONE.equals(action)) {
            Reminders.markDone(context, id, intent.getIntExtra("nid", 0));
        } else if (Reminders.ACTION_REMIND.equals(action)) {
            String time = intent.getStringExtra("time");
            if (time != null) Reminders.fire(context, id, time);
            else Reminders.maybeNotify(context, id, true);
            if (id != null && time != null && Reminders.stillScheduled(context, id, time)) {
                Reminders.scheduleOne(context, null, id, time);
            }
            ReminderService.start(context);
        }
    }
}
