package com.elianiva.jisholens.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.elianiva.jisholens.data.DictionaryDownload
import com.elianiva.jisholens.data.DictionarySource
import com.elianiva.jisholens.data.ImportService

/**
 * Returns an action that opens the file picker and starts the import service for the chosen
 * archive, once the notification permission is asked.
 */
@Composable
fun rememberDictionaryImporter(): () -> Unit {
    val context = LocalContext.current
    val afterAsking = rememberNotificationRequest()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) afterAsking { ImportService.start(context, uri) }
    }
    return remember(picker) { { picker.launch(arrayOf("*/*")) } }
}

/**
 * Returns an action that downloads the given catalogue entries and imports them in one
 * foreground session, in order, once the notification permission is asked. Entries without
 * a publisher URL are never passed here; their card opens the page instead.
 */
@Composable
fun rememberDictionaryDownloader(): (List<DictionarySource>) -> Unit {
    val context = LocalContext.current
    val afterAsking = rememberNotificationRequest()
    return { sources ->
        val downloads = sources.mapNotNull { source ->
            source.url?.let { DictionaryDownload(it, source.title) }
        }
        afterAsking { ImportService.download(context, downloads) }
    }
}

/**
 * Returns a function that runs the work it is given. On Android 13 and later it asks for the
 * notification permission first, so the foreground notification can show progress outside the
 * app, and runs the work whatever the answer.
 */
@Composable
private fun rememberNotificationRequest(): (work: () -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.invoke()
        pending = null
    }
    return { work ->
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pending = work
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            work()
        }
    }
}
