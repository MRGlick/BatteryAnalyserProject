package com.example.batteryanalyser;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;

import com.google.android.gms.tasks.Task;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Calendar;
import java.util.Date;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Random;
import java.util.function.Consumer;

public class BatteryFragment extends BaseFragment {

    private FirebaseFirestore db = FirebaseFirestore.getInstance();
    private FirebaseAuth auth = FirebaseAuth.getInstance();

    private TextView avg_current_tv;
    private TextView voltage_tv;
    private TextView temp_tv;
    private TextView percent_text;
    private TextView time_text;
    private ProgressBar progress_bar;
    private TextView current_tv;
    private TextView expected_charge_rate_tv;
    private Queue<Integer> current_values;

    private boolean charging_detector = false;
    private int TIME_PREDICTION_COUNTER_MAX = 10;
    private int time_prediction_counter = 0;

    // Track state variations to monitor real-time adjustments
    private int lastKnownPercentage = -1;
    private int lastKnownPluggedState = -1;

    // Hardware State Broadcast Receiver
    private final BroadcastReceiver batteryStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int currentPercent = (int) ((level / (float) scale) * 100);
                int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);

                boolean stateChanged = false;

                // 1. Check if percentage value has physically dropped or raised
                if (lastKnownPercentage != -1 && currentPercent != lastKnownPercentage) {
                    stateChanged = true;
                }

                // 2. Check if power source attachment profile changed (AC, USB, Wireless, Unplugged)
                if (lastKnownPluggedState != -1 && plugged != lastKnownPluggedState) {
                    stateChanged = true;
                }

                // Sync internal references
                lastKnownPercentage = currentPercent;
                lastKnownPluggedState = plugged;

                // Force layout logic processing immediately on updates
                if (stateChanged) {
                    forceTimePredictionUpdate();
                    updateUI();
                }
            }
        }
    };

    public BatteryFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_battery, container, false);
    }

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (view == null) System.out.println("View is null.");
        if (view.findViewById(R.id.main) == null) System.out.println("R.id.main wasn't found (is null).");

        ViewCompat.setOnApplyWindowInsetsListener(view.getRootView(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
        startBatteryService();

        if (getActivity() != null) {
            DynamicColors.applyToActivityIfAvailable(getActivity());
        }

        current_values = new LinkedList<>();

        avg_current_tv = view.findViewById(R.id.avgCurrentText);
        voltage_tv = view.findViewById(R.id.voltageText);
        temp_tv = view.findViewById(R.id.tempTextView);
        percent_text = view.findViewById(R.id.batteryPercent);
        time_text = view.findViewById(R.id.batteryTimeText);
        progress_bar = view.findViewById(R.id.batteryProgressBar);
        current_tv = view.findViewById(R.id.currentText);
        expected_charge_rate_tv = view.findViewById(R.id.expectedChargeRateText);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getContext() != null) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            getContext().registerReceiver(batteryStateReceiver, filter);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (getContext() != null) {
            getContext().unregisterReceiver(batteryStateReceiver);
        }
    }

    @Override
    protected void update() {
        super.update();

        final int CURRENT_QUEUE_SIZE = 10;

        if (current_values != null) {
            if (charging_detector != MyUtil.isCharging(getContext())) {
                while (!current_values.isEmpty()) current_values.poll();
                charging_detector = MyUtil.isCharging(getContext());
            }

            current_values.add(getSanitizedAvgCurrent());
            if (current_values.size() > CURRENT_QUEUE_SIZE) {
                current_values.poll();
            }
        }
    }

    @Override
    protected void updateUI() {
        int battery_percentage = MyUtil.getBatteryPercentage(getContext());
        Context ctx = getContext();
        if (ctx == null) return;

        final int START_DELAY = 0;
        final int DURATION = 250;

        BatteryManager battery_manager = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);

        int current_now = getSanitizedCurrent();
        int current_avg = getSanitizedAvgCurrent();

        if (!MyUtil.isCharging(getContext())) {
            current_now *= -1;
            current_avg *= -1;
        }

        current_tv.setText("Current: " + current_now / 1_000_000.0 + "A");
        avg_current_tv.setText("Avg. Current: " + current_avg / 1_000_000.0 + "A");

        IntentFilter i_filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent battery_status = ctx.registerReceiver(null, i_filter);

        int voltage = battery_status.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
        voltage_tv.setText("Voltage: " + voltage + "mV");

        // Fetch and style temperature metrics dynamically
        float temp_c = battery_status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) / 10.0f;
        temp_tv.setText("Temperature: " + temp_c + "°C");

        if (temp_c >= 45.0f) {
            temp_tv.setTextColor(Color.parseColor("#F87171")); // Danger / Hot (Red)
        } else if (temp_c >= 37.0f) {
            temp_tv.setTextColor(Color.parseColor("#FB923C")); // Warning / Warm (Orange)
        } else if (temp_c <= 15.0f && temp_c > -50.0f) {
            temp_tv.setTextColor(Color.parseColor("#38BDF8")); // Cold / Ambient Blue (-50 filter catches missing sensor logs)
        } else {
            temp_tv.setTextColor(Color.parseColor("#CBD5E1")); // Normal / Balanced (Default theme slate grey)
        }

        ObjectAnimator a = ObjectAnimator.ofInt(progress_bar, "progress", progress_bar.getProgress(), battery_percentage)
                .setDuration(DURATION);

        a.setStartDelay(START_DELAY);

        a.addUpdateListener((updated_anim) -> {
            percent_text.setText(((int)updated_anim.getAnimatedValue()) + "%");
        });

        a.start();

        // Time predictions evaluation
        if (time_prediction_counter <= 0) {
            time_prediction_counter = TIME_PREDICTION_COUNTER_MAX;
            if (MyUtil.isCharging(getContext())) {
                estimateChargeTimeRemaining(t -> {
                    long t_mili =(long)(t * 60 * 60 * 1000);

                    String output = "Charging: " + getTimeString(t_mili) + " to full charge";
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            time_text.setText(output);
                            double rate = (100 - MyUtil.getBatteryPercentage(getContext())) / (t);
                            expected_charge_rate_tv.setText("Charge rate: " + (double) Math.round(rate * 10) / 10 + "% per hour");
                        });
                    }
                });
            } else {
                double t = estimateTimeRemaining();
                long t_mili = (long)(t * 60 * 60 * 1000);

                time_text.setText(getTimeString(t_mili) + " remaining");

                double rate = MyUtil.getBatteryPercentage(getContext()) / (t);
                expected_charge_rate_tv.setText("Discharge rate: " + (double)Math.round(rate * 10) / 10 + "% per hour");
            }
        } else {
            time_prediction_counter -= 1;
        }
    }

    private void startServiceVersionProof(Intent i) {
        if (getContext() != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getContext().startForegroundService(i);
            } else {
                getContext().startService(i);
            }
        }
    }

    private void startBatteryService() {
        if (getContext() != null) {
            Intent i = new Intent(getContext(), BatteryService.class);
            startServiceVersionProof(i);
        }
    }

    private DataPoint[] getDummyLogs() {
        DataPoint[] dps = new DataPoint[24];
        for (int i = 0; i < 24; i++) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, i);
            long time = c.getTime().getTime();
            int rand = (new Random()).nextInt() % 4;
            DataPoint dp = new DataPoint(time, 100.0 - 20 * Math.sqrt(i) - rand);
            dps[i] = dp;
        }
        return dps;
    }

    private Task<QuerySnapshot> get24HBatteryLogs() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.HOUR_OF_DAY, -24);

        String uid = auth.getUid();
        if (uid == null) throw new RuntimeException("Null User-ID!");

        return db.collection("users")
                .document(uid)
                .collection("batteryLogs")
                .whereGreaterThan("timestamp", cal.getTime())
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get();
    }

    static class DataPoint {
        public double time_hours, percentage;
        public long time;
        public DataPoint(long time, double percentage) {
            this.time = time;
            this.time_hours = ((double)time / 1000) / 3600;
            this.percentage = percentage;
        }

        public DataPoint(QueryDocumentSnapshot doc) {
            this(doc.getDate("timestamp").getTime(), (double)doc.getLong("percentage"));
        }

        @Override
        public String toString() {
            return "Datapoint[ time=" + new Date(this.time) + "h, percent=" + percentage + "%]";
        }
    }

    public Long getChargeCounter() {
        Context ctx = getContext();
        if (ctx == null) return null;
        BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);

        long value = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);

        if (value == Long.MIN_VALUE) {
            return null;
        }

        if (isEmulator()) {
            return estimateChargeCounter();
        }

        return value;
    }

    public int getSanitizedCurrent() {
        Context ctx = getContext();
        if (ctx == null) return 0;
        BatteryManager battery_manager = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
        int current = Math.abs(battery_manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW));
        Long charge_counter = getChargeCounter();
        if (charge_counter == null) {
            charge_counter = estimateChargeCounter();
            System.out.println("Charge counter estimate: " + charge_counter / 1000 + "mAh");
        }
        if (current == 0) return 0;

        double h = (double)charge_counter / Math.abs(current);

        if (h < 100) return current;
        else if (h < 100_000) return current * 1000;
        else if (h < 100_000_000) return current * 1_000_000;
        else throw new RuntimeException("Garbage value received for current avg or charge counter: " + h);
    }

    public int getSanitizedAvgCurrent() {
        Context ctx = getContext();
        if (ctx == null) return 0;
        BatteryManager battery_manager = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
        int current_avg = Math.abs(battery_manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE));
        Long charge_counter = getChargeCounter();
        if (charge_counter == null) charge_counter = estimateChargeCounter();
        if (current_avg == 0) return 0;

        double h = (double)charge_counter / Math.abs(current_avg);

        if (h < 100) return current_avg;
        else if (h < 100_000) return current_avg * 1000;
        else if (h < 100_000_000) return current_avg * 1_000_000;
        else throw new RuntimeException("Garbage value received for current avg or charge counter.");
    }

    public int getSanitizedSmoothedCurrent() {
        if (current_values.isEmpty()) return 0;
        return current_values.stream().reduce(Integer::sum).get() / current_values.size();
    }

    public long estimateChargeCounter() {
        final long CAP = 5_000_000;
        return (long)(CAP * MyUtil.getBatteryPercentage(getContext()) / 100.0);
    }

    private double estimateTimeRemaining() {
        if (MyUtil.isCharging(getContext()))
            return Double.POSITIVE_INFINITY;

        Long charge_counter = getChargeCounter();
        if (charge_counter == null) charge_counter = estimateChargeCounter();

        return (double)charge_counter / getSanitizedSmoothedCurrent();
    }

    static class A {
        public Long charge_counter, percentage;

        public A(Long charge_counter, Long percentage) {
            this.charge_counter = charge_counter;
            this.percentage = percentage;
        }
    }

    private void estimateChargeTimeRemaining(Consumer<Double> callback) {
        MyUtil.getChargeCapacity((cap, estimate) -> {
            if (!MyUtil.isCharging(getContext())) {
                callback.accept(Double.POSITIVE_INFINITY);
                return;
            }

            Long charge_counter = getChargeCounter();
            if (charge_counter == null) charge_counter = estimateChargeCounter();

            double time_hours = (cap - charge_counter) / getSanitizedSmoothedCurrent();
            callback.accept(time_hours);
        });
    }

    private String getTimeString(long time_mili) {
        String res = "";

        long seconds = time_mili / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;

        if (hours > 0) {
            res += hours + "h ";
            minutes = minutes % 60;
        }
        if (minutes > 0) res += minutes + "m ";

        if (res.isEmpty()) res = " < 1 minute";

        return res;
    }

    public boolean isEmulator() {
        Context ctx = getContext();
        if (ctx == null) return false;
        BatteryManager battery_manager = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
        int charge_counter = battery_manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);

        return charge_counter == 10_000;
    }

    private void forceTimePredictionUpdate() {
        time_prediction_counter = 0;
    }
}