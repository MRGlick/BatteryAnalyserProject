package com.example.batteryanalyser;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public abstract class BaseFragment extends Fragment {

    private long interval_ms = 1000;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable updater = new Runnable() {
        @Override
        public void run() {
            // Run data update
            update();

            // Fragments run on the Main Thread by default,
            // but we check if the fragment is still attached before updating UI
            if (isAdded() && getActivity() != null) {
                updateUI();
                handler.postDelayed(this, interval_ms);
            }
        }
    };

    /**
     * Override this for background/data logic
     */
    protected void update() {
    }

    /**
     * Override this for UI updates
     */
    protected void updateUI() {
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Start the loop when the view is created
        handler.post(updater);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // CRITICAL: Stop the handler when the view is destroyed
        // to prevent memory leaks and battery drain.
        handler.removeCallbacks(updater);
    }

    protected void setUpdateInterval(long interval) {
        this.interval_ms = interval;
    }
}