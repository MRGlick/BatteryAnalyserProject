package com.example.batteryanalyser;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;

public class BatteryReceiver extends BroadcastReceiver {

    private int lastLoggedLevel = -1;

    @Override
    public void onReceive(Context context, Intent intent) {

        BatteryManager battery_manager = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);


        // log the current battery
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);

        if (level == -1 || level == lastLoggedLevel) {
            // this isn't worth the user's sweet compute
            return;
        }

        lastLoggedLevel = level;

        int cap = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);

        if (cap == -1) return;

        int battery_percentage = (int)(((double)level / cap) * 100);

        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean is_charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL;

        int raw_temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        double temp_celsius = raw_temp / 10.0;

        // voltage in mV (10^-3 V)
        int voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);

        int charge_counter = battery_manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);

        int health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);

        BatteryLog log = new BatteryLog(
                battery_percentage,
                voltage,
                health,
                charge_counter,
                is_charging,
                temp_celsius,
                new Date(),
                MyUtil.DEVICE_NAME
        );

        saveLogToDatabase(log);
    }

    private void saveLogToDatabase(BatteryLog log) {

        FirebaseAuth auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {
            Log.e(BatteryReceiver.class.getName(), "Tried saving battery, but you aren't logged in!");
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String uid = auth.getUid();

        db.collection("users").document(uid).collection("batteryLogs").add(log);
    }
}
