/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.UserHandle;
import android.text.TextUtils;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.thermal.ThermalUtils;
import org.lineageos.settings.utils.FileUtils;

public final class BypassChargeUtils {
    private static final String TAG = "BypassChargeUtils";

    public static final String KEY_BYPASS = "bypass_charge_enabled";
    public static final String KEY_AUTO_LIMIT = "bypass_charge_auto_limit";
    public static final String KEY_LIMIT_PERCENT = "bypass_charge_limit_percent";
    public static final String KEY_AUTO_GAMES = "bypass_charge_auto_games";

    public static final int DEFAULT_LIMIT_PERCENT = 80;
    public static final int LIMIT_MIN = 60;
    public static final int LIMIT_MAX = 95;
    private static final int LIMIT_HYSTERESIS = 5;

    private static final String NODE_BYPASS = "/sys/class/qcom-battery/bypass_charge";

    private static volatile boolean sLimitTripped = false;
    private static volatile boolean sInGameApp = false;

    private BypassChargeUtils() {
    }

    public static boolean isSupported() {
        return FileUtils.fileExists(NODE_BYPASS);
    }

    public static boolean isManualEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_BYPASS, false);
    }

    public static boolean isHardwareActive() {
        if (!isSupported()) {
            return false;
        }
        String value = FileUtils.readOneLine(NODE_BYPASS);
        return value != null && "1".equals(value.trim());
    }

    public static boolean isEnabled(Context context) {
        if (isSupported()) {
            return isHardwareActive();
        }
        return isManualEnabled(context);
    }

    public static boolean setEnabled(Context context, boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(KEY_BYPASS, enabled)
                .apply();
        if (!enabled) {
            sLimitTripped = false;
        }
        return reevaluate(context);
    }

    public static boolean isAutoLimitEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_AUTO_LIMIT, false);
    }

    public static void setAutoLimitEnabled(Context context, boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(KEY_AUTO_LIMIT, enabled)
                .apply();
        if (!enabled) {
            sLimitTripped = false;
        }
        updateServiceState(context);
        reevaluate(context);
    }

    public static int getLimitPercent(Context context) {
        int val = PreferenceManager.getDefaultSharedPreferences(context)
                .getInt(KEY_LIMIT_PERCENT, DEFAULT_LIMIT_PERCENT);
        return Math.max(LIMIT_MIN, Math.min(LIMIT_MAX, val));
    }

    public static void setLimitPercent(Context context, int percent) {
        int clamped = Math.max(LIMIT_MIN, Math.min(LIMIT_MAX, percent));
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putInt(KEY_LIMIT_PERCENT, clamped)
                .apply();
        reevaluate(context);
    }

    public static boolean isAutoGamesEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_AUTO_GAMES, false);
    }

    public static void setAutoGamesEnabled(Context context, boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(KEY_AUTO_GAMES, enabled)
                .apply();
        if (!enabled) {
            sInGameApp = false;
        }
        updateServiceState(context);
        reevaluate(context);
    }

    public static void onForegroundAppChanged(Context context, String packageName) {
        if (!isSupported() || !isAutoGamesEnabled(context)) {
            sInGameApp = false;
            return;
        }
        boolean isGame = false;
        if (!TextUtils.isEmpty(packageName)) {
            ThermalUtils thermalUtils = new ThermalUtils(context);
            int state = thermalUtils.getStateForPackage(packageName);
            isGame = (state == ThermalUtils.STATE_GAMING
                    || state == ThermalUtils.STATE_HEAVY_GAMING
                    || state == ThermalUtils.STATE_EXTREME_GAMING);
        }
        if (isGame != sInGameApp) {
            sInGameApp = isGame;
            reevaluate(context);
        }
    }

    public static void onBatteryChanged(Context context, Intent batteryIntent) {
        if (!isSupported() || batteryIntent == null) {
            return;
        }
        boolean plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) > 0;
        int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = (level >= 0 && scale > 0) ? (level * 100) / scale : -1;

        if (!plugged) {
            sLimitTripped = false;
        } else if (isAutoLimitEnabled(context) && pct >= 0) {
            int limit = getLimitPercent(context);
            if (!sLimitTripped && pct >= limit) {
                sLimitTripped = true;
            } else if (sLimitTripped && pct <= (limit - LIMIT_HYSTERESIS)) {
                sLimitTripped = false;
            }
        } else {
            sLimitTripped = false;
        }

        reevaluate(context, plugged);
    }

    public static boolean reevaluate(Context context) {
        Intent sticky = context.registerReceiver(
                null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        boolean plugged = sticky != null
                && sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) > 0;
        if (sticky != null && isAutoLimitEnabled(context) && plugged) {
            int level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = (level >= 0 && scale > 0) ? (level * 100) / scale : -1;
            int limit = getLimitPercent(context);
            if (pct >= limit) {
                sLimitTripped = true;
            } else if (pct <= (limit - LIMIT_HYSTERESIS)) {
                sLimitTripped = false;
            }
        } else if (!plugged) {
            sLimitTripped = false;
        }
        return reevaluate(context, plugged);
    }

    private static boolean reevaluate(Context context, boolean plugged) {
        if (!isSupported()) {
            return false;
        }
        boolean manual = isManualEnabled(context);
        boolean autoLimit = isAutoLimitEnabled(context) && plugged && sLimitTripped;
        boolean autoGame = isAutoGamesEnabled(context) && plugged && sInGameApp;
        boolean desired = manual || autoLimit || autoGame;
        if (desired == isHardwareActive()) {
            return true;
        }
        return apply(desired);
    }

    public static void restore(Context context) {
        if (!isSupported()) {
            return;
        }
        updateServiceState(context);
        reevaluate(context);
    }

    public static void updateServiceState(Context context) {
        if (!isSupported()) {
            return;
        }
        boolean needService = isAutoLimitEnabled(context) || isAutoGamesEnabled(context);
        Intent intent = new Intent(context, BypassChargeService.class);
        if (needService) {
            context.startServiceAsUser(intent, UserHandle.CURRENT);
        } else {
            context.stopServiceAsUser(intent, UserHandle.CURRENT);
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
