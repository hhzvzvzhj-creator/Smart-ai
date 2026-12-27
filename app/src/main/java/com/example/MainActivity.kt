package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppContainer
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutFromGoogle
import com.example.data.model.AppLanguage
import com.example.data.model.MainTab
import com.example.data.model.SubScreen
import com.example.ui.components.SplashScreenOverlay
import com.example.ui.screens.ChatHistoryScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SmartSearchScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VillagePinPickerScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.screens.WeatherScreen
import com.example.ui.theme.SmartAITheme
import com.example.ui.theme.SmartAiTheme
import com.example.ui.viewmodel.SmartAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run immediately after super.onCreate before any Firebase or Compose initialization.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val container = AppContainer(applicationContext)

        setContent {
            val viewModel: SmartAiViewModel = viewModel(
                factory = SmartAiViewModel.provideFactory(container)
            )
            val prefs by viewModel.prefs.collectAsStateWithLifecycle()

            SmartAITheme(themeMode = prefs.themeMode) {
                SmartAiApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SmartAiApp(viewModel: SmartAiViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val subScreen by viewModel.subScreen.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val favoriteNews by viewModel.favoriteNews.collectAsStateWithLifecycle()
    val imageHistory by viewModel.imageHistory.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val chatDraft by viewModel.chatDraft.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val activeChatWeatherSnapshot by viewModel.activeChatWeatherSnapshot.collectAsStateWithLifecycle()
    val citySearchResults by viewModel.citySearchResults.collectAsStateWithLifecycle()
    val isSearchingCities by viewModel.isSearchingCities.collectAsStateWithLifecycle()
    val citySearchError by viewModel.citySearchError.collectAsStateWithLifecycle()
    val cityNotFoundQuery by viewModel.cityNotFoundQuery.collectAsStateWithLifecycle()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsStateWithLifecycle()
    val mapPinQuery by viewModel.mapPinQuery.collectAsStateWithLifecycle()
    val mapPinLanguage by viewModel.mapPinLanguage.collectAsStateWithLifecycle()
    val selectedNewsCategory by viewModel.selectedNewsCategory.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val newsSummaryText by viewModel.newsSummaryText.collectAsStateWithLifecycle()
    val isSummarizingNews by viewModel.isSummarizingNews.collectAsStateWithLifecycle()
    val toolOutput by viewModel.toolOutput.collectAsStateWithLifecycle()
    val isRunningTool by viewModel.isRunningTool.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceTranscriptLog by viewModel.voiceTranscriptLog.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val isSyncingCloud by viewModel.isSyncingCloud.collectAsStateWithLifecycle()
    val lastSyncStatus by viewModel.lastSyncStatus.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showSplash by remember { mutableStateOf(!viewModel.hasShownSplash) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isAuthBusy by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.onAppPaused()
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            currentUser = user
            viewModel.onAuthUserChanged(user?.uid)
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (!viewModel.hasAttemptedAutoSignIn) {
            viewModel.hasAttemptedAutoSignIn = true
            if (Firebase.auth.currentUser == null) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                        viewModel.onAuthUserChanged(Firebase.auth.currentUser?.uid)
                    },
                    onUnauthenticated = {
                        viewModel.onAuthUserChanged(Firebase.auth.currentUser?.uid)
                    },
                    scope = scope,
                )
            }
        }
        if (!viewModel.hasShownSplash) {
            delay(1000L)
            viewModel.hasShownSplash = true
        }
        showSplash = false
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    val ext = SmartAiTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.backgroundDeep),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isExpanded && subScreen == SubScreen.None) {
                        NavigationRail(
                            containerColor = ext.navBarBackground,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Crossfade(targetState = subScreen, label = "subscreen") { screen ->
                            when (screen) {
                                SubScreen.None -> {
                                    when (selectedTab) {
                                        MainTab.HOME -> HomeScreen(
                                            prefs = prefs,
                                            weatherState = weatherState,
                                            newsState = newsState,
                                            recentConversations = conversations,
                                            memoryCount = memories.size,
                                            isLiveAiConnected = viewModel.isLiveAiConnected,
                                            onNavigateTab = viewModel::selectTab,
                                            onOpenSubScreen = viewModel::openSubScreen,
                                            onOpenConversation = viewModel::openConversation,
                                            onQuickPrompt = viewModel::askSmartAiFromShortcut,
                                            onOpenTool = { viewModel.openSubScreen(SubScreen.ToolWorkspace(it)) },
                                        )
                                        MainTab.CHAT -> ChatScreen(
                                            messages = activeMessages,
                                            activeLanguage = AppLanguage.fromCode(prefs.languageCode),
                                            isGenerating = isGenerating,
                                            streamingText = streamingText,
                                            isLiveAiConnected = viewModel.isLiveAiConnected,
                                            onSendMessage = { prompt, label, hasImg, doc, bitmap ->
                                                viewModel.sendMessage(prompt, label, hasImg, doc, bitmap)
                                            },
                                            onStopGeneration = viewModel::stopGeneration,
                                            onRegenerate = viewModel::regenerateLastResponse,
                                            onEditMessage = viewModel::editUserMessage,
                                            onDeleteMessage = viewModel::deleteMessage,
                                            onSpeak = viewModel::speakText,
                                            onNewChat = viewModel::startNewChat,
                                            onOpenHistory = { viewModel.openSubScreen(SubScreen.ChatHistory) },
                                            onSelectLanguage = viewModel::setLanguage,
                                            onReadDocument = { uri -> viewModel.readDocumentSummary(context, uri) },
                                            draftText = chatDraft,
                                            onDraftChanged = viewModel::updateChatDraft,
                                            chatWeatherSnapshot = activeChatWeatherSnapshot,
                                            onOpenFullWeather = { viewModel.openSubScreen(SubScreen.Weather) },
                                        )
                                        MainTab.VOICE -> VoiceScreen(
                                            voiceState = voiceState,
                                            prefs = prefs,
                                            transcriptLog = voiceTranscriptLog,
                                            isLiveAiConnected = viewModel.isLiveAiConnected,
                                            onStartListening = {
                                                viewModel.voiceManager.startListening(
                                                    localeTag = prefs.voiceLanguageCode,
                                                    onFinalResult = viewModel::handleVoiceTranscript,
                                                )
                                            },
                                            onStopListening = viewModel.voiceManager::stopListening,
                                            onStopSpeaking = viewModel::stopSpeaking,
                                            onReplayText = viewModel::speakText,
                                            onSelectVoiceLocale = viewModel::setVoiceLanguage,
                                            onChangeSpeed = viewModel::setVoiceSpeed,
                                            onSelectVoiceName = viewModel.voiceManager::selectVoice,
                                        )
                                        MainTab.TOOLS -> ToolsScreen(
                                            onOpenTool = { viewModel.openSubScreen(SubScreen.ToolWorkspace(it)) },
                                            onOpenSubScreen = viewModel::openSubScreen,
                                        )
                                        MainTab.PROFILE -> ProfileScreen(
                                            prefs = prefs,
                                            conversationCount = conversations.size,
                                            memoryCount = memories.size,
                                            savedNewsCount = favoriteNews.size,
                                            signedInName = currentUser?.displayName,
                                            signedInEmail = currentUser?.email,
                                            isSignedIn = currentUser != null,
                                            isAuthBusy = isAuthBusy,
                                            isSyncingCloud = isSyncingCloud,
                                            lastSyncStatus = lastSyncStatus,
                                            isLiveAiConnected = viewModel.isLiveAiConnected,
                                            onGoogleSignIn = {
                                                isAuthBusy = true
                                                onGoogleSignInClicked(
                                                    context = context,
                                                    credentialManager = credentialManager,
                                                    onAuthSuccess = {
                                                        isAuthBusy = false
                                                        currentUser = Firebase.auth.currentUser
                                                        viewModel.showToast("Signed in with Google")
                                                    },
                                                    onAuthError = { err ->
                                                        isAuthBusy = false
                                                        viewModel.showToast(err)
                                                    },
                                                    onAuthCancelled = {
                                                        isAuthBusy = false
                                                    },
                                                    scope = scope,
                                                )
                                            },
                                            onSignOut = {
                                                isAuthBusy = true
                                                signOutFromGoogle(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onSignOutComplete = {
                                                        isAuthBusy = false
                                                        currentUser = null
                                                        viewModel.showToast("Signed out")
                                                    },
                                                )
                                            },
                                            onSyncToCloud = viewModel::syncAllToCloud,
                                            onPullCloudMemories = viewModel::pullMemoriesFromCloud,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetLanguage = viewModel::setLanguage,
                                            onSetAutoRead = viewModel::setAutoReadReplies,
                                            onSetMemoryEnabled = viewModel::setMemoryEnabled,
                                            onSetNotifications = viewModel::setNotificationsEnabled,
                                            onSetDisplayName = viewModel::setDisplayName,
                                            onOpenSubScreen = viewModel::openSubScreen,
                                            onExportJson = viewModel::buildExportJson,
                                            onClearAllData = viewModel::clearAllLocalData,
                                        )
                                    }
                                }
                                SubScreen.Weather -> WeatherScreen(
                                    weatherState = weatherState,
                                    searchResults = citySearchResults,
                                    isSearchingCities = isSearchingCities,
                                    citySearchError = citySearchError,
                                    cityNotFoundQuery = cityNotFoundQuery,
                                    isDetectingLocation = isDetectingLocation,
                                    initialLanguage = AppLanguage.fromCode(prefs.languageCode),
                                    savedVillagePins = prefs.savedVillagePins,
                                    onBack = viewModel::closeSubScreen,
                                    onRefresh = viewModel::refreshWeather,
                                    onSearchCities = viewModel::searchCities,
                                    onSelectCity = viewModel::selectCityPreset,
                                    onDetectLocation = { viewModel.detectDeviceLocation(context) },
                                    onOpenMapPinPicker = { q ->
                                        viewModel.openMapPinPicker(
                                            query = q,
                                            language = AppLanguage.fromCode(prefs.languageCode),
                                            fromChatConversationId = null,
                                        )
                                    },
                                    onRemoveSavedPin = viewModel::removeSavedVillagePin,
                                )
                                SubScreen.News -> NewsScreen(
                                    selectedCategory = selectedNewsCategory,
                                    newsState = newsState,
                                    favorites = favoriteNews,
                                    summaryText = newsSummaryText,
                                    isSummarizing = isSummarizingNews,
                                    onBack = viewModel::closeSubScreen,
                                    onSelectCategory = viewModel::loadNews,
                                    onToggleFavorite = viewModel::toggleFavoriteNews,
                                    onSummarize = viewModel::summarizeNews,
                                    onDismissSummary = viewModel::clearNewsSummary,
                                )
                                SubScreen.ImageStudio -> ImageStudioScreen(
                                    history = imageHistory,
                                    isLiveAiConnected = viewModel.isLiveAiConnected,
                                    imageGenState = imageGenState,
                                    onBack = viewModel::closeSubScreen,
                                    onSaveHistory = viewModel::recordImageHistory,
                                    onDeleteHistory = viewModel::deleteImageHistory,
                                    onGenerateAiImage = viewModel::generateAiImage,
                                    onClearImageGenState = viewModel::clearImageGenState,
                                    onShowToast = viewModel::showToast,
                                )
                                SubScreen.SmartSearch -> SmartSearchScreen(
                                    searchState = searchState,
                                    isLiveAiConnected = viewModel.isLiveAiConnected,
                                    onBack = viewModel::closeSubScreen,
                                    onSearch = viewModel::runSmartSearch,
                                    onOpenConversation = viewModel::openConversation,
                                    onSelectWeatherCity = { city ->
                                        viewModel.selectCityPreset(city)
                                        viewModel.openSubScreen(SubScreen.Weather)
                                    },
                                )
                                SubScreen.MemoryManager -> MemoryScreen(
                                    memories = memories,
                                    memoryEnabled = prefs.memoryEnabled,
                                    isCloudSynced = currentUser != null,
                                    onBack = viewModel::closeSubScreen,
                                    onToggleGlobalMemory = viewModel::setMemoryEnabled,
                                    onAddMemory = viewModel::addMemory,
                                    onUpdateMemory = viewModel::updateMemory,
                                    onDeleteMemory = viewModel::deleteMemory,
                                    onClearAll = viewModel::clearAllMemories,
                                )
                                SubScreen.ChatHistory -> ChatHistoryScreen(
                                    conversations = conversations,
                                    onBack = viewModel::closeSubScreen,
                                    onOpenConversation = viewModel::openConversation,
                                    onRename = viewModel::renameConversation,
                                    onTogglePin = viewModel::togglePinConversation,
                                    onToggleFavorite = viewModel::toggleFavoriteConversation,
                                    onDelete = viewModel::deleteConversation,
                                )
                                is SubScreen.ToolWorkspace -> ToolWorkspaceScreen(
                                    tool = screen.tool,
                                    output = toolOutput,
                                    isRunning = isRunningTool,
                                    isLiveAiConnected = viewModel.isLiveAiConnected,
                                    onBack = viewModel::closeSubScreen,
                                    onRunTool = { input, option, hasImage, docName, bitmap ->
                                        viewModel.runAiTool(screen.tool, input, option, hasImage, docName, bitmap)
                                    },
                                    onSaveToChat = { input, output ->
                                        viewModel.saveToolOutputToChat(screen.tool, input, output)
                                    },
                                    onReadDocument = { uri -> viewModel.readDocumentSummary(context, uri) },
                                )
                            }
                        }

                        // Floating glass bottom navigation bar on Compact/Medium screens
                        if (!isExpanded && subScreen == SubScreen.None) {
                            SmartAiBottomBar(
                                selectedTab = selectedTab,
                                onSelectTab = viewModel::selectTab,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = mapPinQuery != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            val pendingQuery = mapPinQuery ?: ""
            VillagePinPickerScreen(
                initialPlaceName = pendingQuery,
                language = mapPinLanguage,
                onSavePin = viewModel::saveVillagePinAndFetchWeather,
                onDismiss = viewModel::dismissMapPinPicker,
            )
        }

        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            SplashScreenOverlay()
        }
    }
}

@Composable
private fun SmartAiBottomBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = SmartAiTheme.colors
    val shape = RoundedCornerShape(26.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ext.navBarBackground, shape)
            .border(BorderStroke(1.dp, ext.glassBorder), shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) ext.glowBlue.copy(alpha = 0.2f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .testTag("nav_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = tabIcon(tab, selected),
                    contentDescription = tab.label,
                    tint = if (selected) ext.glowCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) ext.glowCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    MainTab.CHAT -> if (selected) Icons.AutoMirrored.Rounded.Chat else Icons.AutoMirrored.Outlined.Chat
    MainTab.VOICE -> if (selected) Icons.Rounded.Mic else Icons.Outlined.Mic
    MainTab.TOOLS -> if (selected) Icons.Rounded.GridView else Icons.Outlined.GridView
    MainTab.PROFILE -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
}
