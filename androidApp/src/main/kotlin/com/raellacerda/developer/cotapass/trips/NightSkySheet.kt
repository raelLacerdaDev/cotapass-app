package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.raellacerda.developer.cotapass.R

internal object NightSkySheetStrategy : SceneStrategy<NavKey> {
    private const val SHEET = "cotapass.sheet"
    val metadata = mapOf(SHEET to true)

    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): OverlayScene<NavKey>? {
        val entry = entries.lastOrNull() ?: return null
        if (entries.size < 2 || entry.metadata[SHEET] != true) return null
        return SheetScene(entry, entries.dropLast(1))
    }

    private data class SheetScene(
        val entry: NavEntry<NavKey>,
        override val previousEntries: List<NavEntry<NavKey>>,
    ) : OverlayScene<NavKey> {
        override val key = entry.contentKey
        override val overlaidEntries = previousEntries
        override val entries = listOf(entry)
        override val content: @Composable () -> Unit = { entry.Content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NightSkySheet(
    title: String,
    closeLabel: String,
    onClose: () -> Unit,
    busy: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val blocked by rememberUpdatedState(busy)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !blocked })
    ModalBottomSheet(
        onDismissRequest = { if (!blocked) onClose() },
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surface,
        sheetMaxWidth = 600.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(Modifier.padding(top = 2.dp), width = 40.dp) },
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onClose, enabled = !busy, modifier = Modifier.semantics { contentDescription = closeLabel }) {
                Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center) { Text("×", style = MaterialTheme.typography.titleLarge) }
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun SheetField(label: String, value: String, hint: String, enabled: Boolean,
                        keyboard: KeyboardOptions = KeyboardOptions.Default, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        BasicTextField(value, onChange, enabled = enabled, singleLine = true, keyboardOptions = keyboard,
            interactionSource = interaction, cursorBrush = SolidColor(colors.primary),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            modifier = Modifier.fillMaxWidth().clip(shape).background(colors.surfaceVariant)
                .border(1.dp, if (focused) colors.primary else Color.Transparent, shape)
                .semantics { contentDescription = label },
            decorationBox = { input ->
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    input()
                }
            })
    }
}

@Composable
internal fun <T> SheetChoices(title: String, choices: List<T>, selected: T, enabled: Boolean,
                              label: (T) -> String, select: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val columns = if (LocalDensity.current.fontScale > 1.3f) 2 else choices.size
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        choices.chunked(columns).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                group.forEach { item ->
                    val active = item == selected
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if (active) colors.primary else colors.surfaceVariant)
                        .selectable(active, enabled, Role.RadioButton) { select(item) }
                        .heightIn(min = 48.dp).padding(5.dp), contentAlignment = Alignment.Center) {
                        Text(label(item), color = if (active) colors.onPrimary else colors.onSurface,
                            style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SheetDate(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Icon(painterResource(R.drawable.ui_chevron),
            contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary)
    }
}
