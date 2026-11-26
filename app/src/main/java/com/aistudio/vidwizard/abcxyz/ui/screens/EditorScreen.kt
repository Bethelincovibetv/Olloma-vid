package com.aistudio.vidwizard.abcxyz.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.aistudio.vidwizard.abcxyz.R
import com.aistudio.vidwizard.abcxyz.model.ScriptSegment
import com.aistudio.vidwizard.abcxyz.model.TextAnimation
import com.aistudio.vidwizard.abcxyz.model.TextTemplate
import com.aistudio.vidwizard.abcxyz.model.VideoEffect
import com.aistudio.vidwizard.abcxyz.ui.theme.Amber400
import com.aistudio.vidwizard.abcxyz.ui.theme.Emerald400
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo400
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo500
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo600
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo900
import com.aistudio.vidwizard.abcxyz.ui.theme.Red400
import com.aistudio.vidwizard.abcxyz.ui.theme.Red500
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate300
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate400
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate600
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate700
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate800
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate900
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate950
import com.aistudio.vidwizard.abcxyz.ui.theme.Violet600
import com.aistudio.vidwizard.abcxyz.video.SvgBitmapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun EditorScreen(
    segments: List<ScriptSegment>,
    bgmVolume: Float,
    refreshingIds: Set<String>,
    recordingSegmentId: String?,
    mediaModalOpen: Boolean,
    mediaSearchQuery: String,
    mediaSearchResults: List<String>,
    isSearchingMedia: Boolean,
    onUpdateText: (String, String) -> Unit,
    onUpdateVisualPrompt: (String, String) -> Unit,
    onUpdateTemplate: (String, TextTemplate) -> Unit,
    onUpdateFontSize: (String, Int) -> Unit,
    onUpdateAnimation: (String, TextAnimation) -> Unit,
    onUpdateEffect: (String, VideoEffect) -> Unit,
    onMoveSegment: (Int, Boolean) -> Unit,
    onDeleteSegment: (String) -> Unit,
    onRefreshVisual: (String, String) -> Unit,
    onOpenMediaModal: (String, String) -> Unit,
    onCloseMediaModal: () -> Unit,
    onMediaSearchQueryChange: (String) -> Unit,
    onSearchMedia: () -> Unit,
    onSelectMediaUrl: (String) -> Unit,
    onStartRecording: (String) -> Unit,
    onStopRecording: () -> Unit,
    onPickCustomAudio: (String, Uri) -> Unit,
    onClearCustomAudio: (String) -> Unit,
    onUpdateBgmVolume: (Float) -> Unit,
    onCompile: () -> Unit,
    onShowMicRationale: () -> Unit
) {
    val context = LocalContext.current
    var pendingRecordSegmentId by remember { mutableStateOf<String?>(null) }
    var pendingAudioSegmentId by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val segId = pendingRecordSegmentId
        pendingRecordSegmentId = null
        if (granted && segId != null) {
            onStartRecording(segId)
        } else if (!granted) {
            onShowMicRationale()
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        val segId = pendingAudioSegmentId
        pendingAudioSegmentId = null
        if (uri != null && segId != null) {
            onPickCustomAudio(segId, uri)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 180.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.editor_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(R.string.editor_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate400
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Slate800)
                            .border(1.dp, Indigo900, RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${segments.size} Scenes",
                            style = MaterialTheme.typography.labelMedium,
                            color = Indigo400
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = Slate700)
            }

            itemsIndexed(segments, key = { _, seg -> seg.id }) { index, segment ->
                EditorSegmentCard(
                    segment = segment,
                    index = index,
                    totalCount = segments.size,
                    isRefreshing = refreshingIds.contains(segment.id),
                    isRecording = recordingSegmentId == segment.id,
                    onOpenMediaModal = { onOpenMediaModal(segment.id, segment.visualPrompt) },
                    onToggleRecord = {
                        if (recordingSegmentId == segment.id) {
                            onStopRecording()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onStartRecording(segment.id)
                            } else {
                                pendingRecordSegmentId = segment.id
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    onUploadAudio = {
                        pendingAudioSegmentId = segment.id
                        audioPickerLauncher.launch("audio/*")
                    },
                    onClearAudio = { onClearCustomAudio(segment.id) },
                    onTextChange = { onUpdateText(segment.id, it) },
                    onVisualPromptChange = { onUpdateVisualPrompt(segment.id, it) },
                    onRefreshVisual = { onRefreshVisual(segment.id, segment.visualPrompt) },
                    onTemplateChange = { onUpdateTemplate(segment.id, it) },
                    onFontSizeChange = { onUpdateFontSize(segment.id, it) },
                    onAnimationChange = { onUpdateAnimation(segment.id, it) },
                    onEffectChange = { onUpdateEffect(segment.id, it) },
                    onMoveUp = { onMoveSegment(index, true) },
                    onMoveDown = { onMoveSegment(index, false) },
                    onDelete = { onDeleteSegment(segment.id) }
                )
            }
        }

        // Floating Bottom Action Bar (Music Volume + Generate Final Video)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Slate900.copy(alpha = 0.96f), Slate900)
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = Slate800.copy(alpha = 0.94f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Slate700, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = Indigo400,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.music_volume),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Indigo400
                    )
                    Slider(
                        value = bgmVolume,
                        onValueChange = onUpdateBgmVolume,
                        valueRange = 0f..0.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = Indigo500,
                            activeTrackColor = Indigo500,
                            inactiveTrackColor = Slate600
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bgm_volume_slider")
                    )
                    Text(
                        text = "${(bgmVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Slate300
                    )
                }
            }

            Button(
                onClick = onCompile,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Indigo600, Violet600)))
                    .testTag("generate_final_video_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.generate_final_video),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }

    if (mediaModalOpen) {
        MediaLibraryDialog(
            query = mediaSearchQuery,
            results = mediaSearchResults,
            isSearching = isSearchingMedia,
            onQueryChange = onMediaSearchQueryChange,
            onSearch = onSearchMedia,
            onSelectUrl = onSelectMediaUrl,
            onDismiss = onCloseMediaModal
        )
    }
}

