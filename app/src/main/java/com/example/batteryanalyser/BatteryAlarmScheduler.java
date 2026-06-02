package com.example.batteryanalyser;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

public class BatteryAlarmScheduler {
    private static final int REQUEST_CODE = 6767; // Unique ID to manage this specific alarm

    public static void scheduleNightlyCheck(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        System.out.println(alarmManager != null);

        // Create an intent pointing explicitly to our Receiver class
        Intent intent = new Intent(context, NighttimeReminderReceiver.class);

        // Wrap it in a PendingIntent so Android can fire it while our app is closed
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE
        );

        // 9 PM
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(System.currentTimeMillis());
        calendar.set(Calendar.HOUR_OF_DAY, 21);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        // If it's already past the time today, roll the target over to tomorrow
        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        if (alarmManager != null) {
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,      // Wake up the CPU if the device is asleep
                    calendar.getTimeInMillis(),   // The target time
                    pendingIntent                 // The token Android will trigger
            );
            System.out.println("Set repeating alarm");
        }
    }
}