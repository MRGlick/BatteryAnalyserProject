package com.example.batteryanalyser;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.firebase.auth.FirebaseAuth;

import java.util.Random;
import java.util.random.RandomGenerator;

public class BatteryService extends Service {

    private final BatteryReceiver receiver = new BatteryReceiver();
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.NotificationChannel channel = new android.app.NotificationChannel(
                    "BatteryLogChannel",
                    "Battery Monitoring",
                    android.app.NotificationManager.IMPORTANCE_LOW
            );
            android.app.NotificationManager manager = getSystemService(android.app.NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        // Start listening

        Notification notification = new NotificationCompat.Builder(this, "BatteryLogChannel")
                .setContentTitle("Battery Logger Active")
                .setContentText("We're keeping track of your battery for you!")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW) // Keeps it out of the user's face
                .build();


        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, notification);
        }

        if (FirebaseAuth.getInstance().getCurrentUser() != null)
            registerReceiver(receiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        System.out.println("Finished onStartCommand.");
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(receiver);
        } catch (Exception e) {
            // good, its already unregistered
        }

    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
