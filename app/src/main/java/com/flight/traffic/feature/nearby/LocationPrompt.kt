package com.flight.traffic.feature.nearby

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.flight.traffic.R
import com.flight.traffic.domain.repository.NearbyStatus
import com.flight.traffic.ui.CenteredHint
import com.flight.traffic.ui.primaryTitleHeightPx

@Composable
internal fun LocationPrompt(status: NearbyStatus) {
    val context = LocalContext.current
    val permission = status == NearbyStatus.PermissionRequired
    var failed by remember(status) { mutableStateOf(false) }
    val label = when {
        failed && permission -> R.string.permission_settings_help
        failed -> R.string.location_settings_help
        permission -> R.string.nearby_permission
        else -> R.string.nearby_disabled
    }
    // Mirror the header below the content to center the hint on the page.
    val height = primaryTitleHeightPx()
    CenteredHint(
        icon = R.drawable.ic_pin,
        label = label,
        modifier = Modifier.fillMaxSize().padding(bottom = with(LocalDensity.current) { height.toDp() }),
        actionLabel = stringResource(R.string.open_location_settings),
        onClick = { failed = !openLocationSettings(context, permission) },
    )
}

internal fun openLocationSettings(context: Context, permission: Boolean): Boolean {
    val intent = if (permission) {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    } else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
