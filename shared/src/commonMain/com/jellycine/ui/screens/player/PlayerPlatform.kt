package com.jellycine.ui.screens.player

/**
 * Window, display and audio controls the player screen needs from the host platform.
 * Android implements it over Activity/Window/AudioManager, iOS over UIKit.
 */
interface PlayerPlatform {
    /** Landscape, keep the screen on and hide the system bars for the duration of playback. */
    fun enterPlayerMode()

    /** Undo [enterPlayerMode]; optionally put the device volume back to what it was. */
    fun exitPlayerMode(restoreVolume: Boolean)

    fun hideSystemBars()

    /** Window brightness in 0.01..1, or null to go back to the system setting. */
    fun setBrightness(level: Float?)

    /** Current device brightness in 0.01..1, or null when it can't be read. */
    fun deviceBrightness(): Float?

    /** Device media volume in 0..1. */
    fun deviceVolume(): Float

    fun setDeviceVolume(level: Float)

    /** Switch the display to an HDR color mode; false restores the previous mode. */
    fun setHdrMode(enabled: Boolean)

    /**
     * Whether [setPortraitOrientation] actually rotates the player.
     * Hosts without an orientation lock (iOS) keep the default and the
     * overlay hides its Orientation row instead of offering a no-op.
     */
    val supportsOrientationToggle: Boolean
        get() = false

    /**
     * User override of the landscape lock from [enterPlayerMode]:
     * true pins portrait (e.g. for 9:16 video), false returns to
     * sensor landscape. [exitPlayerMode] still restores whatever
     * orientation the host had before the player opened.
     */
    fun setPortraitOrientation(portrait: Boolean) = Unit

    /** True while the user has pinned portrait via [setPortraitOrientation]. */
    val isPortraitPinned: Boolean
        get() = false
}
