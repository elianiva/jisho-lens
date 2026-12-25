package com.elianiva.jisholens.data

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.elianiva.jisholens.JishoLensApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportServiceTest {
    @Test
    fun `a failed import leaves a notification that says so`() {
        val app = ApplicationProvider.getApplicationContext<JishoLensApp>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val archive = Uri.parse("content://files/dictionary.zip")
        shadowOf(app.contentResolver).registerInputStreamSupplier(archive) { throw FileNotFoundException("The file is gone") }
        ImportService.start(app, archive)
        val intent: Intent = shadowOf(app).nextStartedService

        val service = Robolectric.buildService(ImportService::class.java, intent).create().startCommand(0, 1).get()

        val end = System.currentTimeMillis() + 10_000
        while (!shadowOf(service).isStoppedBySelf) {
            assertTrue("the import did not end", System.currentTimeMillis() < end)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        val left = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals("Import failed", left.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("The file is gone", left.extras.getString(Notification.EXTRA_TEXT))
        // Nothing runs any more, so it shows no progress, and the reader can swipe it away.
        assertEquals(false, left.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
        assertEquals(0, left.flags and Notification.FLAG_ONGOING_EVENT)
    }
}
