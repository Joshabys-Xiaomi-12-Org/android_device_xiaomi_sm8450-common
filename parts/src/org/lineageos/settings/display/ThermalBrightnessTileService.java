/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.lineageos.settings.R;

public class ThermalBrightnessTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!ThermalBrightnessUtils.isSupported()) {
            updateTile();
            return;
        }
        boolean next = !ThermalBrightnessUtils.isEnabled(this);
        ThermalBrightnessUtils.setEnabled(this, next);
        updateTile();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        if (!ThermalBrightnessUtils.isSupported()) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.tile_off));
            tile.updateTile();
            return;
        }
        boolean enabled = ThermalBrightnessUtils.isEnabled(this);
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(getString(enabled ? R.string.tile_on : R.string.tile_off));
        tile.updateTile();
    }
}
