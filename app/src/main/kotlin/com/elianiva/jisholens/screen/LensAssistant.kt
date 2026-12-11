package com.elianiva.jisholens.screen

import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.app.voiceinteraction.VoiceInteractionManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.elianiva.jisholens.JishoLensApp

/**
 * The way in while another app is on screen. With Jisho Lens set as the digital assistant,
 * the assistant gesture makes Android take a screenshot before anything else draws, and
 * [LensSession] hands it to [LensActivity]. There is no consent dialog, no running session,
 * and no wait for the screen to settle.
 */
class LensInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        (application as JishoLensApp).container.warmUpLens()
    }
}

class LensSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = LensSession(this)
}

private class LensSession(context: Context) : VoiceInteractionSession(context) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        (context.applicationContext as JishoLensApp).container.warmUpLens()
        // Without this flag Android sends no screenshot at all, so nothing else will open the lens.
        if (showFlags and SHOW_WITH_SCREENSHOT == 0) open(null, noAccess = true)
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        // A null screenshot means the app on screen is secure, unless the reader withheld the screen.
        // The screenshot can be a hardware bitmap, whose pixels the protection check and OCR cannot read.
        val page = if (screenshot?.config == Bitmap.Config.HARDWARE) screenshot.copy(Bitmap.Config.ARGB_8888, false) else screenshot
        open(page, noAccess = page == null && !context.canReadScreen())
    }

    private fun open(page: Bitmap?, noAccess: Boolean) {
        LensActivity.handOff(page, noAccess)
        val intent = LensActivity.intent(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startAssistantActivity(intent) else context.startActivity(intent)
        hide()
    }
}

/** True when Jisho Lens is the digital assistant, so the assistant gesture opens the lens. */
fun Context.isLensAssistant(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
    } else {
        Settings.Secure.getString(contentResolver, "voice_interaction_service")?.startsWith("$packageName/") == true
    }

/** Whether Jisho Lens is the digital assistant, checked again each time the screen resumes. */
@Composable
fun rememberIsLensAssistant(): Boolean {
    val context = LocalContext.current
    var assistant by remember { mutableStateOf(context.isLensAssistant()) }
    LifecycleResumeEffect(context) {
        assistant = context.isLensAssistant()
        onPauseOrDispose {}
    }
    return assistant
}

/** Opens the system screen where the reader picks the digital assistant and its screen access. */
fun Context.openAssistantSettings() {
    val intent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intent) }
        .onFailure { runCatching { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

/**
 * Asks for the screen when Android 17 lets the reader grant it to the assistant directly,
 * and opens the assistant settings otherwise, where "Use screenshot" lives.
 */
@SuppressLint("NewApi", "FlaggedApi") // screenContext checks the version.
fun Context.requestScreenAccess() {
    val request = screenContext { manager ->
        manager.takeIf { it.readScreenContextRequestState == VoiceInteractionManager.READ_SCREEN_CONTEXT_REQUEST_STATE_REQUESTABLE }
            ?.createRequestReadScreenContextIntent()
    }
    if (request == null || runCatching { startActivity(request.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
        openAssistantSettings()
    }
}

/** False when the reader turned off "Use screenshot" or withheld the screen from the assistant. */
@SuppressLint("NewApi", "FlaggedApi") // screenContext checks the version.
private fun Context.canReadScreen(): Boolean {
    val screenshots = runCatching { Settings.Secure.getInt(contentResolver, "assist_screenshot_enabled", 1) != 0 }.getOrDefault(true)
    return screenshots && screenContext { it.canReadScreenContext() } != false
}

/** Runs [block] on Android 17's screen-context API; null where the API or its flag is missing. */
@SuppressLint("NewApi", "FlaggedApi")
private fun <T> Context.screenContext(block: (VoiceInteractionManager) -> T): T? {
    if (Build.VERSION.SDK_INT < 37) return null
    return try {
        getSystemService(VoiceInteractionManager::class.java)?.let(block)
    } catch (_: LinkageError) {
        null
    } catch (_: RuntimeException) {
        null
    }
}
