package com.mirabelle.app.ui.forms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.ui.components.PickedImagePreview
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.shared.dto.ImageDto

@Composable
internal fun HeroPhotoFrame(
    image: EditableImage?,
    compact: Boolean,
    onRemove: () -> Unit,
    actions: @Composable () -> Unit,
    placeholder: @Composable (Modifier) -> Unit,
) {
    val hasImage = image != null
    val height =
        when {
            hasImage && compact -> 230.dp
            hasImage -> 310.dp
            compact -> 150.dp
            else -> 172.dp
        }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(height),
            shape = RoundedCornerShape(if (compact) 24.dp else 30.dp),
            color = CreamBackground,
            border = BorderStroke(1.dp, BorderRule),
        ) {
            Box(Modifier.fillMaxSize()) {
                PhotoPreview(image, placeholder)
                if (image != null) {
                    ImageRemoveOverlayButton(
                        onClick = onRemove,
                        modifier =
                            Modifier.align(Alignment.TopEnd).padding(if (compact) 10.dp else 14.dp),
                    )
                }
                if (!compact) {
                    Row(
                        modifier =
                            Modifier.align(Alignment.BottomStart)
                                .padding(16.dp)
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        actions()
                    }
                }
            }
        }
        if (compact) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                actions()
            }
        }
    }
}

@Composable
private fun PhotoPreview(image: EditableImage?, placeholder: @Composable (Modifier) -> Unit) {
    val modifier = Modifier.fillMaxSize()
    when {
        image?.candidate != null ->
            RemoteImage(ImageDto(image.candidate.id, image.candidate.previewUrl), modifier)
        image?.picked != null -> PickedImagePreview(image.picked, modifier)
        image?.existing != null -> RemoteImage(image.existing, modifier)
        else -> placeholder(modifier)
    }
}