@Composable
private fun EditorSegmentCard(
    segment: ScriptSegment,
    index: Int,
    totalCount: Int,
    isRefreshing: Boolean,
    isRecording: Boolean,
    onOpenMediaModal: () -> Unit,
    onToggleRecord: () -> Unit,
    onUploadAudio: () -> Unit,
    onClearAudio: () -> Unit,
    onTextChange: (String) -> Unit,
    onVisualPromptChange: (String) -> Unit,
    onRefreshVisual: () -> Unit,
    onTemplateChange: (TextTemplate) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onAnimationChange: (TextAnimation) -> Unit,
    onEffectChange: (VideoEffect) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = Slate800.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Slate700, RoundedCornerShape(14.dp))
    ) {
        BoxWithConstraints {
            val isWide = maxWidth >= 700.dp

            if (isWide) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    SegmentWysiwygPreview(
                        segment = segment,
                        index = index,
                        isRefreshing = isRefreshing,
                        onOpenMediaModal = onOpenMediaModal,
                        modifier = Modifier
                            .weight(0.45f)
                            .aspectRatio(16f / 9f)
                    )
                    SegmentControlsPanel(
                        segment = segment,
                        index = index,
                        totalCount = totalCount,
                        isRecording = isRecording,
                        onToggleRecord = onToggleRecord,
                        onUploadAudio = onUploadAudio,
                        onClearAudio = onClearAudio,
                        onTextChange = onTextChange,
                        onVisualPromptChange = onVisualPromptChange,
                        onRefreshVisual = onRefreshVisual,
                        onTemplateChange = onTemplateChange,
                        onFontSizeChange = onFontSizeChange,
                        onAnimationChange = onAnimationChange,
                        onEffectChange = onEffectChange,
                        onMoveUp = onMoveUp,
                        onMoveDown = onMoveDown,
                        onDelete = onDelete,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SegmentWysiwygPreview(
                        segment = segment,
                        index = index,
                        isRefreshing = isRefreshing,
                        onOpenMediaModal = onOpenMediaModal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                    SegmentControlsPanel(
                        segment = segment,
                        index = index,
                        totalCount = totalCount,
                        isRecording = isRecording,
                        onToggleRecord = onToggleRecord,
                        onUploadAudio = onUploadAudio,
                        onClearAudio = onClearAudio,
                        onTextChange = onTextChange,
                        onVisualPromptChange = onVisualPromptChange,
                        onRefreshVisual = onRefreshVisual,
                        onTemplateChange = onTemplateChange,
                        onFontSizeChange = onFontSizeChange,
                        onAnimationChange = onAnimationChange,
                        onEffectChange = onEffectChange,
                        onMoveUp = onMoveUp,
                        onMoveDown = onMoveDown,
                        onDelete = onDelete,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentWysiwygPreview(
    segment: ScriptSegment,
    index: Int,
    isRefreshing: Boolean,
    onOpenMediaModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val svgBitmap by produceState<Bitmap?>(initialValue = null, segment.id, segment.svgContent, segment.imageUrl) {
        if (segment.imageUrl.isNullOrBlank()) {
            value = withContext(Dispatchers.Default) {
                SvgBitmapRenderer.renderSvgToBitmap(
                    svgContent = segment.svgContent,
                    fallbackTitle = segment.visualPrompt,
                    sceneIndex = index,
                    width = 640,
                    height = 360
                )
            }
        } else {
            value = null
        }
    }

    val colorFilter = remember(segment.videoEffect) {
        when (segment.videoEffect) {
            VideoEffect.NOIR -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            VideoEffect.VINTAGE -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.5f) })
            VideoEffect.CYBERPUNK -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.6f) })
            else -> null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "preview_anim_${segment.id}")
    val animFloat by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "anim_progress"
    )

    Box(
        modifier = modifier
            .background(Color.Black)
    ) {
        if (!segment.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = segment.imageUrl,
                contentDescription = segment.visualPrompt,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        } else if (svgBitmap != null) {
            Image(
                bitmap = svgBitmap!!.asImageBitmap(),
                contentDescription = segment.visualPrompt,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Effect Tint
        when (segment.videoEffect) {
            VideoEffect.VINTAGE -> Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x33F0E68C))
            )
            VideoEffect.CYBERPUNK -> Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x334F46E5))
            )
            VideoEffect.DRAMATIC -> Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x44000000))
            )
            else -> Unit
        }

        // Cinematic letterbox bars
        if (segment.textTemplate == TextTemplate.CINEMATIC) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.1f)
                    .align(Alignment.TopCenter)
                    .background(Color.Black)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.1f)
                    .align(Alignment.BottomCenter)
                    .background(Color.Black)
            )
        }

        // Top badges & Swap Visual
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (segment.textAnimation == TextAnimation.NONE) "Static" else "Anim: ${segment.textAnimation.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenMediaModal)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("swap_visual_${index}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = stringResource(R.string.swap_visual),
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.swap_visual),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Overlay Caption Preview
        val previewText = if (segment.textTemplate == TextTemplate.WORD_POP) {
            segment.text.trim().split(Regex("\\s+")).firstOrNull().orEmpty().ifBlank { "Word" }
        } else {
            if (segment.text.length > 56) segment.text.take(56) + "..." else segment.text
        }
        val baseSp = when (segment.textTemplate) {
            TextTemplate.MINIMAL -> 12f
            TextTemplate.BOX_HIGHLIGHT -> 14f
            TextTemplate.NEON -> 16f
            TextTemplate.CINEMATIC -> 12f
            TextTemplate.WORD_POP -> 22f
            else -> 14f
        }
        val scaledSp = (baseSp * (segment.fontSizePercent / 100f)).coerceIn(9f, 30f).sp

        val animOffsetY = if (segment.textAnimation == TextAnimation.BOUNCE || segment.textAnimation == TextAnimation.SLIDE_UP) {
            -4f * animFloat
        } else 0f
        val animScale = if (segment.textAnimation == TextAnimation.POP_IN || segment.textAnimation == TextAnimation.WORD_BY_WORD) {
            0.96f + 0.08f * animFloat
        } else 1f

        val textModifier = Modifier
            .align(
                if (segment.textTemplate == TextTemplate.WORD_POP) Alignment.Center else Alignment.BottomCenter
            )
            .padding(
                horizontal = 16.dp,
                vertical = if (segment.textTemplate == TextTemplate.CINEMATIC) 24.dp else 16.dp
            )
            .graphicsLayer {
                translationY = animOffsetY
                scaleX = animScale
                scaleY = animScale
            }

        Box(
            modifier = when (segment.textTemplate) {
                TextTemplate.BOX_HIGHLIGHT -> textModifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Slate900.copy(alpha = 0.9f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                TextTemplate.NEON -> textModifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, Color(0xFFD946EF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                else -> textModifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            }
        ) {
            Text(
                text = previewText,
                fontSize = scaledSp,
                fontWeight = if (segment.textTemplate == TextTemplate.WORD_POP || segment.textTemplate == TextTemplate.BOX_HIGHLIGHT) {
                    FontWeight.ExtraBold
                } else FontWeight.SemiBold,
                fontStyle = if (segment.textTemplate == TextTemplate.CINEMATIC) FontStyle.Italic else FontStyle.Normal,
                color = when (segment.textTemplate) {
                    TextTemplate.BOX_HIGHLIGHT, TextTemplate.WORD_POP -> Amber400
                    TextTemplate.CINEMATIC -> Slate300
                    else -> Color.White
                },
                textAlign = TextAlign.Center
            )
        }

        if (isRefreshing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Indigo500)
            }
        }
    }
}

