/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.os.Bundle;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class ReverseChargeFragment extends SettingsBasePreferenceFragment {

    private MainSwitchPreference mReverseSwitch;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.reverse_charge_settings);

        mReverseSwitch = findPreference(ReverseChargeUtils.KEY_REVERSE);
        if (mReverseSwitch != null) {
            mReverseSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                boolean ok = ReverseChargeUtils.setEnabled(requireContext(), (Boolean) newValue);
                if (!ok) {
                    refreshState();
                }
                return ok;
            });
        }
        refreshState();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshState();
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
            mReverseSwitch.setSummary(R.string.reverse_charge_low_battery);
        } else {
            mReverseSwitch.setSummary(R.string.reverse_charge_switch_summary);
        }
    }
}
