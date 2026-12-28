package com.anemia.smartglow;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class RingLightTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        boolean next = !Prefs.isRingLightOn(this);
        Prefs.setRingLightOn(this, next);
        SmartGlowController.evaluate(this, true);
        updateTile();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = Prefs.isRingLightOn(this);
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(on ? "Ring On" : "Ring Light");
        tile.updateTile();
    }
}
