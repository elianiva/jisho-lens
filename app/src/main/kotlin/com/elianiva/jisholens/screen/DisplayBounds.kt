package com.elianiva.jisholens.screen

import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager

/**
 * The whole display in screen coordinates, including the system bars.
 *
 * Screen sharing mirrors the whole display, system bars included, so the virtual
 * display must match it. The app's usable area would be the wrong size and would
 * scale the page.
 */
internal fun Context.displayBounds(): Rect {
    val manager = getSystemService(WindowManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        return manager.currentWindowMetrics.bounds
    }
    val point = Point()
    @Suppress("DEPRECATION")
    manager.defaultDisplay.getRealSize(point)
    return Rect(0, 0, point.x, point.y)
}
