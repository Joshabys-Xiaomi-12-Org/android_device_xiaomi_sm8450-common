/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.util.Log;

import org.lineageos.settings.utils.FileUtils;

public final class ReverseChargeUtils {
    private static final String TAG = "ReverseChargeUtils";

    public static final String KEY_REVERSE = "reverse_charge_enabled";
    public static final int MIN_BATTERY_LEVEL = 15;
    private static final String NODE_REVERSE = "/sys/class/qcom-battery/reverse_chg_mode";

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
        return value != null && "1".equals(value.trim());
    }

    public static boolean isBatteryTooLow(Context context) {
        BatteryManager bm = context.getSystemService(BatteryManager.class);
        if (bm == null) {
            return false;
        }
        int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return level > 0 && level < MIN_BATTERY_LEVEL;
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
                + " (ok=" + ok + ")");
        return ok;
    }
}
