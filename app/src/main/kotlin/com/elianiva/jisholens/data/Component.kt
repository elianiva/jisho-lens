package com.elianiva.jisholens.data

/**
 * One part of the app that is fetched after install and kept on the device.
 *
 * Components download when the app opens, not when their feature is first used,
 * so a scan or a lookup never starts a download behind the reader's back.
 */
interface Component {
    val id: String

    /** The name the download indicator shows. */
    val title: String

    /** True when the component is on the device and its feature can run. */
    suspend fun isInstalled(): Boolean

    /**
     * Downloads the component and suspends until it is usable.
     *
     * [onProgress] receives 0 to 100, or null while the size is unknown. Returns
     * false when the download failed.
     */
    suspend fun install(onProgress: (Int?) -> Unit): Boolean
}

/** How far a component is from being usable. */
sealed interface ComponentState {
    /** The app is asking the platform whether the component is on the device. */
    data object Checking : ComponentState

    /** The component is arriving. [percent] is null while the size is unknown. */
    data class Downloading(val percent: Int?) : ComponentState

    /** The component is on the device. */
    data object Ready : ComponentState

    /** The download did not finish. The next app start tries again. */
    data object Failed : ComponentState
}

/** What the download indicator shows for one component. */
data class ComponentStatus(
    val id: String,
    val title: String,
    val state: ComponentState,
)
