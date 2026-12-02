package com.syes.mcal3.ui.calculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syes.mcal3.R
import com.syes.mcal3.domain.calc.CalcError
import com.syes.mcal3.domain.calc.CalcState
import com.syes.mcal3.domain.calc.Mode
import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.calc.Symbols
import com.syes.mcal3.ui.FeedbackKind
import com.syes.mcal3.ui.KeyFeedback
import com.syes.mcal3.ui.theme.CalcPalette
import com.syes.mcal3.ui.theme.LocalNumberStyle

private const val HERO_SP = 68f
private const val SECONDARY_SP = 30f

/** Title row: calculator name (tap to rename) and the tools / settings / history buttons. */
@Composable
fun CalculatorHeader(
    title: String,
    palette: CalcPalette,
    historyCount: Int,
    onRename: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClickLabel = stringResource(R.string.action_rename), onClick = onRename)
                .heightIn(min = 48.dp)
                .padding(horizontal = 4.dp)
                .testTag("title"),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { heading() },
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Outlined.Edit,
                contentDescription = null,
                tint = palette.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
        }
        }
        Spacer(Modifier.width(8.dp))
        HeaderButton(Icons.Outlined.Handyman, stringResource(R.string.tools_title), palette, onOpenTools, "open_tools")
        Spacer(Modifier.width(8.dp))
        HeaderButton(Icons.Outlined.Settings, stringResource(R.string.settings_title), palette, onOpenSettings, "open_settings")
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onOpenHistory,
            colors = IconButtonDefaults.iconButtonColors(containerColor = palette.surface, contentColor = palette.onSurface),
            modifier = Modifier
                .size(48.dp)
                .testTag("open_history"),
        ) {
            BadgedBox(
                badge = {
                    if (historyCount > 0) {
                        Badge(containerColor = palette.accent, contentColor = palette.onAccent) {
                            Text(if (historyCount > 99) "99+" else "$historyCount")
                        }
                    }
                },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_history),
                    contentDescription = pluralStringResource(R.plurals.history_button, historyCount, historyCount),
                )
            }
        }
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, label: String, palette: CalcPalette, onClick: () -> Unit, tag: String) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(containerColor = palette.surface, contentColor = palette.onSurface),
        modifier = Modifier
            .size(48.dp)
            .testTag(tag),
    ) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
fun CalculatorDisplay(
    state: CalcState,
    palette: CalcPalette,
    memory: String?,
    /** Other calculators a result can be sent to: index and name. */
    sendTargets: List<Pair<Int, String>>,
    feedback: KeyFeedback,
    onCursorChange: (Int) -> Unit,
    onCopy: () -> Unit,
    onSend: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalNumberStyle.current
    val isResult = state.mode == Mode.Result
    val spring = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
    val exprSize by animateFloatAsState(if (isResult) SECONDARY_SP else HERO_SP, spring, label = "exprSize")
    val resultSize by animateFloatAsState(if (isResult) HERO_SP else SECONDARY_SP, spring, label = "resultSize")
    val exprColor by animateColorAsState(if (isResult) palette.onSurfaceVariant else palette.onSurface, label = "exprColor")
    val resultColor by animateColorAsState(
        when {
            state.error != null -> palette.error
            isResult -> palette.onSurface
            else -> palette.onSurfaceVariant
        },
        label = "resultColor",
    )

    Column(modifier) {
        AnimatedVisibility(
            visible = memory != null,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f),
        ) {
            MemoryChip(memory?.let { NumberFormatter.displayRaw(it, style) }.orEmpty(), palette)
        }

        Spacer(Modifier.weight(1f))

        ExpressionText(
            text = NumberFormatter.displayExpression(state.expression, style),
            cursor = state.cursor,
            showCursor = !isResult,
            maxFontSp = exprSize,
            color = exprColor,
            cursorColor = palette.accent,
            feedback = feedback,
            onCursorChange = onCursorChange,
        )

        Spacer(Modifier.height(8.dp))

        val secondary: String = when {
            state.error != null -> errorMessage(state.error)
            isResult -> state.resultRaw?.let { NumberFormatter.displayRaw(it, style) }.orEmpty()
            else -> state.previewRaw?.let { NumberFormatter.displayRaw(it, style) }.orEmpty()
        }
        ResultText(
            text = secondary,
            hasValue = state.error == null && (isResult || state.previewRaw != null || state.expression.isNotEmpty()),
            isResult = isResult,
            isError = state.error != null,
            fontSp = resultSize,
            color = resultColor,
            sendTargets = sendTargets,
            feedback = feedback,
            onCopy = onCopy,
            onSend = onSend,
        )
    }
}

