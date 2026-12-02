package com.syes.mcal3.ui.tools

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syes.mcal3.R
import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.tools.MeasureUnit
import com.syes.mcal3.domain.tools.PercentMode
import com.syes.mcal3.domain.tools.UnitCategory
import com.syes.mcal3.domain.tools.UnitConverter
import com.syes.mcal3.ui.theme.CalcPalette
import com.syes.mcal3.ui.theme.LocalNumberStyle
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    state: ToolsUiState,
    palette: CalcPalette,
    onIntent: (ToolsIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.tools_title), fontWeight = FontWeight.SemiBold) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background),
            windowInsets = WindowInsets(0),
        )
        PrimaryTabRow(
            selectedTabIndex = state.tab.ordinal,
            containerColor = palette.background,
            contentColor = palette.onSurface,
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(state.tab.ordinal, matchContentSize = true),
                    color = palette.accent,
                )
            },
            divider = {},
        ) {
            ToolTab.entries.forEach { tab ->
                Tab(
                    selected = state.tab == tab,
                    onClick = { onIntent(ToolsIntent.SelectTab(tab)) },
                    selectedContentColor = palette.accent,
                    unselectedContentColor = palette.onSurfaceVariant,
                    text = {
                        Text(
                            stringResource(
                                when (tab) {
                                    ToolTab.Tip -> R.string.tools_tip
                                    ToolTab.Percent -> R.string.tools_percent
                                    ToolTab.Converter -> R.string.tools_converter
                                },
                            ),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    },
                    modifier = Modifier.testTag("tab_${tab.name}"),
                )
            }
        }
        AnimatedContent(
            targetState = state.tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "toolTab",
            modifier = Modifier.weight(1f),
        ) { tab ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (tab) {
                    ToolTab.Tip -> TipTool(state, palette, onIntent)
                    ToolTab.Percent -> PercentTool(state, palette, onIntent)
                    ToolTab.Converter -> ConverterTool(state, palette, onIntent)
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Tip & split

private val TipPresets = listOf(10, 12, 15, 18, 20, 25)

@Composable
private fun TipTool(state: ToolsUiState, palette: CalcPalette, onIntent: (ToolsIntent) -> Unit) {
    val style = LocalNumberStyle.current
    NumberField(
        value = state.bill,
        label = stringResource(R.string.tip_bill),
        palette = palette,
        tag = "bill",
        onChange = { onIntent(ToolsIntent.SetBill(it)) },
    )

    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.tip_percent), style = MaterialTheme.typography.titleSmall, color = palette.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(
                "${state.tipPercent}%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.accent,
                modifier = Modifier.testTag("tip_percent_value"),
            )
        }
        Slider(
            value = state.tipPercent.toFloat(),
            onValueChange = { onIntent(ToolsIntent.SetTipPercent(it.toInt())) },
            valueRange = 0f..50f,
            steps = 49,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.function,
                activeTickColor = palette.accent.copy(alpha = 0f),
                inactiveTickColor = palette.function.copy(alpha = 0f),
            ),
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .testTag("tip_slider"),
        )
        ChipRow {
            TipPresets.forEach { p ->
                AccentChip("$p%", state.tipPercent == p, palette, "tip_$p") { onIntent(ToolsIntent.SetTipPercent(p)) }
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.tip_people),
            style = MaterialTheme.typography.titleSmall,
            color = palette.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Stepper(
            value = state.people,
            palette = palette,
            decreaseLabel = stringResource(R.string.tip_people_fewer),
            increaseLabel = stringResource(R.string.tip_people_more),
            onChange = { onIntent(ToolsIntent.SetPeople(it)) },
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
        Column(
            Modifier
                .weight(1f)
                .padding(end = 16.dp),
        ) {
            Text(stringResource(R.string.tip_round_up), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.tip_round_up_body),
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceVariant,
            )
        }
        Switch(
            checked = state.roundUp,
            onCheckedChange = { onIntent(ToolsIntent.SetRoundUp(it)) },
            colors = switchColors(palette),
            modifier = Modifier.testTag("round_up"),
        )
    }

    val tip = state.tip
    ResultCard(palette) {
        if (tip == null) {
            Text(stringResource(R.string.tip_enter_bill), color = palette.onSurfaceVariant)
        } else {
            val perPerson = NumberFormatter.displayFixed(tip.perPerson, 2, style)
            Text(
                stringResource(if (state.people == 1) R.string.tip_total_due else R.string.tip_each_pays),
                style = MaterialTheme.typography.labelLarge,
                color = palette.onSurfaceVariant,
            )
            HeroNumber(perPerson, palette, "tip_per_person")
            Spacer(Modifier.height(8.dp))
            DetailLine(stringResource(R.string.tip_tip), NumberFormatter.displayFixed(tip.tip, 2, style), palette)
            DetailLine(stringResource(R.string.tip_total), NumberFormatter.displayFixed(tip.total, 2, style), palette, "tip_total")
            if (state.people > 1) {
                DetailLine(stringResource(R.string.tip_tip_each), NumberFormatter.displayFixed(tip.tipPerPerson, 2, style), palette)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UseButton(stringResource(R.string.tip_use_each), palette, "use_per_person") {
                    onIntent(ToolsIntent.Use(NumberFormatter.toRaw(tip.perPerson)))
                }
                UseButton(stringResource(R.string.tip_use_total), palette, "use_total") {
                    onIntent(ToolsIntent.Use(NumberFormatter.toRaw(tip.total)))
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Percent

@Composable
private fun PercentTool(state: ToolsUiState, palette: CalcPalette, onIntent: (ToolsIntent) -> Unit) {
    val style = LocalNumberStyle.current
    ChipRow {
        PercentMode.entries.forEach { mode ->
            AccentChip(stringResource(mode.titleRes()), state.percentMode == mode, palette, "percent_${mode.name}") {
                onIntent(ToolsIntent.SetPercentMode(mode))
            }
        }
    }
    val (labelA, labelB) = percentLabels(state.percentMode)
    NumberField(state.percentA, stringResource(labelA), palette, "percent_a", allowNegative = true) {
        onIntent(ToolsIntent.SetPercentA(it))
    }
    NumberField(state.percentB, stringResource(labelB), palette, "percent_b", allowNegative = true) {
        onIntent(ToolsIntent.SetPercentB(it))
    }
    ResultCard(palette) {
        val raw = state.percentResult
        when {
            state.percentUndefined -> Text(stringResource(R.string.percent_undefined), color = palette.error)
            raw == null -> Text(stringResource(R.string.percent_enter_values), color = palette.onSurfaceVariant)
            else -> {
                val value = NumberFormatter.displayRaw(raw, style)
                val isPercent = state.percentMode == PercentMode.Change || state.percentMode == PercentMode.WhatPercent
                val shown = when {
                    state.percentMode == PercentMode.Change && BigDecimal(raw).signum() > 0 -> "+$value%"
                    isPercent -> "$value%"
                    else -> value
                }
                Text(
                    stringResource(state.percentMode.answerRes()),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onSurfaceVariant,
                )
                HeroNumber(shown, palette, "percent_result")
                Spacer(Modifier.height(12.dp))
                UseButton(stringResource(R.string.tools_use), palette, "use_percent") { onIntent(ToolsIntent.Use(raw)) }
            }
        }
    }
}

private fun percentLabels(mode: PercentMode): Pair<Int, Int> = when (mode) {
    PercentMode.PercentOf -> R.string.percent_label_percent to R.string.percent_label_of
    PercentMode.Discount -> R.string.percent_label_discount to R.string.percent_label_price
    PercentMode.Increase -> R.string.percent_label_increase to R.string.percent_label_value
    PercentMode.Change -> R.string.percent_label_from to R.string.percent_label_to
    PercentMode.WhatPercent -> R.string.percent_label_part to R.string.percent_label_whole
}

private fun PercentMode.titleRes(): Int = when (this) {
    PercentMode.PercentOf -> R.string.percent_mode_of
    PercentMode.Discount -> R.string.percent_mode_discount
    PercentMode.Increase -> R.string.percent_mode_increase
    PercentMode.Change -> R.string.percent_mode_change
    PercentMode.WhatPercent -> R.string.percent_mode_what
}

private fun PercentMode.answerRes(): Int = when (this) {
    PercentMode.PercentOf -> R.string.percent_answer_of
    PercentMode.Discount -> R.string.percent_answer_discount
    PercentMode.Increase -> R.string.percent_answer_increase
    PercentMode.Change -> R.string.percent_answer_change
    PercentMode.WhatPercent -> R.string.percent_answer_what
}

// ------------------------------------------------------------------------------------------------
// Unit converter

@Composable
private fun ConverterTool(state: ToolsUiState, palette: CalcPalette, onIntent: (ToolsIntent) -> Unit) {
    val style = LocalNumberStyle.current
    ChipRow {
        UnitCategory.entries.forEach { c ->
            AccentChip(stringResource(c.titleRes()), state.category == c, palette, "category_${c.name}") {
                onIntent(ToolsIntent.SetCategory(c))
            }
        }
    }
    val units = remember(state.category) { UnitConverter.unitsOf(state.category) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        NumberField(
            state.convertInput, stringResource(R.string.convert_value), palette, "convert_input",
            allowNegative = state.category == UnitCategory.Temperature,
            modifier = Modifier.weight(1f), horizontalPadding = 0.dp,
        ) { onIntent(ToolsIntent.SetConvertInput(it)) }
        UnitPicker(state.from, units, palette, "from_unit", Modifier.weight(1f)) { onIntent(ToolsIntent.SetFrom(it)) }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        FilledIconButton(
            onClick = { onIntent(ToolsIntent.Swap) },
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = palette.operator, contentColor = palette.onOperator),
            modifier = Modifier.testTag("swap"),
        ) {
            Icon(Icons.Outlined.SwapVert, contentDescription = stringResource(R.string.convert_swap))
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.weight(1f))
        UnitPicker(state.to, units, palette, "to_unit", Modifier.weight(1f)) { onIntent(ToolsIntent.SetTo(it)) }
    }

    ResultCard(palette) {
        val raw = state.convertResult
        if (raw == null) {
            Text(stringResource(R.string.convert_enter_value), color = palette.onSurfaceVariant)
        } else {
            Text(
                "${NumberFormatter.displayExpression(state.convertInput, style)} ${state.from.symbol} =",
                style = MaterialTheme.typography.labelLarge,
                color = palette.onSurfaceVariant,
            )
            HeroNumber("${NumberFormatter.displayRaw(raw, style)} ${state.to.symbol}", palette, "convert_result")
            Spacer(Modifier.height(12.dp))
            UseButton(stringResource(R.string.tools_use), palette, "use_convert") { onIntent(ToolsIntent.Use(raw)) }
        }
    }

    // Every other unit at a glance.
    val input = ToolsViewModel.parse(state.convertInput, style)
    if (input != null) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.convert_all_units),
                style = MaterialTheme.typography.titleSmall,
                color = palette.accent,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .semantics { heading() },
            )
            units.filter { it != state.from }.forEach { u ->
                val value = NumberFormatter.toRaw(UnitConverter.convert(input, state.from, u))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp),
                ) {
                    Text(u.label, color = palette.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(
                        "${NumberFormatter.displayRaw(value, style)} ${u.symbol}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private fun UnitCategory.titleRes(): Int = when (this) {
    UnitCategory.Length -> R.string.unit_length
    UnitCategory.Mass -> R.string.unit_mass
    UnitCategory.Temperature -> R.string.unit_temperature
    UnitCategory.Volume -> R.string.unit_volume
    UnitCategory.Area -> R.string.unit_area
    UnitCategory.Speed -> R.string.unit_speed
    UnitCategory.Time -> R.string.unit_time
    UnitCategory.Data -> R.string.unit_data
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitPicker(
    selected: MeasureUnit,
    units: List<MeasureUnit>,
    palette: CalcPalette,
    tag: String,
    modifier: Modifier = Modifier,
    onSelect: (MeasureUnit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = "${selected.label} (${selected.symbol})",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            colors = fieldColors(palette),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag(tag),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            units.forEach { u ->
                DropdownMenuItem(
                    text = {
                        Row {
                            Text(u.label, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(12.dp))
                            Text(u.symbol, color = palette.onSurfaceVariant)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(u)
                    },
                    modifier = Modifier.testTag("${tag}_${u.id}"),
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Shared pieces

@Composable
private fun NumberField(
    value: String,
    label: String,
    palette: CalcPalette,
    tag: String,
    allowNegative: Boolean = false,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowNegative) KeyboardType.Number else KeyboardType.Decimal,
        ),
        textStyle = MaterialTheme.typography.titleLarge,
        colors = fieldColors(palette),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .testTag(tag),
    )
}

@Composable
private fun fieldColors(palette: CalcPalette) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = palette.accent,
    unfocusedBorderColor = palette.function,
    focusedLabelColor = palette.accent,
    cursorColor = palette.accent,
    focusedContainerColor = palette.surface,
    unfocusedContainerColor = palette.surface,
)

@Composable
private fun switchColors(palette: CalcPalette) = SwitchDefaults.colors(
    checkedThumbColor = palette.onAccent,
    checkedTrackColor = palette.accent,
    uncheckedTrackColor = palette.function,
    uncheckedBorderColor = palette.onSurfaceVariant,
    uncheckedThumbColor = palette.onSurfaceVariant,
)

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) { content() }
}

@Composable
private fun AccentChip(label: String, selected: Boolean, palette: CalcPalette, tag: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = palette.surface,
            labelColor = palette.onSurface,
            selectedContainerColor = palette.accent,
            selectedLabelColor = palette.onAccent,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = selected, borderColor = palette.function, selectedBorderColor = palette.accent,
        ),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .testTag(tag),
    )
}

@Composable
private fun Stepper(value: Int, palette: CalcPalette, decreaseLabel: String, increaseLabel: String, onChange: (Int) -> Unit) {
    val colors = IconButtonDefaults.filledIconButtonColors(containerColor = palette.function, contentColor = palette.onFunction)
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledIconButton(onClick = { onChange(value - 1) }, enabled = value > 1, colors = colors, modifier = Modifier.testTag("people_minus")) {
            Icon(Icons.Outlined.Remove, contentDescription = decreaseLabel)
        }
        Text(
            "$value",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .widthIn(min = 48.dp)
                .padding(horizontal = 8.dp)
                .semantics { stateDescription = "$value" }
                .testTag("people_value"),
            textAlign = TextAlign.Center,
        )
        FilledIconButton(
            onClick = { onChange(value + 1) },
            enabled = value < ToolsViewModel.MAX_PEOPLE,
            colors = colors,
            modifier = Modifier.testTag("people_plus"),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = increaseLabel)
        }
    }
}

@Composable
private fun ResultCard(palette: CalcPalette, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(palette.surface)
            .padding(20.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) { content() }
}

@Composable
private fun HeroNumber(text: String, palette: CalcPalette, tag: String) {
    Text(
        text,
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Normal,
        color = palette.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 36.sp, stepSize = 1.sp),
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun DetailLine(label: String, value: String, palette: CalcPalette, tag: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = palette.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(
            value,
            fontWeight = FontWeight.Medium,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        )
    }
}

@Composable
private fun UseButton(label: String, palette: CalcPalette, tag: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent,
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}
