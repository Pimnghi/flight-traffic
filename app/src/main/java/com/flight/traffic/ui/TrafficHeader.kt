package com.flight.traffic.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flight.traffic.R
import com.flight.traffic.ui.theme.pageHeaderTitle

@Composable
internal fun PageTitle(@StringRes title: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(title),
        modifier.fillMaxWidth().semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
    )
}

@Composable
internal fun BackButton(onClick: () -> Unit, label: String = stringResource(R.string.detail_back)) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_back), contentDescription = label)
    }
}

@Composable
internal fun MenuChevron() {
    Icon(
        painter = painterResource(R.drawable.ic_back),
        contentDescription = null,
        modifier = Modifier.scale(scaleX = -1f, scaleY = 1f),
    )
}

@Composable
internal fun TrafficHeader(
    title: String,
    onBack: () -> Unit,
    @StringRes backLabel: Int = R.string.detail_back,
    action: @Composable () -> Unit = {},
) {
    BoxWithConstraints(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 8.dp)) {
        val stacked = maxWidth < 270.dp * LocalDensity.current.fontScale
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack, stringResource(backLabel))
                if (!stacked) {
                    HeaderTitle(title, Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                action()
            }
            if (stacked) HeaderTitle(title, Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun HeaderTitle(title: String, modifier: Modifier) {
    Text(title, modifier.semantics { heading() }, style = MaterialTheme.typography.pageHeaderTitle)
}
