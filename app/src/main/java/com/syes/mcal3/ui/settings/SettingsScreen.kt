package com.syes.mcal3.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.syes.mcal3.R
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.settings.HapticStrength
import com.syes.mcal3.domain.settings.NumberFormatOption
import com.syes.mcal3.domain.settings.ThemeMode
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.ui.theme.CalcPalette
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: UserSettings,
    palette: CalcPalette,
    onIntent: (SettingsIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.SemiBold) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background),
            windowInsets = WindowInsets(0),
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(stringResource(R.string.settings_appearance), palette) {
                Label(stringResource(R.string.settings_theme))
                Segmented(
                    options = ThemeMode.entries,
                    selected = state.themeMode,
                    label = {
                        stringResource(
                            when (it) {
                                ThemeMode.System -> R.string.theme_system
                                ThemeMode.Light -> R.string.theme_light
                                ThemeMode.Dark -> R.string.theme_dark
                            },
                        )
                    },
                    palette = palette,
                    tag = "theme",
                    onSelect = { onIntent(SettingsIntent.SetTheme(it)) },
                )
                SwitchRow(
                    title = stringResource(R.string.settings_dynamic),
                    body = stringResource(R.string.settings_dynamic_body),
                    checked = state.dynamicColor,
                    palette = palette,
                    tag = "dynamic_color",
                    onChange = { onIntent(SettingsIntent.SetDynamicColor(it)) },
                )
            }

            Section(stringResource(R.string.settings_numbers), palette) {
                Label(stringResource(R.string.settings_number_format))
                val locale = LocalConfiguration.current.locales[0]
                val sample = BigDecimal("1234567.89")
                Column(Modifier.selectableGroup()) {
                    NumberFormatOption.entries.forEach { option ->
                        val example = NumberFormatter.display(sample, state.copy(numberFormat = option).numberStyle(locale))
                        val title = when (option) {
                            NumberFormatOption.Auto -> stringResource(R.string.format_auto, example)
                            else -> example
                        }
                        RadioRow(title, state.numberFormat == option, palette, "format_${option.name}") {
                            onIntent(SettingsIntent.SetNumberFormat(option))
                        }
                    }
                }
                SwitchRow(
                    title = stringResource(R.string.settings_grouping),
                    body = stringResource(R.string.settings_grouping_body),
                    checked = state.grouping,
                    palette = palette,
                    tag = "grouping",
                    onChange = { onIntent(SettingsIntent.SetGrouping(it)) },
                )
                Label(stringResource(R.string.settings_angle))
                Segmented(
                    options = AngleUnit.entries,
                    selected = state.angleUnit,
                    label = { stringResource(if (it == AngleUnit.Degrees) R.string.angle_degrees else R.string.angle_radians) },
                    palette = palette,
                    tag = "angle",
                    onSelect = { onIntent(SettingsIntent.SetAngleUnit(it)) },
                )
            }

            Section(stringResource(R.string.settings_feedback), palette) {
                Label(stringResource(R.string.settings_vibration))
                Segmented(
                    options = HapticStrength.entries,
                    selected = state.haptics,
                    label = {
                        stringResource(
                            when (it) {
                                HapticStrength.Off -> R.string.haptics_off
                                HapticStrength.Light -> R.string.haptics_light
                                HapticStrength.Medium -> R.string.haptics_medium
                                HapticStrength.Strong -> R.string.haptics_strong
                            },
                        )
                    },
                    palette = palette,
                    tag = "haptics",
                    onSelect = { onIntent(SettingsIntent.SetHaptics(it)) },
                )
                SwitchRow(
                    title = stringResource(R.string.settings_sounds),
                    body = stringResource(R.string.settings_sounds_body),
                    checked = state.keySounds,
                    palette = palette,
                    tag = "key_sounds",
                    onChange = { onIntent(SettingsIntent.SetKeySounds(it)) },
                )
            }

            Section(stringResource(R.string.settings_calculators), palette) {
                Text(
                    stringResource(R.string.settings_rename_tip),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onIntent(SettingsIntent.ResetNames) },
                    enabled = state.names.any { it.isNotBlank() },
                    modifier = Modifier.testTag("reset_names"),
                ) {
                    Text(stringResource(R.string.settings_reset_names))
                }
            }

            val context = LocalContext.current
            val version = remember(context) {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            }
            Text(
                stringResource(R.string.settings_version, version),
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Section(title: String, palette: CalcPalette, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(palette.surface)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.accent,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .semantics { heading() },
        )
        content()
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    palette: CalcPalette,
    tag: String,
    onSelect: (T) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = palette.accent,
                    activeContentColor = palette.onAccent,
                    activeBorderColor = palette.accent,
                    inactiveContainerColor = palette.surface,
                    inactiveContentColor = palette.onSurface,
                    inactiveBorderColor = palette.function,
                ),
                icon = {},
                label = { Text(label(option), maxLines = 1) },
                modifier = Modifier.testTag("${tag}_$i"),
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    palette: CalcPalette,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(top = 8.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .testTag(tag),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedTrackColor = palette.function,
                uncheckedBorderColor = palette.onSurfaceVariant,
                uncheckedThumbColor = palette.onSurfaceVariant,
            ),
        )
    }
}

@Composable
private fun RadioRow(title: String, selected: Boolean, palette: CalcPalette, tag: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag(tag),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = palette.onSurfaceVariant),
        )
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
    }
}
