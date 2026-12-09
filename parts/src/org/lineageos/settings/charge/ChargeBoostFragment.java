/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.content.Context;
import android.os.Bundle;

import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class ChargeBoostFragment extends SettingsBasePreferenceFragment {

    private MainSwitchPreference mBoostSwitch;
    private SwitchPreferenceCompat mForceAuthSwitch;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.charge_boost_settings);

        final Context context = requireContext();
        final boolean supported = ChargeBoostUtils.isSupported();
        final boolean boostEnabled = ChargeBoostUtils.isEnabled(context);
        final boolean forceAuthEnabled = ChargeBoostUtils.isForceAuthEnabled(context);

        mBoostSwitch = findPreference(ChargeBoostUtils.KEY_BOOST);
        mForceAuthSwitch = findPreference(ChargeBoostUtils.KEY_FORCE_AUTH);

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
}
