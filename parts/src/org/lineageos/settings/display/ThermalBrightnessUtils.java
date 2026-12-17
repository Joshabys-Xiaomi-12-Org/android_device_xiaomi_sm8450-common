/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display;

import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.utils.FileUtils;

public final class ThermalBrightnessUtils {
    private static final String TAG = "ThermalBrightnessUtils";

    public static final String KEY_BYPASS = "thermal_brightness_bypass";
    public static final String KEY_CUTOFF_ENABLED = "thermal_brightness_cutoff_enabled";
    public static final String KEY_CUTOFF_TEMP = "thermal_brightness_cutoff_temp";

    public static final int CUTOFF_MIN_C = 40;
    public static final int CUTOFF_MAX_C = 50;
    public static final int DEFAULT_CUTOFF_C = 45;
    private static final int HYSTERESIS_DECI_C = 20; // 2.0 C

    private static final String NODE_BYPASS =
            "/sys/class/backlight/panel0-backlight/thermal_brightness_bypass";

    private static volatile boolean sCutoffTripped = false;

    private ThermalBrightnessUtils() {
    }

    public static boolean isSupported() {
        return FileUtils.fileExists(NODE_BYPASS);
    }

    public static boolean isEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_BYPASS, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(KEY_BYPASS, enabled)
                .apply();
        if (!enabled) {
            sCutoffTripped = false;
        }
        apply(enabled && !sCutoffTripped);
        updateServiceState(context);
    }

    public static boolean isCutoffEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_CUTOFF_ENABLED, false);
    }

    public static void setCutoffEnabled(Context context, boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(KEY_CUTOFF_ENABLED, enabled)
                .apply();
        if (!enabled) {
            sCutoffTripped = false;
            if (isEnabled(context)) {
                apply(true);
            }
        }
        updateServiceState(context);
    }

    public static int getCutoffTempC(Context context) {
        int val = PreferenceManager.getDefaultSharedPreferences(context)
                .getInt(KEY_CUTOFF_TEMP, DEFAULT_CUTOFF_C);
        return Math.max(CUTOFF_MIN_C, Math.min(CUTOFF_MAX_C, val));
    }

    public static void setCutoffTempC(Context context, int tempC) {
        int clamped = Math.max(CUTOFF_MIN_C, Math.min(CUTOFF_MAX_C, tempC));
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putInt(KEY_CUTOFF_TEMP, clamped)
                .apply();
    }

    public static void onBatteryTemperatureChanged(Context context, int tempDeciC) {
        if (!isSupported() || !isEnabled(context) || !isCutoffEnabled(context)) {
            return;
        }
        int limitDeciC = getCutoffTempC(context) * 10;
        boolean nextTripped = sCutoffTripped;
        if (!sCutoffTripped && tempDeciC >= limitDeciC) {
            nextTripped = true;
        } else if (sCutoffTripped && tempDeciC <= (limitDeciC - HYSTERESIS_DECI_C)) {
            nextTripped = false;
        }
        if (nextTripped != sCutoffTripped) {
            sCutoffTripped = nextTripped;
            Log.i(TAG, "Thermal brightness safety cutoff "
                    + (nextTripped ? "tripped" : "cleared")
                    + " at " + (tempDeciC / 10.0f) + "C");
            apply(!nextTripped);
        }
    }

    public static void restore(Context context) {
        if (isSupported()) {
            apply(isEnabled(context));
            updateServiceState(context);
        }
    }

    private static void updateServiceState(Context context) {
        if (!isSupported()) {
            return;
        }
        Intent svc = new Intent(context, ThermalBrightnessService.class);
        if (isEnabled(context) && isCutoffEnabled(context)) {
            context.startServiceAsUser(svc, UserHandle.CURRENT);
        } else {
            context.stopServiceAsUser(svc, UserHandle.CURRENT);
        }
    }

    private static void apply(boolean enabled) {
        if (!isSupported()) {
            return;
        }
        boolean ok = FileUtils.writeLine(NODE_BYPASS, enabled ? "1" : "0");
        Log.i(TAG, "Thermal brightness bypass " + (enabled ? "enabled" : "disabled")
                + " (ok=" + ok + ")");
    }
}
