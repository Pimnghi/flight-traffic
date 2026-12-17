package com.flight.traffic.feature.navigation

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun SlidingPageDialog(
    onDismiss: () -> Unit,
    onNestedBack: (() -> Unit)? = null,
    content: @Composable (close: () -> Unit) -> Unit,
) {
    var closing by remember { mutableStateOf(false) }
    val overlays = LocalPageOverlays.current
    DisposableEffect(overlays, closing) {
        val active = overlays?.takeUnless { closing }
        if (active != null) active.value++
        onDispose { if (active != null) active.value-- }
    }
    val close = { closing = true }
    val dismiss by rememberUpdatedState(onDismiss)
    Dialog(
        onDismissRequest = onNestedBack ?: close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        val lightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f
        @Suppress("DEPRECATION")
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            if (Build.VERSION.SDK_INT < 35) {
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBackground
                isAppearanceLightNavigationBars = lightBackground
            }
        }
        val offset = remember { Animatable(1f) }
        LaunchedEffect(closing) {
            offset.animateTo(if (closing) 1f else 0f, tween(PAGE_SLIDE_MS))
            if (closing) dismiss()
        }
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * offset.value }) {
            content(close)
        }
    }
}
