package com.syes.mcal3.ui.calculator

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.syes.mcal3.R
import com.syes.mcal3.ui.theme.CalcPalette
import com.syes.mcal3.ui.theme.LocalPalettes

/** Short label for a tab: the custom name, or "Calc N". */
@Composable
fun tabName(names: List<String>, index: Int): String =
    names.getOrNull(index)?.takeIf { it.isNotBlank() } ?: stringResource(R.string.calc_tab, index + 1)

/** Full title: the custom name, or "Calculator N". */
@Composable
fun calculatorTitle(names: List<String>, index: Int): String =
    names.getOrNull(index)?.takeIf { it.isNotBlank() } ?: stringResource(R.string.calc_title, index + 1)

/**
 * Segmented control with one pill per calculator; each pill previews its calculator's color.
 * Long-press a pill to rename it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalculatorSelector(
    selected: Int,
    names: List<String>,
    palette: CalcPalette,
    onSelect: (Int) -> Unit,
    onRename: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groupLabel = stringResource(R.string.calc_selector)
    val renameLabel = stringResource(R.string.action_rename)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(palette.surface)
            .padding(4.dp)
            .selectableGroup()
            .semantics { contentDescription = groupLabel },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LocalPalettes.current.forEachIndexed { index, itemPalette ->
            val isSelected = index == selected
            val container by animateColorAsState(
                if (isSelected) itemPalette.accent else Color.Transparent, label = "tabContainer",
            )
            val content by animateColorAsState(
                if (isSelected) itemPalette.onAccent else palette.onSurface, label = "tabContent",
            )
            val dot by animateColorAsState(
                if (isSelected) itemPalette.onAccent else itemPalette.accent, label = "tabDot",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(container)
                    .semantics {
                        this.selected = isSelected
                        role = Role.Tab
                    }
                    .combinedClickable(
                        interactionSource = null,
                        indication = ripple(color = content),
                        onLongClickLabel = renameLabel,
                        onLongClick = { onRename(index) },
                        onClick = { onSelect(index) },
                    )
                    .padding(horizontal = 10.dp)
                    .testTag("tab_$index"),
            ) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dot),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tabName(names, index),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
