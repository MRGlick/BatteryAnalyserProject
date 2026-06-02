package com.example.batteryanalyser;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.transition.MaterialSharedAxis;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 1. Runtime check for Exact Alarm permission on Android 12+ (API 31+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                System.out.println("Exact Alarm permission missing. Redirecting user to Settings...");

                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                intent.setData(Uri.fromParts("package", getPackageName(), null));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            }
        }

        // 2. Initialize the automated loop
        BatteryAlarmScheduler.scheduleNightlyCheck(this);

        // 3. Set up Logout Floating Action Button
        ExtendedFloatingActionButton fabLogout = findViewById(R.id.fab_logout);
        fabLogout.setOnClickListener(v -> {
            Toast.makeText(MainActivity.this, "Logging out...", Toast.LENGTH_SHORT).show();

            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(MainActivity.this, Login.class));
            finish();
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);

        // Set the default fragment when the app first opens
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new BatteryFragment())
                    .commit();
        }

        System.out.println("Set the default fragment.");

        // Set up the listener for nav bar clicks
        bottomNav.setOnItemSelectedListener(item -> {
            Fragment selectedFragment = null;
            int itemId = item.getItemId();

            if (itemId == R.id.navigation_battery) {
                selectedFragment = new BatteryFragment();
            } else if (itemId == R.id.navigation_health) {
                selectedFragment = new HealthFragment();
            } else if (itemId == R.id.navigation_history) {
                selectedFragment = new HistoryFragment();
            }

            if (selectedFragment != null) {
                loadFragment(selectedFragment);
                return true;
            }
            return false;
        });

        System.out.println("Set item selected listener. ");
    }

    private void loadFragment(Fragment fragment) {
        MaterialSharedAxis enterTransition = new MaterialSharedAxis(MaterialSharedAxis.X, true);
        MaterialSharedAxis exitTransition = new MaterialSharedAxis(MaterialSharedAxis.X, false);

        fragment.setEnterTransition(enterTransition);

        Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (currentFragment != null) {
            currentFragment.setExitTransition(exitTransition);
        }

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }
}