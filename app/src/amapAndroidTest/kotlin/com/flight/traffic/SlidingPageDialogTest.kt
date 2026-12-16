package com.flight.traffic

import com.flight.traffic.ui.BackButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.flight.traffic.feature.navigation.PAGE_SLIDE_MS
import com.flight.traffic.feature.navigation.SlidingPageDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SlidingPageDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dismissOnceAfterExit() {
        val dismissals = mutableStateOf(0)
        compose.setContent {
            if (dismissals.value == 0) {
                SlidingPageDialog({ dismissals.value++ }) { close ->
                    BackButton(onClick = { close(); close() })
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithContentDescription("返回").performClick()
            compose.mainClock.advanceTimeBy(PAGE_SLIDE_MS / 2L)
            assertEquals(0, dismissals.value)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithContentDescription("返回").assertDoesNotExist()
        assertEquals(1, dismissals.value)
    }
}
