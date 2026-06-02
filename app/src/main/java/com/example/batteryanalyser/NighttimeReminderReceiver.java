package com.example.batteryanalyser;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

public class NighttimeReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "NIGHTTIME_REMINDER_RECEIVER";

    @Override
    public void onReceive(Context context, Intent intent) {

        boolean is_charging = MyUtil.isCharging(context);

        int percentage = MyUtil.getBatteryPercentage(context);
        sendWarningNotification(context, percentage);

        if (!is_charging && percentage < 60) {
            sendWarningNotification(context, percentage);
        }

        BatteryAlarmScheduler.scheduleNightlyCheck(context);
    }

    public static void sendWarningNotification(Context context, int currentPercentage) {
        createNotificationChannel(context);

        // Build the notification appearance and behavior
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging) // System icon for charging/battery
                .setContentTitle("Charge your phone!")
                .setContentText("Your phone is unplugged and at " + currentPercentage + "%. Plug it in before bed!")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);

        // Android 13+ requires checking the POST_NOTIFICATIONS permission at runtime
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            notificationManager.notify(2002, builder.build());
        }
    }

    private static void createNotificationChannel(Context context) {
        // Notification channels are mandatory starting from Android 8.0 (API 26)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Nightly Reminders",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Alerts you if your phone isn't charging before bed.");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}