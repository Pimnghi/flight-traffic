package com.flight.traffic.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flight.traffic.ui.theme.sectionTitle

@Composable
internal fun CenteredHint(
    icon: Int,
    label: Int,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val action = if (onClick == null) Modifier else Modifier.clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
            Icon(painterResource(icon), actionLabel, Modifier.size(if (onClick == null) 40.dp else ActionSize).then(action), MaterialTheme.colorScheme.primary)
            Text(
                stringResource(label),
                style = MaterialTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