@Composable
private fun SegmentControlsPanel(
    segment: ScriptSegment,
    index: Int,
    totalCount: Int,
    isRecording: Boolean,
    onToggleRecord: () -> Unit,
    onUploadAudio: () -> Unit,
    onClearAudio: () -> Unit,
    onTextChange: (String) -> Unit,
    onVisualPromptChange: (String) -> Unit,
    onRefreshVisual: () -> Unit,
    onTemplateChange: (TextTemplate) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onAnimationChange: (TextAnimation) -> Unit,
    onEffectChange: (VideoEffect) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Slate900,
        unfocusedContainerColor = Slate900,
        focusedBorderColor = Indigo600,
        unfocusedBorderColor = Slate700,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        disabledTextColor = Slate400,
        disabledContainerColor = Slate900.copy(alpha = 0.6f),
        disabledBorderColor = Slate700
    )

    Column(
        modifier = modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Voiceover & Audio Sync
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "VOICEOVER & AUDIO SYNC",
                style = MaterialTheme.typography.labelSmall,
                color = Indigo400,
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isRecording) Red500.copy(alpha = 0.25f) else Slate700)
                        .border(1.dp, if (isRecording) Red500 else Slate600, RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleRecord)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("record_audio_${index}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isRecording) "Stop Recording" else "Record Voiceover",
                        tint = if (isRecording) Red400 else Slate300,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isRecording) "Stop Rec" else "Rec",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRecording) Red400 else Color.White
                    )
                }

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Slate700)
                        .border(1.dp, Slate600, RoundedCornerShape(8.dp))
                        .clickable(onClick = onUploadAudio)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("upload_audio_${index}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.UploadFile,
                        contentDescription = "Upload Audio",
                        tint = Slate300,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Upload",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }

                if (segment.customAudioUri != null) {
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelMedium,
                        color = Red400,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onClearAudio)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    )
                }
            }

            if (segment.customAudioLabel != null) {
                Text(
                    text = "Custom Audio: ${segment.customAudioLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Emerald400
                )
            }

            OutlinedTextField(
                value = segment.text,
                onValueChange = onTextChange,
                enabled = segment.customAudioUri == null,
                minLines = 2,
                maxLines = 4,
                colors = fieldColors,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = { Text("Voiceover script...", color = Slate400) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Visual Prompt + Refresh
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "VISUAL PROMPT",
                style = MaterialTheme.typography.labelSmall,
                color = Indigo400,
                fontWeight = FontWeight.Bold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = segment.visualPrompt,
                    onValueChange = onVisualPromptChange,
                    singleLine = true,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefreshVisual,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Slate700)
                        .testTag("refresh_visual_${index}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh Visual",
                        tint = Color.White
                    )
                }
            }
        }

        // Text Style & Font Size
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactEnumDropdown(
                label = "TEXT STYLE",
                selectedLabel = segment.textTemplate.label,
                options = TextTemplate.entries.map { it to it.label },
                onSelected = onTemplateChange,
                modifier = Modifier.weight(1f)
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FONT SIZE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate400,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${segment.fontSizePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate300
                    )
                }
                Slider(
                    value = segment.fontSizePercent.toFloat(),
                    onValueChange = { onFontSizeChange((it / 10).toInt() * 10) },
                    valueRange = 50f..200f,
                    colors = SliderDefaults.colors(
                        thumbColor = Indigo500,
                        activeTrackColor = Indigo500,
                        inactiveTrackColor = Slate700
                    )
                )
            }
        }

        // Animation & Video Filter
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactEnumDropdown(
                label = "ANIMATION",
                selectedLabel = segment.textAnimation.label,
                options = TextAnimation.entries.map { it to it.label },
                onSelected = onAnimationChange,
                modifier = Modifier.weight(1f)
            )
            CompactEnumDropdown(
                label = "VIDEO FILTER",
                selectedLabel = segment.videoEffect.label,
                options = VideoEffect.entries.map { it to it.label },
                onSelected = onEffectChange,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = Slate700.copy(alpha = 0.6f))

        // Reorder & Delete Footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = index > 0,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = "Move Scene Up",
                        tint = if (index > 0) Slate300 else Slate600
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = index < totalCount - 1,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = "Move Scene Down",
                        tint = if (index < totalCount - 1) Slate300 else Slate600
                    )
                }
            }

            TextButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete Scene",
                    tint = Red400,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Delete", color = Red400)
            }
        }
    }
}

