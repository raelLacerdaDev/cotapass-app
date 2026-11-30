package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raellacerda.developer.cotapass.R

internal enum class MainDestination(val label: String, val icon: Int) {
    TRIPS("Viagens", R.drawable.nav_trips),
    SUMMARY("Resumo", R.drawable.nav_summary),
    SETTINGS("Ajustes", R.drawable.nav_settings),
}

@Composable
internal fun PrimaryNavigation(selected: MainDestination, onSelect: (MainDestination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalNightSkyDark.current
    Column(Modifier.fillMaxWidth().background(nightSkyNavigationColor()).windowInsetsPadding(WindowInsets.navigationBars)) {
        HorizontalDivider(color = colors.onSurface.copy(alpha = 0.09f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).selectableGroup()) {
            MainDestination.entries.forEach { destination ->
                val active = selected == destination
                Column(
                    Modifier.weight(1f).heightIn(min = 54.dp)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(destination) })
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(56.dp, 28.dp).background(if (active) colors.primary else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(destination.icon), null, Modifier.size(16.dp),
                            tint = if (active) colors.onPrimary else colors.onSurfaceVariant)
                    }
                    Text(destination.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.sp),
                        color = if (active) (if (dark) colors.primary else colors.onSurface) else colors.onSurfaceVariant)
                }
            }
        }
    }
}
