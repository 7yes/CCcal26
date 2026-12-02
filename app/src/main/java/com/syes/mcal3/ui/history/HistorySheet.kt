package com.syes.mcal3.ui.history

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.syes.mcal3.R
import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.history.HistoryEntry
import com.syes.mcal3.ui.calculator.speakExpression
import com.syes.mcal3.ui.theme.CalcPalette
import com.syes.mcal3.ui.theme.LocalNumberStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(
    state: HistoryUiState,
    title: String,
    /** All saved calculations of this calculator, regardless of the search. */
    totalCount: Int,
    palette: CalcPalette,
    onIntent: (HistoryIntent) -> Unit,
    effects: Flow<HistoryEffect>,
    onDismiss: () -> Unit,
    onRestore: (HistoryEntry) -> Unit,
    onInsert: (HistoryEntry) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val deletedLabel = stringResource(R.string.history_deleted)
    val undoLabel = stringResource(R.string.action_undo)
    val shareTitle = stringResource(R.string.history_share_title)

    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is HistoryEffect.Deleted -> launch {
                    val result = snackbar.showSnackbar(deletedLabel, undoLabel, duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) onIntent(HistoryIntent.UndoDelete(effect.entry))
                }
                is HistoryEffect.ShareText -> shareText(context, effect.text, shareTitle)
                is HistoryEffect.ShareCsv -> shareCsv(context, effect.fileName, effect.csv, shareTitle)
            }
        }
    }

    val closeThen: (() -> Unit) -> Unit = { action ->
        action()
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.onSurface,
        scrimColor = palette.background.copy(alpha = 0.6f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.onSurfaceVariant) },
    ) {
        Box(Modifier.fillMaxHeight(0.92f)) {
            Column {
                SheetHeader(state, title, totalCount, palette, onIntent)
                SearchField(state.query, palette) { onIntent(HistoryIntent.Search(it)) }

                when {
                    state.loading -> Unit
                    state.entries.isEmpty() && state.query.isNotBlank() -> EmptyState(
                        palette, stringResource(R.string.history_no_matches_title),
                        stringResource(R.string.history_no_matches_body, state.query),
                    )
                    state.entries.isEmpty() -> EmptyState(
                        palette, stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body),
                    )
                    else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), modifier = Modifier.testTag("history_list")) {
                        if (state.pinned.isNotEmpty()) {
                            item(key = "pinned_header") { SectionHeader(stringResource(R.string.history_pinned), palette) }
                            items(state.pinned, key = { it.id }) { entry ->
                                HistoryRow(entry, palette, onIntent, { closeThen { onRestore(entry) } }, { closeThen { onInsert(entry) } })
                            }
                        }
                        if (state.recent.isNotEmpty()) {
                            if (state.pinned.isNotEmpty()) {
                                item(key = "recent_header") { SectionHeader(stringResource(R.string.history_recent), palette) }
                            }
                            items(state.recent, key = { it.id }) { entry ->
                                HistoryRow(entry, palette, onIntent, { closeThen { onRestore(entry) } }, { closeThen { onInsert(entry) } })
                            }
                        }
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }

    state.editingNote?.let { NoteDialog(it, onIntent) }
    if (state.confirmClear) {
        AlertDialog(
            onDismissRequest = { onIntent(HistoryIntent.DismissClear) },
            icon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_body)) },
            confirmButton = {
                TextButton(onClick = { onIntent(HistoryIntent.ConfirmClear) }, modifier = Modifier.testTag("confirm_clear")) {
                    Text(stringResource(R.string.history_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { onIntent(HistoryIntent.DismissClear) }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun SheetHeader(state: HistoryUiState, title: String, totalCount: Int, palette: CalcPalette, onIntent: (HistoryIntent) -> Unit) {
    var shareMenu by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 24.dp, end = 8.dp, bottom = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = pluralStringResource(R.plurals.history_subtitle, totalCount, title, totalCount),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val hasEntries = state.entries.isNotEmpty() || state.query.isNotBlank()
        Box {
            IconButton(onClick = { shareMenu = true }, enabled = hasEntries, modifier = Modifier.testTag("history_share")) {
                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.history_share))
            }
            DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.history_share_text)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.TextSnippet, contentDescription = null) },
                    onClick = {
                        shareMenu = false
                        onIntent(HistoryIntent.Export(ExportFormat.Text, title))
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.history_share_csv)) },
                    leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                    onClick = {
                        shareMenu = false
                        onIntent(HistoryIntent.Export(ExportFormat.Csv, title))
                    },
                )
            }
        }
        IconButton(
            onClick = { onIntent(HistoryIntent.RequestClear) },
            enabled = state.recent.isNotEmpty(),
            modifier = Modifier.testTag("history_clear"),
        ) {
            Icon(Icons.Outlined.DeleteSweep, contentDescription = stringResource(R.string.history_clear))
        }
    }
}

