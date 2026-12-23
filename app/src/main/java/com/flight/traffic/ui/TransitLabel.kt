package com.flight.traffic.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.flight.traffic.R

@Composable
internal fun TransitLabel(
    @DrawableRes icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    supporting: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val station = icon == R.drawable.ic_bus_stop
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = MaterialTheme.shapes.small,
            color = if (station) colors.tertiaryContainer else colors.primaryContainer,
            contentColor = if (station) colors.onTertiaryContainer else colors.onPrimaryContainer,
        ) {
            Icon(painterResource(icon), null, Modifier.padding(9.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                    supporting()
                }
            }
        }
    }
}
