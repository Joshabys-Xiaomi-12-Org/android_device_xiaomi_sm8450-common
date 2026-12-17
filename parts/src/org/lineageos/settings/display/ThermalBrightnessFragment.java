/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display;

import android.content.Context;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;

import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.CustomSeekBarPreference;
import org.lineageos.settings.R;
import org.lineageos.settings.utils.TileUtils;

public class ThermalBrightnessFragment extends SettingsBasePreferenceFragment {

    private MainSwitchPreference mBypassSwitch;
    private SwitchPreferenceCompat mCutoffSwitch;
    private CustomSeekBarPreference mCutoffTempSeekBar;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.thermal_brightness_settings);
        setHasOptionsMenu(true);

        final Context context = requireContext();
        final boolean supported = ThermalBrightnessUtils.isSupported();
        final boolean enabled = ThermalBrightnessUtils.isEnabled(context);
        final boolean cutoffEnabled = ThermalBrightnessUtils.isCutoffEnabled(context);

        mBypassSwitch = findPreference(ThermalBrightnessUtils.KEY_BYPASS);
        mCutoffSwitch = findPreference(ThermalBrightnessUtils.KEY_CUTOFF_ENABLED);
        mCutoffTempSeekBar = findPreference(ThermalBrightnessUtils.KEY_CUTOFF_TEMP);

        if (mBypassSwitch != null) {
            mBypassSwitch.setSummary(supported
                    ? R.string.thermal_brightness_switch_summary
                    : R.string.thermal_brightness_unsupported);
            mBypassSwitch.setChecked(enabled && supported);
            mBypassSwitch.setEnabled(supported);
            mBypassSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                boolean next = (Boolean) newValue;
                ThermalBrightnessUtils.setEnabled(context, next);
                updateCutoffControls(supported, next, ThermalBrightnessUtils.isCutoffEnabled(context));
                return true;
            });
        }

        if (mCutoffSwitch != null) {
            mCutoffSwitch.setChecked(cutoffEnabled);
            mCutoffSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                boolean next = (Boolean) newValue;
                ThermalBrightnessUtils.setCutoffEnabled(context, next);
                updateCutoffControls(supported, ThermalBrightnessUtils.isEnabled(context), next);
                return true;
            });
        }

        if (mCutoffTempSeekBar != null) {
            mCutoffTempSeekBar.setValue(ThermalBrightnessUtils.getCutoffTempC(context));
            mCutoffTempSeekBar.setOnPreferenceChangeListener((pref, newValue) -> {
                ThermalBrightnessUtils.setCutoffTempC(context, (Integer) newValue);
                return true;
            });
        }

        updateCutoffControls(supported, enabled, cutoffEnabled);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mBypassSwitch != null && ThermalBrightnessUtils.isSupported()) {
            boolean enabled = ThermalBrightnessUtils.isEnabled(requireContext());
            mBypassSwitch.setChecked(enabled);
            updateCutoffControls(true, enabled,
                    ThermalBrightnessUtils.isCutoffEnabled(requireContext()));
        }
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
                    ThermalBrightnessTileService.class,
                    R.string.thermal_brightness_title,
                    R.drawable.ic_thermal_brightness_tile);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void updateCutoffControls(boolean supported, boolean bypassEnabled,
            boolean cutoffEnabled) {
        if (mCutoffSwitch != null) {
            mCutoffSwitch.setEnabled(supported && bypassEnabled);
        }
        if (mCutoffTempSeekBar != null) {
            mCutoffTempSeekBar.setEnabled(supported && bypassEnabled && cutoffEnabled);
        }
    }
}
