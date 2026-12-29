package studio.manjupets.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import studio.manjupets.ui.theme.CardWhite
import studio.manjupets.ui.theme.Muted
import studio.manjupets.ui.theme.Orange
import studio.manjupets.ui.theme.OrangeSoft

data class StudioTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun StudioBottomBar(
    tabs: List<StudioTab>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
) {
    NavigationBar(containerColor = CardWhite) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = selectedRoute == tab.route,
                onClick = { onSelect(tab.route) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Orange,
                    selectedTextColor = Orange,
                    indicatorColor = OrangeSoft,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted,
                ),
            )
        }
    }
}

@Composable
fun StudioBottomBar(
    tabs: List<StudioTab>,
    isSelected: (StudioTab) -> Boolean,
    onSelect: (String) -> Unit,
) {
    NavigationBar(containerColor = CardWhite) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = isSelected(tab),
                onClick = { onSelect(tab.route) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Orange,
                    selectedTextColor = Orange,
                    indicatorColor = OrangeSoft,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted,
                ),
            )
        }
    }
}

@Composable
fun StudioIconLabel(
    icon: ImageVector,
    text: String,
    content: @Composable RowScope.() -> Unit = {},
) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Orange)
        Text(text)
        content()
    }
}
