package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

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
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onClose, enabled = !busy) { Text(closeLabel) }
        }
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}
