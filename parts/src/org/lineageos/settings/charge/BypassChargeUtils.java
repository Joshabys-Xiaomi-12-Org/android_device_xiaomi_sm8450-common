/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.utils.FileUtils;

public final class BypassChargeUtils {
    private static final String TAG = "BypassChargeUtils";

    public static final String KEY_BYPASS = "bypass_charge_enabled";
    private static final String NODE_BYPASS = "/sys/class/qcom-battery/bypass_charge";

    private BypassChargeUtils() {
    }

    public static boolean isSupported() {
        return FileUtils.fileExists(NODE_BYPASS);
    }

    public static boolean isEnabled(Context context) {
        if (isSupported()) {
            String value = FileUtils.readOneLine(NODE_BYPASS);
            if (value != null) {
                return "1".equals(value.trim());
            }
        }
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_BYPASS, false);
    }

    public static boolean setEnabled(Context context, boolean enabled) {
        boolean ok = apply(enabled);
        if (ok) {
            PreferenceManager.getDefaultSharedPreferences(context)
                    .edit()
                    .putBoolean(KEY_BYPASS, enabled)
                    .apply();
        }
        return ok;
    }

    public static void restore(Context context) {
        if (isSupported()) {
            boolean saved = PreferenceManager.getDefaultSharedPreferences(context)
                    .getBoolean(KEY_BYPASS, false);
            if (saved) {
                apply(true);
            }
        }
    }

    private static boolean apply(boolean enabled) {
        if (!isSupported()) {
            return false;
        }
        boolean ok = FileUtils.writeLine(NODE_BYPASS, enabled ? "1" : "0");
        Log.i(TAG, "Bypass charging " + (enabled ? "enabled" : "disabled") + " (ok=" + ok + ")");
        return ok;
    }
}
