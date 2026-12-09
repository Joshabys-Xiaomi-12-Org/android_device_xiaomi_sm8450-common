/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.utils.FileUtils;

/**
 * Wired fast charge boost, written to the nodes HyperOS uses (SecurityCenter through the
 * MiCharge HAL): sport_mode 1/0 and thermal_message/charger_temp 8/0.
 *
 * Optionally marks the charger as verified (pd_verifed) when it never reached fastchg_mode 1.
 * Every node is checked first, so a kernel that lacks one just skips it.
 */
public final class ChargeBoostUtils {
    private static final String TAG = "ChargeBoost";

    public static final String KEY_BOOST = "charge_boost_enabled";
    public static final String KEY_FORCE_AUTH = "charge_boost_force_auth";

    private static final String NODE_SPORT_MODE = "/sys/class/qcom-battery/sport_mode";
    private static final String NODE_FASTCHG_MODE = "/sys/class/qcom-battery/fastchg_mode";
    private static final String NODE_PD_VERIFED = "/sys/class/qcom-battery/pd_verifed";
    private static final String NODE_CHARGER_TEMP =
            "/sys/class/thermal/thermal_message/charger_temp";

    // HyperOS tells the thermal driver about boost with charger_temp 8, and 0 without it.
    private static final String CHARGER_TEMP_BOOST = "8";

    // Battery temperature guard, in tenths of a degree Celsius.
    public static final int TEMP_HOT = 420;
    public static final int TEMP_RESUME = 400;

    /** Set by {@link ChargeBoostService} while the battery is above the temperature guard. */
    public static volatile boolean hot = false;

    private ChargeBoostUtils() {
    }

    public static boolean isSupported() {
        return FileUtils.fileExists(NODE_SPORT_MODE) || FileUtils.fileExists(NODE_CHARGER_TEMP);
    }

    public static boolean isEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_BOOST, true);
    }

    public static void setEnabled(Context context, boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(KEY_BOOST, enabled)
                .apply();
        applyBoost(context);
    }

    public static boolean isForceAuthEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_FORCE_AUTH, false);
    }

    public static void setForceAuthEnabled(Context context, boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(KEY_FORCE_AUTH, enabled)
                .apply();
        nudgeAuthentication(context);
    }

    private static String readFastChargeMode() {
        if (!FileUtils.fileExists(NODE_FASTCHG_MODE)) {
            return null;
        }
        String line = FileUtils.readOneLine(NODE_FASTCHG_MODE);
        return line != null ? line.trim() : null;
    }

    public static void applyBoost(Context context) {
        boolean on = isEnabled(context) && !hot;
        boolean sport = FileUtils.fileExists(NODE_SPORT_MODE)
                && FileUtils.writeLine(NODE_SPORT_MODE, on ? "1" : "0");
        boolean temp = FileUtils.fileExists(NODE_CHARGER_TEMP)
                && FileUtils.writeLine(NODE_CHARGER_TEMP, on ? CHARGER_TEMP_BOOST : "0");
        Log.i(TAG, "Boost " + (on ? "on" : "off")
                + " (sport_mode=" + sport
                + ", charger_temp=" + temp
                + ", fastchg_mode=" + readFastChargeMode() + ")");
    }

    /**
     * Marks the charger as verified when it never reached the Xiaomi fast mode. Only runs while
     * the boost is on and the battery is not hot, and only when fastchg_mode can be read.
     */
    public static void nudgeAuthentication(Context context) {
        if (!isForceAuthEnabled(context) || !isEnabled(context) || hot) {
            return;
        }
        if (!FileUtils.fileExists(NODE_FASTCHG_MODE)) {
            Log.i(TAG, "No fastchg_mode node, not forcing charger authentication");
            return;
        }
        String mode = readFastChargeMode();
        if ("1".equals(mode)) {
            return;
        }
        if (!FileUtils.fileExists(NODE_PD_VERIFED)) {
            Log.i(TAG, "fastchg_mode is " + mode + " but there is no pd_verifed node");
            return;
        }
        boolean ok = FileUtils.writeLine(NODE_PD_VERIFED, "1");
        Log.i(TAG, "fastchg_mode was " + mode + ", wrote pd_verifed: " + ok);
    }

    public static void startService(Context context) {
        if (isSupported()) {
            context.startServiceAsUser(
                    new Intent(context, ChargeBoostService.class), UserHandle.CURRENT);
        }
    }
}
