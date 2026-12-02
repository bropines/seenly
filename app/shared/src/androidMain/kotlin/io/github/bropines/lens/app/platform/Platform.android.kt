package io.github.bropines.lens.app.platform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext

actual fun androidx.compose.ui.graphics.ImageBitmap.encodePng(): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
    return out.toByteArray()
}

@Composable
actual fun platformDynamicColorScheme(dark: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

/**
 * A screen that sets the bars' icons for itself while it is open (the camera, whose background is
 * not the theme's): true for dark icons, false for light ones, null to follow the theme.
 */
object SystemBarsOverride {
    internal var lightIcons by androidx.compose.runtime.mutableStateOf<Boolean?>(null)
    private var generation by androidx.compose.runtime.mutableIntStateOf(0)
    internal val refreshes: Int get() = generation

    /** Sets the bars again: something outside Compose (the splash screen leaving) has reset them. */
    fun refresh() { generation++ }
}

@androidx.compose.runtime.Composable
actual fun PlatformSystemBars(dark: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    val light = SystemBarsOverride.lightIcons ?: !dark
    // Again after every configuration change too (language, dark mode, turning): the window
    // resets the bars' appearance from its theme then.
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    // Read so that a refresh() recomposes this and sets the bars again.
    @Suppress("UNUSED_VARIABLE") val refreshes = SystemBarsOverride.refreshes
    val current = androidx.compose.runtime.rememberUpdatedState(light)
    androidx.compose.runtime.SideEffect { setBarIcons(view, light) }
    androidx.compose.runtime.LaunchedEffect(configuration) {
        // The reset can come after this frame; once more a moment later.
        kotlinx.coroutines.delay(100)
        setBarIcons(view, current.value)
    }
    // Something outside the app can put the icons back to the system's dark mode while the app's
    // theme differs: seen after the screen-capture consent over the app. Set them again whenever
    // the app comes back to the front or its window gets the focus back.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle, view) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val again = Runnable { setBarIcons(view, current.value) }
        fun reassert() {
            setBarIcons(view, current.value)
            handler.removeCallbacks(again)
            handler.postDelayed(again, 150)
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) reassert()
        }
        val focus = android.view.ViewTreeObserver.OnWindowFocusChangeListener { focused -> if (focused) reassert() }
        lifecycle.addObserver(observer)
        view.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        onDispose {
            handler.removeCallbacks(again)
            lifecycle.removeObserver(observer)
            if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnWindowFocusChangeListener(focus)
        }
    }
}

private fun setBarIcons(view: android.view.View, light: Boolean) {
    val window = (view.context as? android.app.Activity)?.window ?: return
    androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
        // Always set: enableEdgeToEdge() sets them by the system's dark mode through the platform
        // controller, and reading them back through this one can tell the wrong story.
        isAppearanceLightStatusBars = light
        isAppearanceLightNavigationBars = light
    }
}
