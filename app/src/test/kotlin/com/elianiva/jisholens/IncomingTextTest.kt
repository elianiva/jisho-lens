package com.elianiva.jisholens

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Text that another app shares to this one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IncomingTextTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `shared text opens once, not again when the screen turns`() {
        val share = Intent(app, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "猫")
        ActivityScenario.launch<MainActivity>(share).use { scenario ->
            assertEquals(LookupActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
            scenario.recreate()
            assertNull(shadowOf(app).nextStartedActivity)
        }
    }
}
