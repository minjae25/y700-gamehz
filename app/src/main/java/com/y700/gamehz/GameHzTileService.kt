package com.y700.gamehz

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile for toggling GameHz auto refresh rate control.
 */
class GameHzTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val current = PrefsStore.loadConfig(this)
        val nextEnabled = !current.enabled
        if (nextEnabled && !ShizukuBridge.hasPermission()) {
            syncTileUi("Shizuku 권한 필요")
            return
        }

        PrefsStore.setEnabled(this, nextEnabled)
        if (nextEnabled) {
            GameModeMonitorService.start(this)
        } else {
            GameModeMonitorService.stopAndRestore(this)
        }
        syncTileUi()
    }

    private fun syncTileUi(overrideSubtitle: String? = null) {
        val tile = qsTile ?: return
        val config = PrefsStore.loadConfig(this)
        tile.state = if (config.enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = overrideSubtitle ?: if (config.enabled) {
            PrefsStore.loadLastStatus(this)
        } else {
            "꺼짐 (${config.restoreHz.toInt()}Hz)"
        }
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, GameHzTileService::class.java)
                )
            }
        }
    }
}
