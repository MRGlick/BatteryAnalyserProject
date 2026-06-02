package com.example.batteryanalyser;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.BarLineChartBase;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HistoryFragment extends Fragment {

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private LineChart todayLineChart; // Changed type to LineChart
    private BarChart weekBarChart;
    private BarChart monthLineChart;

    private TextView mostIntensiveText;
    private TextView leastIntensiveText;
    private TextView sampleSizeWarning;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        todayLineChart = view.findViewById(R.id.todayLineChart); // Points to updated XML id
        weekBarChart = view.findViewById(R.id.weekBarChart);
        monthLineChart = view.findViewById(R.id.monthLineChart);
        mostIntensiveText = view.findViewById(R.id.mostIntensiveText);
        leastIntensiveText = view.findViewById(R.id.leastIntensiveText);
        sampleSizeWarning = view.findViewById(R.id.sampleSizeWarning);

        // Safe shared style logic execution
        styleChartCommon(todayLineChart);
        styleChartCommon(weekBarChart);
        styleChartCommon(monthLineChart);

        fetchBatteryData();
    }

    private void fetchBatteryData() {
        String uid = auth.getUid();
        if (uid == null) return;

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -30);

        db.collection("users")
                .document(uid)
                .collection("batteryLogs")
                .whereGreaterThan("timestamp", cal.getTime())
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<DocumentSnapshot> logs = queryDocumentSnapshots.getDocuments();
                    if (logs.isEmpty()) return;

                    sampleSizeWarning.setVisibility(logs.size() < 10 ? View.VISIBLE : View.GONE);

                    populateTodayChart(logs);
                    populateWeeklyAndInsights(logs);
                    populateDailyDrainMonthlyChart(logs);
                });
    }

    /**
     * Component 1: Today's Usage (Sleek Line Chart Format)
     */
    private void populateTodayChart(List<DocumentSnapshot> logs) {
        List<Entry> entries = new ArrayList<>(); // Converted to base Entry objects
        long now = System.currentTimeMillis();
        long twentyFourHoursAgo = now - (24L * 60 * 60 * 1000);

        for (DocumentSnapshot doc : logs) {
            Date date = doc.getDate("timestamp");
            Long levelObj = doc.getLong("percentage");
            if (date == null || levelObj == null) continue;

            long time = date.getTime();
            if (time >= twentyFourHoursAgo) {
                float hoursSinceStart = (float) (time - twentyFourHoursAgo) / (1000f * 60f * 60f);
                entries.add(new Entry(hoursSinceStart, levelObj.floatValue()));
            }
        }

        LineDataSet dataSet = new LineDataSet(entries, "Battery Percentage");
        dataSet.setColor(Color.parseColor("#38BDF8"));
        dataSet.setLineWidth(2.5f);
        dataSet.setDrawCircles(false);
        dataSet.setDrawValues(false);

        // Add smooth curve and elegant bottom shadow fill
        dataSet.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(Color.parseColor("#38BDF8"));
        dataSet.setFillAlpha(25);

        LineData lineData = new LineData(dataSet);
        todayLineChart.setData(lineData);

        XAxis xAxis = todayLineChart.getXAxis();
        xAxis.setAxisMinimum(0f);
        xAxis.setAxisMaximum(24f);
        xAxis.setLabelCount(5, true);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int hoursAgo = 24 - (int) value;
                if (hoursAgo == 0) return "Now";
                return "-" + hoursAgo + "h";
            }
        });

        YAxis yAxisLeft = todayLineChart.getAxisLeft();
        yAxisLeft.setAxisMinimum(0f);
        yAxisLeft.setAxisMaximum(100f);

        todayLineChart.invalidate();
    }

    /**
     * Component 2 & 3: Weekly Chart & Efficiency Text Insights
     */
    private void populateWeeklyAndInsights(List<DocumentSnapshot> logs) {
        String[] daysOfWeek = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        Map<Integer, List<Integer>> dayLevels = new HashMap<>();
        for (int i = 0; i < 7; i++) dayLevels.put(i, new ArrayList<>());

        Calendar cal = Calendar.getInstance();
        long sevenDaysAgo = System.currentTimeMillis() - (7L * 24 * 60 * 60 * 1000);

        for (DocumentSnapshot doc : logs) {
            Date date = doc.getDate("timestamp");
            Long percentage = doc.getLong("percentage");
            if (date == null || percentage == null) continue;

            if (date.getTime() >= sevenDaysAgo) {
                cal.setTime(date);
                int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1;
                dayLevels.get(dayOfWeek).add(percentage.intValue());
            }
        }

        List<BarEntry> entries = new ArrayList<>();
        int maxDrain = -1, minDrain = Integer.MAX_VALUE;
        String intensiveDay = "N/A", efficientDay = "N/A";

        cal.setTime(new Date());
        int currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1;

        for (int i = 0; i < 7; i++) {
            int chronologicalDayIndex = (currentDayOfWeek - 6 + i + 7) % 7;

            List<Integer> levels = dayLevels.get(chronologicalDayIndex);
            int drain = 0;
            if (levels != null && levels.size() > 1) {
                drain = Collections.max(levels) - Collections.min(levels);
            }

            entries.add(new BarEntry(i, drain));

            if (drain > maxDrain && drain > 0) {
                maxDrain = drain;
                intensiveDay = daysOfWeek[chronologicalDayIndex];
            }
            if (drain < minDrain && drain > 0) {
                minDrain = drain;
                efficientDay = daysOfWeek[chronologicalDayIndex];
            }
        }

        mostIntensiveText.setText(String.format("Most Intensive: %s (-%d%%)", intensiveDay, maxDrain == -1 ? 0 : maxDrain));
        leastIntensiveText.setText(String.format("Least Intensive: %s (-%d%%)", efficientDay, minDrain == Integer.MAX_VALUE ? 0 : minDrain));

        BarDataSet dataSet = new BarDataSet(entries, "Total Daily Use");
        dataSet.setColor(Color.parseColor("#F59E0B"));
        dataSet.setValueTextColor(Color.parseColor("#CBD5E1"));
        dataSet.setValueTextSize(10f);
        dataSet.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return value > 0 ? (int) value + "%" : "";
            }
        });

        BarData barData = new BarData(dataSet);
        weekBarChart.setData(barData);

        XAxis xAxis = weekBarChart.getXAxis();
        xAxis.setLabelCount(7);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int index = (int) value;
                if (index >= 0 && index < 7) {
                    int chronologicalDayIndex = (currentDayOfWeek - 6 + index + 7) % 7;
                    return daysOfWeek[chronologicalDayIndex];
                }
                return "";
            }
        });

        weekBarChart.invalidate();
    }

    /**
     * Component 4: 30-Day Daily Drain Bar Graph
     */
    private void populateDailyDrainMonthlyChart(List<DocumentSnapshot> logs) {
        List<BarEntry> entries = new ArrayList<>();
        long now = System.currentTimeMillis();
        long thirtyDaysAgo = now - (30L * 24 * 60 * 60 * 1000);

        Map<Integer, List<Integer>> dailyBuckets = new HashMap<>();
        for (int i = 0; i < 30; i++) {
            dailyBuckets.put(i, new ArrayList<>());
        }

        for (DocumentSnapshot doc : logs) {
            Date date = doc.getDate("timestamp");
            Long percentage = doc.getLong("percentage");
            if (date == null || percentage == null) continue;

            long time = date.getTime();
            if (time >= thirtyDaysAgo) {
                int dayIndex = (int) ((time - thirtyDaysAgo) / (1000L * 60 * 60 * 24));
                if (dayIndex >= 0 && dayIndex < 30) {
                    dailyBuckets.get(dayIndex).add(percentage.intValue());
                }
            }
        }

        for (int i = 0; i < 30; i++) {
            List<Integer> levels = dailyBuckets.get(i);
            int dailyDrain = 0;

            if (levels != null && levels.size() > 1) {
                dailyDrain = Collections.max(levels) - Collections.min(levels);
            }
            entries.add(new BarEntry(i, dailyDrain));
        }

        BarDataSet dataSet = new BarDataSet(entries, "Daily Battery Drain");
        dataSet.setColor(Color.parseColor("#22C55E"));
        dataSet.setDrawValues(false);

        BarData barData = new BarData(dataSet);
        barData.setBarWidth(0.6f);
        monthLineChart.setData(barData);

        XAxis xAxis = monthLineChart.getXAxis();
        xAxis.setAxisMinimum(-0.5f);
        xAxis.setAxisMaximum(29.5f);
        xAxis.setLabelCount(4, true);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int daysAgo = 29 - (int) value;
                if (daysAgo <= 0) return "Today";
                return daysAgo + "d ago";
            }
        });

        monthLineChart.invalidate();
    }

    /**
     * Re-architected base styling helper accepting BarLineChartBase.
     * Prevents ClassCastException bugs when processing LineCharts and BarCharts concurrently.
     */
    private void styleChartCommon(BarLineChartBase<?> chart) {
        chart.getDescription().setEnabled(false);
        chart.getLegend().setTextColor(Color.parseColor("#94A3B8"));
        chart.getLegend().setTextSize(11f);
        chart.setBackgroundColor(Color.parseColor("#1E293B"));
        chart.setExtraOffsets(12, 12, 12, 12);

        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setTextColor(Color.parseColor("#94A3B8"));
        xAxis.setTextSize(10f);
        xAxis.setDrawGridLines(false);
        xAxis.setYOffset(8f);

        YAxis yAxisLeft = chart.getAxisLeft();
        chart.getAxisRight().setEnabled(false);

        yAxisLeft.setTextColor(Color.parseColor("#94A3B8"));
        yAxisLeft.setTextSize(10f);
        yAxisLeft.setGridColor(Color.parseColor("#334155"));
        yAxisLeft.setDrawAxisLine(false);
        yAxisLeft.setXOffset(8f);

        yAxisLeft.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return (int) value + "%";
            }
        });
    }
}