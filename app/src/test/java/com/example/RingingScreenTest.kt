package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.alarm.Ringing
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.ui.screens.RingingScreen
import com.example.ui.theme.FajrAlarmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ar-rMA-w360dp-h760dp-mdpi")
class RingingScreenTest {
    @get:Rule val compose = createComposeRule()
    private val alarm = AlarmEntity(hour = 5, minute = 0, dismissMethod = DismissMethod.MATH.name)

    @Test fun stopStartsTheChosenChallengeWithoutSilencingTheAlarm() {
        var showChallenge by mutableStateOf(false)
        val ring = Ringing(alarm)
        compose.setContent {
            FajrAlarmTheme(true) {
                RingingScreen(ring, "AR", showChallenge, { showChallenge = true }, { error("Unsolved") }, {}, {})
            }
        }
        compose.onNodeWithText("ما الناتج؟").assertDoesNotExist()
        compose.onNodeWithText("غفوة").assertIsDisplayed().assertWidthIsAtLeast(100.dp)
        compose.onNodeWithText("إيقاف").assertIsDisplayed().assertWidthIsAtLeast(100.dp).performClick()
        compose.onNodeWithText("ما الناتج؟").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-rMA-w640dp-h320dp-land-mdpi")
    fun snoozeIsAvailableInLandscapeUntilTheLastOneIsUsed() {
        var snoozes = 0
        var ring by mutableStateOf(Ringing(alarm))
        compose.setContent {
            FajrAlarmTheme(true) {
                RingingScreen(ring, "AR", false, {}, {}, { snoozes++ }, {})
            }
        }
        compose.onNodeWithText("غفوة").assertIsDisplayed().performClick()
        assertEquals(1, snoozes)
        ring = Ringing(alarm.copy(snoozeCount = alarm.maxSnoozes))
        compose.onNodeWithText("غفوة").assertDoesNotExist()
        compose.onNodeWithText("انتهت الغفوات").assertIsDisplayed()
        compose.onNodeWithText("إيقاف").assertIsDisplayed()
    }
}
