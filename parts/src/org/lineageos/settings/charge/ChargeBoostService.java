/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

/**
 * Re-applies the boost after each charger handshake and holds it off while the battery is hot.
 */
public class ChargeBoostService extends Service {
    private static final String TAG = "ChargeBoostService";
    private static final long[] APPLY_DELAYS_MS = { 2000L, 5000L, 12000L };

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private final Runnable mApplyAll = () -> {
        ChargeBoostUtils.nudgeAuthentication(this);
        ChargeBoostUtils.applyBoost(this);
    };

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null) {
                return;
            }
            switch (action) {
                case Intent.ACTION_POWER_CONNECTED:
                    scheduleApply();
                    break;
                case Intent.ACTION_POWER_DISCONNECTED:
                    mHandler.removeCallbacks(mApplyAll);
                    break;
                case Intent.ACTION_BATTERY_CHANGED:
                    checkTemperature(intent);
                    break;
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);

        Intent sticky = registerReceiver(mReceiver, filter);
        if (sticky != null) {
            // Catch a battery that is already hot before the next broadcast arrives.
            checkTemperature(sticky);
            if (sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) > 0) {
                scheduleApply();
            }
        }
    }

    // The charger handshake can reset the nodes, so apply a few times after plug-in.
    private void scheduleApply() {
        mHandler.removeCallbacks(mApplyAll);
        for (long delayMs : APPLY_DELAYS_MS) {
            mHandler.postDelayed(mApplyAll, delayMs);
        }
    }

    private void checkTemperature(Intent status) {
        int temp = status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        boolean hot = ChargeBoostUtils.hot;
        if (!hot && temp >= ChargeBoostUtils.TEMP_HOT) {
            hot = true;
        } else if (hot && temp <= ChargeBoostUtils.TEMP_RESUME) {
            hot = false;
        }
        if (hot != ChargeBoostUtils.hot) {
            ChargeBoostUtils.hot = hot;
            Log.i(TAG, "Battery at " + (temp / 10f) + "C, boost "
                    + (hot ? "held off" : "resumed"));
            ChargeBoostUtils.applyBoost(this);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        mHandler.removeCallbacks(mApplyAll);
        unregisterReceiver(mReceiver);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
