package com.paisa.finance.presentation.ansh

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.ui.components.AnshIdentityOrb
import com.paisa.finance.core.ui.components.GlassBottomSheet
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.components.ResponsiveBox
import com.paisa.finance.core.ui.components.rememberVoiceInputLauncher
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.data.local.entity.ChatConversationEntity
import com.paisa.finance.data.local.entity.ChatMessageEntity
import com.paisa.finance.data.repository.AnshRepository
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.domain.model.AnshActionProposal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnshUiState(
    val conversations: List<ChatConversationEntity> = emptyList(),
    val activeConversationId: String? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val streamingText: String = "",
    val isSending: Boolean = false,
    val consentGranted: Boolean = false,
    val statusNotice: String? = null
)

@HiltViewModel
class AnshViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val anshRepository: AnshRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    private val _activeConvId = MutableStateFlow<String?>(null)
    private val _streamingText = MutableStateFlow("")
    private val _isSending = MutableStateFlow(false)
    private val _notice = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AnshUiState> = authRepository.sessionState
        .flatMapLatest { session ->
            val uid = (session as? AuthSessionState.Authenticated)?.profile?.uid
                ?: return@flatMapLatest flowOf(AnshUiState())
            combine(
                anshRepository.observeConversations(uid),
                _activeConvId.flatMapLatest { cid ->
                    if (cid == null) flowOf(emptyList()) else anshRepository.observeMessages(cid)
                },
                preferencesStore.preferencesFlow,
                _streamingText,
                combine(_isSending, _notice) { s, n -> s to n }
            ) { convs, msgs, prefs, streaming, (sending, notice) ->
                val resolvedCid = _activeConvId.value ?: convs.firstOrNull()?.id
                AnshUiState(
                    conversations = convs,
                    activeConversationId = resolvedCid,
                    messages = msgs,
                    streamingText = streaming,
                    isSending = sending,
                    consentGranted = prefs.aiConsentGranted,
                    statusNotice = notice
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnshUiState())

    init {
        viewModelScope.launch {
            authRepository.sessionState.collect { session ->
                val uid = (session as? AuthSessionState.Authenticated)?.profile?.uid ?: return@collect
                if (_activeConvId.value == null) {
                    val created = anshRepository.createConversation(uid, "ANSH Chat")
                    _activeConvId.value = created.id
                }
            }
        }
    }

    fun selectConversation(id: String) { _activeConvId.value = id }

    fun newConversation() {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            val conv = anshRepository.createConversation(uid, "New chat")
            _activeConvId.value = conv.id
            _notice.value = null
        }
    }

    fun clearCurrentConversation() {
        val cid = uiState.value.activeConversationId ?: return
        viewModelScope.launch { anshRepository.clearConversation(cid) }
    }

    fun grantAiConsent() {
        viewModelScope.launch { preferencesStore.setAiConsent(true) }
    }

    fun send(text: String) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            val cid = _activeConvId.value ?: anshRepository.createConversation(uid, text.take(30)).also { _activeConvId.value = it.id }.id
            _isSending.value = true
            _streamingText.value = ""
            _notice.value = null
            anshRepository.sendMessage(uid, cid, text) { delta ->
                _streamingText.value = delta
            }
            _streamingText.value = ""
            _isSending.value = false
        }
    }

    fun regenerateLast() {
        val lastUser = uiState.value.messages.lastOrNull { it.role == "user" } ?: return
        send(lastUser.content)
    }

    fun confirmProposal(messageId: String, proposal: AnshActionProposal) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            when (val res = anshRepository.executeConfirmedProposal(uid, messageId, proposal)) {
                is AppResult.Success -> _notice.value = res.data
                is AppResult.Error -> _notice.value = res.message
            }
        }
    }

    fun decodeProposal(json: String?): AnshActionProposal? = anshRepository.decodeProposal(json)
}

