/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

/**
 * Monitors battery level and battery saver while reverse wireless charging is active,
 * disabling it automatically when the configured minimum threshold is reached.
 */
public class ReverseChargeService extends Service {
    private static final String TAG = "ReverseChargeService";

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!ReverseChargeUtils.isEnabled()) {
                stopSelf();
                return;
            }
            if (ReverseChargeUtils.isPowerSaveMode(context)
                    || ReverseChargeUtils.isBatteryTooLow(context)) {
                Log.i(TAG, "Auto-disabling reverse wireless charging due to battery/power-save limit");
                ReverseChargeUtils.setEnabled(context, false);
                stopSelf();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        registerReceiver(mReceiver, filter);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!ReverseChargeUtils.isEnabled()) {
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
}
