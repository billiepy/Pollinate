package com.music.bitchord.ui.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.music.bitchord.data.chat.ChatFilter
import com.music.bitchord.data.chat.ChatRepository
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.data.chat.DEFAULT_QUICK_REACTION_EMOJIS
import com.music.bitchord.data.chat.DisappearingDuration
import com.music.bitchord.data.chat.DisappearingMode
import com.music.bitchord.data.chat.EmojiCategoryPage
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageReaction
import com.music.bitchord.data.chat.MessageReply
import com.music.bitchord.data.chat.NotificationLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Presentation state for the Chats list and active conversation thread.
 * Depends solely on [ChatRepository] so real transports can drop in later.
 */
class ChatsViewModel(
    private val repository: ChatRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filter = MutableStateFlow(ChatFilter.ALL)
    val filter: StateFlow<ChatFilter> = _filter.asStateFlow()

    val conversations: StateFlow<List<Conversation>> = repository
        .observeConversations()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val messageRequests: StateFlow<List<Conversation>> = conversations
        .map { chats -> chats.filter { it.isMessageRequest && !it.isBlocked } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val blockedConversations: StateFlow<List<Conversation>> = conversations
        .map { chats -> chats.filter { it.isBlocked } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val quickReactionEmojis: StateFlow<List<String>> = repository
        .observeQuickReactionEmojis()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DEFAULT_QUICK_REACTION_EMOJIS,
        )

    val messageRequestCount: StateFlow<Int> = messageRequests
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    val pinnedConversations: StateFlow<List<Conversation>> = combine(
        conversations,
        _searchQuery,
        _filter,
    ) { chats, query, activeFilter ->
        if (activeFilter != ChatFilter.ALL) return@combine emptyList()
        val pinned = chats.filter { it.isPinned && !it.isMessageRequest && !it.isBlocked }.take(9)
        if (query.isBlank()) pinned
        else pinned.filter { it.matches(query) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val filteredConversations: StateFlow<List<Conversation>> = combine(
        conversations,
        _searchQuery,
        _filter,
    ) { chats, query, activeFilter ->
        val visible = chats.filter { !it.isBlocked }
        val byCategory = when (activeFilter) {
            ChatFilter.ALL -> visible.filter { !it.isMessageRequest }
            ChatFilter.UNREAD -> visible.filter { !it.isMessageRequest && it.unreadCount > 0 }
            ChatFilter.MESSAGE_REQUESTS -> visible.filter { it.isMessageRequest }
            ChatFilter.COMMUNITIES -> visible.filter { it.isCommunity }
        }
        if (query.isBlank()) byCategory
        else byCategory.filter { it.matches(query) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val totalUnreadCount: StateFlow<Int> = conversations
        .map { chats -> chats.filter { !it.isMessageRequest && !it.isBlocked }.sumOf { it.unreadCount } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: ChatFilter) {
        _filter.value = filter
    }

    fun observeMessages(conversationId: String): Flow<List<Message>> =
        repository.observeMessages(conversationId)

    fun observeConversation(conversationId: String): Flow<Conversation?> =
        conversations.map { list -> list.firstOrNull { it.id == conversationId } }

    fun openConversation(conversationId: String) {
        viewModelScope.launch {
            repository.markAsRead(conversationId)
        }
    }

    fun togglePinned(conversationId: String) {
        viewModelScope.launch {
            repository.togglePinned(conversationId)
        }
    }

    fun toggleMuted(conversationId: String) {
        viewModelScope.launch {
            repository.toggleMuted(conversationId)
        }
    }

    fun toggleRead(conversationId: String) {
        viewModelScope.launch {
            repository.toggleRead(conversationId)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
        }
    }

    fun deleteConversations(conversationIds: Set<String>) {
        viewModelScope.launch {
            repository.deleteConversations(conversationIds)
        }
    }

    fun markConversationsAsRead(conversationIds: Set<String>) {
        viewModelScope.launch {
            repository.markConversationsAsRead(conversationIds)
        }
    }

    fun sendMessage(conversationId: String, text: String, replyTo: MessageReply? = null) {
        viewModelScope.launch {
            repository.sendTextMessage(conversationId, text, replyTo)
        }
    }

    fun sendSongCard(
        conversationId: String,
        title: String,
        artist: String,
        mediaId: String? = null,
        durationMs: Long = 0L,
        thumbUrl: String? = null,
    ) {
        viewModelScope.launch {
            repository.sendSongCard(
                conversationId = conversationId,
                title = title,
                artist = artist,
                mediaId = mediaId,
                durationMs = durationMs,
                thumbUrl = thumbUrl,
            )
        }
    }

    fun sendJamInvite(conversationId: String, title: String) {
        viewModelScope.launch {
            repository.sendJamInvite(conversationId, title)
        }
    }

    fun setReaction(conversationId: String, messageId: String, reaction: MessageReaction) {
        viewModelScope.launch {
            repository.setReaction(conversationId, messageId, reaction)
        }
    }

    fun setReaction(conversationId: String, messageId: String, emoji: String) {
        viewModelScope.launch {
            repository.setReaction(conversationId, messageId, emoji)
        }
    }

    suspend fun getEmojiPickerPages(): List<EmojiCategoryPage> =
        repository.getEmojiPickerPages()

    fun editMessage(conversationId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            repository.editMessage(conversationId, messageId, newText)
        }
    }

    fun forwardMessage(sourceConversationId: String, messageId: String, targetConversationIds: List<String>) {
        if (targetConversationIds.isEmpty()) return
        viewModelScope.launch {
            repository.forwardMessage(sourceConversationId, messageId, targetConversationIds)
        }
    }

    suspend fun saveMediaAttachment(conversationId: String, messageId: String): Boolean =
        repository.saveMediaAttachment(conversationId, messageId)

    fun toggleSaved(conversationId: String, messageId: String) {
        viewModelScope.launch {
            repository.toggleSaved(conversationId, messageId)
        }
    }

    fun deleteMessage(conversationId: String, messageId: String, forEveryone: Boolean = false) {
        viewModelScope.launch {
            repository.deleteMessage(conversationId, messageId, forEveryone)
        }
    }

    fun sendMediaAttachment(
        conversationId: String,
        uriString: String,
        mimeType: String? = null,
        fileName: String? = null,
        isVoiceNote: Boolean = false,
        durationMs: Long = 0L,
        caption: String? = null,
        replyTo: MessageReply? = null,
    ) {
        viewModelScope.launch {
            repository.sendMediaAttachment(
                conversationId = conversationId,
                uriString = uriString,
                mimeType = mimeType,
                fileName = fileName,
                isVoiceNote = isVoiceNote,
                durationMs = durationMs,
                caption = caption,
                replyTo = replyTo,
            )
        }
    }

    fun toggleJamJoined(conversationId: String, messageId: String) {
        viewModelScope.launch {
            repository.toggleJamJoined(conversationId, messageId)
        }
    }

    fun createDirectOrOpen(target: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val id = repository.createDirectOrOpen(target)
            onReady(id)
        }
    }

    fun createGroup(name: String, members: List<String>, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val id = repository.createGroup(name, members)
            onReady(id)
        }
    }

    fun joinCommunity(url: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val id = repository.joinCommunity(url)
            onReady(id)
        }
    }

    fun acceptMessageRequest(conversationId: String) {
        viewModelScope.launch {
            repository.acceptMessageRequest(conversationId)
        }
    }

    fun blockConversation(conversationId: String) {
        viewModelScope.launch {
            repository.blockConversation(conversationId)
        }
    }

    fun unblockConversation(conversationId: String) {
        viewModelScope.launch {
            repository.unblockConversation(conversationId)
        }
    }

    fun setDisappearing(
        conversationId: String,
        mode: DisappearingMode,
        duration: DisappearingDuration,
    ) {
        viewModelScope.launch {
            repository.setDisappearing(conversationId, mode, duration)
        }
    }

    fun setNotificationLevel(conversationId: String, level: NotificationLevel) {
        viewModelScope.launch {
            repository.setNotificationLevel(conversationId, level)
        }
    }

    fun clearMessages(conversationId: String) {
        viewModelScope.launch {
            repository.clearMessages(conversationId)
        }
    }

    fun leaveConversation(conversationId: String) {
        viewModelScope.launch {
            repository.leaveConversation(conversationId)
        }
    }

    private fun Conversation.matches(rawQuery: String): Boolean {
        val needle = rawQuery.trim()
        if (needle.isEmpty()) return true
        return name.contains(needle, ignoreCase = true) ||
            lastMessage.contains(needle, ignoreCase = true) ||
            participants.any { it.contains(needle, ignoreCase = true) }
    }

    companion object {
        fun factory(repository: ChatRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(ChatsViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return ChatsViewModel(repository) as T
                }
            }
    }
}
