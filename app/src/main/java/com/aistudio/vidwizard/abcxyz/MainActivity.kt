package com.aistudio.vidwizard.abcxyz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.vidwizard.abcxyz.ai.configureAppCheck
import com.aistudio.vidwizard.abcxyz.model.AppPhase
import com.aistudio.vidwizard.abcxyz.ui.components.TopStudioBar
import com.aistudio.vidwizard.abcxyz.ui.screens.CompileAndResultScreen
import com.aistudio.vidwizard.abcxyz.ui.screens.ConfigScreen
import com.aistudio.vidwizard.abcxyz.ui.screens.EditorScreen
import com.aistudio.vidwizard.abcxyz.ui.screens.StoryboardScreen
import com.aistudio.vidwizard.abcxyz.ui.theme.VidWizardTheme
import com.aistudio.vidwizard.abcxyz.viewmodel.VidWizardViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            VidWizardTheme {
                val vm: VidWizardViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val micRationale = stringResource(R.string.mic_permission_rationale)

                LaunchedEffect(uiState.errorMessage, uiState.infoMessage) {
                    val msg = uiState.errorMessage ?: uiState.infoMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearMessages()
                    }
                }

                if (uiState.phase == AppPhase.STORYBOARD ||
                    uiState.phase == AppPhase.EDITOR ||
                    uiState.phase == AppPhase.FINISHED
                ) {
                    BackHandler {
                        vm.navigateBack()
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        TopStudioBar(
                            phase = uiState.phase,
                            onBackClick = { vm.navigateBack() }
                        )
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when (uiState.phase) {
                                AppPhase.INPUT, AppPhase.GENERATING_SCRIPT -> {
                                    ConfigScreen(
                                        config = uiState.config,
                                        ollamaConfig = uiState.ollamaConfig,
                                        connectionStatus = uiState.connectionStatus,
                                        isTestingOllama = uiState.isTestingOllama,
                                        videoStyle = uiState.videoStyle,
                                        isGenerating = uiState.phase == AppPhase.GENERATING_SCRIPT,
                                        logs = uiState.logs,
                                        onTopicChange = vm::updateTopic,
                                        onKnowledgeBaseChange = vm::updateKnowledgeBase,
                                        onImportDocument = vm::importKnowledgeBaseDocument,
                                        onVideoStyleChange = vm::updateVideoStyle,
                                        onDurationChange = vm::updateDuration,
                                        onVoiceChange = vm::updateVoice,
                                        onPreviewVoice = vm::previewVoice,
                                        onToneChange = vm::updateStyleInstruction,
                                        onAiModeChange = vm::updateAiMode,
                                        onOllamaBaseUrlChange = vm::updateOllamaBaseUrl,
                                        onOllamaApiKeyChange = vm::updateOllamaApiKey,
                                        onOllamaModelChange = vm::updateOllamaModelName,
                                        onTestOllamaConnection = { vm.testOllamaConnection(silent = false) },
                                        onCreateMagic = vm::startScriptGeneration
                                    )
                                }

                                AppPhase.STORYBOARD -> {
                                    StoryboardScreen(
                                        frames = uiState.storyboardFrames,
                                        isRegenerating = uiState.regeneratingStoryboard,
                                        onUpdateFrame = vm::updateStoryboardFrame,
                                        onRegenerateFrame = vm::regenerateStoryboard,
                                        onApproveAndRender = vm::approveStoryboard
                                    )
                                }

                                AppPhase.EDITOR -> {
                                    EditorScreen(
                                        segments = uiState.segments,
                                        bgmVolume = uiState.config.bgmVolume,
                                        refreshingIds = uiState.refreshingSegmentIds,
                                        recordingSegmentId = uiState.recordingSegmentId,
                                        mediaModalOpen = uiState.mediaModalSegmentId != null,
                                        mediaSearchQuery = uiState.mediaSearchQuery,
                                        mediaSearchResults = uiState.mediaSearchResults,
                                        isSearchingMedia = uiState.isSearchingMedia,
                                        onUpdateText = vm::updateSegmentText,
                                        onUpdateVisualPrompt = vm::updateSegmentVisualPrompt,
                                        onUpdateTemplate = vm::updateSegmentTemplate,
                                        onUpdateFontSize = vm::updateSegmentFontSize,
                                        onUpdateAnimation = vm::updateSegmentAnimation,
                                        onUpdateEffect = vm::updateSegmentEffect,
                                        onMoveSegment = vm::moveSegment,
                                        onDeleteSegment = vm::deleteSegment,
                                        onRefreshVisual = vm::refreshSegmentImage,
                                        onOpenMediaModal = vm::openMediaModal,
                                        onCloseMediaModal = vm::closeMediaModal,
                                        onMediaSearchQueryChange = vm::updateMediaSearchQuery,
                                        onSearchMedia = vm::searchMedia,
                                        onSelectMediaUrl = vm::selectMediaForActiveSegment,
                                        onStartRecording = vm::startRecordingForSegment,
                                        onStopRecording = vm::stopRecordingForSegment,
                                        onPickCustomAudio = vm::setCustomAudioUri,
                                        onClearCustomAudio = vm::clearCustomAudio,
                                        onUpdateBgmVolume = vm::updateBgmVolume,
                                        onCompile = vm::startCompilation,
                                        onShowMicRationale = {
                                            // Triggered when user denies RECORD_AUDIO
                                            android.widget.Toast.makeText(
                                                this@MainActivity,
                                                micRationale,
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    )
                                }

                                AppPhase.COMPILING, AppPhase.FINISHED -> {
                                    CompileAndResultScreen(
                                        isFinished = uiState.phase == AppPhase.FINISHED,
                                        progress = uiState.progress,
                                        previewFrame = uiState.previewFrame,
                                        finalVideoPath = uiState.finalVideoPath,
                                        logs = uiState.logs,
                                        onSaveVideoToUri = vm::saveFinalVideoToUri,
                                        onMakeAnother = vm::resetForNewVideo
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
