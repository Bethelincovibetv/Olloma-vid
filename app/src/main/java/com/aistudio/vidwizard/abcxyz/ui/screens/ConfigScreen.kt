package com.aistudio.vidwizard.abcxyz.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.aistudio.vidwizard.abcxyz.R
import com.aistudio.vidwizard.abcxyz.model.AiConnectionBadge
import com.aistudio.vidwizard.abcxyz.model.AiConnectionStatus
import com.aistudio.vidwizard.abcxyz.model.AiProviderMode
import com.aistudio.vidwizard.abcxyz.model.AppConfig
import com.aistudio.vidwizard.abcxyz.model.LogEntry
import com.aistudio.vidwizard.abcxyz.model.LogType
import com.aistudio.vidwizard.abcxyz.model.OllamaConfig
import com.aistudio.vidwizard.abcxyz.model.VideoStyle
import com.aistudio.vidwizard.abcxyz.model.VidWizardConstants
import com.aistudio.vidwizard.abcxyz.model.VoiceOption
import com.aistudio.vidwizard.abcxyz.ui.theme.Amber400
import com.aistudio.vidwizard.abcxyz.ui.theme.Emerald400
import com.aistudio.vidwizard.abcxyz.ui.theme.Emerald500
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo400
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo500
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo600
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo900
import com.aistudio.vidwizard.abcxyz.ui.theme.Red400
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate300
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate400
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate600
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate700
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate800
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate900
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate950

