package com.mirabelle.app.images

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.random.Random
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_use_image_url
import mirabelle.composeapp.generated.resources.field_image_url
import org.jetbrains.compose.resources.stringResource

@Composable
fun ImageUrlImportDialog(onDismiss: () -> Unit, onPicked: (PickedImage) -> Unit) {
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.action_use_image_url)) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(stringResource(Res.string.field_image_url)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                enabled = url.isNotBlank(),
                onClick = {
                    onPicked(url.toPickedImage())
                    onDismiss()
                },
            ) {
                Text(stringResource(Res.string.action_use_image_url))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

private fun String.toPickedImage(): PickedImage {
    val trimmed = trim()
    val fileName = trimmed.substringBefore('?').substringAfterLast('/').ifBlank { "image-from-url" }
    return PickedImage(
        uploadKey = "url-${Random.nextLong()}",
        fileName = fileName,
        contentType = "",
        sourceUrl = trimmed,
    )
}
