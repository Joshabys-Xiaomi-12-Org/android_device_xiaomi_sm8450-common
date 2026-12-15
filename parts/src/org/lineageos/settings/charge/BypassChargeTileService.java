/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.lineageos.settings.R;

public class BypassChargeTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!BypassChargeUtils.isSupported()) {
            updateTile();
            return;
        }
        boolean target = !BypassChargeUtils.isEnabled(this);
        BypassChargeUtils.setEnabled(this, target);
        updateTile();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        if (!BypassChargeUtils.isSupported()) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.bypass_charge_unsupported));
        } else {
            boolean enabled = BypassChargeUtils.isEnabled(this);
            tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.setSubtitle(getString(enabled ? R.string.tile_on : R.string.tile_off));
        }
        tile.updateTile();
    }
}