@Composable
private fun MemoryChip(value: String, palette: CalcPalette) {
    val cd = stringResource(R.string.memory_cd, value)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 8.dp)
            .clip(CircleShape)
            .background(palette.operator)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .widthIn(max = 280.dp)
            .testTag("memory_chip")
            .clearAndSetSemantics { contentDescription = cd },
    ) {
        Text("M", color = palette.onOperator, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            color = palette.onOperator,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun errorMessage(error: CalcError): String = stringResource(
    when (error) {
        CalcError.DivideByZero -> R.string.error_div_zero
        CalcError.Invalid -> R.string.error_invalid
        CalcError.TooLarge -> R.string.error_too_large
        CalcError.Undefined -> R.string.error_undefined
    },
)

/**
 * The expression line. Tapping anywhere places the cursor at the nearest character so a
 * number or sign can be inserted in the middle — also after a result was shown.
 */
@Composable
private fun ExpressionText(
    text: String,
    cursor: Int,
    showCursor: Boolean,
    maxFontSp: Float,
    color: Color,
    cursorColor: Color,
    feedback: KeyFeedback,
    onCursorChange: (Int) -> Unit,
) {
    val isEmpty = text.isEmpty()
    val shown = if (isEmpty) "0" else text
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentOnCursorChange by rememberUpdatedState(onCursorChange)

    // Blink like a text field, restarting solid on every edit or cursor move.
    // An infinite animation (not a delay loop) so the frame clock can idle and tests can settle.
    val cursorAlpha = remember { Animatable(1f) }
    LaunchedEffect(text, cursor, showCursor) {
        cursorAlpha.snapTo(1f)
        if (showCursor) {
            cursorAlpha.animateTo(
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    keyframes {
                        durationMillis = CURSOR_BLINK_MS * 2
                        1f at 0
                        1f at CURSOR_BLINK_MS - 1
                        0f at CURSOR_BLINK_MS
                        0f at CURSOR_BLINK_MS * 2
                    },
                ),
            )
        }
    }

    val spoken = speakExpression(text)
    val emptyLabel = stringResource(R.string.expression_empty)
    val exprCd = stringResource(R.string.expression_cd, if (isEmpty) emptyLabel else spoken)
    val cursorState = stringResource(R.string.cursor_state, cursor, text.length)
    val editLabel = stringResource(R.string.action_edit)
    val leftLabel = stringResource(R.string.action_cursor_left)
    val rightLabel = stringResource(R.string.action_cursor_right)
    val startLabel = stringResource(R.string.action_cursor_start)
    val endLabel = stringResource(R.string.action_cursor_end)

    val baseStyle = TextStyle(
        color = color,
        textAlign = TextAlign.End,
        fontWeight = FontWeight.Light,
        fontFeatureSettings = "tnum",
        letterSpacing = 0.sp,
    )

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Prefer shrinking on one line; wrap to several lines only when it no longer fits.
        val measurer = rememberTextMeasurer()
        val singleLineMin = minOf(36f, maxFontSp * 0.8f)
        val fitsOneLine = remember(shown, constraints.maxWidth, singleLineMin) {
            measurer.measure(shown, baseStyle.copy(fontSize = singleLineMin.sp), softWrap = false, maxLines = 1)
                .size.width <= constraints.maxWidth
        }
        val minSp = if (fitsOneLine) singleLineMin else minOf(22f, singleLineMin)

        BasicText(
            text = shown,
            style = baseStyle,
            maxLines = if (fitsOneLine) 1 else 4,
            autoSize = TextAutoSize.StepBased(minFontSize = minSp.sp, maxFontSize = maxFontSp.sp, stepSize = 1.sp),
            onTextLayout = { layout = it },
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(isEmpty) {
                    detectTapGestures { position ->
                        val offset = if (isEmpty) 0 else layout?.getOffsetForPosition(position) ?: return@detectTapGestures
                        feedback.perform(FeedbackKind.Tick)
                        currentOnCursorChange(offset)
                    }
                }
                // Room for the cursor at either end without overlapping a glyph.
                .padding(horizontal = 6.dp)
                .drawWithContent {
                    drawContent()
                    val l = layout ?: return@drawWithContent
                    if (!showCursor) return@drawWithContent
                    val offset = if (isEmpty) 1 else cursor.coerceIn(0, text.length)
                    val rect = l.getCursorRect(offset)
                    val width = 3.dp.toPx()
                    val inset = rect.height * 0.12f
                    drawRoundRect(
                        color = cursorColor,
                        alpha = cursorAlpha.value,
                        // At the very end, sit just after the last glyph instead of over it.
                        topLeft = Offset(
                            if (offset >= shown.length) rect.left + 2.dp.toPx() else rect.left - width / 2,
                            rect.top + inset,
                        ),
                        size = Size(width, rect.height - inset * 2),
                        cornerRadius = CornerRadius(width / 2),
                    )
                }
                .testTag("expression")
                .clearAndSetSemantics {
                    contentDescription = exprCd
                    if (showCursor) stateDescription = cursorState
                    onClick(label = editLabel) {
                        currentOnCursorChange(text.length)
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction(leftLabel) { currentOnCursorChange(cursor - 1); true },
                        CustomAccessibilityAction(rightLabel) { currentOnCursorChange(cursor + 1); true },
                        CustomAccessibilityAction(startLabel) { currentOnCursorChange(0); true },
                        CustomAccessibilityAction(endLabel) { currentOnCursorChange(text.length); true },
                    )
                },
        )
    }
}

