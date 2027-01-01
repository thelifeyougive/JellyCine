package com.jellycine.ui.screens.player

import android.app.Activity
import android.content.*
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.core.view.*

class AndroidPlayerPlatform(context: Context) : PlayerPlatform {
    private val appContext = context.applicationContext
    private val activity: Activity? = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<Activity>()
        .firstOrNull()
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var originalColorMode: Int? = null
    // Guards enter/exit balance per instance: a spurious or repeated
    // exit must not decrement another player's count or restore
    // orientation under it.
    private var enteredPlayerMode = false

    override val supportsOrientationToggle: Boolean = true

    override val isPortraitPinned: Boolean
        get() = portraitPinned

    override fun enterPlayerMode() {
        val act = activity ?: return
        if (enteredPlayerMode) return
        enteredPlayerMode = true
        // Overlapping player instances (nav transition, detail player
        // over a downloads player, recreation) each get their own
        // platform object, so the saved pre-player state and the
        // active count live in the companion: only the first enter
        // captures what to restore, and only the last exit restores
        // it. Without this, one instance disposing mid-playback
        // restored the portrait/unspecified orientation under the
        // still-playing instance, and a second enter overwrote the
        // saved original with the landscape lock itself.
        if (activePlayerCount == 0) {
            savedOrientation = act.requestedOrientation
            // layoutInDisplayCutoutMode is API 28+; minSdk is 27.
            savedCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                act.window.attributes.layoutInDisplayCutoutMode
            } else {
                null
            }
            savedVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            portraitPinned = false
        }
        activePlayerCount++
        // SENSOR_LANDSCAPE forces landscape on entry (both landscape
        // sides, ignoring the system auto-rotate lock) instead of
        // letterboxing 16:9 video into a portrait window. Re-asserted
        // on every enter so a stale restore can't leave it portrait
        // (unless the user pinned portrait, handled just below).
        // A fresh (first) entry forces landscape; an overlapping
        // entry keeps the existing portrait pin instead of silently
        // un-pinning under the player that set it.
        act.requestedOrientation = if (portraitPinned) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        // Let the video and scrims extend into the punch-hole area on
        // the short edges; the overlay keeps its controls clear via
        // displayCutout insets. Without this the window is inset away
        // from the cutout, leaving a black bar on the camera side.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = act.window.attributes
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            act.window.attributes = params
        }
        act.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
    }

    override fun exitPlayerMode(restoreVolume: Boolean) {
        val act = activity ?: return
        if (!enteredPlayerMode) return
        enteredPlayerMode = false
        if (activePlayerCount > 0) activePlayerCount--
        // Another player instance is still on screen; it owns the
        // landscape lock, bars and volume until it exits.
        if (activePlayerCount > 0) return
        act.requestedOrientation = savedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        savedOrientation = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = act.window.attributes
            params.layoutInDisplayCutoutMode = savedCutoutMode
                ?: WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            act.window.attributes = params
            savedCutoutMode = null
        }
        act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (restoreVolume) {
            // Companion-held: the instance that captured the volume
            // may have exited while another player was still active.
            savedVolume?.let { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
        }
        savedVolume = null
        portraitPinned = false
        setBrightness(null)
        WindowCompat.getInsetsController(act.window, act.window.decorView)
            .show(WindowInsetsCompat.Type.systemBars())
    }

    override fun setPortraitOrientation(portrait: Boolean) {
        val act = activity ?: return
        // Only meaningful while a player holds the orientation lock;
        // exit still restores the pre-player orientation either way.
        if (activePlayerCount == 0) return
        portraitPinned = portrait
        act.requestedOrientation = if (portrait) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
    }

    private companion object {
        var activePlayerCount = 0
        var savedOrientation: Int? = null
        var savedCutoutMode: Int? = null
        var savedVolume: Int? = null
        var portraitPinned = false
    }

    override fun hideSystemBars() {
        val act = activity ?: return
        WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun setBrightness(level: Float?) {
        val act = activity ?: return
        val params = act.window.attributes
        params.screenBrightness = level ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        act.window.attributes = params
    }

    override fun deviceBrightness(): Float? = runCatching {
        Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            .toFloat()
            .div(255f)
            .coerceIn(0.01f, 1f)
    }.getOrNull()

    override fun deviceVolume(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return 0f
        return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    override fun setDeviceVolume(level: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val volume = (level * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
    }

    override fun setHdrMode(enabled: Boolean) {
        val window = activity?.window ?: return
        if (enabled) {
            if (originalColorMode == null) originalColorMode = window.colorMode
            window.colorMode = ActivityInfo.COLOR_MODE_HDR
            setDesiredHdrHeadroomCompat(window, 4.0f)
        } else {
            val original = originalColorMode ?: return
            window.colorMode = original
            setDesiredHdrHeadroomCompat(window, 1.0f)
            originalColorMode = null
        }
    }

    /**
     * Applies Window.setDesiredHdrHeadroom on Android 15+ via reflection.
     *
     * The API only exists on API 35+, but with R8 minification a direct call gets outlined
     * into a shared synthetic method whose unresolved reference throws NoSuchMethodError on
     * older devices (e.g. Android 14) even when the SDK_INT branch is never taken. Invoking
     * reflectively keeps any hard reference to the missing method out of the dex.
     */
    private fun setDesiredHdrHeadroomCompat(window: android.view.Window, headroom: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        runCatching {
            android.view.Window::class.java
                .getMethod("setDesiredHdrHeadroom", Float::class.javaPrimitiveType)
                .invoke(window, headroom)
        }
    }
}
