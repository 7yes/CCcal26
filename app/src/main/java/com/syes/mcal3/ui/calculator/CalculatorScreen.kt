package com.syes.mcal3.ui.calculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.syes.mcal3.R
import com.syes.mcal3.domain.calc.CalcKey
import com.syes.mcal3.domain.settings.CALCULATOR_COUNT
import com.syes.mcal3.domain.settings.MAX_NAME_LENGTH
import com.syes.mcal3.ui.KeyFeedback
import com.syes.mcal3.ui.theme.CalcPalette
import com.syes.mcal3.ui.theme.LocalPalettes

@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    feedback: KeyFeedback,
    onIntent: (CalculatorIntent) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val index = state.selected
    val palette = LocalPalettes.current[index]
    val names = state.settings.names
    val onKey: (CalcKey) -> Unit = { onIntent(CalculatorIntent.Press(it)) }

    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && maxWidth >= 560.dp
        val sendTargets = (0 until CALCULATOR_COUNT).filter { it != index }.map { it to tabName(names, it) }

        val selector = @Composable { m: Modifier ->
            CalculatorSelector(
                selected = index,
                names = names,
                palette = palette,
                onSelect = { onIntent(CalculatorIntent.Select(it)) },
                onRename = { onIntent(CalculatorIntent.StartRename(it)) },
                modifier = m,
            )
        }
        val header = @Composable { m: Modifier ->
            CalculatorHeader(
                title = calculatorTitle(names, index),
                palette = palette,
                historyCount = state.historyCounts.getOrElse(index) { 0 },
                onRename = { onIntent(CalculatorIntent.StartRename(index)) },
                onOpenTools = onOpenTools,
                onOpenSettings = onOpenSettings,
                onOpenHistory = onOpenHistory,
                modifier = m,
            )
        }
        val display = @Composable { m: Modifier ->
            CalculatorDisplay(
                state = state.current,
                palette = palette,
                memory = state.memory,
                sendTargets = sendTargets,
                feedback = feedback,
                onCursorChange = { onIntent(CalculatorIntent.MoveCursor(it)) },
                onCopy = { onIntent(CalculatorIntent.CopyResult) },
                onSend = { onIntent(CalculatorIntent.SendResult(it)) },
                modifier = m,
            )
        }
        val memoryBar = @Composable { m: Modifier ->
            MemoryBar(
                palette = palette,
                hasMemory = state.memory != null,
                scientific = state.settings.scientific,
                onMemory = { onIntent(CalculatorIntent.Memory(it)) },
                onToggleScientific = { onIntent(CalculatorIntent.ToggleScientific) },
                modifier = m,
            )
        }
        val scientific = @Composable { spacing: androidx.compose.ui.unit.Dp ->
            AnimatedVisibility(
                visible = state.settings.scientific,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                ScientificPad(
                    palette = palette,
                    angle = state.settings.angleUnit,
                    feedback = feedback,
                    onKey = onKey,
                    onToggleAngle = { onIntent(CalculatorIntent.ToggleAngle) },
                    spacing = spacing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = spacing),
                )
            }
        }

        if (wide) {
            // Landscape / tablets / foldables: display on the left, keys on the right.
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    selector(Modifier)
                    header(Modifier.padding(top = 12.dp))
                    display(
                        Modifier
                            .weight(1f)
                            .padding(top = 8.dp),
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    memoryBar(Modifier.padding(bottom = 8.dp))
                    scientific(8.dp)
                    Keypad(
                        palette = palette,
                        feedback = feedback,
                        onKey = onKey,
                        spacing = 8.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize(),
            ) {
                selector(Modifier)
                header(Modifier.padding(top = 12.dp))
                display(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                )
                memoryBar(Modifier.padding(bottom = 10.dp))
                scientific(8.dp)
                Keypad(
                    palette = palette,
                    feedback = feedback,
                    onKey = onKey,
                    spacing = if (state.settings.scientific) 8.dp else 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (state.settings.scientific) 1.12f else 0.92f, matchHeightConstraintsFirst = false),
                )
            }
        }
    }

    state.renaming?.let { renaming ->
        RenameDialog(
            index = renaming,
            current = names.getOrElse(renaming) { "" },
            onSave = { onIntent(CalculatorIntent.Rename(renaming, it)) },
            onDismiss = { onIntent(CalculatorIntent.CancelRename) },
        )
    }
}

/** MC · MR · M+ · M− and the scientific-mode switch. */
@Composable
private fun MemoryBar(
    palette: CalcPalette,
    hasMemory: Boolean,
    scientific: Boolean,
    onMemory: (MemoryOp) -> Unit,
    onToggleScientific: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        MemoryButton("MC", stringResource(R.string.memory_clear), hasMemory, palette, "mem_clear") { onMemory(MemoryOp.Clear) }
        MemoryButton("MR", stringResource(R.string.memory_recall), hasMemory, palette, "mem_recall") { onMemory(MemoryOp.Recall) }
        MemoryButton("M+", stringResource(R.string.memory_add), true, palette, "mem_add") { onMemory(MemoryOp.Add) }
        MemoryButton("M−", stringResource(R.string.memory_subtract), true, palette, "mem_subtract") { onMemory(MemoryOp.Subtract) }
        Spacer(Modifier.weight(1f))
        val label = stringResource(R.string.scientific_mode)
        val stateLabel = stringResource(if (scientific) R.string.state_on else R.string.state_off)
        FilledIconToggleButton(
            checked = scientific,
            onCheckedChange = { onToggleScientific() },
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = palette.surface,
                contentColor = palette.onSurface,
                checkedContainerColor = palette.accent,
                checkedContentColor = palette.onAccent,
            ),
            modifier = Modifier
                .size(48.dp, 40.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = stateLabel
                }
                .testTag("toggle_scientific"),
        ) {
            Icon(Icons.Outlined.Functions, contentDescription = null)
        }
    }
}

@Composable
private fun MemoryButton(
    label: String,
    description: String,
    enabled: Boolean,
    palette: CalcPalette,
    tag: String,
    onClick: () -> Unit,
) {
    val content by animateColorAsState(
        if (enabled) palette.onSurface else palette.onSurfaceVariant.copy(alpha = 0.5f),
        label = "memoryContent",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = palette.surface,
        contentColor = content,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .widthIn(min = 52.dp)
            .semantics { contentDescription = description }
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RenameDialog(index: Int, current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var value by rememberSaveable(index, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(current, TextRange(0, current.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val defaultName = stringResource(R.string.calc_title, index + 1)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.text.length <= MAX_NAME_LENGTH) value = it },
                    singleLine = true,
                    placeholder = { Text(defaultName) },
                    supportingText = {
                        Text(stringResource(R.string.rename_counter, value.text.length, MAX_NAME_LENGTH))
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSave(value.text) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .testTag("rename_field"),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.rename_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.text) }, modifier = Modifier.testTag("rename_save")) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
