package com.example.jarvisai.presentation.chat

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.jarvisai.data.util.DocumentParser
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.Role
import com.example.jarvisai.presentation.chat.components.ActionConfirmationDialog
import com.example.jarvisai.presentation.chat.components.ChatActiveMascotBanner
import com.example.jarvisai.presentation.chat.components.ChatInputBar
import com.example.jarvisai.presentation.chat.components.ChatTopBar
import com.example.jarvisai.presentation.chat.components.EmptyChatPlaceholder
import com.example.jarvisai.presentation.chat.components.FallbackNoticeBanner
import com.example.jarvisai.presentation.chat.components.JarvisLiveModeDialog
import com.example.jarvisai.presentation.chat.components.MessageBubble
import com.example.jarvisai.presentation.chat.components.NoModelLoadedBanner
import com.example.jarvisai.ui.mascot.JarvisMascotHudSheet
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisElevation
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import kotlinx.coroutines.launch
import java.io.InputStream
import java.util.Locale

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onNavigateToModels: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToAgentPlanner: () -> Unit,
    onNavigateToDocuments: () -> Unit = {},
    onNavigateToDeviceControl: () -> Unit = {},
    onNavigateToMemory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showMascotHud by remember { mutableStateOf(false) }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                viewModel.onInputChange(
                    if (uiState.inputPrompt.isBlank()) spokenText else "${uiState.inputPrompt} $spokenText"
                )
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                val bytes = inputStream?.readBytes()
                inputStream?.close()
                if (bytes != null) {
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                    viewModel.attachImage(uri.toString(), base64, mimeType)
                }
            } catch (_: Exception) {
                // Ignore read error
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}

            val parsed = DocumentParser.parseDocument(context, uri)
            viewModel.attachDocument(
                title = parsed.title,
                fileType = parsed.fileType,
                content = parsed.content,
                uriString = uri.toString(),
                imageBase64 = parsed.imageBase64
            )
        }
    }

    var prevMessageCount by remember { mutableIntStateOf(0) }
    var prevConversationId by remember { mutableStateOf<String?>(null) }

    val isNearBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) true
            else visibleItems.last().index >= layoutInfo.totalItemsCount - 2
        }
    }

    LaunchedEffect(uiState.conversation?.id) {
        val currentConvId = uiState.conversation?.id
        if (currentConvId != prevConversationId) {
            prevConversationId = currentConvId
            prevMessageCount = 0
            if (uiState.messages.isNotEmpty()) {
                listState.scrollToItem(uiState.messages.size - 1)
            }
        }
    }

    LaunchedEffect(uiState.messages.size) {
        val currentCount = uiState.messages.size
        if (currentCount > 0) {
            if (prevMessageCount == 0) {
                listState.scrollToItem(currentCount - 1)
            } else if (currentCount > prevMessageCount) {
                val isUserMsg = uiState.messages.lastOrNull()?.role == Role.USER
                if (isUserMsg || isNearBottom) {
                    listState.animateScrollToItem(currentCount - 1)
                }
            }
            prevMessageCount = currentCount
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.dismissError()
        }
    }

    val openLiveModeAction = {
        if (!uiState.isLiveModeActive) {
            viewModel.startLiveMode(context)
        } else {
            viewModel.openLiveMode()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisBackground)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = JarvisBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                ChatTopBar(
                    selectedModelId = uiState.selectedModelId,
                    discoveredModelsByProvider = uiState.discoveredModelsByProvider,
                    activeExecutionInfo = uiState.activeExecutionInfo,
                    onModelSelected = { viewModel.selectModel(it) },
                    isModelLoaded = uiState.isModelLoaded,
                    isProviderReady = { uiState.isProviderReady(it) },
                    tokensPerSecond = uiState.tokensPerSecond,
                    onShareClick = {
                        val exportText = viewModel.getConversationExportText()
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Conversación con Jarvis AI")
                            putExtra(Intent.EXTRA_TEXT, exportText)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Compartir conversación"))
                    },
                    onDeviceControlClick = onNavigateToDeviceControl,
                    onModelsClick = onNavigateToModels,
                    onHistoryClick = onNavigateToHistory,
                    isLiveModeActive = uiState.isLiveModeActive,
                    onLiveModeClick = openLiveModeAction
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                ) {
                    if (!uiState.isModelLoaded) {
                        val currentModel = CloudAiModel.findByIdOrNull(
                            uiState.selectedModelId,
                            uiState.discoveredModelsByProvider
                        )
                        NoModelLoadedBanner(
                            providerName = currentModel?.provider?.displayName ?: "Modelo no registrado",
                            onLoadClick = onNavigateToModels
                        )
                    }

                    uiState.fallbackNoticeBanner?.let { fallbackBanner ->
                        FallbackNoticeBanner(
                            executionInfo = fallbackBanner,
                            onDismiss = viewModel::dismissFallbackNotice
                        )
                    }

                    ChatActiveMascotBanner(
                        isGenerating = uiState.isGenerating,
                        isSpeakingTts = uiState.isSpeakingTts,
                        tokensPerSecond = uiState.tokensPerSecond,
                        isStreaming = uiState.streamingMessageId != null
                    )

                    ChatInputBar(
                        inputText = uiState.inputPrompt,
                        onInputChange = viewModel::onInputChange,
                        onSendClick = viewModel::sendMessage,
                        onMicClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla para dictarle a Jarvis...")
                            }
                            try {
                                speechRecognizerLauncher.launch(intent)
                            } catch (_: Exception) {
                                // STT not supported on this device
                            }
                        },
                        onPickImageClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        attachedImageUri = uiState.attachedImageUri,
                        onRemoveImageClick = { viewModel.clearAttachedImage() },
                        attachedDocumentTitle = uiState.attachedDocumentTitle,
                        attachedDocumentType = uiState.attachedDocumentType,
                        onPickDocumentClick = {
                            documentPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/plain",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        onRemoveDocumentClick = { viewModel.removeAttachedDocument() },
                        isGenerating = uiState.inferenceStatus is ChatInferenceStatus.Generating,
                        onStopClick = viewModel::stopGeneration,
                        isEnabled = uiState.isModelLoaded
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (uiState.messages.isEmpty()) {
                    EmptyChatPlaceholder(
                        docsCount = uiState.totalDocumentsLearned,
                        onConfigureModelClick = onNavigateToModels,
                        onOpenLiveMode = openLiveModeAction,
                        onOpenDocuments = onNavigateToDocuments,
                        onOpenDeviceControl = onNavigateToDeviceControl,
                        onOpenAgentPlanner = onNavigateToAgentPlanner,
                        onOpenMemory = onNavigateToMemory,
                        onQuickActionClick = viewModel::onQuickActionClick,
                        userCallSign = uiState.userProfile.preferredCallSign
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
                    ) {
                        items(
                            items = uiState.messages,
                            key = { it.id }
                        ) { message ->
                            MessageBubble(
                                message = message,
                                executionInfo = uiState.messageExecutionMap[message.id],
                                isSpeaking = uiState.isSpeakingTts && message.role != Role.USER,
                                onSpeakClick = { viewModel.speakText(it) },
                                onStopSpeakClick = { viewModel.stopTts() }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = !isNearBottom && uiState.messages.size > 2,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 12.dp)
                    ) {
                        Surface(
                            onClick = {
                                coroutineScope.launch {
                                    if (uiState.messages.isNotEmpty()) {
                                        listState.animateScrollToItem(uiState.messages.size - 1)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = JarvisSurfaceElevated,
                            border = BorderStroke(JarvisSizes.border, JarvisPrimary.copy(alpha = 0.5f)),
                            shadowElevation = JarvisElevation.floating,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Ir al final del chat",
                                    tint = JarvisPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        uiState.pendingActionConfirmation?.let { pendingAction ->
            ActionConfirmationDialog(
                request = pendingAction,
                onConfirm = viewModel::confirmPendingAction,
                onCancel = viewModel::cancelPendingAction
            )
        }

        if (uiState.showLiveModeDialog) {
            JarvisLiveModeDialog(
                liveEngine = viewModel.liveVoiceEngine,
                settings = uiState.settings,
                visualContextProvider = viewModel.visualContextProvider,
                selectedModelId = uiState.selectedModelId,
                onCaptureFrameProvider = { provider ->
                    viewModel.liveVisionFrameProvider = provider
                },
                onDismiss = { viewModel.dismissLiveModeDialog() },
                onStopLiveMode = { viewModel.stopLiveMode(context) }
            )
        }

        if (showMascotHud) {
            JarvisMascotHudSheet(
                onDismissRequest = { showMascotHud = false },
                onLaunchLiveMode = {
                    showMascotHud = false
                    openLiveModeAction()
                },
                onNavigateToDeviceControl = {
                    showMascotHud = false
                    onNavigateToDeviceControl()
                }
            )
        }
    }
}
