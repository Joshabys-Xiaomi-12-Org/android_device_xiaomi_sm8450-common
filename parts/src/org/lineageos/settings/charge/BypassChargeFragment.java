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

public class BypassChargeFragment extends SettingsBasePreferenceFragment {

    private MainSwitchPreference mBypassSwitch;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.bypass_charge_settings);

        final Context context = requireContext();
        final boolean supported = BypassChargeUtils.isSupported();

        mBypassSwitch = findPreference(BypassChargeUtils.KEY_BYPASS);
        if (mBypassSwitch != null) {
            mBypassSwitch.setSummary(supported
                    ? R.string.bypass_charge_switch_summary
                    : R.string.bypass_charge_unsupported);
            mBypassSwitch.setChecked(supported && BypassChargeUtils.isEnabled(context));
            mBypassSwitch.setEnabled(supported);
            mBypassSwitch.setOnPreferenceChangeListener((pref, newValue) ->
                    BypassChargeUtils.setEnabled(context, (Boolean) newValue));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mBypassSwitch != null && BypassChargeUtils.isSupported()) {
            mBypassSwitch.setChecked(BypassChargeUtils.isEnabled(requireContext()));
        }
    }
}
