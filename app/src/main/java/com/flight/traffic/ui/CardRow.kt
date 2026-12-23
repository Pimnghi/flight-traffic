package com.flight.traffic.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flight.traffic.feature.settings.SettingsTextInset

// Keep a 48dp touch target and allow wrapped or enlarged text to grow.
internal fun Modifier.cardRow(twoLines: Boolean = false, horizontal: Dp = SettingsTextInset): Modifier =
    heightIn(min = if (twoLines) 64.dp else 48.dp)
        .padding(horizontal = horizontal, vertical = if (twoLines) 6.dp else 8.dp)
