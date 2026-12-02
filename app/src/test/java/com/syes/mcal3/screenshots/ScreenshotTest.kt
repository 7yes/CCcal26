package com.syes.mcal3.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.syes.mcal3.domain.settings.ThemeMode
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.ui.ScreenHarness
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

/**
 * Golden images in app/src/test/screenshots.
 * Record: ./gradlew recordRoborazziDebug   Verify: ./gradlew verifyRoborazziDebug
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Before fun fixedZone() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    private fun capture(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun ScreenHarness.typeExample() = listOf("1", "2", "5", "0", "×", "1", "8", "%").forEach {
        rule.onNodeWithTag("key_$it").performClick()
    }

    private fun calculator(theme: ThemeMode, selected: Int, scientific: Boolean = false) {
        val h = ScreenHarness(UserSettings(themeMode = theme, selected = selected, scientific = scientific))
        rule.setContent { h.Calculator() }
        h.typeExample()
        capture("calculator_${theme.name.lowercase()}_${selected + 1}" + if (scientific) "_scientific" else "")
    }

    @Test fun calculatorLight1() = calculator(ThemeMode.Light, 0)
    @Test fun calculatorLight2() = calculator(ThemeMode.Light, 1)
    @Test fun calculatorLight3() = calculator(ThemeMode.Light, 2)
    @Test fun calculatorDark1() = calculator(ThemeMode.Dark, 0)
    @Test fun calculatorDark2() = calculator(ThemeMode.Dark, 1)
    @Test fun calculatorDark3() = calculator(ThemeMode.Dark, 2)
    @Test fun calculatorScientificDark() = calculator(ThemeMode.Dark, 0, scientific = true)
    @Test fun calculatorScientificLight() = calculator(ThemeMode.Light, 1, scientific = true)

    @Test fun calculatorWithMemoryAndName() {
        val h = ScreenHarness(
            UserSettings(themeMode = ThemeMode.Dark, names = listOf("Groceries", "", ""), memory = listOf("42.5", null, null)),
        )
        rule.setContent { h.Calculator() }
        h.typeExample()
        capture("calculator_memory_named")
    }

    @Test fun history() {
        val h = ScreenHarness(UserSettings(themeMode = ThemeMode.Dark))
        runBlocking {
            h.history.record(0, "1250×18%", "225", 1_764_680_000_000)
            h.history.record(0, "84.5÷3", "28.1666666666667", 1_764_690_000_000)
            h.history.record(0, "2.75×2", "5.5", 1_764_700_000_000)
            h.history.setPinned(1, true)
            h.history.setNote(2, "Bus fare")
        }
        rule.setContent { h.History() }
        capture("history_dark")
    }

    @Test fun toolsTip() {
        val h = ScreenHarness(UserSettings(themeMode = ThemeMode.Light))
        rule.setContent { h.Tools(prefill = "84.5") }
        rule.onNodeWithTag("people_plus").performClick()
        rule.onNodeWithTag("people_plus").performClick()
        capture("tools_tip_light")
    }

    @Test fun toolsConverter() {
        val h = ScreenHarness(UserSettings(themeMode = ThemeMode.Dark, selected = 1))
        rule.setContent { h.Tools() }
        rule.onNodeWithTag("tab_Converter").performClick()
        capture("tools_converter_dark")
    }

    @Test fun settingsLight() {
        val h = ScreenHarness(UserSettings(themeMode = ThemeMode.Light))
        rule.setContent { h.Settings() }
        capture("settings_light")
    }

    @Test fun settingsDark() {
        val h = ScreenHarness(UserSettings(themeMode = ThemeMode.Dark, selected = 2))
        rule.setContent { h.Settings() }
        capture("settings_dark")
    }
}
