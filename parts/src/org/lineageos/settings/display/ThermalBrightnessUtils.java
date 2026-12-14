/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display;

import android.content.Context;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.utils.FileUtils;

public final class ThermalBrightnessUtils {
    private static final String TAG = "ThermalBrightnessUtils";

    public static final String KEY_BYPASS = "thermal_brightness_bypass";
    private static final String NODE_BYPASS =
            "/sys/class/backlight/panel0-backlight/thermal_brightness_bypass";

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
        apply(enabled);
    }

    public static void restore(Context context) {
        if (isSupported()) {
            apply(isEnabled(context));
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
