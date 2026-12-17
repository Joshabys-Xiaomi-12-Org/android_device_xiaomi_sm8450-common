/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.CustomSeekBarPreference;
import org.lineageos.settings.R;
import org.lineageos.settings.utils.TileUtils;

public class ReverseChargeFragment extends SettingsBasePreferenceFragment {

    private MainSwitchPreference mReverseSwitch;
    private CustomSeekBarPreference mMinBatterySeekBar;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.reverse_charge_settings);
        setHasOptionsMenu(true);

        Context context = requireContext();
        mReverseSwitch = findPreference(ReverseChargeUtils.KEY_REVERSE);
        mMinBatterySeekBar = findPreference(ReverseChargeUtils.KEY_MIN_BATTERY);

        if (mReverseSwitch != null) {
            mReverseSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                boolean ok = ReverseChargeUtils.setEnabled(requireContext(), (Boolean) newValue);
                if (!ok) {
                    refreshState();
                }
                return ok;
            });
        }

        if (mMinBatterySeekBar != null) {
            mMinBatterySeekBar.setValue(ReverseChargeUtils.getMinBatteryLevel(context));
            mMinBatterySeekBar.setEnabled(ReverseChargeUtils.isSupported());
            mMinBatterySeekBar.setOnPreferenceChangeListener((pref, newValue) -> {
                ReverseChargeUtils.setMinBatteryLevel(requireContext(), (Integer) newValue);
                refreshState();
                return true;
            });
        }
        refreshState();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshState();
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
                    ReverseChargeTileService.class,
                    R.string.reverse_charge_title,
                    R.drawable.ic_reverse_charge_tile);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void refreshState() {
        if (mReverseSwitch == null) {
            return;
        }
        Context context = requireContext();
        boolean supported = ReverseChargeUtils.isSupported();
        if (!supported) {
            mReverseSwitch.setEnabled(false);
            mReverseSwitch.setChecked(false);
            mReverseSwitch.setSummary(R.string.reverse_charge_unsupported);
            return;
        }

        boolean enabled = ReverseChargeUtils.isEnabled();
        boolean blocked = !enabled && (ReverseChargeUtils.isPowerSaveMode(context)
                || ReverseChargeUtils.isBatteryTooLow(context));
        mReverseSwitch.setChecked(enabled);
        mReverseSwitch.setEnabled(!blocked);
        if (ReverseChargeUtils.isPowerSaveMode(context)) {
            mReverseSwitch.setSummary(R.string.reverse_charge_power_save);
        } else if (ReverseChargeUtils.isBatteryTooLow(context)) {
            mReverseSwitch.setSummary(getString(R.string.reverse_charge_low_battery_dynamic,
                    ReverseChargeUtils.getMinBatteryLevel(context)));
        } else {
            mReverseSwitch.setSummary(R.string.reverse_charge_switch_summary);
        }
    }
}
