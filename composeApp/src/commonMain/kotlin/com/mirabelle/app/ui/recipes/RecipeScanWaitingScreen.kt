package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.theme.*
import com.mirabelle.app.ui.components.PickedImagePreview
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RecipeScanWaitingScreen(photo: PickedImage?, onCancel: () -> Unit) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }
    Dialog(
        onDismissRequest = onCancel,
        properties =
            DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Background, contentColor = InkPrimary) {
            Box(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier =
                        Modifier.widthIn(max = 420.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    photo?.let {
                        PickedImagePreview(
                            image = it,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(MirabelleRadius.field)),
                            contentScale = ContentScale.Fit,
                        )
                        Spacer(Modifier.height(32.dp))
                    }
                    CircularProgressIndicator(
                        modifier = Modifier.size(44.dp),
                        color = Accent,
                        trackColor = BorderRule,
                        strokeWidth = 3.dp,
                    )
                    Spacer(Modifier.height(28.dp))
                    Text(
                        stringResource(Res.string.recipe_scan_waiting_title),
                        modifier =
                            Modifier.semantics {
                                heading()
                                liveRegion = LiveRegionMode.Polite
                            },
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        color = InkPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(Res.string.recipe_scan_waiting_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        stringResource(Res.string.recipe_scan_waiting_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(32.dp))
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(MirabelleRadius.field),
                        border = BorderStroke(1.dp, BorderRule),
                        colors =
                            ButtonDefaults.outlinedButtonColors(
                                containerColor = CardBackground,
                                contentColor = InkPrimary,
                            ),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                    ) {
                        Text(
                            stringResource(Res.string.recipe_scan_waiting_cancel),
                            color = InkPrimary,
                        )
                    }
                }
            }
        }
    }
}