@Composable
private fun <T> CompactEnumDropdown(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Slate400,
            fontWeight = FontWeight.Bold
        )
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Slate900)
                    .border(1.dp, Slate700, RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = "Select $label",
                    tint = Slate400,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Slate800)
            ) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(
                        text = { Text(text = text, color = Color.White) },
                        onClick = {
                            expanded = false
                            onSelected(value)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaLibraryDialog(
    query: String,
    results: List<String>,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelectUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSelectUrl(uri.toString())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Slate900,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .border(1.dp, Slate700, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate800.copy(alpha = 0.6f))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.media_library),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(R.string.media_library_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate400
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Media Library",
                            tint = Slate400
                        )
                    }
                }

                // Search & Photo Picker Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate800.copy(alpha = 0.4f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            placeholder = {
                                Text(stringResource(R.string.search_pexels_placeholder), color = Slate400)
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = Slate400)
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Slate950,
                                unfocusedContainerColor = Slate950,
                                focusedBorderColor = Indigo600,
                                unfocusedBorderColor = Slate700,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onSearch,
                            colors = ButtonDefaults.buttonColors(containerColor = Indigo600),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text(stringResource(R.string.search_button), color = Color.White)
                        }
                    }

                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Slate700),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.pick_photo), color = Color.White)
                    }
                }

                // Results Grid
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSearching) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = Indigo500)
                            Text("Searching visuals...", color = Slate400)
                        }
                    } else if (results.isEmpty()) {
                        Text(
                            text = "No results yet. Try searching or pick a photo from your device.",
                            color = Slate400,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 140.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(results) { url ->
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, Slate700, RoundedCornerShape(10.dp))
                                        .clickable { onSelectUrl(url) }
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "Visual option",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
