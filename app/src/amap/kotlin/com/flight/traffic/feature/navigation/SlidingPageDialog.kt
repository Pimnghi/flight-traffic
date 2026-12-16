package com.flight.traffic.feature.navigation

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
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
