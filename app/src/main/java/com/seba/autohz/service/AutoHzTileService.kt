package com.seba.autohz.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.seba.autohz.data.ConfigStore

class AutoHzTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val rates = com.seba.autohz.engine.RefreshRateApplier.detectSupportedRates(this)
        val cycle: List<Int?> = listOf(null) + rates
        val current = ConfigStore.load(this).manualOverrideHz
        val idx = cycle.indexOf(current)
        val next = cycle[(idx + 1) % cycle.size]
        ConfigStore.update(this) { it.copy(enabled = true, manualOverrideHz = next) }
        AutoHzService.triggerEvaluate(this)
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val cfg = ConfigStore.load(this)
        tile.label = when (val forced = cfg.manualOverrideHz) {
            null -> "AutoHz · Auto"
            else -> "AutoHz · $forced Hz"
        }
        tile.state = if (cfg.enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
