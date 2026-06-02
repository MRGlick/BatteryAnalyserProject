package com.example.batteryanalyser;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.util.Patterns;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class MyUtil {

    public static final String DEVICE_NAME = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL;
    public static boolean isValidName(@NonNull String s) {
        return s.matches("[a-zA-Z0-9_ ]*");
    }
    public static void checkNameValidity(@NonNull String name) throws Exception {
        if (name.isBlank()) {
            throw new Exception("Name is blank!");
        }
        int NAME_MAX_LENGTH = 20;
        if (name.length() > NAME_MAX_LENGTH) {
            throw new Exception("Name is too long! Maximum allowed name length is " + NAME_MAX_LENGTH);
        }
        if (!isValidName(name)) {
            throw new Exception("Name has disallowed characters! Only letters, numbers, '_' and space are allowed.");
        }
    }

    public static void checkEmailValidity(String email) throws Exception {
        if (email.isBlank()) {
            throw new Exception("Email is blank!");
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            throw new Exception("Email '" + email + "' is invalid!");
        }
    }

    public static void checkPasswordValidity(String password) throws Exception {
        if (password.isBlank()) {
            throw new Exception("Password is blank!");
        }
        int PASSWORD_MAX_LENGTH = 20;
        int PASSWORD_MIN_LENGTH = 8;

        if (password.length() > PASSWORD_MAX_LENGTH) {
            throw new Exception("Password is too long! Maximum allowed password length is " + PASSWORD_MAX_LENGTH);
        }

        if (password.length() < PASSWORD_MIN_LENGTH) {
            throw new Exception("Password is too short! Minimum allowed password length is " + PASSWORD_MIN_LENGTH);
        }
    }

    // to avoid "this function always returns" errors when 'disabling' functions in debugging
    public static boolean almostAlwaysTrue() {
        return Math.random() != 0.9595;
    }

    public static void getChargeCapacity(BiConsumer<Double, Boolean> callback) {

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        FirebaseAuth auth = FirebaseAuth.getInstance();

        db.collection("users")
                .document(auth.getUid())
                .collection("batteryLogs")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    // First approach, check if we have a high-percentage snapshot to get the charge counter from

                    double best_result = -1;
                    double highest_percentage = -1;

                    for (DocumentSnapshot doc : querySnapshot) {
                        Long charge_counter = doc.getLong("chargeCounter");
                        Long percentage = doc.getLong("percentage");
                        if (charge_counter != null && percentage != null && percentage > highest_percentage) {
                            best_result = charge_counter;
                            highest_percentage = percentage;
                        }
                    }

                    if (highest_percentage > 95) {
                        System.out.println("Returning best charge cap");
                        callback.accept(best_result, false);
                        return;
                    }

                    if (querySnapshot.size() < 2) {
                        System.out.println("Returning default cap.");
                        callback.accept(5_000_000.0, true); // we did what we could...
                        return;
                    }

                    // Second approach, we train a model on the percentage (near 50%) and try to predict the charge counter.
                    // Then we take the coefficient of the model since that accurately represents how many uAh are in 1%,
                    // which we then multiply by 100 to get a good approximation of the charge capacity
                    LinearRegressor model = new LinearRegressor(0.001);

                    for (DocumentSnapshot doc : querySnapshot) {
                        Long charge_counter = doc.getLong("chargeCounter");
                        Long battery_percentage = doc.getLong("percentage");

                        if (charge_counter == null || battery_percentage == null) {
                            System.out.println("Returning default cap.");
                            callback.accept(5_000_000.0, true); // we did what we could...
                            return;
                        }
                        if (battery_percentage < 20 || battery_percentage > 80) continue;

                        model.addData(new BatteryFragment.A[]{new BatteryFragment.A(charge_counter, battery_percentage)});
                    }

                    System.out.println("Query snapshot size: " + querySnapshot.size());

                    model.train("charge_counter");

                    double coeff = model.getCoeffs().get("percentage");

                    System.out.println("Returning cap estimate.");
                    callback.accept(coeff * 100, true);
                });

    }

    public static int getBatteryPercentage(Context ctx) {

        if (ctx == null) return 0;

        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);

        Intent batteryStatus = ctx.registerReceiver(null, filter);

        if (batteryStatus == null) return 0;

        int current_battery = batteryStatus.getIntExtra("level", -1);
        int max_battery = batteryStatus.getIntExtra("scale", -1);

        if (max_battery == 0) return -1;

        return (int)(((double)current_battery / max_battery) * 100);
    }

    public static boolean isCharging(Context ctx) {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        if (ctx == null) return false;
        Intent batteryStatus = ctx.registerReceiver(null, filter);

        if (batteryStatus == null) return false;

        int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);

        return status == BatteryManager.BATTERY_STATUS_CHARGING;
    }


}
