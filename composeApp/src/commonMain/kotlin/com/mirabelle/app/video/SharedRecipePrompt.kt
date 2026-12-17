package com.mirabelle.app.video

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.navigation3.runtime.NavKey
import com.mirabelle.app.navigation.Route
import kotlinx.coroutines.delay
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SharedRecipePrompt(route: NavKey?, onOpen: (String) -> Unit) {
    val pending by VideoShares.pending.collectAsState()
    val share = pending ?: return
    val discard: () -> Unit = { VideoShares.take(share.id)?.video?.close() }
    LaunchedEffect(share.id) {
        delay(3_600_000)
        discard()
    }
    if (route is Route.RecipeForm && route.shareId == share.id) return
    if (
        route is Route.RecipeForm ||
            route is Route.WineForm ||
            route is Route.CocktailForm ||
            route is Route.DrinkForm ||
            route is Route.DinnerForm
    ) {
        var shown by remember(share.id) { mutableStateOf(true) }
        if (shown) {
            AlertDialog(
                onDismissRequest = { shown = false },
                text = { Text(stringResource(Res.string.video_share_wait)) },
                confirmButton = {
                    TextButton(onClick = { shown = false }) {
                        Text(stringResource(Res.string.action_done))
                    }
                },
                dismissButton = {
                    TextButton(onClick = discard) { Text(stringResource(Res.string.action_cancel)) }
                },
            )
        }
        return
    }
    AlertDialog(
        onDismissRequest = discard,
        title = { Text(stringResource(Res.string.video_share_title)) },
        text = {
            Text(
                stringResource(
                    when {
                        share.video != null -> Res.string.video_share_movie
                        share.readLink -> Res.string.video_share_link
                        else -> Res.string.video_share_text
                    }
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onOpen(share.id) }) {
                Text(stringResource(Res.string.video_share_open))
            }
        },
        dismissButton = {
            TextButton(onClick = discard) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}
