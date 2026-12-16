package com.flight.traffic.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val Typography.sectionTitle: TextStyle
    get() = titleMedium.copy(fontWeight = FontWeight.SemiBold)

internal val Typography.pageHeaderTitle: TextStyle
    get() = sectionTitle.copy(fontSize = 18.sp)

internal val Typography = Typography().let { defaults ->
    defaults.copy(
        headlineLarge = TextStyle(
            fontSize = 32.sp, lineHeight = defaults.headlineLarge.lineHeight, fontWeight = FontWeight.Bold,
        ),
        titleMedium = TextStyle(
            fontSize = 16.sp, lineHeight = defaults.titleMedium.lineHeight, fontWeight = FontWeight.Medium,
        ),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = defaults.bodyMedium.lineHeight),
    )
}
