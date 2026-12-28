package com.anemia.smartglow;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class SmartGlowTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        boolean next = !Prefs.isMasterEnabled(this);
        Prefs.setMasterEnabled(this, next);
        if (!next) {
            Prefs.setRingLightOn(this, false);
            SmartGlowController.clearManual(this);
        } else {
            SmartGlowController.refreshBatteryFromSticky(this);
            SmartGlowController.evaluate(this, true);
        }
        updateTile();
        SmartGlowController.requestTileRefresh(this);
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = Prefs.isMasterEnabled(this);
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(on ? "Smart Glow" : "Glow Off");
        tile.updateTile();
    }
}
