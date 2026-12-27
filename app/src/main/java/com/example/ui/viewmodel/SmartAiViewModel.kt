package com.example.ui.viewmodel

import android.annotation.SuppressLint
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppContainer
import com.example.data.firebase.CloudSyncRepository
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteNewsEntity
import com.example.data.local.ImageHistoryEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MemoryExtractor
import com.example.data.local.MessageEntity
import com.example.data.local.UserPrefsState
import com.example.data.local.UserScopeStorage
import com.example.data.model.AiTool
import com.example.data.model.AppLanguage
import com.example.data.model.CityPreset
import com.example.data.model.LoadableState
import com.example.data.model.MainTab
import com.example.data.model.NewsArticle
import com.example.data.model.NewsCategory
import com.example.data.model.SubScreen
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.WeatherChatHelper
import com.example.data.remote.WeatherIntent
import com.example.data.remote.WeatherService
import com.example.data.voice.VoiceUiState
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

data class SearchResultsState(
    val query: String = "",
    val matchingConversations: List<ConversationEntity> = emptyList(),
    val matchingMessages: List<MessageEntity> = emptyList(),
    val matchingMemories: List<MemoryEntity> = emptyList(),
    val matchingNews: List<NewsArticle> = emptyList(),
    val matchingCities: List<CityPreset> = emptyList(),
    val aiPreviewSummary: String = "",
    val isSearching: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SmartAiViewModel(private val container: AppContainer) : ViewModel() {

    private val dao = container.dao
    private val prefsRepo = container.preferences
    private val weatherService = container.weatherService
    private val newsService = container.newsService
    private val aiRepo = container.aiRepository
    private val cloudSync: CloudSyncRepository = container.cloudSyncRepository
    val voiceManager = container.voiceManager

    // Navigation
    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _subScreen = MutableStateFlow<SubScreen>(SubScreen.None)
    val subScreen: StateFlow<SubScreen> = _subScreen.asStateFlow()

    // Preferences
    val prefs: StateFlow<UserPrefsState> = prefsRepo.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPrefsState(),
    )

    // Voice state
    val voiceState: StateFlow<VoiceUiState> = voiceManager.state

    // Local Room streams
    val conversations: StateFlow<List<ConversationEntity>> = dao.observeConversations().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val memories: StateFlow<List<MemoryEntity>> = dao.observeMemories().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val favoriteNews: StateFlow<List<FavoriteNewsEntity>> = dao.observeFavoriteNews().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val imageHistory: StateFlow<List<ImageHistoryEntity>> = dao.observeImageHistory().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    // Active Chat
    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else dao.observeMessages(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _chatDraft = MutableStateFlow("")
    val chatDraft: StateFlow<String> = _chatDraft.asStateFlow()

    private var draftSaveJob: Job? = null
    private var generationJob: Job? = null
    private var hasRestoredResumeState = false
    private var activeScopeKey: String? = null
    private var isCloudLoading = false

    // Prevent splash replay / auto sign-in hang on returning from background
    var hasShownSplash: Boolean = false
    var hasAttemptedAutoSignIn: Boolean = false

    // Weather
    private val _weatherState = MutableStateFlow<LoadableState<WeatherSnapshot>>(LoadableState.Idle)
    val weatherState: StateFlow<LoadableState<WeatherSnapshot>> = _weatherState.asStateFlow()

    private val _chatWeatherByConv = MutableStateFlow<Map<Long, WeatherSnapshot>>(emptyMap())
    val activeChatWeatherSnapshot: StateFlow<WeatherSnapshot?> = combine(
        _activeConversationId,
        _chatWeatherByConv,
    ) { convId, map ->
        if (convId == null) null else map[convId]
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    private val _citySearchResults = MutableStateFlow<List<CityPreset>>(emptyList())
    val citySearchResults: StateFlow<List<CityPreset>> = _citySearchResults.asStateFlow()

    private val _isSearchingCities = MutableStateFlow(false)
    val isSearchingCities: StateFlow<Boolean> = _isSearchingCities.asStateFlow()

    private val _citySearchError = MutableStateFlow<String?>(null)
    val citySearchError: StateFlow<String?> = _citySearchError.asStateFlow()

    private val _cityNotFoundQuery = MutableStateFlow<String?>(null)
    val cityNotFoundQuery: StateFlow<String?> = _cityNotFoundQuery.asStateFlow()

    private var citySearchJob: Job? = null

    private val _isDetectingLocation = MutableStateFlow(false)
    val isDetectingLocation: StateFlow<Boolean> = _isDetectingLocation.asStateFlow()

    private val _mapPinQuery = MutableStateFlow<String?>(null)
    val mapPinQuery: StateFlow<String?> = _mapPinQuery.asStateFlow()

    private val _mapPinLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val mapPinLanguage: StateFlow<AppLanguage> = _mapPinLanguage.asStateFlow()

    private var mapPinFromConversationId: Long? = null

    // News
    private val _selectedNewsCategory = MutableStateFlow(NewsCategory.PAKISTAN)
    val selectedNewsCategory: StateFlow<NewsCategory> = _selectedNewsCategory.asStateFlow()

    private val _newsState = MutableStateFlow<LoadableState<List<NewsArticle>>>(LoadableState.Idle)
    val newsState: StateFlow<LoadableState<List<NewsArticle>>> = _newsState.asStateFlow()

    private val _newsSummaryText = MutableStateFlow<String?>(null)
    val newsSummaryText: StateFlow<String?> = _newsSummaryText.asStateFlow()

    private val _isSummarizingNews = MutableStateFlow(false)
    val isSummarizingNews: StateFlow<Boolean> = _isSummarizingNews.asStateFlow()

    // Tool Workspace
    private val _toolOutput = MutableStateFlow("")
    val toolOutput: StateFlow<String> = _toolOutput.asStateFlow()

    private val _isRunningTool = MutableStateFlow(false)
    val isRunningTool: StateFlow<Boolean> = _isRunningTool.asStateFlow()

    // Smart Search
    private val _searchState = MutableStateFlow(SearchResultsState())
    val searchState: StateFlow<SearchResultsState> = _searchState.asStateFlow()

    // Voice transcript session log
    private val _voiceTranscriptLog = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val voiceTranscriptLog: StateFlow<List<Pair<String, String>>> = _voiceTranscriptLog.asStateFlow()

    // Image Generation (Gemini)
    private val _imageGenState = MutableStateFlow<LoadableState<Bitmap>>(LoadableState.Idle)
    val imageGenState: StateFlow<LoadableState<Bitmap>> = _imageGenState.asStateFlow()

    // Cloud Sync (Firestore)
    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _lastSyncStatus = MutableStateFlow<String?>(null)
    val lastSyncStatus: StateFlow<String?> = _lastSyncStatus.asStateFlow()

    // Snackbar/Toast feedback
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val isLiveAiConnected: Boolean get() = aiRepo.isLiveCloudAiConnected

    init {
        refreshWeather()
        loadNews(NewsCategory.PAKISTAN)
        restoreResumeStateOnce()
    }

    private fun restoreResumeStateOnce() {
        if (hasRestoredResumeState) return
        hasRestoredResumeState = true
        viewModelScope.launch {
            val saved = prefsRepo.prefsFlow.first()
            if (_chatDraft.value.isEmpty() && saved.lastChatDraft.isNotEmpty()) {
                _chatDraft.value = saved.lastChatDraft
            }
            val tab = MainTab.entries.firstOrNull { it.name == saved.lastTab }
            if (tab != null) _selectedTab.value = tab
            when (saved.lastSubScreen) {
                "Weather" -> _subScreen.value = SubScreen.Weather
                "News" -> _subScreen.value = SubScreen.News
                "ImageStudio" -> _subScreen.value = SubScreen.ImageStudio
                "SmartSearch" -> _subScreen.value = SubScreen.SmartSearch
                "MemoryManager" -> _subScreen.value = SubScreen.MemoryManager
                "ChatHistory" -> _subScreen.value = SubScreen.ChatHistory
            }
            if (saved.lastConversationId > 0L && dao.getConversation(saved.lastConversationId) != null) {
                _activeConversationId.value = saved.lastConversationId
            }
        }
    }

    fun updateChatDraft(text: String) {
        _chatDraft.value = text
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            kotlinx.coroutines.delay(250L)
            prefsRepo.setLastChatDraft(text)
        }
    }

    fun onAppPaused() {
        val currentTabName = _selectedTab.value.name
        val currentSubName = when (_subScreen.value) {
            SubScreen.Weather -> "Weather"
            SubScreen.News -> "News"
            SubScreen.ImageStudio -> "ImageStudio"
            SubScreen.SmartSearch -> "SmartSearch"
            SubScreen.MemoryManager -> "MemoryManager"
            SubScreen.ChatHistory -> "ChatHistory"
            else -> "NONE"
        }
        val convId = _activeConversationId.value ?: -1L
        val draft = _chatDraft.value
        val scopeKey = activeScopeKey ?: UserScopeStorage.scopeKey(cloudSync.currentUserIdOrNull())
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.setLastResumeState(currentTabName, currentSubName, convId, draft)
            UserScopeStorage.saveScopeSnapshot(
                context = container.appContext,
                scopeKey = scopeKey,
                memories = dao.getAllMemories(),
                conversations = dao.getAllConversations(),
                messages = dao.getAllMessages(),
            )
        }
    }

    fun onAppResumed() {
        // Unstick any orphaned loading flags left behind while app was in background
        if (_isGenerating.value && generationJob?.isActive != true) {
            _isGenerating.value = false
            _streamingText.value = ""
        }
        if (_isSearchingCities.value && citySearchJob?.isActive != true) {
            _isSearchingCities.value = false
        }
        // Reload logged-in user's memory & chats silently without clearing current UI
        val uid = cloudSync.currentUserIdOrNull()
        if (uid != null) {
            loadUserCloudDataSilently(uid)
        }
    }

    fun onAuthUserChanged(uid: String?) {
        val targetScope = UserScopeStorage.scopeKey(uid)
        viewModelScope.launch {
            val savedOwner = activeScopeKey ?: prefsRepo.prefsFlow.first().lastOwnerUid.ifBlank { "guest" }
            if (savedOwner != targetScope) {
                // Save outgoing scope's local cache before isolating
                UserScopeStorage.saveScopeSnapshot(
                    context = container.appContext,
                    scopeKey = savedOwner,
                    memories = dao.getAllMemories(),
                    conversations = dao.getAllConversations(),
                    messages = dao.getAllMessages(),
                )
                stopGeneration()
                _activeConversationId.value = null
                dao.clearConversations()
                dao.clearMemories()
                UserScopeStorage.restoreScopeSnapshotIntoDao(
                    context = container.appContext,
                    scopeKey = targetScope,
                    dao = dao,
                )
                prefsRepo.setLastOwnerUid(targetScope)
            } else if (activeScopeKey == null) {
                prefsRepo.setLastOwnerUid(targetScope)
            }
            activeScopeKey = targetScope
            if (uid != null) {
                loadUserCloudDataSilently(uid)
            }
        }
    }

    private fun loadUserCloudDataSilently(uid: String) {
        if (isCloudLoading) return
        isCloudLoading = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (cloudSync.currentUserIdOrNull() != uid) return@launch
                cloudSync.loadAllMemories().onSuccess { cloudMemories ->
                    val existing = dao.getAllMemories().associateBy { it.title.lowercase(Locale.US) }
                    cloudMemories.forEach { cm ->
                        val title = cm.title.trim()
                        val content = cm.content.trim()
                        if (title.isBlank() || content.isBlank()) return@forEach
                        val local = existing[title.lowercase(Locale.US)]
                        if (local == null) {
                            dao.insertMemory(
                                MemoryEntity(
                                    title = title,
                                    content = content,
                                    category = cm.category,
                                    isEnabled = cm.enabled,
                                    createdAt = cm.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                    updatedAt = cm.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                )
                            )
                        } else if (local.content != content) {
                            val cloudUpdated = cm.updatedAt?.toDate()?.time ?: 0L
                            if (cloudUpdated >= local.updatedAt) {
                                dao.updateMemory(
                                    local.copy(
                                        content = content,
                                        category = cm.category,
                                        isEnabled = cm.enabled,
                                        updatedAt = cloudUpdated,
                                    )
                                )
                            }
                        }
                    }
                }

                if (cloudSync.currentUserIdOrNull() != uid) return@launch
                cloudSync.loadAllConversationsWithMessages().onSuccess { cloudPairs ->
                    val existingConvs = dao.getAllConversations()
                    val existingByTitle = existingConvs.associateBy { it.title.trim().lowercase(Locale.US) }
                    val allMsgs = dao.getAllMessages().groupBy { it.conversationId }

                    cloudPairs.forEach { (cc, cMsgs) ->
                        val key = cc.title.trim().lowercase(Locale.US)
                        val match = existingByTitle[key]
                        if (match == null) {
                            val newId = dao.insertConversation(
                                ConversationEntity(
                                    title = cc.title,
                                    languageCode = cc.languageCode,
                                    isPinned = cc.pinned,
                                    isFavorite = cc.favorite,
                                    createdAt = cc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                    updatedAt = cc.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                )
                            )
                            cMsgs.forEach { m ->
                                dao.insertMessage(
                                    MessageEntity(
                                        conversationId = newId,
                                        role = m.role,
                                        content = m.content,
                                        timestamp = m.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                        languageCode = m.languageCode,
                                        attachmentLabel = m.attachmentLabel,
                                    )
                                )
                            }
                        } else {
                            val existingContents = allMsgs[match.id].orEmpty().map { "${it.role}|${it.content}" }.toSet()
                            cMsgs.forEach { m ->
                                val sig = "${m.role}|${m.content}"
                                if (sig !in existingContents) {
                                    dao.insertMessage(
                                        MessageEntity(
                                            conversationId = match.id,
                                            role = m.role,
                                            content = m.content,
                                            timestamp = m.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                            languageCode = m.languageCode,
                                            attachmentLabel = m.attachmentLabel,
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SmartAiVM", "Silent cloud load failed: ${e.message}")
            } finally {
                isCloudLoading = false
            }
        }
    }

    private fun extractAndPersistUserFacts(text: String) {
        if (!prefs.value.memoryEnabled) return
        val extracted = MemoryExtractor.extractFacts(text)
        if (extracted.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getAllMemories().associateBy { it.title.lowercase(Locale.US) }
            extracted.forEach { fact ->
                val local = existing[fact.title.lowercase(Locale.US)]
                val memId = if (local != null) {
                    val updated = local.copy(
                        content = fact.content,
                        category = fact.category,
                        isEnabled = true,
                        updatedAt = System.currentTimeMillis(),
                    )
                    dao.updateMemory(updated)
                    local.id
                } else {
                    dao.insertMemory(
                        MemoryEntity(
                            title = fact.title,
                            content = fact.content,
                            category = fact.category,
                            isEnabled = true,
                        )
                    )
                }
                if (cloudSync.currentUserIdOrNull() != null) {
                    cloudSync.upsertMemory(
                        memoryId = "local_$memId",
                        title = fact.title,
                        content = fact.content,
                        category = fact.category,
                        enabled = true,
                    )
                }
            }
            val scopeKey = activeScopeKey ?: UserScopeStorage.scopeKey(cloudSync.currentUserIdOrNull())
            UserScopeStorage.saveScopeSnapshot(
                context = container.appContext,
                scopeKey = scopeKey,
                memories = dao.getAllMemories(),
                conversations = dao.getAllConversations(),
                messages = dao.getAllMessages(),
            )
        }
    }

    private fun syncConversationToCloudAndCache(convId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val conv = dao.getConversation(convId) ?: return@launch
            val msgs = dao.getMessages(convId)
            if (cloudSync.currentUserIdOrNull() != null) {
                cloudSync.syncConversationWithMessages(
                    convKey = "local_${conv.id}",
                    title = conv.title,
                    languageCode = conv.languageCode,
                    pinned = conv.isPinned,
                    favorite = conv.isFavorite,
                    messages = msgs.map { Triple(it.role, it.content, it.attachmentLabel) },
                )
            }
            val scopeKey = activeScopeKey ?: UserScopeStorage.scopeKey(cloudSync.currentUserIdOrNull())
            UserScopeStorage.saveScopeSnapshot(
                context = container.appContext,
                scopeKey = scopeKey,
                memories = dao.getAllMemories(),
                conversations = dao.getAllConversations(),
                messages = dao.getAllMessages(),
            )
        }
    }

    fun selectTab(tab: MainTab) {
        _subScreen.value = SubScreen.None
        _selectedTab.value = tab
    }

    fun openSubScreen(screen: SubScreen) {
        _toolOutput.value = ""
        _subScreen.value = screen
    }

    fun closeSubScreen() {
        _subScreen.value = SubScreen.None
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    // ---- Preferences ----
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch {
        prefsRepo.setLanguageCode(lang.code)
        prefsRepo.setVoiceLanguage(lang.speechLocale)
    }
    fun setVoiceLanguage(locale: String) = viewModelScope.launch { prefsRepo.setVoiceLanguage(locale) }
    fun setVoiceSpeed(speed: Float) = viewModelScope.launch { prefsRepo.setVoiceSpeed(speed) }
    fun setAutoReadReplies(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoReadReplies(enabled) }
    fun setMemoryEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setMemoryEnabled(enabled) }
    fun setDisplayName(name: String) = viewModelScope.launch { prefsRepo.setDisplayName(name) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setNotificationsEnabled(enabled) }

    // ---- Chat Actions ----
    fun startNewChat() {
        stopGeneration()
        _activeConversationId.value = null
        _selectedTab.value = MainTab.CHAT
        _subScreen.value = SubScreen.None
    }

    fun openConversation(id: Long) {
        stopGeneration()
        _activeConversationId.value = id
        _selectedTab.value = MainTab.CHAT
        _subScreen.value = SubScreen.None
    }

    fun sendMessage(
        prompt: String,
        attachmentLabel: String? = null,
        hasImage: Boolean = false,
        documentContext: String? = null,
        imageBitmap: Bitmap? = null,
        autoSpeak: Boolean = false,
    ) {
        val text = prompt.trim()
        if (text.isEmpty() || _isGenerating.value) return

        val currentLang = AppLanguage.fromCode(prefs.value.languageCode)

        generationJob = viewModelScope.launch {
            var convId: Long? = null
            try {
                convId = _activeConversationId.value ?: run {
                    val newId = dao.insertConversation(
                        ConversationEntity(
                            title = aiRepo.generateChatTitle(text),
                            languageCode = currentLang.code,
                        )
                    )
                    _activeConversationId.value = newId
                    newId
                }

                dao.insertMessage(
                    MessageEntity(
                        conversationId = convId,
                        role = "user",
                        content = text,
                        languageCode = currentLang.code,
                        attachmentLabel = attachmentLabel,
                    )
                )

                val existingConv = dao.getConversation(convId)
                if (existingConv != null) {
                    dao.updateConversation(existingConv.copy(updatedAt = System.currentTimeMillis()))
                }

                val activeMemories = if (prefs.value.memoryEnabled) dao.getEnabledMemories() else emptyList()
                // Automatically remember personal facts shared by the user (name, city/village, phone, likes, work, family)
                extractAndPersistUserFacts(text)
                // Always persist user message to Firestore / local cache permanently
                syncConversationToCloudAndCache(convId)

                _isGenerating.value = true
                _streamingText.value = ""

                val weatherIntent = if (imageBitmap == null && documentContext.isNullOrBlank()) {
                    WeatherChatHelper.detectWeatherQuery(text, currentLang)
                } else null

                val finalReply = if (weatherIntent != null) {
                    val liveReport = resolveLiveWeatherReply(weatherIntent)
                    _streamingText.value = liveReport
                    liveReport
                } else {
                    val historyContext = if (MemoryExtractor.isMemoryOrHistoryRecallQuery(text)) {
                        MemoryExtractor.buildPastChatRecallContext(
                            query = text,
                            conversations = dao.getAllConversations(),
                            messages = dao.getAllMessages(),
                        )
                    } else ""
                    val combinedDocContext = listOfNotNull(
                        documentContext?.takeIf { it.isNotBlank() },
                        historyContext.takeIf { it.isNotBlank() },
                    ).joinToString("\n\n").ifBlank { null }

                    val buffer = StringBuilder()
                    aiRepo.streamChatResponse(
                        userPrompt = text,
                        language = currentLang,
                        memories = activeMemories,
                        hasImage = hasImage || imageBitmap != null,
                        documentContext = combinedDocContext,
                        imageBitmap = imageBitmap,
                    ).collect { chunk ->
                        buffer.clear()
                        buffer.append(chunk)
                        _streamingText.value = chunk
                    }
                    buffer.toString()
                }
                if (finalReply.isNotBlank()) {
                    dao.insertMessage(
                        MessageEntity(
                            conversationId = convId,
                            role = "assistant",
                            content = finalReply,
                            languageCode = currentLang.code,
                            isPlaceholder = !aiRepo.isLiveCloudAiConnected,
                        )
                    )
                    syncConversationToCloudAndCache(convId)
                    if (autoSpeak && prefs.value.autoReadReplies) {
                        voiceManager.speak(finalReply, prefs.value.voiceLanguageCode, prefs.value.voiceSpeed)
                    }
                }
            } catch (e: CancellationException) {
                val partial = _streamingText.value
                val activeId = convId ?: _activeConversationId.value
                if (activeId != null && partial.isNotBlank()) {
                    dao.insertMessage(
                        MessageEntity(
                            conversationId = activeId,
                            role = "assistant",
                            content = "$partial\n\n_(Generation stopped)_",
                            languageCode = currentLang.code,
                            isPlaceholder = !aiRepo.isLiveCloudAiConnected,
                        )
                    )
                }
                throw e
            } catch (e: Exception) {
                val errText = formatAiError(e)
                Log.e("SmartAiVM", "Chat generation failed", e)
                showToast(errText)
                val activeId = convId ?: _activeConversationId.value
                if (activeId != null) {
                    dao.insertMessage(
                        MessageEntity(
                            conversationId = activeId,
                            role = "assistant",
                            content = "⚠️ Unable to complete AI request: $errText",
                            languageCode = currentLang.code,
                            isPlaceholder = true,
                        )
                    )
                }
            } finally {
                _isGenerating.value = false
                _streamingText.value = ""
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        _isGenerating.value = false
    }

    fun regenerateLastResponse() {
        val convId = _activeConversationId.value ?: return
        val msgs = activeMessages.value
        val lastUserMsg = msgs.lastOrNull { it.role == "user" } ?: return
        viewModelScope.launch {
            val lastAssistant = msgs.lastOrNull { it.role == "assistant" }
            if (lastAssistant != null && lastAssistant.id > lastUserMsg.id) {
                dao.deleteMessage(lastAssistant.id)
            }
            streamAssistantForPrompt(convId, lastUserMsg.content)
        }
    }

    fun editUserMessage(message: MessageEntity, newContent: String) {
        val trimmed = newContent.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            dao.updateMessage(message.copy(content = trimmed))
            dao.deleteMessagesAfter(message.conversationId, message.id)
            streamAssistantForPrompt(message.conversationId, trimmed)
        }
    }

    private fun streamAssistantForPrompt(convId: Long, prompt: String) {
        val currentLang = AppLanguage.fromCode(prefs.value.languageCode)
        generationJob = viewModelScope.launch {
            val activeMemories = if (prefs.value.memoryEnabled) dao.getEnabledMemories() else emptyList()
            _isGenerating.value = true
            _streamingText.value = ""
            try {
                var finalReply = ""
                aiRepo.streamChatResponse(prompt, currentLang, activeMemories).collect { chunk ->
                    finalReply = chunk
                    _streamingText.value = chunk
                }
                if (finalReply.isNotBlank()) {
                    dao.insertMessage(
                        MessageEntity(
                            conversationId = convId,
                            role = "assistant",
                            content = finalReply,
                            languageCode = currentLang.code,
                            isPlaceholder = !aiRepo.isLiveCloudAiConnected,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = formatAiError(e)
                Log.e("SmartAiVM", "Regenerate failed", e)
                showToast(errText)
                dao.insertMessage(
                    MessageEntity(
                        conversationId = convId,
                        role = "assistant",
                        content = "⚠️ Unable to regenerate response: $errText",
                        languageCode = currentLang.code,
                        isPlaceholder = true,
                    )
                )
            } finally {
                _isGenerating.value = false
                _streamingText.value = ""
            }
        }
    }

    fun deleteMessage(message: MessageEntity) = viewModelScope.launch {
        dao.deleteMessage(message.id)
    }

    fun renameConversation(conv: ConversationEntity, newTitle: String) = viewModelScope.launch {
        if (newTitle.isNotBlank()) {
            dao.updateConversation(conv.copy(title = newTitle.trim(), updatedAt = System.currentTimeMillis()))
        }
    }

    fun togglePinConversation(conv: ConversationEntity) = viewModelScope.launch {
        dao.updateConversation(conv.copy(isPinned = !conv.isPinned))
    }

    fun toggleFavoriteConversation(conv: ConversationEntity) = viewModelScope.launch {
        dao.updateConversation(conv.copy(isFavorite = !conv.isFavorite))
    }

    fun deleteConversation(id: Long) = viewModelScope.launch {
        dao.deleteConversation(id)
        if (_activeConversationId.value == id) {
            _activeConversationId.value = null
        }
    }

    fun askSmartAiFromShortcut(prompt: String) {
        _selectedTab.value = MainTab.CHAT
        _subScreen.value = SubScreen.None
        _activeConversationId.value = null
        sendMessage(prompt)
    }

    // ---- Voice Assistant ----
    fun handleVoiceTranscript(transcript: String) {
        val currentLang = AppLanguage.fromCode(prefs.value.languageCode)
        viewModelScope.launch {
            try {
                extractAndPersistUserFacts(transcript)
                val weatherIntent = WeatherChatHelper.detectWeatherQuery(transcript, currentLang)
                val reply = if (weatherIntent != null) {
                    resolveLiveWeatherReply(weatherIntent)
                } else {
                    val memoriesList = if (prefs.value.memoryEnabled) dao.getEnabledMemories() else emptyList()
                    val historyContext = if (MemoryExtractor.isMemoryOrHistoryRecallQuery(transcript)) {
                        MemoryExtractor.buildPastChatRecallContext(
                            query = transcript,
                            conversations = dao.getAllConversations(),
                            messages = dao.getAllMessages(),
                        ).ifBlank { null }
                    } else null
                    val buffer = StringBuilder()
                    aiRepo.streamChatResponse(transcript, currentLang, memoriesList, documentContext = historyContext).collect {
                        buffer.clear()
                        buffer.append(it)
                    }
                    buffer.toString()
                }
                _voiceTranscriptLog.value = listOf(transcript to reply) + _voiceTranscriptLog.value.take(15)
                if (prefs.value.autoReadReplies && reply.isNotBlank()) {
                    voiceManager.speak(reply, prefs.value.voiceLanguageCode, prefs.value.voiceSpeed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = formatAiError(e)
                Log.e("SmartAiVM", "Voice AI response failed", e)
                showToast(errText)
                _voiceTranscriptLog.value = listOf(transcript to "⚠️ Error: $errText") + _voiceTranscriptLog.value.take(15)
            }
        }
    }

    fun speakText(text: String) {
        voiceManager.speak(text, prefs.value.voiceLanguageCode, prefs.value.voiceSpeed)
    }

    fun stopSpeaking() = voiceManager.stopSpeaking()

    // ---- Memory Management ----
    fun addMemory(title: String, content: String, category: String = "Personal") = viewModelScope.launch {
        if (title.isBlank() || content.isBlank()) return@launch
        val memId = dao.insertMemory(
            MemoryEntity(
                title = title.trim(),
                content = content.trim(),
                category = category,
            )
        )
        if (cloudSync.currentUserIdOrNull() != null) {
            cloudSync.upsertMemory("local_$memId", title.trim(), content.trim(), category, true)
            showToast("Saved permanently to Firebase & device")
        } else {
            showToast("Saved permanently on this phone")
        }
    }

    fun updateMemory(memory: MemoryEntity) = viewModelScope.launch {
        dao.updateMemory(memory.copy(updatedAt = System.currentTimeMillis()))
        if (cloudSync.currentUserIdOrNull() != null) {
            cloudSync.upsertMemory("local_${memory.id}", memory.title, memory.content, memory.category, memory.isEnabled)
        }
        showToast("Memory updated")
    }

    fun deleteMemory(memory: MemoryEntity) = viewModelScope.launch {
        dao.deleteMemory(memory)
        if (cloudSync.currentUserIdOrNull() != null) {
            cloudSync.deleteMemory("local_${memory.id}")
        }
        showToast("Memory deleted")
    }

    fun clearAllMemories() = viewModelScope.launch {
        val all = dao.getAllMemories()
        dao.clearMemories()
        if (cloudSync.currentUserIdOrNull() != null) {
            all.forEach { cloudSync.deleteMemory("local_${it.id}") }
        }
        showToast("All memories cleared")
    }

    // ---- Live Weather ----
    fun refreshWeather() {
        val p = prefs.value
        fetchWeatherFor(p.selectedCity, p.selectedRegion, p.selectedLat, p.selectedLon)
    }

    fun selectCityPreset(city: CityPreset) {
        viewModelScope.launch {
            prefsRepo.setSelectedLocation(city.name, city.region, city.latitude, city.longitude)
            _citySearchResults.value = emptyList()
            _citySearchError.value = null
            _cityNotFoundQuery.value = null
            fetchWeatherFor(city.name, city.region, city.latitude, city.longitude)
        }
    }

    private fun fetchWeatherFor(city: String, region: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            _weatherState.value = LoadableState.Loading
            weatherService.fetchWeather(city, region, lat, lon)
                .onSuccess { _weatherState.value = LoadableState.Success(it) }
                .onFailure {
                    _weatherState.value = LoadableState.Error(
                        it.localizedMessage ?: "Unable to fetch live weather. Check your connection."
                    )
                }
        }
    }

    fun searchCities(query: String, explicitSubmit: Boolean = false) {
        citySearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _citySearchResults.value = emptyList()
            _citySearchError.value = null
            _cityNotFoundQuery.value = null
            _isSearchingCities.value = false
            return
        }
        citySearchJob = viewModelScope.launch {
            _isSearchingCities.value = true
            _citySearchError.value = null
            _cityNotFoundQuery.value = null
            val normalized = WeatherChatHelper.normalizeQueryForGeocoding(trimmed)
            val savedPins = prefs.value.savedVillagePins

            // Check permanently saved village pins first
            val savedPin = WeatherService.findSavedPin(normalized, savedPins)
            if (savedPin != null) {
                _citySearchResults.value = listOf(savedPin)
                if (explicitSubmit) {
                    selectCityPreset(savedPin)
                }
                _isSearchingCities.value = false
                return@launch
            }

            weatherService.searchCities(normalized, savedPins)
                .onSuccess { list ->
                    _citySearchResults.value = list
                    if (list.isEmpty()) {
                        _cityNotFoundQuery.value = trimmed
                        if (explicitSubmit) {
                            openMapPinPicker(
                                query = trimmed,
                                language = AppLanguage.fromCode(prefs.value.languageCode),
                                fromChatConversationId = null,
                            )
                        }
                    } else if (explicitSubmit) {
                        selectCityPreset(list.first())
                    }
                }
                .onFailure { err ->
                    _citySearchResults.value = emptyList()
                    _citySearchError.value = err.localizedMessage ?: "Unable to search places right now. Check your internet connection."
                }
            _isSearchingCities.value = false
        }
    }

    fun openMapPinPicker(
        query: String,
        language: AppLanguage = AppLanguage.fromCode(prefs.value.languageCode),
        fromChatConversationId: Long? = null,
    ) {
        _mapPinLanguage.value = language
        mapPinFromConversationId = fromChatConversationId
        _mapPinQuery.value = query.trim()
    }

    fun dismissMapPinPicker() {
        _mapPinQuery.value = null
        mapPinFromConversationId = null
    }

    fun saveVillagePinAndFetchWeather(villageName: String, lat: Double, lon: Double) {
        val cleanName = villageName.trim()
        if (cleanName.isEmpty()) return
        val lang = _mapPinLanguage.value
        val chatConvId = mapPinFromConversationId
        _mapPinQuery.value = null
        mapPinFromConversationId = null

        viewModelScope.launch {
            val coordsText = "${"%.4f".format(Locale.US, lat)}, ${"%.4f".format(Locale.US, lon)}"
            val region = "Saved Map Pin ($coordsText)"
            val pin = CityPreset(
                name = cleanName,
                region = region,
                latitude = lat,
                longitude = lon,
            )
            prefsRepo.saveVillagePin(pin)
            prefsRepo.setSelectedLocation(cleanName, region, lat, lon)
            _citySearchResults.value = emptyList()
            _citySearchError.value = null
            _cityNotFoundQuery.value = null

            _weatherState.value = LoadableState.Loading
            weatherService.fetchWeather(cleanName, region, lat, lon)
                .onSuccess { snapshot ->
                    _weatherState.value = LoadableState.Success(snapshot)
                    showToast("Saved \"$cleanName\" exact pin permanently")
                    if (chatConvId != null) {
                        val report = WeatherService.formatDetailedWeatherReport(snapshot, lang)
                        dao.insertMessage(
                            MessageEntity(
                                conversationId = chatConvId,
                                role = "assistant",
                                content = report,
                                languageCode = lang.code,
                                isPlaceholder = false,
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _weatherState.value = LoadableState.Error(
                        err.localizedMessage ?: "Saved pin, but unable to fetch live weather right now."
                    )
                }
        }
    }

    fun removeSavedVillagePin(name: String) {
        viewModelScope.launch {
            prefsRepo.removeVillagePin(name)
            showToast("Removed saved pin \"$name\"")
        }
    }

    fun clearCitySearchFeedback() {
        _citySearchError.value = null
        _cityNotFoundQuery.value = null
    }

    private fun attachWeatherToActiveChat(snapshot: WeatherSnapshot) {
        val convId = _activeConversationId.value ?: return
        _chatWeatherByConv.value = _chatWeatherByConv.value + (convId to snapshot)
    }

    private suspend fun resolveLiveWeatherReply(intent: WeatherIntent): String {
        val lang = intent.language
        val place = intent.placeQuery?.trim()
        _weatherState.value = LoadableState.Loading

        if (!place.isNullOrBlank()) {
            val savedPins = prefs.value.savedVillagePins
            val lookupResult = weatherService.findBestPlace(place, savedPins)
            val found = lookupResult.getOrElse { err ->
                val msg = err.localizedMessage ?: "network error"
                _weatherState.value = LoadableState.Error(msg)
                return when (lang) {
                    AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                        "لائیو موسم کا ڈیٹا اس وقت دستیاب نہیں ہے ($msg)۔ براہِ کرم انٹرنیٹ چیک کر کے دوبارہ کوشش کریں۔"
                    AppLanguage.ROMAN_URDU ->
                        "Live weather data is waqt dastiyab nahi hai ($msg). Baraye meharbani internet check karein aur dobara koshish karein."
                    else ->
                        "Live weather data is temporarily unavailable ($msg). Please check your internet connection and try again."
                }
            }
            if (found == null) {
                openMapPinPicker(
                    query = place,
                    language = lang,
                    fromChatConversationId = _activeConversationId.value,
                )
                return WeatherService.buildNotFoundMessage(place, lang)
            }
            val snapshot = weatherService.fetchWeather(
                cityName = found.name,
                region = found.region,
                latitude = found.latitude,
                longitude = found.longitude,
            ).getOrElse { err ->
                val msg = err.localizedMessage ?: "network error"
                _weatherState.value = LoadableState.Error(msg)
                return when (lang) {
                    AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                        "${found.name} کا لائیو موسم اس وقت دستیاب نہیں ہے ($msg)۔ دوبارہ کوشش کریں۔"
                    AppLanguage.ROMAN_URDU ->
                        "${found.name} ka live mausam is waqt dastiyab nahi hai ($msg). Dobara koshish karein."
                    else ->
                        "Live weather data for ${found.name} is temporarily unavailable ($msg). Please try again."
                }
            }
            _weatherState.value = LoadableState.Success(snapshot)
            attachWeatherToActiveChat(snapshot)
            prefsRepo.setSelectedLocation(found.name, found.region, found.latitude, found.longitude)
            return WeatherService.formatFocusedWeatherReply(snapshot, lang, intent.focus)
        }

        // User did not name a place: try phone location with permission first
        val ctx = container.appContext
        val hasFine = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val loc = if (hasFine || hasCoarse) getLastKnownDeviceLocation(ctx) else null

        if (loc != null) {
            val (cityName, region) = reverseGeocodeLocation(ctx, loc)
            val snapshot = weatherService.fetchWeather(cityName, region, loc.latitude, loc.longitude)
                .getOrElse { err ->
                    val msg = err.localizedMessage ?: "network error"
                    _weatherState.value = LoadableState.Error(msg)
                    return when (lang) {
                        AppLanguage.URDU, AppLanguage.PAKISTANI_URDU ->
                            "آپ کی لوکیشن کا لائیو موسم اس وقت دستیاب نہیں ہے ($msg)۔"
                        AppLanguage.ROMAN_URDU ->
                            "Aap ki location ka live mausam is waqt dastiyab nahi hai ($msg)."
                        else ->
                            "Live weather data for your location is temporarily unavailable ($msg)."
                    }
                }
            _weatherState.value = LoadableState.Success(snapshot)
            attachWeatherToActiveChat(snapshot)
            prefsRepo.setSelectedLocation(cityName, region, loc.latitude, loc.longitude)
            return WeatherService.formatFocusedWeatherReply(snapshot, lang, intent.focus)
        }

        // If no GPS yet, check if user saved their City / Village in memory
        val rememberedCity = dao.getEnabledMemories()
            .firstOrNull { it.title.equals("City / Village", ignoreCase = true) }
            ?.content
            ?.trim()
        if (!rememberedCity.isNullOrBlank()) {
            val foundMem = weatherService.findBestPlace(rememberedCity, prefs.value.savedVillagePins).getOrNull()
            if (foundMem != null) {
                val snapshot = weatherService.fetchWeather(foundMem.name, foundMem.region, foundMem.latitude, foundMem.longitude).getOrNull()
                if (snapshot != null) {
                    _weatherState.value = LoadableState.Success(snapshot)
                    attachWeatherToActiveChat(snapshot)
                    prefsRepo.setSelectedLocation(foundMem.name, foundMem.region, foundMem.latitude, foundMem.longitude)
                    return WeatherService.formatFocusedWeatherReply(snapshot, lang, intent.focus)
                }
            }
        }

        return WeatherService.buildLocationNeededMessage(lang)
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownDeviceLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        return providers.firstNotNullOfOrNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }
    }

    private suspend fun reverseGeocodeLocation(context: Context, location: Location): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val addr = runCatching {
                @Suppress("DEPRECATION")
                Geocoder(context, Locale.getDefault())
                    .getFromLocation(location.latitude, location.longitude, 1)
                    ?.firstOrNull()
            }.getOrNull()
            val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: "My Location"
            val region = listOfNotNull(addr?.adminArea, addr?.countryName)
                .filter { it.isNotBlank() && it != city }
                .distinct()
                .joinToString(", ")
                .ifBlank { "GPS Location" }
            city to region
        }

    @SuppressLint("MissingPermission")
    fun detectDeviceLocation(context: Context) {
        viewModelScope.launch {
            _isDetectingLocation.value = true
            try {
                val location = getLastKnownDeviceLocation(context)
                if (location != null) {
                    val (cityName, region) = reverseGeocodeLocation(context, location)
                    selectCityPreset(CityPreset(cityName, region, location.latitude, location.longitude))
                    showToast("Weather updated for $cityName")
                } else {
                    val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        "No cached GPS location found. Turn on Location or search a city below."
                    } else {
                        "No cached GPS location found. Select a city below."
                    }
                    showToast(hint)
                }
            } finally {
                _isDetectingLocation.value = false
            }
        }
    }

    // ---- Live News ----
    fun loadNews(category: NewsCategory) {
        _selectedNewsCategory.value = category
        viewModelScope.launch {
            _newsState.value = LoadableState.Loading
            newsService.fetchCategoryNews(category)
                .onSuccess { _newsState.value = LoadableState.Success(it) }
                .onFailure {
                    _newsState.value = LoadableState.Error(
                        it.localizedMessage ?: "Failed to load ${category.label} RSS feed."
                    )
                }
        }
    }

    fun toggleFavoriteNews(article: NewsArticle) = viewModelScope.launch {
        val exists = favoriteNews.value.any { it.id == article.id }
        if (exists) {
            dao.removeFavoriteNews(article.id)
            showToast("Removed from saved articles")
        } else {
            dao.saveFavoriteNews(
                FavoriteNewsEntity(
                    id = article.id,
                    title = article.title,
                    description = article.description,
                    source = article.source,
                    url = article.url,
                    category = article.category.label,
                    pubDate = article.pubDate,
                )
            )
            showToast("Saved article offline")
        }
    }

    fun summarizeNews(article: NewsArticle) {
        viewModelScope.launch {
            _isSummarizingNews.value = true
            _newsSummaryText.value = null
            try {
                val summary = aiRepo.summarizeNewsArticle(article, AppLanguage.fromCode(prefs.value.languageCode))
                _newsSummaryText.value = summary
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = formatAiError(e)
                Log.e("SmartAiVM", "News summary failed", e)
                _newsSummaryText.value = "⚠️ Summary unavailable: $errText"
            } finally {
                _isSummarizingNews.value = false
            }
        }
    }

    fun clearNewsSummary() {
        _newsSummaryText.value = null
    }

    // ---- AI Tools Workspace ----
    fun runAiTool(
        tool: AiTool,
        input: String,
        selectedOption: String?,
        hasImage: Boolean = false,
        documentName: String? = null,
        imageBitmap: Bitmap? = null,
    ) {
        if (input.isBlank() && !hasImage && imageBitmap == null && documentName == null) {
            showToast("Please enter text or attach a file first")
            return
        }
        viewModelScope.launch {
            _isRunningTool.value = true
            try {
                val result = aiRepo.runTool(
                    tool = tool,
                    input = input,
                    selectedOption = selectedOption,
                    language = AppLanguage.fromCode(prefs.value.languageCode),
                    hasImage = hasImage || imageBitmap != null,
                    documentName = documentName,
                    imageBitmap = imageBitmap,
                )
                _toolOutput.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = formatAiError(e)
                Log.e("SmartAiVM", "Tool run failed", e)
                _toolOutput.value = "⚠️ Error running ${tool.title}: $errText"
                showToast(errText)
            } finally {
                _isRunningTool.value = false
            }
        }
    }

    fun saveToolOutputToChat(tool: AiTool, input: String, output: String) {
        viewModelScope.launch {
            val convId = dao.insertConversation(
                ConversationEntity(
                    title = "${tool.shortTitle}: ${aiRepo.generateChatTitle(input)}",
                    languageCode = prefs.value.languageCode,
                )
            )
            dao.insertMessage(MessageEntity(conversationId = convId, role = "user", content = input))
            dao.insertMessage(
                MessageEntity(
                    conversationId = convId,
                    role = "assistant",
                    content = output,
                    isPlaceholder = !aiRepo.isLiveCloudAiConnected,
                )
            )
            _activeConversationId.value = convId
            _selectedTab.value = MainTab.CHAT
            _subScreen.value = SubScreen.None
        }
    }

    // ---- Image Studio History ----
    fun recordImageHistory(title: String, filterName: String, path: String) = viewModelScope.launch {
        dao.insertImageHistory(
            ImageHistoryEntity(title = title, filterName = filterName, imagePath = path)
        )
    }

    fun deleteImageHistory(id: Long) = viewModelScope.launch {
        dao.deleteImageHistory(id)
    }

    suspend fun requestAiImagePreview(prompt: String, style: String): String =
        aiRepo.requestImageGenerationPreview(prompt, style)

    fun generateAiImage(prompt: String, style: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            showToast("Please describe the image you want to create")
            return
        }
        viewModelScope.launch {
            _imageGenState.value = LoadableState.Loading
            try {
                val bmp = aiRepo.generateImage(trimmed, style)
                    ?: throw IllegalStateException("Image generation did not return an image.")
                _imageGenState.value = LoadableState.Success(bmp)
            } catch (e: CancellationException) {
                _imageGenState.value = LoadableState.Idle
                throw e
            } catch (e: Exception) {
                val msg = formatAiError(e)
                Log.e("SmartAiVM", "Image generation failed", e)
                _imageGenState.value = LoadableState.Error(msg)
            }
        }
    }

    fun clearImageGenState() {
        _imageGenState.value = LoadableState.Idle
    }

    // ---- Cloud Firestore Sync (Requires Google Sign-In) ----
    fun syncAllToCloud() {
        if (cloudSync.currentUserIdOrNull() == null) {
            showToast("Please sign in with Google first to sync your data.")
            return
        }
        if (_isSyncingCloud.value) return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                var syncedMemories = 0
                var syncedConvs = 0
                var syncedNews = 0
                var firstError: String? = null

                dao.getAllMemories().forEach { mem ->
                    cloudSync.upsertMemory(
                        memoryId = "local_${mem.id}",
                        title = mem.title,
                        content = mem.content,
                        category = mem.category,
                        enabled = mem.isEnabled,
                    ).onSuccess { syncedMemories++ }
                        .onFailure { if (firstError == null) firstError = it.localizedMessage }
                }

                val messagesByConv = dao.getAllMessages().groupBy { it.conversationId }
                dao.getAllConversations().forEach { conv ->
                    val msgs = messagesByConv[conv.id].orEmpty().map {
                        Triple(it.role, it.content, it.attachmentLabel)
                    }
                    cloudSync.syncConversationWithMessages(
                        convKey = "local_${conv.id}",
                        title = conv.title,
                        languageCode = conv.languageCode,
                        pinned = conv.isPinned,
                        favorite = conv.isFavorite,
                        messages = msgs,
                    ).onSuccess { syncedConvs++ }
                        .onFailure { if (firstError == null) firstError = it.localizedMessage }
                }

                favoriteNews.value.forEach { article ->
                    cloudSync.syncFavoriteNews(
                        articleId = article.id,
                        title = article.title,
                        description = article.description,
                        source = article.source,
                        url = article.url,
                        category = article.category,
                        pubDate = article.pubDate,
                    ).onSuccess { syncedNews++ }
                        .onFailure { if (firstError == null) firstError = it.localizedMessage }
                }

                if (firstError != null) {
                    _lastSyncStatus.value = "Partial sync • Error: $firstError"
                    showToast("Sync finished with error: $firstError")
                } else {
                    val summary = "Synced $syncedMemories memories, $syncedConvs chats, $syncedNews news items."
                    _lastSyncStatus.value = summary
                    showToast(summary)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Cloud sync failed."
                _lastSyncStatus.value = "Sync failed: $msg"
                showToast(msg)
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun pullMemoriesFromCloud() {
        if (cloudSync.currentUserIdOrNull() == null) {
            showToast("Please sign in with Google first to pull cloud memories.")
            return
        }
        if (_isSyncingCloud.value) return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                val cloudList = cloudSync.observeMemories().first()
                val existingTitles = dao.getAllMemories().map { "${it.title}|${it.content}" }.toSet()
                var added = 0
                cloudList.forEach { cm ->
                    val key = "${cm.title}|${cm.content}"
                    if (key !in existingTitles && cm.title.isNotBlank() && cm.content.isNotBlank()) {
                        dao.insertMemory(
                            MemoryEntity(
                                title = cm.title,
                                content = cm.content,
                                category = cm.category,
                                isEnabled = cm.enabled,
                            )
                        )
                        added++
                    }
                }
                val msg = if (added > 0) "Pulled $added new memories from cloud." else "Memories are already up to date (${cloudList.size} in cloud)."
                _lastSyncStatus.value = msg
                showToast(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to pull cloud memories."
                _lastSyncStatus.value = "Pull failed: $msg"
                showToast(msg)
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    private fun formatAiError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            raw.contains("billing", ignoreCase = true) || raw.contains("blaze", ignoreCase = true) ->
                "This model requires the Firebase Blaze billing plan or quota. ($raw)"
            raw.contains("app check", ignoreCase = true) ->
                "App Check verification failed. Please retry shortly."
            raw.contains("quota", ignoreCase = true) || raw.contains("429") ->
                "AI rate limit reached. Please wait a moment and try again."
            raw.isNotBlank() -> raw
            else -> "Please check your internet connection and try again."
        }
    }

    // ---- Smart Search ----
    fun runSmartSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) {
            _searchState.value = SearchResultsState()
            return
        }
        viewModelScope.launch {
            _searchState.value = _searchState.value.copy(query = q, isSearching = true)
            val convMatches = dao.searchConversationsByTitle(q)
            val msgMatches = dao.searchMessages(q)
            val memMatches = memories.value.filter {
                it.title.contains(q, true) || it.content.contains(q, true)
            }
            val currentNews = (_newsState.value as? LoadableState.Success)?.data.orEmpty()
            val newsMatches = currentNews.filter {
                it.title.contains(q, true) || it.description.contains(q, true)
            }
            val cityMatches = weatherService.searchCities(q).getOrDefault(emptyList())
            val totalMatches = convMatches.size + memMatches.size + newsMatches.size + cityMatches.size
            val preview = if (isLiveAiConnected) {
                "Found $totalMatches matches across your local chats (${convMatches.size}), saved memories (${memMatches.size}), live RSS headlines (${newsMatches.size}), and Open-Meteo cities (${cityMatches.size}). Use Chat for open-ended Gemini AI answers."
            } else {
                "Placeholder AI Search Overview for \"$q\": Live Gemini summaries require Firebase AI Logic. Showing matches from your local chats, saved memories, loaded RSS news, and Open-Meteo city lookup."
            }

            _searchState.value = SearchResultsState(
                query = q,
                matchingConversations = convMatches,
                matchingMessages = msgMatches,
                matchingMemories = memMatches,
                matchingNews = newsMatches,
                matchingCities = cityMatches,
                aiPreviewSummary = preview,
                isSearching = false,
            )
        }
    }

    // ---- Document text helper (SAF, zero permission) ----
    suspend fun readDocumentSummary(context: Context, uri: Uri): Pair<String, String> =
        withContext(Dispatchers.IO) {
            var fileName = "document"
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIdx) ?: "document"
                    }
                }
            }
            val snippet = runCatching {
                if (fileName.endsWith(".pdf", ignoreCase = true)) {
                    "PDF selected: $fileName (paste key text or use plain text/.md/.csv files for direct extraction)."
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BufferedReader(InputStreamReader(stream)).use { reader ->
                            val sb = StringBuilder()
                            var line: String?
                            while (reader.readLine().also { line = it } != null && sb.length < 3000) {
                                sb.append(line).append("\n")
                            }
                            sb.toString().trim()
                        }
                    }.orEmpty()
                }
            }.getOrDefault("Unable to read file contents.")
            fileName to snippet
        }

    // ---- Export & Clear Local Data ----
    suspend fun buildExportJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "Smart AI")
        root.put("exportedAt", System.currentTimeMillis())

        val memArray = JSONArray()
        dao.getAllMemories().forEach {
            memArray.put(
                JSONObject()
                    .put("title", it.title)
                    .put("content", it.content)
                    .put("category", it.category)
                    .put("enabled", it.isEnabled)
            )
        }
        root.put("memories", memArray)

        val convArray = JSONArray()
        val allMessages = dao.getAllMessages().groupBy { it.conversationId }
        dao.getAllConversations().forEach { conv ->
            val msgArray = JSONArray()
            allMessages[conv.id].orEmpty().forEach { m ->
                msgArray.put(
                    JSONObject()
                        .put("role", m.role)
                        .put("content", m.content)
                        .put("timestamp", m.timestamp)
                )
            }
            convArray.put(
                JSONObject()
                    .put("title", conv.title)
                    .put("language", conv.languageCode)
                    .put("pinned", conv.isPinned)
                    .put("favorite", conv.isFavorite)
                    .put("messages", msgArray)
            )
        }
        root.put("conversations", convArray)
        root.toString(2)
    }

    fun clearAllLocalData() = viewModelScope.launch {
        stopGeneration()
        _activeConversationId.value = null
        dao.clearConversations()
        dao.clearMemories()
        dao.clearFavoriteNews()
        dao.clearImageHistory()
        showToast("All local chats, memories & history cleared")
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SmartAiViewModel(container) }
        }
    }
}
