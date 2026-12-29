package com.elianiva.jisholens.lens

import android.content.Context
import android.util.Size
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.awaitCancellation
import java.nio.ByteBuffer
import java.util.concurrent.Executors

/**
 * Sends the back camera's frames to [reader] until the caller cancels it, and hands the camera to
 * [onCamera]. Throws when the phone has no back camera.
 *
 * There is no separate preview. The screen draws the frame that the tracker saw, so the marks and
 * the text under them always come from the same moment.
 */
internal suspend fun runCamera(context: Context, owner: LifecycleOwner, rotation: Int, reader: LiveReader, onCamera: (Camera) -> Unit): Nothing {
    val provider = ProcessCameraProvider.awaitInstance(context)
    val thread = Executors.newSingleThreadExecutor { task -> Thread(task, "live-camera") }
    val frames = ImageAnalysis.Builder()
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO))
                .setResolutionStrategy(ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                .build(),
        )
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        .setOutputImageRotationEnabled(true)
        .setTargetRotation(rotation)
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .build()
    frames.setAnalyzer(thread) { image -> image.use { it.sendTo(reader) } }
    try {
        provider.unbindAll()
        onCamera(provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, frames))
        awaitCancellation()
    } finally {
        provider.unbind(frames)
        frames.clearAnalyzer()
        thread.shutdown()
    }
}

private fun ImageProxy.sendTo(reader: LiveReader) {
    val plane = planes[0]
    val whole = plane.rowStride * height
    val pixels = if (plane.buffer.capacity() >= whole) {
        plane.buffer
    } else {
        // Some phones leave the padding off the last row.
        ByteBuffer.allocateDirect(whole).also { it.put(plane.buffer) }
    }
    reader.onFrame(pixels, width, height, plane.rowStride)
}
