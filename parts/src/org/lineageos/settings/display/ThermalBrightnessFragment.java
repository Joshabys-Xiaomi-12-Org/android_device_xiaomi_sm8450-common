/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display;

import android.content.Context;
import android.os.Bundle;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class ThermalBrightnessFragment extends SettingsBasePreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.thermal_brightness_settings);

        final Context context = requireContext();
        final boolean supported = ThermalBrightnessUtils.isSupported();
        final boolean enabled = ThermalBrightnessUtils.isEnabled(context);

        MainSwitchPreference bypassSwitch = findPreference(ThermalBrightnessUtils.KEY_BYPASS);
        if (bypassSwitch != null) {
            bypassSwitch.setSummary(supported
                    ? R.string.thermal_brightness_switch_summary
                    : R.string.thermal_brightness_unsupported);
            bypassSwitch.setChecked(enabled && supported);
            bypassSwitch.setEnabled(supported);
            bypassSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                ThermalBrightnessUtils.setEnabled(context, (Boolean) newValue);
                return true;
            });
        }
    }
}
