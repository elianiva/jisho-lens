package com.elianiva.jisholens.screen

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.elianiva.jisholens.R

/**
 * The way in while another app is on screen. The tile collapses the shade and opens
 * [LensActivity], which asks for screen sharing the first time after each unlock and
 * then freezes the page. The tile is active while a sharing session is open.
 */
class LensTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = if (ScreenCaptureService.instance != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.screen_lens_tile)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = if (ScreenCaptureService.instance != null) getString(R.string.screen_lens_tile_sharing) else null
            }
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = LensActivity.intent(this, fromShade = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            @Suppress("DEPRECATION")
            @SuppressLint("StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