@Composable
fun ConfigScreen(
    config: AppConfig,
    ollamaConfig: OllamaConfig,
    connectionStatus: AiConnectionStatus,
    isTestingOllama: Boolean,
    videoStyle: VideoStyle,
    isGenerating: Boolean,
    logs: List<LogEntry>,
    onTopicChange: (String) -> Unit,
    onKnowledgeBaseChange: (String) -> Unit,
    onImportDocument: (Uri) -> Unit,
    onVideoStyleChange: (VideoStyle) -> Unit,
    onDurationChange: (String) -> Unit,
    onVoiceChange: (VoiceOption) -> Unit,
    onPreviewVoice: (VoiceOption) -> Unit,
    onToneChange: (String) -> Unit,
    onAiModeChange: (AiProviderMode) -> Unit,
    onOllamaBaseUrlChange: (String) -> Unit,
    onOllamaApiKeyChange: (String) -> Unit,
    onOllamaModelChange: (String) -> Unit,
    onTestOllamaConnection: () -> Unit,
    onCreateMagic: () -> Unit
) {
    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportDocument(uri)
    }

    var showOllamaSettings by remember { mutableStateOf(false) }
    var showApiKey by remember { mutableStateOf(false) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Slate900,
        unfocusedContainerColor = Slate900,
        focusedBorderColor = Indigo600,
        unfocusedBorderColor = Slate700,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            color = Slate800,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 4.dp,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .border(1.dp, Slate700, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.create_your_video),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AiConnectionStatusBadge(
                        status = connectionStatus,
                        onClick = { showOllamaSettings = !showOllamaSettings }
                    )
                }

                // Topic
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.topic_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate400
                    )
                    OutlinedTextField(
                        value = config.topic,
                        onValueChange = onTopicChange,
                        placeholder = { Text(stringResource(R.string.topic_placeholder), color = Slate400) },
                        singleLine = true,
                        colors = textFieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("topic_input")
                    )
                }

                // Knowledge Base
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.knowledge_base_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate400,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Indigo900.copy(alpha = 0.45f))
                                    .border(1.dp, Indigo900, RoundedCornerShape(8.dp))
                                    .clickable {
                                        docPicker.launch(arrayOf("text/*", "application/json", "text/csv"))
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("upload_doc_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.UploadFile,
                                    contentDescription = stringResource(R.string.upload_document),
                                    tint = Indigo400,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.upload_document),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Indigo400
                                )
                            }

                            Text(
                                text = stringResource(R.string.clear_text),
                                style = MaterialTheme.typography.labelMedium,
                                color = Slate400,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onKnowledgeBaseChange("") }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                    .testTag("clear_kb_button")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = config.knowledgeBase,
                        onValueChange = onKnowledgeBaseChange,
                        placeholder = {
                            Text(stringResource(R.string.knowledge_base_placeholder), color = Slate400)
                        },
                        minLines = 4,
                        maxLines = 6,
                        textStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Slate950,
                            unfocusedContainerColor = Slate950,
                            focusedBorderColor = Indigo600,
                            unfocusedBorderColor = Slate700
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("knowledge_base_input")
                    )
                }

                // Editing Style & Duration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudioDropdownField(
                        label = stringResource(R.string.editing_style_label),
                        selectedLabel = videoStyle.label,
                        options = VideoStyle.entries.map { it to it.label },
                        onSelected = onVideoStyleChange,
                        testTag = "editing_style_dropdown",
                        modifier = Modifier.weight(1f)
                    )

                    StudioDropdownField(
                        label = stringResource(R.string.duration_label),
                        selectedLabel = config.duration,
                        options = VidWizardConstants.DURATION_OPTIONS.map { it to it },
                        onSelected = onDurationChange,
                        testTag = "duration_dropdown",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Voice & Tone
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.voice_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Slate400
                            )
                            IconButton(
                                onClick = { onPreviewVoice(config.baseVoice) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("preview_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = stringResource(R.string.preview_voice),
                                    tint = Indigo400,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        StudioDropdownField(
                            label = null,
                            selectedLabel = config.baseVoice.voiceName,
                            options = VoiceOption.entries.map { it to it.voiceName },
                            onSelected = onVoiceChange,
                            testTag = "voice_dropdown",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tone_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate400,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        OutlinedTextField(
                            value = config.styleInstruction,
                            onValueChange = onToneChange,
                            placeholder = { Text(stringResource(R.string.tone_placeholder), color = Slate400) },
                            singleLine = true,
                            colors = textFieldColors,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tone_input")
                        )
                    }
                }

                // Local AI (Ollama) Settings Collapsible Card
                Surface(
                    color = Slate900,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Slate700, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { showOllamaSettings = !showOllamaSettings }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("ollama_settings_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    tint = Indigo400,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.local_ai_settings),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${ollamaConfig.mode.label} • ${ollamaConfig.modelName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Slate400
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showOllamaSettings) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "Toggle Ollama settings",
                                tint = Slate400
                            )
                        }

                        AnimatedVisibility(visible = showOllamaSettings) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Mode Selector Pills
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.ai_mode_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Slate400
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AiProviderMode.entries.forEach { mode ->
                                            val selected = ollamaConfig.mode == mode
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (selected) Indigo600 else Slate800)
                                                    .border(
                                                        1.dp,
                                                        if (selected) Indigo400 else Slate700,
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable { onAiModeChange(mode) }
                                                    .padding(vertical = 10.dp)
                                                    .testTag("ai_mode_${mode.id}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = mode.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) Color.White else Slate300,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }

                                // Base URL
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.ollama_base_url_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Slate400
                                    )
                                    OutlinedTextField(
                                        value = ollamaConfig.baseUrl,
                                        onValueChange = onOllamaBaseUrlChange,
                                        placeholder = {
                                            Text(stringResource(R.string.ollama_base_url_placeholder), color = Slate400)
                                        },
                                        singleLine = true,
                                        leadingIcon = {
                                            Icon(Icons.Filled.Lan, contentDescription = null, tint = Slate400)
                                        },
                                        textStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                                        colors = textFieldColors,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ollama_base_url_input")
                                    )
                                }

                                // Optional API Key
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.ollama_api_key_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Slate400
                                    )
                                    OutlinedTextField(
                                        value = ollamaConfig.apiKey,
                                        onValueChange = onOllamaApiKeyChange,
                                        placeholder = {
                                            Text(stringResource(R.string.ollama_api_key_placeholder), color = Slate400)
                                        },
                                        singleLine = true,
                                        leadingIcon = {
                                            Icon(Icons.Filled.Key, contentDescription = null, tint = Slate400)
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                                Icon(
                                                    imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = "Toggle API key visibility",
                                                    tint = Slate400
                                                )
                                            }
                                        },
                                        visualTransformation = if (showApiKey) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        textStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                                        colors = textFieldColors,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ollama_api_key_input")
                                    )
                                }

                                // Model Name + Quick Chips
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.ollama_model_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Slate400
                                    )
                                    OutlinedTextField(
                                        value = ollamaConfig.modelName,
                                        onValueChange = onOllamaModelChange,
                                        placeholder = {
                                            Text(stringResource(R.string.ollama_model_placeholder), color = Slate400)
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                                        colors = textFieldColors,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ollama_model_input")
                                    )

                                    val modelChoices = connectionStatus.availableModels
                                        .ifEmpty { VidWizardConstants.SUGGESTED_OLLAMA_MODELS }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        modelChoices.forEach { model ->
                                            val active = ollamaConfig.modelName == model
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(if (active) Indigo900 else Slate800)
                                                    .border(
                                                        1.dp,
                                                        if (active) Indigo400 else Slate700,
                                                        RoundedCornerShape(16.dp)
                                                    )
                                                    .clickable { onOllamaModelChange(model) }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = model,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (active) Color.White else Slate300
                                                )
                                            }
                                        }
                                    }
                                }

                                // Test Connection / Fetch Models Button
                                OutlinedButton(
                                    onClick = onTestOllamaConnection,
                                    enabled = !isTestingOllama,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("test_ollama_button")
                                ) {
                                    if (isTestingOllama) {
                                        CircularProgressIndicator(
                                            color = Indigo400,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.testing_connection),
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = Indigo400,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.test_ollama_connection),
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }

                                if (!connectionStatus.detail.isNullOrBlank()) {
                                    Text(
                                        text = "Status: ${connectionStatus.label} (${connectionStatus.detail})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (connectionStatus.badge) {
                                            AiConnectionBadge.LOCAL_CONNECTED -> Emerald400
                                            AiConnectionBadge.CLOUD_AI -> Indigo400
                                            AiConnectionBadge.OFFLINE_FALLBACK -> Amber400
                                            AiConnectionBadge.CHECKING -> Slate400
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Create Magic CTA
                Button(
                    onClick = onCreateMagic,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Indigo600,
                        disabledContainerColor = Slate700
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("create_magic_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.processing),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.create_magic),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // Live Generation Log Console
                AnimatedVisibility(visible = isGenerating && logs.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Slate900)
                            .border(1.dp, Slate700, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        logs.forEach { log ->
                            Text(
                                text = "> ${log.message}",
                                style = MaterialTheme.typography.labelMedium,
                                color = when (log.type) {
                                    LogType.ERROR -> Red400
                                    else -> Emerald400
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiConnectionStatusBadge(
    status: AiConnectionStatus,
    onClick: () -> Unit
) {
    val (accentColor, bgColor, icon) = when (status.badge) {
        AiConnectionBadge.LOCAL_CONNECTED -> Triple(Emerald400, Emerald500.copy(alpha = 0.14f), Icons.Filled.Lan)
        AiConnectionBadge.CLOUD_AI -> Triple(Indigo400, Indigo500.copy(alpha = 0.16f), Icons.Filled.Cloud)
        AiConnectionBadge.OFFLINE_FALLBACK -> Triple(Amber400, Amber400.copy(alpha = 0.14f), Icons.Filled.WifiOff)
        AiConnectionBadge.CHECKING -> Triple(Slate400, Slate900, Icons.Filled.Refresh)
    }

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("ai_connection_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (status.badge == AiConnectionBadge.CHECKING) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 1.5.dp,
                modifier = Modifier.size(12.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun <T> StudioDropdownField(
    label: String?,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelected: (T) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Slate400
            )
        }
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Slate900)
                    .border(1.dp, Slate700, RoundedCornerShape(10.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .testTag(testTag),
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
                    contentDescription = "Expand options",
                    tint = Slate400,
                    modifier = Modifier.size(18.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Slate800)
            ) {
                options.forEach { (value, optionLabel) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = optionLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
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
