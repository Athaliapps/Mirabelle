package com.mirabelle.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.navigation.Route
import com.mirabelle.app.navigation.TopLevelDestination
import com.mirabelle.app.theme.*
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_manage_account
import mirabelle.composeapp.generated.resources.app_name
import mirabelle.composeapp.generated.resources.app_tagline
import mirabelle.composeapp.generated.resources.mirabelle_icon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun MirabelleSidebar(
    currentRoute: Route,
    onTabSelected: (Route) -> Unit,
    modifier: Modifier = Modifier,
    onManageAccount: (() -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .width(240.dp)
                .fillMaxHeight()
                .background(SidebarBg)
                .padding(vertical = 32.dp, horizontal = 16.dp)
    ) {
        // Logo / app title
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(Res.drawable.mirabelle_icon),
                contentDescription = null,
                modifier = Modifier.size(42.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    stringResource(Res.string.app_name),
                    color = SidebarText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(stringResource(Res.string.app_tagline), color = SidebarDim, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(40.dp))

        TopLevelDestination.entries.forEach { dest ->
            val isActive = currentRoute == dest.route
            val label = stringResource(dest.label)
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isActive) Accent else SidebarBg)
                        .testTag(dest.testTag)
                        .clickable { onTabSelected(dest.route) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    dest.icon,
                    contentDescription = label,
                    tint = if (isActive) SidebarText else SidebarDim,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = label,
                    color = if (isActive) SidebarText else SidebarDim,
                    fontSize = 14.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(4.dp))
        }
        onManageAccount?.let { openAccount ->
            Spacer(Modifier.weight(1f))
            androidx.compose.material3.TextButton(
                onClick = openAccount,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.action_manage_account), color = SidebarText)
            }
        }
    }
}
