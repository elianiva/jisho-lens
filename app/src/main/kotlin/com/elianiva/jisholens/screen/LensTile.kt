package com.elianiva.jisholens.screen

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.core.content.ContextCompat
import com.elianiva.jisholens.R

/** True when Android can add the Screen lens tile for the reader in one tap (13 and later). */
val canAddLensTile: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Asks the system to add the Screen lens tile to Quick Settings. [onResult] gets true
 * when the tile is in place, including when it already was.
 */
fun Context.addLensTile(onResult: (Boolean) -> Unit = {}) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        onResult(false)
        return
    }
    val manager = getSystemService(StatusBarManager::class.java) ?: return onResult(false)
    runCatching {
        manager.requestAddTileService(
            ComponentName(this, LensTileService::class.java),
            getString(R.string.screen_lens_tile),
            Icon.createWithResource(this, R.drawable.ic_screen_lens),
            ContextCompat.getMainExecutor(this),
        ) { result ->
            onResult(
                result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                    result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED,
            )
        }
    }.onFailure { onResult(false) }
}