@Composable
private fun SearchField(query: String, palette: CalcPalette, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.history_search)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_clear_search))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.function,
            cursorColor = palette.accent,
            focusedLeadingIconColor = palette.accent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("history_search"),
    )
}

@Composable
private fun SectionHeader(text: String, palette: CalcPalette) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.accent,
        modifier = Modifier
            .padding(start = 24.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    palette: CalcPalette,
    onIntent: (HistoryIntent) -> Unit,
    onRestore: () -> Unit,
    onInsert: () -> Unit,
) {
    val style = LocalNumberStyle.current
    val result = NumberFormatter.displayRaw(entry.result, style)
    val expression = NumberFormatter.displayExpression(entry.expression, style)
    val now = System.currentTimeMillis()
    val time = if (now - entry.timestamp < DateUtils.MINUTE_IN_MILLIS) {
        stringResource(R.string.history_just_now)
    } else {
        DateUtils.getRelativeTimeSpanString(entry.timestamp, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }
    val rowCd = stringResource(R.string.history_entry_cd, speakExpression(expression), speakExpression(result), time) +
        if (entry.note.isNotBlank()) ". " + entry.note else ""
    val insertCd = stringResource(R.string.history_insert_cd, speakExpression(result))
    val pinLabel = stringResource(if (entry.pinned) R.string.history_unpin else R.string.history_pin)
    var menu by remember { mutableStateOf(false) }

    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.history_restore), onClick = onRestore)
                .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                .testTag("history_row_${entry.id}"),
        ) {
            IconButton(
                onClick = { onIntent(HistoryIntent.TogglePin(entry)) },
                modifier = Modifier
                    .semantics { stateDescription = pinLabel }
                    .testTag("pin_${entry.id}"),
            ) {
                Icon(
                    if (entry.pinned) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = pinLabel,
                    tint = if (entry.pinned) palette.accent else palette.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = rowCd },
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(text = time, style = MaterialTheme.typography.labelMedium, color = palette.onSurfaceVariant)
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = palette.accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                    )
                }
                Text(
                    text = expression,
                    fontSize = 18.sp,
                    color = palette.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // Shrink long results to fit instead of cutting digits off.
                Text(
                    text = "= $result",
                    color = palette.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 28.sp, stepSize = 1.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(12.dp))
            OutlinedButton(
                onClick = onInsert,
                border = BorderStroke(1.5.dp, palette.accent),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = insertCd },
            ) {
                Text(stringResource(R.string.history_insert), color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.testTag("more_${entry.id}")) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.action_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (entry.note.isBlank()) R.string.history_add_note else R.string.history_edit_note))
                        },
                        leadingIcon = { Icon(Icons.Outlined.EditNote, contentDescription = null) },
                        onClick = {
                            menu = false
                            onIntent(HistoryIntent.EditNote(entry))
                        },
                        modifier = Modifier.testTag("note_${entry.id}"),
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = {
                            menu = false
                            onIntent(HistoryIntent.Delete(entry))
                        },
                        modifier = Modifier.testTag("delete_${entry.id}"),
                    )
                }
            }
        }
        HorizontalDivider(color = palette.function, modifier = Modifier.padding(horizontal = 24.dp))
    }
}

@Composable
private fun NoteDialog(entry: HistoryEntry, onIntent: (HistoryIntent) -> Unit) {
    var text by rememberSaveable(entry.id) { mutableStateOf(entry.note) }
    AlertDialog(
        onDismissRequest = { onIntent(HistoryIntent.CancelNote) },
        icon = { Icon(Icons.Outlined.EditNote, contentDescription = null) },
        title = { Text(stringResource(if (entry.note.isBlank()) R.string.history_add_note else R.string.history_edit_note)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= HistoryViewModel.MAX_NOTE_LENGTH) text = it },
                placeholder = { Text(stringResource(R.string.history_note_placeholder)) },
                supportingText = { Text("${text.length} / ${HistoryViewModel.MAX_NOTE_LENGTH}") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_field"),
            )
        },
        confirmButton = {
            TextButton(onClick = { onIntent(HistoryIntent.SaveNote(text)) }, modifier = Modifier.testTag("note_save")) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(HistoryIntent.CancelNote) }) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun EmptyState(palette: CalcPalette, title: String, body: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_history),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = palette.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

private fun shareText(context: Context, text: String, title: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, title))
}

private fun shareCsv(context: Context, fileName: String, csv: String, title: String) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() } // only the latest export is kept
    val file = File(dir, fileName).apply { writeText(csv) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, fileName)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(fileName, uri)
    context.startActivity(Intent.createChooser(send, title))
}