@Composable
fun AnshScreen(
    onBack: () -> Unit,
    onOpenConfig: () -> Unit,
    viewModel: AnshViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val launchVoice = rememberVoiceInputLauncher(
        languageTag = "en-IN",
        prompt = "Ask ANSH in English, Hindi, or Hinglish",
        onResult = { input = it },
        onError = {}
    )

    LaunchedEffect(state.messages.size, state.streamingText) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    ResponsiveBox(maxContentWidth = 760.dp, modifier = Modifier.statusBarsPadding().navigationBarsPadding().imePadding()) { _ ->
    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, size = 38.dp)
                AnshIdentityOrb(size = 38.dp, isActive = state.isSending)
                Column {
                    Text("ANSH", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Text("ANSH — Powered by Groq", style = MaterialTheme.typography.labelSmall, color = colors.emeraldAccent)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassIconButton(Icons.Rounded.History, "History", { showHistory = true }, size = 36.dp)
                GlassIconButton(Icons.Rounded.AddComment, "New chat", viewModel::newConversation, size = 36.dp)
                GlassIconButton(Icons.Rounded.DeleteSweep, "Clear", viewModel::clearCurrentConversation, size = 36.dp)
                GlassIconButton(Icons.Rounded.Settings, "ANSH Config", onOpenConfig, size = 36.dp)
            }
        }

        // Consent Banner
        if (!state.consentGranted) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                accentGlow = colors.warning
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("AI Financial Context Consent", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Text(
                        "ANSH only sends minimal summary totals (no account numbers or PII) to Groq when you consent. Quick Hinglish expense parsing works offline without sending data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    GlassButton("Grant Consent", onClick = viewModel::grantAiConsent, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        state.statusNotice?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.emeraldAccent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.messages.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Namaste! Main ANSH hoon.", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                            Text("Try asking in English, Hindi, or Hinglish:", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            listOf(
                                "Ansh, mera is month ka total kharcha kitna hai?",
                                "Aaj 150 rupaye food par kharch hue.",
                                "Mere monthly budget ki situation batao."
                            ).forEach { prompt ->
                                Box(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .background(colors.glassSurfaceSubtle)
                                        .clickable { viewModel.send(prompt) }
                                        .padding(10.dp)
                                ) {
                                    Text(prompt, style = MaterialTheme.typography.bodyMedium, color = colors.emeraldAccent)
                                }
                            }
                        }
                    }
                }
            } else {
                items(state.messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    val displayText = if (!isUser && msg.content.isBlank() && state.isSending) {
                        state.streamingText.ifBlank { "Thinking..." }
                    } else msg.content
                    val proposal = remember(msg.proposalJson) { viewModel.decodeProposal(msg.proposalJson) }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    when {
                                        isUser -> colors.forestAccent
                                        msg.isError -> colors.expense.copy(alpha = 0.16f)
                                        else -> colors.glassSurface
                                    }
                                )
                                .border(1.dp, colors.glassBorderTop.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = displayText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) androidx.compose.ui.graphics.Color.White else colors.textPrimary
                            )
                        }

                        // Action Proposal Confirmation Card (NEVER auto-executes without explicit tap!)
                        if (proposal != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            GlassCard(modifier = Modifier.widthIn(max = 310.dp), accentGlow = colors.emeraldAccent) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(proposal.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text(proposal.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    if (msg.proposalExecuted) {
                                        Text("Confirmed & saved to database ✓", style = MaterialTheme.typography.labelSmall, color = colors.income)
                                    } else {
                                        GlassButton(
                                            text = "Confirm & Save",
                                            onClick = { viewModel.confirmProposal(msg.id, proposal) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        if (!isUser && displayText.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 3.dp, start = 4.dp)) {
                                Icon(
                                    Icons.Rounded.ContentCopy, "Copy",
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(16.dp).clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("ANSH", displayText))
                                    }
                                )
                                Icon(
                                    Icons.Rounded.Refresh, "Regenerate",
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(16.dp).clickable { viewModel.regenerateLast() }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Glass Composer
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassIconButton(Icons.Rounded.Mic, "Voice input", launchVoice, tint = colors.emeraldAccent)
            GlassTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Ask ANSH or type an expense...",
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.weight(1f)
            )
            if (state.isSending) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.4.dp, color = colors.emeraldAccent)
            } else {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = colors.emeraldAccent,
                    onClick = {
                        if (input.isNotBlank()) {
                            val txt = input
                            input = ""
                            viewModel.send(txt)
                        }
                    }
                )
            }
        }
    }
    }

    if (showHistory) {
        GlassBottomSheet(onDismissRequest = { showHistory = false }, title = "Conversation History") {
            state.conversations.forEach { conv ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    accentGlow = if (conv.id == state.activeConversationId) colors.emeraldAccent else null,
                    onClick = { viewModel.selectConversation(conv.id); showHistory = false }
                ) {
                    Text(conv.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                }
            }
        }
    }
}
