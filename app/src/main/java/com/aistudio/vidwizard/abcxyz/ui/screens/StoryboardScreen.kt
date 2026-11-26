package com.aistudio.vidwizard.abcxyz.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.vidwizard.abcxyz.R
import com.aistudio.vidwizard.abcxyz.model.StoryboardFrame
import com.aistudio.vidwizard.abcxyz.ui.theme.Emerald600
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo400
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo600
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate400
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate700
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate800
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate900
import com.aistudio.vidwizard.abcxyz.ui.theme.Teal600
import com.aistudio.vidwizard.abcxyz.video.SvgBitmapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun StoryboardScreen(
    frames: List<StoryboardFrame>,
    isRegenerating: Boolean,
    onUpdateFrame: (
        frameId: String,
        beatTitle: String?,
        cameraShot: String?,
        durationSec: Float?,
        subjectAction: String?,
        motionNotes: String?,
        narrationLine: String?
    ) -> Unit,
    onRegenerateFrame: (String) -> Unit,
    onApproveAndRender: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 720.dp) 2 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            item(span = { GridItemSpan(columns) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.storyboard_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.storyboard_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Slate400
                            )
                        }
                    }

                    Button(
                        onClick = onApproveAndRender,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(Emerald600, Teal600)))
                            .testTag("approve_storyboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.approve_and_render),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    HorizontalDivider(color = Slate700)
                }
            }

            itemsIndexed(frames, key = { _, frame -> frame.id }) { index, frame ->
                StoryboardFrameCard(
                    frame = frame,
                    index = index,
                    isRegenerating = isRegenerating,
                    onUpdate = { beat, shot, dur, action, motion, narration ->
                        onUpdateFrame(frame.id, beat, shot, dur, action, motion, narration)
                    },
                    onRegenerate = { onRegenerateFrame(frame.id) }
                )
            }
        }
    }
}

@Composable
private fun StoryboardFrameCard(
    frame: StoryboardFrame,
    index: Int,
    isRegenerating: Boolean,
    onUpdate: (
        beatTitle: String?,
        cameraShot: String?,
        durationSec: Float?,
        subjectAction: String?,
        motionNotes: String?,
        narrationLine: String?
    ) -> Unit,
    onRegenerate: () -> Unit
) {
    val previewBitmap by produceState<Bitmap?>(initialValue = null, frame.id, frame.svgContent) {
        value = withContext(Dispatchers.Default) {
            SvgBitmapRenderer.renderSvgToBitmap(
                svgContent = frame.svgContent,
                fallbackTitle = frame.beatTitle,
                sceneIndex = index,
                width = 640,
                height = 360
            )
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Slate900,
        unfocusedContainerColor = Slate900,
        focusedBorderColor = Indigo600,
        unfocusedBorderColor = Slate700,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White
    )

    Surface(
        color = Slate800.copy(alpha = 0.85f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Slate700, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Scene Badge + Regenerate button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Indigo600)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Scene ${frame.sceneNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onRegenerate,
                    enabled = !isRegenerating,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("regenerate_frame_${index}")
                ) {
                    if (isRegenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = Indigo400
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.regenerate_frame),
                            tint = Indigo400,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.regenerate_frame),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }

            // SVG Preview Thumbnail
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .border(1.dp, Slate700, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = frame.beatTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(color = Indigo400, modifier = Modifier.size(28.dp))
                }
            }

            // Beat Title
            LabeledField(label = "Beat Title") {
                OutlinedTextField(
                    value = frame.beatTitle,
                    onValueChange = { onUpdate(it, null, null, null, null, null) },
                    singleLine = true,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Camera Shot + Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LabeledField(label = "Camera Shot", modifier = Modifier.weight(1.4f)) {
                    OutlinedTextField(
                        value = frame.cameraShot,
                        onValueChange = { onUpdate(null, it, null, null, null, null) },
                        singleLine = true,
                        colors = fieldColors,
                        textStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                LabeledField(label = "Duration (s)", modifier = Modifier.weight(0.8f)) {
                    OutlinedTextField(
                        value = frame.durationSec.toInt().toString(),
                        onValueChange = { raw ->
                            val parsed = raw.toFloatOrNull()?.coerceIn(2f, 20f) ?: frame.durationSec
                            onUpdate(null, null, parsed, null, null, null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        textStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            LabeledField(label = "Subject Action / Animation") {
                OutlinedTextField(
                    value = frame.characterOrSubjectAction,
                    onValueChange = { onUpdate(null, null, null, it, null, null) },
                    singleLine = true,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LabeledField(label = "Motion & Camera Notes") {
                OutlinedTextField(
                    value = frame.motionNotes,
                    onValueChange = { onUpdate(null, null, null, null, it, null) },
                    singleLine = true,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.labelMedium.copy(color = Indigo400),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LabeledField(label = "Narration Line") {
                OutlinedTextField(
                    value = frame.narrationLine,
                    onValueChange = { onUpdate(null, null, null, null, null, it) },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Indigo400,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}
