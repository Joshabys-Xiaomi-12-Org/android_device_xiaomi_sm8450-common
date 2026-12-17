/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.powertools;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.IBinder;
import android.util.Log;

import androidx.preference.PreferenceManager;

/**
 * Automatically switches PowerTools to the Battery preset when unplugged battery level drops
 * below the configured threshold, and restores the previous profile on recharge.
 */
public class PowertoolsAutoBatteryService extends Service {
    private static final String TAG = "PowertoolsAutoBattery";
    private static final int HYSTERESIS = 5;

    private boolean mAutoActive = false;

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null) {
                evaluate(context, intent);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        Intent sticky = registerReceiver(mReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) {
            evaluate(this, sticky);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        if (!prefs.getBoolean(PowertoolsSettingsFragment.KEY_AUTO_BATTERY, false)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(mReceiver);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void evaluate(Context context, Intent battery) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (!prefs.getBoolean(PowertoolsSettingsFragment.KEY_AUTO_BATTERY, false)) {
            stopSelf();
            return;
        }
        boolean plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) > 0;
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = (level >= 0 && scale > 0) ? (level * 100) / scale : -1;
        int threshold = prefs.getInt(PowertoolsSettingsFragment.KEY_AUTO_BATTERY_LEVEL, 20);

        if (!mAutoActive && !plugged && pct > 0 && pct <= threshold) {
            mAutoActive = true;
            Log.i(TAG, "Low battery (" + pct + "% <= " + threshold + "%): applying battery preset");
            CPUUtils.setPrimeCoreOnline(false);
            CPUUtils.setWaltProfile("battery");
            CPUUtils.setUclampProfile("battery");
            CPUUtils.setInputBoost("off");
            String gpuCap = GPUUtils.getBatteryMaxFrequency();
            if (gpuCap != null) {
                GPUUtils.setGPUMaxFrequency(gpuCap);
            }
        } else if (mAutoActive && (plugged || pct >= threshold + HYSTERESIS)) {
            mAutoActive = false;
            Log.i(TAG, "Battery recovered (" + pct + "%, plugged=" + plugged + "): restoring settings");
            CPUUtils.setPrimeCoreOnline(true);
            PowertoolsBootHelper.applySavedSettings(context);
        }
    }
}
