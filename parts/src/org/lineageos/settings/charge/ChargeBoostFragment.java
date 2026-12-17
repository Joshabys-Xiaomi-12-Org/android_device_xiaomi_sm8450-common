/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;
import org.lineageos.settings.battery.BatteryHealthUtils;
import org.lineageos.settings.utils.TileUtils;

import java.util.Locale;

public class ChargeBoostFragment extends SettingsBasePreferenceFragment {

    private static final long REFRESH_INTERVAL_MS = 2000L;

    private MainSwitchPreference mBoostSwitch;
    private SwitchPreferenceCompat mForceAuthSwitch;
    private Preference mLiveStatusPref;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mUpdater = new Runnable() {
        @Override
        public void run() {
            updateLiveStatus();
            mHandler.postDelayed(this, REFRESH_INTERVAL_MS);
        }
    };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.charge_boost_settings);
        setHasOptionsMenu(true);

        final Context context = requireContext();
        final boolean supported = ChargeBoostUtils.isSupported();
        final boolean boostEnabled = ChargeBoostUtils.isEnabled(context);
        final boolean forceAuthEnabled = ChargeBoostUtils.isForceAuthEnabled(context);

        mBoostSwitch = findPreference(ChargeBoostUtils.KEY_BOOST);
        mForceAuthSwitch = findPreference(ChargeBoostUtils.KEY_FORCE_AUTH);
        mLiveStatusPref = findPreference("charge_boost_live_status");

        if (mBoostSwitch != null) {
            mBoostSwitch.setSummary(supported
                    ? R.string.charge_boost_switch_summary
                    : R.string.charge_boost_unsupported);
            mBoostSwitch.setChecked(boostEnabled && supported);
            mBoostSwitch.setEnabled(supported);
            mBoostSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                boolean enabled = (Boolean) newValue;
                ChargeBoostUtils.setEnabled(context, enabled);
                if (mForceAuthSwitch != null) {
                    mForceAuthSwitch.setEnabled(supported && enabled);
                }
                updateLiveStatus();
                return true;
            });
        }

        if (mForceAuthSwitch != null) {
            mForceAuthSwitch.setChecked(forceAuthEnabled && supported);
            mForceAuthSwitch.setEnabled(supported && boostEnabled);
            mForceAuthSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                boolean enabled = (Boolean) newValue;
                ChargeBoostUtils.setForceAuthEnabled(context, enabled);
                return true;
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mBoostSwitch != null && ChargeBoostUtils.isSupported()) {
            boolean enabled = ChargeBoostUtils.isEnabled(requireContext());
            mBoostSwitch.setChecked(enabled);
            if (mForceAuthSwitch != null) {
                mForceAuthSwitch.setEnabled(enabled);
            }
        }
        mHandler.removeCallbacks(mUpdater);
        mHandler.post(mUpdater);
    }

    @Override
    public void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mUpdater);
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.saturation_menu, menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.add_tile) {
            TileUtils.requestAddTileService(
                    requireContext(),
                    ChargeBoostTileService.class,
                    R.string.charge_boost_title,
                    R.drawable.ic_charge_boost_tile);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void updateLiveStatus() {
        if (!isAdded() || getContext() == null || mLiveStatusPref == null) {
            return;
        }
        Context context = requireContext();
        Intent battery = BatteryHealthUtils.getBatteryIntent(context);
        int tempDeciC = battery != null
                ? battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE)
                : Integer.MIN_VALUE;
        int currentMa = BatteryHealthUtils.getCurrentMa(context);
        float voltageV = BatteryHealthUtils.getVoltageVolts(battery);

        StringBuilder sb = new StringBuilder();
        if (currentMa != Integer.MIN_VALUE && voltageV > 0f) {
            float watts = (Math.abs(currentMa) * voltageV) / 1000.0f;
            sb.append(String.format(Locale.getDefault(), "%.1f W · %d mA", watts, Math.abs(currentMa)));
        }
        if (tempDeciC != Integer.MIN_VALUE) {
            float tempC = tempDeciC / 10.0f;
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(String.format(Locale.getDefault(), "%.1f °C", tempC));
            int stageRes;
            if (tempDeciC >= 460) {
                stageRes = R.string.charge_boost_stage_throttled;
            } else if (tempDeciC >= 440) {
                stageRes = R.string.charge_boost_stage_moderate;
            } else {
                stageRes = R.string.charge_boost_stage_fast;
            }
            sb.append("\n").append(getString(stageRes));
        }

        mLiveStatusPref.setSummary(sb.length() > 0
                ? sb.toString()
                : getString(R.string.battery_health_unavailable));
    }
}
