package com.example.batteryanalyser;

import android.os.BatteryManager;

import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.Date;

public class BatteryLog {



    private int voltage_mA, percentage, health, charge_counter;
    private boolean is_charging;
    private double temp_celsius;
    private Date timestamp;
    private String device_name;


    public BatteryLog() {
        this.voltage_mA = -1;
        this.percentage = -1;
        this.health = -1;
        this.charge_counter = -1;
        this.is_charging = false;
        this.temp_celsius = -1;
        this.timestamp = new Date(0);
        this.device_name = "";
    }

    public BatteryLog(int p, int v, int h, int cc, boolean c, double temp, Date time, String devname) {
        this.voltage_mA = v;
        this.percentage = p;
        this.health = h;
        this.charge_counter = cc;
        this.is_charging = c;
        this.temp_celsius = temp;
        this.timestamp = time;
        this.device_name = devname;
    }

    public BatteryLog(QueryDocumentSnapshot doc) {
        this();
        if (doc == null)
            return;

        this.voltage_mA = doc.getLong("voltage").intValue();
        this.percentage = doc.getLong("percentage").intValue();
        this.health = doc.getLong("health").intValue();
        this.is_charging = doc.getBoolean("charging");
        this.temp_celsius = doc.getDouble("tempCelsius");
        this.timestamp = doc.getDate("timestamp");
        this.device_name = doc.getString("deviceName");
        this.charge_counter = doc.getLong("chargeCounter").intValue();
    }

    public int getVoltage() {
        return voltage_mA;
    }

    public int getPercentage() {
        return percentage;
    }

    public boolean isCharging() {
        return is_charging;
    }

    public double getTempCelsius() {
        return temp_celsius;
    }

    public Date getTimestamp() {
        return timestamp;
    }

    public String getDeviceName() {
        return device_name;
    }

    public int getHealth() {
        return health;
    }

    public int getChargeCounter() {
        return charge_counter;
    }

    public void setVoltageMA(int voltage_mA) {
        this.voltage_mA = voltage_mA;
    }

    public void setPercentage(int percentage) {
        this.percentage = percentage;
    }

    public void setHealth(int health) {
        this.health = health;
    }

    public void setIsCharging(boolean is_charging) {
        this.is_charging = is_charging;
    }

    public void setTempCelsius(double temp_celsius) {
        this.temp_celsius = temp_celsius;
    }

    public void setTimestamp(Date timestamp) {
        this.timestamp = timestamp;
    }

    public void setDeviceName(String device_name) {
        this.device_name = device_name;
    }

    public void setChargeCounter(int charge_counter) {
        this.charge_counter = charge_counter;
    }
}

