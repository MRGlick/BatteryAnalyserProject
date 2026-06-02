package com.example.batteryanalyser;

import static android.view.View.GONE;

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

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

public class HealthFragment extends BaseFragment {

    private boolean has_accurate_capacity = true;
    private long design_capacity = -1, current_capacity = -1;

    // UI References
    private TextView cap_mAh_text, cap_percent_text;
    private MaterialCardView calibration_text, capacity_warning, good_battery_text;
    private ProgressBar health_progress_circle;
    private TextView health_category_text;
    private TextView cycle_count_text, battery_type_text;

    public HealthFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Initialize UI References
        cap_mAh_text = view.findViewById(R.id.capacityMahText);
        cap_percent_text = view.findViewById(R.id.capacityPercentage);
        calibration_text = view.findViewById(R.id.calibrationNote);
        capacity_warning = view.findViewById(R.id.capacityWarningCard);
        good_battery_text = view.findViewById(R.id.peakPerformanceNote);
        health_progress_circle = view.findViewById(R.id.healthProgressCircle);
        health_category_text = view.findViewById(R.id.healthCategoryText);
        cycle_count_text = view.findViewById(R.id.cycleCountText);
        battery_type_text = view.findViewById(R.id.batteryTypeText);

        // 2. Run initial Logic
        design_capacity = getCapacityFromPowerProfile(requireContext());

        if (has_accurate_capacity) {
            capacity_warning.setVisibility(GONE);
        }

        // Load real-time hardware specifications from the sticky intent
        loadBatteryStats();

        // 3. Fetch current capacity
        MyUtil.getChargeCapacity((cap, is_estimate) -> {
            current_capacity = cap.longValue();

            if (isAdded() && getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (current_capacity < design_capacity) {
                        good_battery_text.setVisibility(GONE);
                    }
                    if (!is_estimate) {
                        calibration_text.setVisibility(GONE);
                    }
                    updateUI();
                });
            }
        });
    }

    private void loadBatteryStats() {
        Context context = requireContext();

        IntentFilter ifilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batteryStatus = context.registerReceiver(null, ifilter);

        if (batteryStatus != null) {

            // 1. Fetch Cycle Count (Official API 34+ Extra)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                int cycles = batteryStatus.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1);
                if (cycles > 0) {
                    cycle_count_text.setText("Cycle Count: " + cycles);
                } else {
                    calculateManualCycleCount(); // Fallback 1: OS failed to report hardware metric
                }
            } else {
                // Pre-Android 14 fallback: Try matching common OEM custom skin extras
                int cycles = batteryStatus.getIntExtra("cycle_count", -1);
                if (cycles > 0) {
                    cycle_count_text.setText("Cycle Count: " + cycles);
                } else {
                    calculateManualCycleCount(); // Fallback 2: Legacy OS version
                }
            }

            // 2. Fetch Battery Technology
            String tech = batteryStatus.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
            if (tech != null && !tech.trim().isEmpty()) {
                battery_type_text.setText("Battery Type: " + tech);
            } else {
                battery_type_text.setText("Battery Type: Unknown");
            }
        } else {
            calculateManualCycleCount(); // Fallback 3: Broadcast context was entirely null
            battery_type_text.setText("Battery Type: Unknown");
        }
    }

    /**
     * Fallback Method: Programmatically calculates battery cycle metrics
     * by aggregating continuous percentage drops within history collections.
     */
    private void calculateManualCycleCount() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String uid = auth.getUid();

        if (uid == null) {
            cycle_count_text.setText("Cycle Count: N/A (Signed Out)");
            return;
        }

        cycle_count_text.setText("Cycle Count: Calculating...");

        db.collection("users")
                .document(uid)
                .collection("batteryLogs")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (!isAdded() || getActivity() == null) return;

                    List<DocumentSnapshot> logs = queryDocumentSnapshots.getDocuments();
                    if (logs.isEmpty()) {
                        cycle_count_text.setText("Cycle Count: 0 (No log history)");
                        return;
                    }

                    int accumulatedDischarge = 0;
                    Integer lastKnownPercentage = null;

                    for (DocumentSnapshot doc : logs) {
                        Long percentageObj = doc.getLong("percentage");
                        if (percentageObj == null) continue;

                        int currentPercentage = percentageObj.intValue();

                        // Accumulate absolute capacity drops
                        if (lastKnownPercentage != null && currentPercentage < lastKnownPercentage) {
                            accumulatedDischarge += (lastKnownPercentage - currentPercentage);
                        }
                        lastKnownPercentage = currentPercentage;
                    }

                    // A complete cycle equals 100% combined structural capacity drain
                    int calculatedCycles = accumulatedDischarge / 100;

                    cycle_count_text.setText("Cycle Count: ~" + calculatedCycles);
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        cycle_count_text.setText("Cycle Count: N/A (Load Failed)");
                    }
                });
    }

    private long getCapacityFromPowerProfile(Context context) {
        final long FALLBACK_CAPACITY = 5_000_000;
        has_accurate_capacity = true;

        try {
            String powerProfileClass = "com.android.internal.os.PowerProfile";
            Class<?> clazz = Class.forName(powerProfileClass);
            Constructor<?> constructor = clazz.getConstructor(Context.class);
            Object mPowerProfile = constructor.newInstance(context);

            try {
                Method getAveragePower = clazz.getMethod("getAveragePower", String.class);
                Double res = (Double) getAveragePower.invoke(mPowerProfile, "battery.capacity");
                if (res == null || res == 0 || res == 1000) throw new RuntimeException();
                return res.longValue() * 1000;
            } catch (Exception e) {
                Method getBatteryCapacity = clazz.getMethod("getBatteryCapacity");
                Double res = (Double) getBatteryCapacity.invoke(mPowerProfile);
                if (res == null || res == 0 || res == 1000) throw new RuntimeException();
                return res.longValue() * 1000;
            }
        } catch (Exception e) {
            has_accurate_capacity = false;
            return FALLBACK_CAPACITY;
        }
    }

    @Override
    protected void updateUI() {
        if (cap_mAh_text != null && cap_percent_text != null && current_capacity != -1) {
            cap_mAh_text.setText(current_capacity / 1000 + " mAh / " + design_capacity / 1000 + " mAh");

            double percent = (current_capacity / (double) design_capacity) * 100.0;
            cap_percent_text.setText(String.format("%.1f%%", percent));

            if (health_progress_circle != null) {
                health_progress_circle.setProgress((int) percent);
            }

            if (health_category_text != null) {
                if (percent >= 90.0) {
                    health_category_text.setText("GREAT");
                    health_category_text.setTextColor(Color.parseColor("#22C55E"));
                } else if (percent >= 80.0) {
                    health_category_text.setText("GOOD");
                    health_category_text.setTextColor(Color.parseColor("#3B82F6"));
                } else if (percent >= 70.0) {
                    health_category_text.setText("OK");
                    health_category_text.setTextColor(Color.parseColor("#FACC15"));
                } else {
                    health_category_text.setText("POOR");
                    health_category_text.setTextColor(Color.parseColor("#F87171"));
                }
            }
        }
    }
}