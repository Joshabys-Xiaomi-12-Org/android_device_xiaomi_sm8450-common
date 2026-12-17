/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.os.UserHandle;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.utils.FileUtils;

public final class ReverseChargeUtils {
    private static final String TAG = "ReverseChargeUtils";

    public static final String KEY_REVERSE = "reverse_charge_enabled";
    public static final String KEY_MIN_BATTERY = "reverse_charge_min_battery";
    public static final int MIN_BATTERY_FLOOR = 15;
    public static final int MIN_BATTERY_CEIL = 80;
    public static final int DEFAULT_MIN_BATTERY = 25;

    private static final String NODE_REVERSE = "/sys/class/qcom-battery/reverse_chg_mode";
    private static final String NODE_REVERSE_STATE = "/sys/class/qcom-battery/reverse_chg_state";

    private ReverseChargeUtils() {
    }

    public static boolean isSupported() {
        return FileUtils.fileExists(NODE_REVERSE);
    }

    public static boolean isEnabled() {
        if (!isSupported()) {
            return false;
        }
        String value = FileUtils.readOneLine(NODE_REVERSE);
        if (value == null) {
            return false;
        }
        try {
            return Integer.parseInt(value.trim()) != 0;
        } catch (NumberFormatException ignored) {
            return !"0".equals(value.trim()) && !value.trim().isEmpty();
        }
    }

    public static int getHardwareState() {
        if (!FileUtils.fileExists(NODE_REVERSE_STATE)) {
            return -1;
        }
        String value = FileUtils.readOneLine(NODE_REVERSE_STATE);
        if (value == null) {
            return -1;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static int getMinBatteryLevel(Context context) {
        int val = PreferenceManager.getDefaultSharedPreferences(context)
                .getInt(KEY_MIN_BATTERY, DEFAULT_MIN_BATTERY);
        return Math.max(MIN_BATTERY_FLOOR, Math.min(MIN_BATTERY_CEIL, val));
    }

    public static void setMinBatteryLevel(Context context, int percent) {
        int clamped = Math.max(MIN_BATTERY_FLOOR, Math.min(MIN_BATTERY_CEIL, percent));
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putInt(KEY_MIN_BATTERY, clamped)
                .apply();
        if (isEnabled() && isBatteryTooLow(context)) {
            setEnabled(context, false);
        }
    }

    public static boolean isBatteryTooLow(Context context) {
        BatteryManager bm = context.getSystemService(BatteryManager.class);
        if (bm == null) {
            return false;
        }
        int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return level > 0 && level < getMinBatteryLevel(context);
    }

    public static boolean isPowerSaveMode(Context context) {
        PowerManager pm = context.getSystemService(PowerManager.class);
        return pm != null && pm.isPowerSaveMode();
    }

    public static boolean setEnabled(Context context, boolean enabled) {
        if (!isSupported()) {
            return false;
        }
        if (enabled && (isPowerSaveMode(context) || isBatteryTooLow(context))) {
            return false;
        }
        boolean ok = FileUtils.writeLine(NODE_REVERSE, enabled ? "1" : "0");
        Log.i(TAG, "Reverse wireless charging " + (enabled ? "enabled" : "disabled")
                + " (ok=" + ok + ", readback=" + FileUtils.readOneLine(NODE_REVERSE) + ")");
        if (ok) {
            Intent svc = new Intent(context, ReverseChargeService.class);
            if (enabled) {
                context.startServiceAsUser(svc, UserHandle.CURRENT);
            } else {
                context.stopServiceAsUser(svc, UserHandle.CURRENT);
            }
        }
        return ok;
    }

    public static void ensureDisabledOnBoot(Context context) {
        if (isSupported() && isEnabled()) {
            setEnabled(context, false);
        }
    }
}
