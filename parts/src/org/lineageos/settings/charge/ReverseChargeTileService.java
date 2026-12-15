/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.lineageos.settings.R;

public class ReverseChargeTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!ReverseChargeUtils.isSupported()) {
            updateTile();
            return;
        }
        boolean target = !ReverseChargeUtils.isEnabled();
        ReverseChargeUtils.setEnabled(this, target);
        updateTile();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        if (!ReverseChargeUtils.isSupported()) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.reverse_charge_unsupported));
        } else if (ReverseChargeUtils.isPowerSaveMode(this)) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.reverse_charge_power_save));
        } else if (ReverseChargeUtils.isBatteryTooLow(this)) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.reverse_charge_low_battery));
        } else {
            boolean enabled = ReverseChargeUtils.isEnabled();
            tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.setSubtitle(getString(enabled ? R.string.tile_on : R.string.tile_off));
        }
        tile.updateTile();
    }
}
