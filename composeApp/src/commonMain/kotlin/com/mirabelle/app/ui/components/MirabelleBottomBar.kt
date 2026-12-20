package com.mirabelle.app.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.mirabelle.app.navigation.Route
import com.mirabelle.app.navigation.TopLevelDestination
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.InkTertiary
import org.jetbrains.compose.resources.stringResource

@Composable
fun MirabelleBottomBar(currentRoute: Route, onTabSelected: (Route) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        TopLevelDestination.entries.forEach { dest ->
            val isSelected = currentRoute == dest.route
            val label = stringResource(dest.label)
            NavigationBarItem(
                modifier = Modifier.testTag(dest.testTag),
                selected = isSelected,
                onClick = { onTabSelected(dest.route) },
                icon = { Icon(dest.icon, contentDescription = label) },
                colors =
                    NavigationBarItemDefaults.colors(
                        selectedIconColor = Accent,
                        unselectedIconColor = InkTertiary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
            )
        }
    }
}
