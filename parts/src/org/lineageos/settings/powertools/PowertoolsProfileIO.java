/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.powertools;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;

public final class PowertoolsProfileIO {
    private static final String TAG = "PowertoolsProfileIO";

    private static final String[] EXPORT_KEYS = {
        PowertoolsSettingsFragment.KEY_POWER_PRESET,
        PowertoolsSettingsFragment.KEY_APPLY_ON_BOOT,
        PowertoolsSettingsFragment.KEY_AUTO_BATTERY,
        PowertoolsSettingsFragment.KEY_AUTO_BATTERY_LEVEL,
        PowertoolsSettingsFragment.KEY_GPU_ENABLE,
        PowertoolsSettingsFragment.KEY_GPU_MIN_FREQ,
        PowertoolsSettingsFragment.KEY_GPU_MAX_FREQ,
        PowertoolsSettingsFragment.KEY_GPU_GOVERNOR,
        PowertoolsSettingsFragment.KEY_GPU_ADRENO_IDLER,
        PowertoolsSettingsFragment.KEY_GPU_IDLE_TIMER,
        PowertoolsSettingsFragment.KEY_GPU_NO_NAP,
        PowertoolsSettingsFragment.KEY_GPU_BUS_SPLIT,
        PowertoolsSettingsFragment.KEY_GPU_THROTTLING,
        PowertoolsSettingsFragment.KEY_CPU_ENABLE,
        PowertoolsSettingsFragment.KEY_CPU_INPUT_BOOST,
        PowertoolsSettingsFragment.KEY_CPU_WALT_PROFILE,
        PowertoolsSettingsFragment.KEY_CPU_LIMIT_PRIME,
        PowertoolsSettingsFragment.KEY_CPU_PRIME_OFFLINE,
        PowertoolsSettingsFragment.KEY_CPU_BG_CPUSET,
        PowertoolsSettingsFragment.KEY_CPU_UCLAMP_PROFILE,
        PowertoolsSettingsFragment.KEY_CPU_LITTLE_MIN_FREQ,
        PowertoolsSettingsFragment.KEY_CPU_LITTLE_MAX_FREQ,
        PowertoolsSettingsFragment.KEY_CPU_LITTLE_GOVERNOR,
        PowertoolsSettingsFragment.KEY_CPU_BIG_MIN_FREQ,
        PowertoolsSettingsFragment.KEY_CPU_BIG_MAX_FREQ,
        PowertoolsSettingsFragment.KEY_CPU_BIG_GOVERNOR,
        PowertoolsSettingsFragment.KEY_CPU_PRIME_MIN_FREQ,
        PowertoolsSettingsFragment.KEY_CPU_PRIME_MAX_FREQ,
        PowertoolsSettingsFragment.KEY_CPU_PRIME_GOVERNOR,
        PowertoolsSettingsFragment.KEY_ZRAM_ENABLE,
        PowertoolsSettingsFragment.KEY_ZRAM_SIZE,
        PowertoolsSettingsFragment.KEY_ZRAM_ALGO,
        PowertoolsSettingsFragment.KEY_VM_SWAPPINESS,
        PowertoolsSettingsFragment.KEY_VM_VFS_PRESSURE,
        PowertoolsSettingsFragment.KEY_VM_PAGE_CLUSTER,
        PowertoolsSettingsFragment.KEY_VM_DIRTY_PROFILE,
        PowertoolsSettingsFragment.KEY_VM_WATERMARK_SCALE,
        PowertoolsSettingsFragment.KEY_IO_ENABLE,
        PowertoolsSettingsFragment.KEY_IO_SCHEDULER,
        PowertoolsSettingsFragment.KEY_IO_READ_AHEAD,
        PowertoolsSettingsFragment.KEY_IO_STATS,
        PowertoolsSettingsFragment.KEY_IO_ADD_RANDOM,
        PowertoolsSettingsFragment.KEY_IO_UFS_CLKSCALE,
        PowertoolsSettingsFragment.KEY_NET_ENABLE,
        PowertoolsSettingsFragment.KEY_NET_TCP_CONGESTION,
        PowertoolsSettingsFragment.KEY_NET_QDISC,
        PowertoolsSettingsFragment.KEY_NET_TCP_FASTOPEN,
        PowertoolsSettingsFragment.KEY_NET_TCP_ECN,
    };

    private PowertoolsProfileIO() {}

    public static boolean exportToUri(Context context, Uri uri) {
        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            Map<String, ?> all = prefs.getAll();
            JSONObject root = new JSONObject();
            root.put("_format", "xiaomiparts_powertools_v1");
            for (String key : EXPORT_KEYS) {
                if (all.containsKey(key)) {
                    root.put(key, all.get(key));
                }
            }
            try (OutputStream out = context.getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    return false;
                }
                out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                out.flush();
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to export PowerTools profile", e);
            return false;
        }
    }

    public static boolean importFromUri(Context context, Uri uri) {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return false;
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            JSONObject root = new JSONObject(sb.toString());
            SharedPreferences.Editor editor =
                    PreferenceManager.getDefaultSharedPreferences(context).edit();
            for (String key : EXPORT_KEYS) {
                if (!root.has(key) || root.isNull(key)) {
                    continue;
                }
                Object val = root.get(key);
                if (val instanceof Boolean) {
                    editor.putBoolean(key, (Boolean) val);
                } else if (val instanceof Integer) {
                    editor.putInt(key, (Integer) val);
                } else if (val instanceof Number) {
                    editor.putInt(key, ((Number) val).intValue());
                } else if (val instanceof String) {
                    editor.putString(key, (String) val);
                }
            }
            editor.apply();
            PowertoolsBootHelper.applySavedSettings(context);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to import PowerTools profile", e);
            return false;
        }
    }
}