/** The result / live preview. Long-press for Copy and "Send to" another calculator. */
@Composable
private fun ResultText(
    text: String,
    hasValue: Boolean,
    isResult: Boolean,
    isError: Boolean,
    fontSp: Float,
    color: Color,
    sendTargets: List<Pair<Int, String>>,
    feedback: KeyFeedback,
    onCopy: () -> Unit,
    onSend: (Int) -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val copyLabel = stringResource(R.string.action_copy)
    val sendLabels = sendTargets.map { (i, name) -> i to stringResource(R.string.action_send_to, name) }
    val cd = when {
        text.isEmpty() -> ""
        isError -> text
        isResult -> stringResource(R.string.result_cd, speakExpression(text))
        else -> stringResource(R.string.preview_cd, speakExpression(text))
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
        BasicText(
            // Keep a line reserved so the layout does not jump while typing.
            text = text.ifEmpty { " " },
            style = TextStyle(
                color = color,
                textAlign = TextAlign.End,
                fontWeight = if (isResult) FontWeight.Normal else FontWeight.Light,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = minOf(20f, fontSp).sp,
                maxFontSize = fontSp.sp,
                stepSize = 1.sp,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(hasValue) {
                    detectTapGestures(
                        onLongPress = {
                            if (hasValue) {
                                feedback.perform(FeedbackKind.LongPress)
                                menuOpen = true
                            }
                        },
                    )
                }
                .testTag("result")
                .clearAndSetSemantics {
                    if (cd.isNotEmpty()) contentDescription = cd
                    if (isResult || isError) liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
                    if (hasValue) {
                        onLongClick(label = copyLabel) { menuOpen = true; true }
                        customActions = listOf(CustomAccessibilityAction(copyLabel) { onCopy(); true }) +
                            sendLabels.map { (i, label) -> CustomAccessibilityAction(label) { onSend(i); true } }
                    }
                },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(copyLabel) },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onCopy()
                },
                modifier = Modifier.testTag("menu_copy"),
            )
            sendLabels.forEach { (i, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onSend(i)
                    },
                    modifier = Modifier.testTag("menu_send_$i"),
                )
            }
        }
    }
}

/** Turns "12×(3−1)" into "12 times open parenthesis 3 minus 1 close parenthesis" for TalkBack. */
@Composable
fun speakExpression(text: String): String {
    val words = mapOf(
        Symbols.PLUS to stringResource(R.string.speak_plus),
        Symbols.MINUS to stringResource(R.string.speak_minus),
        '-' to stringResource(R.string.speak_minus),
        Symbols.TIMES to stringResource(R.string.speak_times),
        Symbols.DIVIDE to stringResource(R.string.speak_divide),
        Symbols.PERCENT to stringResource(R.string.speak_percent),
        Symbols.OPEN to stringResource(R.string.speak_open),
        Symbols.CLOSE to stringResource(R.string.speak_close),
        Symbols.POWER to stringResource(R.string.speak_power),
        Symbols.SQUARE to stringResource(R.string.speak_squared),
        Symbols.FACTORIAL to stringResource(R.string.speak_factorial),
        Symbols.PI to stringResource(R.string.speak_pi),
        '√' to stringResource(R.string.speak_sqrt),
    )
    return remember(text, words) {
        buildString {
            text.forEach { c ->
                val word = words[c]
                if (word != null) append(' ').append(word).append(' ') else append(c)
            }
        }.replace(Regex("\\s+"), " ").trim()
    }
}

private const val CURSOR_BLINK_MS = 530
