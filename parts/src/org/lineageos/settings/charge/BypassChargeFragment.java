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

import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.CustomSeekBarPreference;
import org.lineageos.settings.R;
import org.lineageos.settings.utils.TileUtils;

public class BypassChargeFragment extends SettingsBasePreferenceFragment {

    private MainSwitchPreference mBypassSwitch;
    private SwitchPreferenceCompat mAutoLimitSwitch;
    private CustomSeekBarPreference mLimitSeekBar;
    private SwitchPreferenceCompat mAutoGamesSwitch;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.bypass_charge_settings);
        setHasOptionsMenu(true);

        final Context context = requireContext();
        final boolean supported = BypassChargeUtils.isSupported();

        mBypassSwitch = findPreference(BypassChargeUtils.KEY_BYPASS);
        mAutoLimitSwitch = findPreference(BypassChargeUtils.KEY_AUTO_LIMIT);
        mLimitSeekBar = findPreference(BypassChargeUtils.KEY_LIMIT_PERCENT);
        mAutoGamesSwitch = findPreference(BypassChargeUtils.KEY_AUTO_GAMES);

        if (mBypassSwitch != null) {
            mBypassSwitch.setSummary(supported
                    ? R.string.bypass_charge_switch_summary
                    : R.string.bypass_charge_unsupported);
            mBypassSwitch.setChecked(supported && BypassChargeUtils.isEnabled(context));
            mBypassSwitch.setEnabled(supported);
            mBypassSwitch.setOnPreferenceChangeListener((pref, newValue) ->
                    BypassChargeUtils.setEnabled(context, (Boolean) newValue));
        }

        if (mAutoLimitSwitch != null) {
            boolean autoLimit = BypassChargeUtils.isAutoLimitEnabled(context);
            mAutoLimitSwitch.setEnabled(supported);
            mAutoLimitSwitch.setChecked(supported && autoLimit);
            mAutoLimitSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                boolean enabled = (Boolean) newValue;
                BypassChargeUtils.setAutoLimitEnabled(context, enabled);
                if (mLimitSeekBar != null) {
                    mLimitSeekBar.setEnabled(supported && enabled);
                }
                return true;
            });
        }

        if (mLimitSeekBar != null) {
            mLimitSeekBar.setValue(BypassChargeUtils.getLimitPercent(context));
            mLimitSeekBar.setEnabled(supported && BypassChargeUtils.isAutoLimitEnabled(context));
            mLimitSeekBar.setOnPreferenceChangeListener((pref, newValue) -> {
                BypassChargeUtils.setLimitPercent(context, (Integer) newValue);
                return true;
            });
        }

        if (mAutoGamesSwitch != null) {
            mAutoGamesSwitch.setEnabled(supported);
            mAutoGamesSwitch.setChecked(supported && BypassChargeUtils.isAutoGamesEnabled(context));
            mAutoGamesSwitch.setOnPreferenceChangeListener((pref, newValue) -> {
                BypassChargeUtils.setAutoGamesEnabled(context, (Boolean) newValue);
                return true;
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mBypassSwitch != null && BypassChargeUtils.isSupported()) {
            mBypassSwitch.setChecked(BypassChargeUtils.isEnabled(requireContext()));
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
                    BypassChargeTileService.class,
                    R.string.bypass_charge_title,
                    R.drawable.ic_bypass_charge_tile);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
