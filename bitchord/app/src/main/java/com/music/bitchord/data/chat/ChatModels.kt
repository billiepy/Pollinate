package com.music.bitchord.data.chat

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.math.abs

/**
 * Filter categories exposed in the Chats header "..." menu.
 */
enum class ChatFilter {
    ALL,
    UNREAD,
    MESSAGE_REQUESTS,
    COMMUNITIES,
}

/**
 * Tapback reactions supported on messages.
 */
enum class MessageReaction {
    HEART,
    THUMBS_UP,
    THUMBS_DOWN,
    HAHA,
    EXCLAMATION,
    QUESTION,
}

@Immutable
data class ReactionChip(
    val emoji: String,
    val count: Int = 1,
    val isFromMe: Boolean = false,
)

@Immutable
data class EmojiCategoryPage(
    val title: String,
    val emojis: List<String>,
)

val DEFAULT_QUICK_REACTION_EMOJIS: List<String> = listOf("❤️", "👍", "👎", "😂", "😢", "🙏")

fun defaultEmojiPickerPages(): List<EmojiCategoryPage> = listOf(
    EmojiCategoryPage(
        title = "Smileys & People",
        emojis = listOf("❤️", "👍", "👎", "😂", "😢", "🙏", "🔥", "🎉", "👏", "😍", "🥳", "🤔", "😮", "😎", "🤯", "😭"),
    ),
    EmojiCategoryPage(
        title = "Music & Symbols",
        emojis = listOf("🎵", "🎶", "🎧", "🎸", "🎹", "🥁", "🎤", "💿", "🔊", "✨", "💯", "⚡", "👀", "🙌", "🤝", "🫶"),
    ),
)

/**
 * Delivery receipt shown under the last outgoing message.
 */
enum class DeliveryStatus {
    SENDING,
    SENT,
    READ,
    FAILED,
}

object BubbleStatusMapper {
    /**
     * Maps raw Session MessageRecord flags to the Stage H bubble status icon.
     * Session has no delivered receipt: READ is shown ONLY when read receipts
     * are enabled on both sides (our setting is on AND a read receipt arrived).
     */
    fun mapOutgoingStatus(
        isFailed: Boolean,
        isSyncFailed: Boolean,
        isPending: Boolean,
        isSending: Boolean,
        isSent: Boolean,
        isRead: Boolean,
        ourReadReceiptsEnabled: Boolean,
    ): DeliveryStatus? = when {
        isFailed || isSyncFailed -> DeliveryStatus.FAILED
        isPending || isSending -> DeliveryStatus.SENDING
        ourReadReceiptsEnabled && isRead -> DeliveryStatus.READ
        isSent || isRead -> DeliveryStatus.SENT
        else -> DeliveryStatus.SENDING
    }
}

/**
 * Disappearing message timer modes.
 */
enum class DisappearingMode(val label: String) {
    OFF("Off"),
    AFTER_SEND("After send"),
    AFTER_READ("After read"),
}

/**
 * Disappearing message duration options.
 */
enum class DisappearingDuration(val label: String) {
    S5("5s"),
    S10("10s"),
    S30("30s"),
    M1("1m"),
    M5("5m"),
    H1("1h"),
    H12("12h"),
    D1("1d"),
    W1("1w"),
}

/**
 * Per-conversation notification setting.
 */
enum class NotificationLevel(val label: String) {
    ALL("All"),
    MENTIONS_ONLY("Mentions only"),
    MUTED("Muted"),
}

/**
 * Chat-specific preferences stored in-memory for the merged Settings screen.
 */
@Immutable
data class ChatSettingsState(
    val displayName: String? = null,
    val myAccountId: String = "05a8f39e4c7b120d9a3e8f61b4c2d07e1f9a2b3c4d5e6f708192a3b4c5d6e71c",
    val avatarModel: Any? = null,
    val notificationsEnabled: Boolean = true,
    val fastModeNotifications: Boolean = true,
    val messagePreviews: Boolean = true,
    val readReceipts: Boolean = true,
    val typingIndicators: Boolean = true,
    val linkPreviews: Boolean = true,
    val screenLock: Boolean = false,
    val screenLockAvailable: Boolean = true,
    val enterToSend: Boolean = false,
    val autoplayAudio: Boolean = true,
    val trimThreads: Boolean = false,
    val onionPathHops: Int = 3,
    val onionPathStatusLabel: String = "3 hops",
    val recoveryPhrase: String = "velvet echo prism lantern chord quartz ember velvet orbit pulse nylon cedar",
)

/**
 * Summary metadata for a conversation row in the Chats list.
 */
@Immutable
data class Conversation(
    val id: String,
    val name: String,
    val avatarSeed: String = name,
    val accountId: String = dummyAccountId(id),
    val lastMessage: String,
    val timestamp: String,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isTyping: Boolean = false,
    val isMuted: Boolean = false,
    val isGroup: Boolean = false,
    val participants: List<String> = emptyList(),
    val admins: List<String> = emptyList(),
    val isCommunity: Boolean = false,
    val communityUrl: String? = if (isCommunity) "https://pollinate.community/$id" else null,
    val isMessageRequest: Boolean = false,
    val isBlocked: Boolean = false,
    val disappearingMode: DisappearingMode = DisappearingMode.OFF,
    val disappearingDuration: DisappearingDuration = DisappearingDuration.H1,
    val notificationLevel: NotificationLevel = if (isMuted) NotificationLevel.MUTED else NotificationLevel.ALL,
    val memberCount: Int = participants.size,
    val communityDescription: String? = null,
    val isAdmin: Boolean = false,
    val canWrite: Boolean = true,
    val canDeleteAnyMessage: Boolean = false,
    val canBanUsers: Boolean = false,
    val wallpaperId: String = "default",
)

@Immutable
data class MediaAlbumItem(
    val kind: MediaAttachmentKind,
    val uri: String,
    val thumbnailUri: String? = null,
    val mimeType: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val attachmentId: Long? = null,
    val isPendingDownload: Boolean = false,
    val isDownloadFailed: Boolean = false,
    val isUploading: Boolean = false,
    val isExpired: Boolean = false,
)

@Immutable
data class EmbeddedLinkPreview(
    val url: String,
    val title: String,
    val description: String = "",
    val domain: String = "",
    val thumbnailUri: String? = null,
)

@Immutable
data class MediaUploadRequest(
    val uriString: String,
    val mimeType: String? = null,
    val fileName: String? = null,
    val isVoiceNote: Boolean = false,
    val durationMs: Long = 0L,
)

@Immutable
data class StarredMessageItem(
    val conversationId: String,
    val conversationName: String,
    val message: Message,
)

@Immutable
data class ConversationMediaItem(
    val id: String,
    val messageId: String,
    val uri: String,
    val thumbnailUri: String? = null,
    val kind: MediaAttachmentKind,
    val mimeType: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val timestampMs: Long = 0L,
    val dateLabel: String = "",
    val senderName: String = "",
    val attachmentId: Long? = null,
)

@Immutable
data class ConversationLinkItem(
    val id: String,
    val messageId: String,
    val url: String,
    val title: String,
    val domain: String,
    val senderName: String,
    val timestampMs: Long = 0L,
    val dateLabel: String = "",
)

@Immutable
data class ConversationMediaTabs(
    val media: List<ConversationMediaItem> = emptyList(),
    val links: List<ConversationLinkItem> = emptyList(),
    val docs: List<ConversationMediaItem> = emptyList(),
    val voice: List<ConversationMediaItem> = emptyList(),
)

enum class GroupMemberRole {
    ADMIN,
    STANDARD,
    PENDING,
    FAILED,
}

@Immutable
data class GroupMemberItem(
    val id: String,
    val name: String,
    val isAdmin: Boolean = false,
    val isMe: Boolean = false,
    val role: GroupMemberRole = if (isAdmin) GroupMemberRole.ADMIN else GroupMemberRole.STANDARD,
    val statusText: String? = null,
)

@Immutable
data class MentionCandidate(
    val accountId: String,
    val displayName: String,
    val isAdmin: Boolean = false,
    val isAllMention: Boolean = false,
)

@Immutable
data class AudioPlaybackSnapshot(
    val activeMessageId: String? = null,
    val uri: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
)

@Immutable
data class UnreadOpenSnapshot(
    val unreadCount: Int = 0,
    val firstUnreadMessageId: String? = null,
    val firstUnreadTimestampMs: Long = 0L,
)

@Immutable
data class ChatWallpaperOption(
    val id: String,
    val label: String,
    val isSolid: Boolean,
    val colorsHex: List<Long>,
)

val DEFAULT_CHAT_WALLPAPERS: List<ChatWallpaperOption> = listOf(
    ChatWallpaperOption("default", "Default", isSolid = true, colorsHex = listOf(0xFF0A0A0C)),
    ChatWallpaperOption("indigo_glow", "Midnight Indigo", isSolid = false, colorsHex = listOf(0xFF10132A, 0xFF090B14)),
    ChatWallpaperOption("emerald_depth", "Deep Emerald", isSolid = false, colorsHex = listOf(0xFF0A241E, 0xFF070F0D)),
    ChatWallpaperOption("warm_plum", "Velvet Plum", isSolid = false, colorsHex = listOf(0xFF281226, 0xFF0D0810)),
    ChatWallpaperOption("ocean_dusk", "Ocean Dusk", isSolid = false, colorsHex = listOf(0xFF0D2134, 0xFF080E16)),
    ChatWallpaperOption("sunset_amber", "Obsidian Amber", isSolid = false, colorsHex = listOf(0xFF26170D, 0xFF0E0907)),
    ChatWallpaperOption("solid_slate", "Slate", isSolid = true, colorsHex = listOf(0xFF161A20)),
    ChatWallpaperOption("solid_forest", "Forest", isSolid = true, colorsHex = listOf(0xFF101C16)),
    ChatWallpaperOption("solid_navy", "Navy", isSolid = true, colorsHex = listOf(0xFF101626)),
    ChatWallpaperOption("solid_burgundy", "Burgundy", isSolid = true, colorsHex = listOf(0xFF221116)),
)

object ForwardAndStarLogic {
    fun buildForwardPayloads(messages: List<Message>): List<String> =
        messages.mapNotNull { msg ->
            when (val t = msg.type) {
                is MessageType.Text -> t.text
                is MessageType.LinkPreview -> t.url
                is MessageType.SongCard -> "${t.title} — ${t.artist}"
                is MessageType.JamInvite -> "Join Jam: ${t.title} (${t.inviteCode})"
                is MessageType.CommunityInvite -> "Join community ${t.name}: ${t.url}"
                is MessageType.Media -> t.caption?.takeIf { it.isNotBlank() } ?: t.fileName.ifBlank { "[Media]" }
                is MessageType.MediaAlbum -> t.caption?.takeIf { it.isNotBlank() } ?: "[${t.items.size} items]"
            }.takeIf { it.isNotBlank() }
        }

    fun toggleStar(starredIds: Set<String>, messageId: String): Pair<Set<String>, Boolean> {
        val nowStarred = messageId !in starredIds
        val next = if (nowStarred) starredIds + messageId else starredIds - messageId
        return next to nowStarred
    }
}

private fun dummyAccountId(seed: String): String {
    val hex = "0123456789abcdef"
    val base = abs(seed.hashCode()).toString(16).padStart(8, '0')
    val tail = buildString {
        var acc = abs(seed.reversed().hashCode()) + 17
        repeat(56) { idx ->
            acc = (acc * 31 + idx + seed.length) and 0x7FFFFFFF
            append(hex[acc % 16])
        }
    }
    return "05${base.take(6)}$tail".take(66)
}

/**
 * Payload variants rendered inside a [Message] bubble.
 */
sealed interface MessageType {
    data class Text(val text: String) : MessageType

    data class SongCard(
        val title: String,
        val artist: String,
        val duration: String = "3:42",
        val mediaId: String? = null,
        val durationMs: Long = 0L,
        val thumbUrl: String? = null,
    ) : MessageType

    data class JamInvite(
        val title: String,
        val hostName: String,
        val listenerCount: Int = 1,
        val inviteCode: String = "SYN-842",
        val jamId: String = inviteCode,
        val isJoined: Boolean = false,
    ) : MessageType

    data class LinkPreview(
        val url: String,
        val domain: String,
        val title: String,
        val subtitle: String,
    ) : MessageType

    data class Media(
        val kind: MediaAttachmentKind,
        val uri: String,
        val thumbnailUri: String? = null,
        val mimeType: String = "",
        val fileName: String = "",
        val fileSizeBytes: Long = 0L,
        val durationMs: Long = 0L,
        val caption: String? = null,
        val isPendingDownload: Boolean = false,
        val isUploading: Boolean = false,
        val attachmentId: Long? = null,
        val isDownloadFailed: Boolean = false,
        val isExpired: Boolean = false,
        val waveform: List<Float> = emptyList(),
    ) : MessageType

    data class MediaAlbum(
        val items: List<MediaAlbumItem>,
        val caption: String? = null,
    ) : MessageType

    data class CommunityInvite(
        val name: String,
        val url: String,
    ) : MessageType
}

enum class MediaAttachmentKind {
    PHOTO,
    VIDEO,
    GIF,
    FILE,
    AUDIO,
}

/**
 * Quoted-reply context attached above a reply bubble.
 */
@Immutable
data class MessageReply(
    val senderName: String,
    val preview: String,
    val quotedMessageId: String? = null,
)

/**
 * Single message item in a conversation thread.
 */
@Immutable
data class Message(
    val id: String,
    val conversationId: String,
    val senderName: String,
    val isFromMe: Boolean,
    val type: MessageType,
    val timestampMs: Long = 0L,
    val dayLabel: String? = null,
    val timestampLabel: String? = null,
    val replyTo: MessageReply? = null,
    val reaction: MessageReaction? = null,
    val reactionEmoji: String? = null,
    val reactions: List<ReactionChip> = emptyList(),
    val deliveryStatus: DeliveryStatus? = null,
    val isSaved: Boolean = false,
    val senderId: String? = null,
    val expiresInMs: Long = 0L,
    val mediaSummary: String? = null,
    val canDeleteForEveryone: Boolean = false,
    val isEdited: Boolean = false,
    val canEdit: Boolean = false,
    val isStarred: Boolean = isSaved,
    val isSenderAdmin: Boolean = false,
    val linkPreview: EmbeddedLinkPreview? = null,
)

/**
 * Abstraction for conversation and message streams so a real backend can replace
 * [FakeChatRepository] without touching [com.music.bitchord.ui.chats.ChatsViewModel].
 */
interface ChatRepository {
    fun observeConversations(): Flow<List<Conversation>>
    fun observeMessages(conversationId: String): Flow<List<Message>>
    fun observeSettings(): Flow<ChatSettingsState> = DummyChatStore.chatSettings
    suspend fun updateSettings(transform: (ChatSettingsState) -> ChatSettingsState) {
        DummyChatStore.updateSettings(transform)
    }
    suspend fun clearAllData() {}
    suspend fun sendTextMessage(conversationId: String, text: String, replyTo: MessageReply? = null)
    suspend fun sendSongCard(
        conversationId: String,
        title: String,
        artist: String,
        mediaId: String? = null,
        durationMs: Long = 0L,
        thumbUrl: String? = null,
    )
    suspend fun sendJamInvite(conversationId: String, title: String)
    suspend fun markAsRead(conversationId: String)
    suspend fun toggleRead(conversationId: String)
    suspend fun togglePinned(conversationId: String)
    suspend fun toggleMuted(conversationId: String)
    suspend fun deleteConversation(conversationId: String)
    suspend fun deleteConversations(conversationIds: Set<String>)
    suspend fun markConversationsAsRead(conversationIds: Set<String>)
    fun observeQuickReactionEmojis(): Flow<List<String>> = flowOf(DEFAULT_QUICK_REACTION_EMOJIS)
    suspend fun getEmojiPickerPages(): List<EmojiCategoryPage> = defaultEmojiPickerPages()
    suspend fun setReaction(conversationId: String, messageId: String, reaction: MessageReaction)
    suspend fun setReaction(conversationId: String, messageId: String, emoji: String) {}
    suspend fun toggleSaved(conversationId: String, messageId: String)
    suspend fun deleteMessage(conversationId: String, messageId: String, forEveryone: Boolean = false)
    suspend fun editMessage(conversationId: String, messageId: String, newText: String): Boolean = false
    suspend fun forwardMessage(sourceConversationId: String, messageId: String, targetConversationIds: List<String>) {}
    suspend fun saveMediaAttachment(conversationId: String, messageId: String): Boolean = false
    suspend fun sendMediaAttachment(
        conversationId: String,
        uriString: String,
        mimeType: String? = null,
        fileName: String? = null,
        isVoiceNote: Boolean = false,
        durationMs: Long = 0L,
        caption: String? = null,
        replyTo: MessageReply? = null,
    ) {}
    suspend fun toggleJamJoined(conversationId: String, messageId: String)
    suspend fun createDirectOrOpen(target: String): String
    suspend fun createGroup(name: String, members: List<String>): String
    suspend fun joinCommunity(url: String): String
    suspend fun acceptMessageRequest(conversationId: String)
    suspend fun blockConversation(conversationId: String)
    suspend fun unblockConversation(conversationId: String)
    suspend fun setDisappearing(conversationId: String, mode: DisappearingMode, duration: DisappearingDuration)
    suspend fun setNotificationLevel(conversationId: String, level: NotificationLevel)
    suspend fun clearMessages(conversationId: String)
    suspend fun leaveConversation(conversationId: String)
    suspend fun updateDisplayName(name: String): Result<Unit> = Result.success(Unit)
    suspend fun clearAccountData(clearNetwork: Boolean = false): Result<Unit> = Result.success(Unit)
    suspend fun resendMessage(conversationId: String, messageId: String): Result<Unit> = Result.success(Unit)
    suspend fun retryMediaDownload(conversationId: String, messageId: String, attachmentId: Long? = null): Result<Unit> = Result.success(Unit)
    suspend fun sendMediaAttachments(
        conversationId: String,
        attachments: List<MediaUploadRequest>,
        caption: String? = null,
        replyTo: MessageReply? = null,
    ) {
        attachments.forEachIndexed { idx, req ->
            sendMediaAttachment(
                conversationId = conversationId,
                uriString = req.uriString,
                mimeType = req.mimeType,
                fileName = req.fileName,
                isVoiceNote = req.isVoiceNote,
                durationMs = req.durationMs,
                caption = if (idx == 0) caption else null,
                replyTo = if (idx == 0) replyTo else null,
            )
        }
    }
    suspend fun forwardMessages(
        sourceConversationId: String,
        messageIds: List<String>,
        targetConversationIds: List<String>,
    ) {
        messageIds.forEach { msgId ->
            forwardMessage(sourceConversationId, msgId, targetConversationIds)
        }
    }
    suspend fun toggleStarred(conversationId: String, messageId: String) = toggleSaved(conversationId, messageId)
    fun observeStarredMessages(): Flow<List<StarredMessageItem>> = flowOf(emptyList())
    suspend fun captureOpenUnreadSnapshot(conversationId: String): UnreadOpenSnapshot = UnreadOpenSnapshot()
    fun observeConversationMediaTabs(conversationId: String): Flow<ConversationMediaTabs> = flowOf(ConversationMediaTabs())
    suspend fun setConversationWallpaper(conversationId: String, wallpaperId: String) {}
    fun observeGroupMembers(conversationId: String): Flow<List<GroupMemberItem>> = flowOf(emptyList())
    suspend fun updateGroupName(conversationId: String, newName: String): Result<Unit> = Result.success(Unit)
    suspend fun updateGroupPhoto(conversationId: String, uriString: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Group photo update not configured"))
    suspend fun addGroupMembers(conversationId: String, memberIds: List<String>): Result<Unit> = Result.success(Unit)
    suspend fun removeGroupMembers(conversationId: String, memberIds: List<String>, removeMessages: Boolean = false): Result<Unit> = Result.success(Unit)
    suspend fun promoteGroupAdmins(conversationId: String, memberIds: List<String>): Result<Unit> = Result.success(Unit)
    suspend fun demoteGroupAdmins(conversationId: String, memberIds: List<String>): Result<Unit> =
        Result.failure(UnsupportedOperationException("Session Groups v2 does not support demoting admins"))
    suspend fun deleteGroup(conversationId: String): Result<Unit> = Result.success(Unit)
    suspend fun declineGroupInvite(conversationId: String): Result<Unit> = Result.success(Unit)
    suspend fun inviteToCommunity(conversationId: String, contactIds: List<String>): Result<Unit> = Result.success(Unit)
    suspend fun banCommunityUser(conversationId: String, senderId: String, deleteAllMessages: Boolean = false): Result<Unit> = Result.success(Unit)
    fun observeMentionCandidates(conversationId: String, query: String): Flow<List<MentionCandidate>> = flowOf(emptyList())
    fun onTypingStarted(conversationId: String) {}
    fun onTypingStopped(conversationId: String) {}
}

/**
 * Shared in-memory dummy store so [ChatsScreen], [ChatScreen], [MessageRequestsSheet],
 * and [SettingsScreen] stay in sync without growing MainActivity.
 */
object DummyChatStore {
    val conversationsFlow = MutableStateFlow(seedConversations())
    val messagesFlow = MutableStateFlow(seedMessages())
    private val _chatSettings = MutableStateFlow(ChatSettingsState())
    val chatSettings: StateFlow<ChatSettingsState> = _chatSettings.asStateFlow()
    val activeJamPeer = MutableStateFlow<String?>(null)
    var nextIdCounter = 100

    fun updateSettings(transform: (ChatSettingsState) -> ChatSettingsState) {
        _chatSettings.update(transform)
    }

    fun clearAllData() {
        conversationsFlow.value = emptyList()
        messagesFlow.value = emptyMap()
        activeJamPeer.value = null
    }

    private fun seedConversations(): List<Conversation> = listOf(
        Conversation(
            id = "maya",
            name = "Maya Lin",
            lastMessage = "Count me in, joining right now!",
            timestamp = "9:41 AM",
            unreadCount = 1,
            isPinned = true,
            isTyping = true,
        ),
        Conversation(
            id = "crate_trio",
            name = "Late Night Crate",
            lastMessage = "Devon: Drop that Pitchfork ambient list",
            timestamp = "9:30 AM",
            unreadCount = 2,
            isPinned = true,
            isGroup = true,
            participants = listOf("Maya Lin", "Devon Brooks", "Julian Vance"),
            admins = listOf("You", "Maya Lin"),
        ),
        Conversation(
            id = "devon",
            name = "Devon Brooks",
            lastMessage = "Are we starting a Listen Together jam?",
            timestamp = "9:18 AM",
            unreadCount = 3,
            isPinned = true,
        ),
        Conversation(
            id = "lossless_club",
            name = "lossless-heads",
            lastMessage = "Elena: FLAC 24-bit vinyl rip uploaded",
            timestamp = "8:55 AM",
            unreadCount = 4,
            isGroup = true,
            isCommunity = true,
            participants = listOf("Elena Rostova", "Aria Patel", "Devon Brooks"),
            admins = listOf("Elena Rostova"),
            communityUrl = "https://pollinate.community/lossless-heads",
        ),
        Conversation(
            id = "studio",
            name = "Studio Club",
            lastMessage = "New lossless rip sounds unreal on open-backs",
            timestamp = "Yesterday",
            isMuted = true,
            notificationLevel = NotificationLevel.MUTED,
        ),
        Conversation(
            id = "aria",
            name = "Aria Patel",
            lastMessage = "That transition at 2:14 caught me off guard",
            timestamp = "Tue",
        ),
        Conversation(
            id = "julian",
            name = "Julian Vance",
            lastMessage = "Sent you my late-night ambient crate",
            timestamp = "Mon",
        ),
        Conversation(
            id = "elena",
            name = "Elena Rostova",
            lastMessage = "Vinyl master vs streaming is night and day",
            timestamp = "Sun",
        ),
        Conversation(
            id = "req_marcus",
            name = "Marcus Reid",
            lastMessage = "Hey! Saw your Midnight City jam room",
            timestamp = "9:04 AM",
            unreadCount = 1,
            isMessageRequest = true,
        ),
        Conversation(
            id = "req_kai",
            name = "Kai Nakamura",
            lastMessage = "Can you share that ambient synth playlist?",
            timestamp = "Yesterday",
            unreadCount = 1,
            isMessageRequest = true,
        ),
    )

    private fun seedMessages(): Map<String, List<Message>> = mapOf(
        "maya" to listOf(
            Message(
                id = "m0",
                conversationId = "maya",
                senderName = "Maya Lin",
                isFromMe = false,
                dayLabel = "Yesterday",
                timestampLabel = "8:15 PM",
                type = MessageType.Text("Still thinking about that live analog synth set"),
            ),
            Message(
                id = "m1",
                conversationId = "maya",
                senderName = "Maya Lin",
                isFromMe = false,
                dayLabel = "Today",
                timestampLabel = "9:28 AM",
                type = MessageType.Text("Did you hear that late-night synth cut?"),
            ),
            Message(
                id = "m2",
                conversationId = "maya",
                senderName = "Maya Lin",
                isFromMe = false,
                type = MessageType.Text("The outro at 2:14 is unreal on headphones"),
            ),
            Message(
                id = "m3",
                conversationId = "maya",
                senderName = "Maya Lin",
                isFromMe = false,
                type = MessageType.SongCard(
                    title = "Midnight City",
                    artist = "M83",
                    duration = "4:03",
                ),
                reaction = MessageReaction.HEART,
            ),
            Message(
                id = "m4",
                conversationId = "maya",
                senderName = "You",
                isFromMe = true,
                replyTo = MessageReply(
                    senderName = "Maya Lin",
                    preview = "The outro at 2:14 is unreal on headphones",
                ),
                type = MessageType.Text("Just put it on — that sax solo hits every time"),
            ),
            Message(
                id = "m5",
                conversationId = "maya",
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("Spin up a jam if you're free"),
            ),
            Message(
                id = "m6",
                conversationId = "maya",
                senderName = "Maya Lin",
                isFromMe = false,
                timestampLabel = "9:41 AM",
                type = MessageType.JamInvite(
                    title = "Late Night Synth Jam",
                    hostName = "Maya Lin",
                    listenerCount = 3,
                    inviteCode = "SYN-842",
                    isJoined = true,
                ),
            ),
            Message(
                id = "m7",
                conversationId = "maya",
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("Count me in, joining right now!"),
                deliveryStatus = DeliveryStatus.READ,
            ),
        ),
        "crate_trio" to listOf(
            Message(
                id = "ct1",
                conversationId = "crate_trio",
                senderName = "Maya Lin",
                isFromMe = false,
                dayLabel = "Yesterday",
                timestampLabel = "10:14 PM",
                type = MessageType.Text("Who's curating tonight's crate?"),
            ),
            Message(
                id = "ct2",
                conversationId = "crate_trio",
                senderName = "Julian Vance",
                isFromMe = false,
                type = MessageType.SongCard(
                    title = "An Ending (Ascent)",
                    artist = "Brian Eno",
                    duration = "4:18",
                ),
                reaction = MessageReaction.THUMBS_UP,
            ),
            Message(
                id = "ct3",
                conversationId = "crate_trio",
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("Starting with Eno is always the right call"),
                deliveryStatus = DeliveryStatus.READ,
            ),
            Message(
                id = "ct4",
                conversationId = "crate_trio",
                senderName = "Devon Brooks",
                isFromMe = false,
                dayLabel = "Today",
                timestampLabel = "9:22 AM",
                type = MessageType.Text("Found a great roundup of new tape-loop records"),
            ),
            Message(
                id = "ct5",
                conversationId = "crate_trio",
                senderName = "Devon Brooks",
                isFromMe = false,
                type = MessageType.LinkPreview(
                    url = "https://pitchfork.com/features/lists-and-guides/best-ambient-2026",
                    domain = "pitchfork.com",
                    title = "The Best Ambient & Tape-Loop Releases of 2026",
                    subtitle = "Warm analog textures, modular sketches, and late-night listening essentials.",
                ),
            ),
            Message(
                id = "ct6",
                conversationId = "crate_trio",
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("Queueing the top three for our evening session"),
                deliveryStatus = DeliveryStatus.SENT,
            ),
            Message(
                id = "ct7",
                conversationId = "crate_trio",
                senderName = "Maya Lin",
                isFromMe = false,
                timestampLabel = "9:30 AM",
                type = MessageType.JamInvite(
                    title = "Crate Trio Morning Sync",
                    hostName = "Maya Lin",
                    listenerCount = 3,
                    inviteCode = "CRT-309",
                ),
            ),
        ),
        "devon" to listOf(
            Message(
                id = "d1",
                conversationId = "devon",
                senderName = "Devon Brooks",
                isFromMe = false,
                dayLabel = "Today",
                timestampLabel = "9:12 AM",
                type = MessageType.Text("Morning! Still buzzing from last night's set"),
            ),
            Message(
                id = "d2",
                conversationId = "devon",
                senderName = "Devon Brooks",
                isFromMe = false,
                type = MessageType.SongCard(
                    title = "Resonance",
                    artist = "HOME",
                    duration = "3:32",
                ),
            ),
            Message(
                id = "d3",
                conversationId = "devon",
                senderName = "Devon Brooks",
                isFromMe = false,
                type = MessageType.Text("Are we starting a Listen Together jam?"),
            ),
        ),
        "lossless_club" to listOf(
            Message(
                id = "lc1",
                conversationId = "lossless_club",
                senderName = "Aria Patel",
                isFromMe = false,
                dayLabel = "Today",
                timestampLabel = "8:40 AM",
                type = MessageType.Text("Anyone comparing the Japanese SHM pressing vs Qobuz?"),
            ),
            Message(
                id = "lc2",
                conversationId = "lossless_club",
                senderName = "Elena Rostova",
                isFromMe = false,
                type = MessageType.Text("Dynamic range is +3dB cleaner on the vinyl rip"),
                reaction = MessageReaction.EXCLAMATION,
            ),
            Message(
                id = "lc3",
                conversationId = "lossless_club",
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("Testing on bit-perfect USB DAC mode now"),
                deliveryStatus = DeliveryStatus.READ,
            ),
        ),
        "studio" to listOf(
            Message(
                id = "s1",
                conversationId = "studio",
                senderName = "You",
                isFromMe = true,
                dayLabel = "Yesterday",
                timestampLabel = "8:40 PM",
                type = MessageType.Text("Anyone test the new Automix crossfade curve yet?"),
                deliveryStatus = DeliveryStatus.READ,
            ),
            Message(
                id = "s2",
                conversationId = "studio",
                senderName = "Studio Club",
                isFromMe = false,
                type = MessageType.Text("Yeah, beat alignment locks in cleanly at 124 BPM"),
                reaction = MessageReaction.HEART,
            ),
            Message(
                id = "s3",
                conversationId = "studio",
                senderName = "Studio Club",
                isFromMe = false,
                type = MessageType.Text("New lossless rip sounds unreal on open-backs"),
            ),
        ),
        "aria" to listOf(
            Message(
                id = "a1",
                conversationId = "aria",
                senderName = "You",
                isFromMe = true,
                dayLabel = "Tue",
                timestampLabel = "6:15 PM",
                type = MessageType.SongCard(
                    title = "Nights",
                    artist = "Frank Ocean",
                    duration = "5:07",
                ),
                deliveryStatus = DeliveryStatus.READ,
            ),
            Message(
                id = "a2",
                conversationId = "aria",
                senderName = "Aria Patel",
                isFromMe = false,
                type = MessageType.Text("That transition at 2:14 caught me off guard"),
            ),
        ),
        "julian" to listOf(
            Message(
                id = "j1",
                conversationId = "julian",
                senderName = "Julian Vance",
                isFromMe = false,
                dayLabel = "Mon",
                timestampLabel = "11:04 PM",
                type = MessageType.Text("Sent you my late-night ambient crate"),
            ),
        ),
        "elena" to listOf(
            Message(
                id = "e1",
                conversationId = "elena",
                senderName = "Elena Rostova",
                isFromMe = false,
                dayLabel = "Sun",
                timestampLabel = "4:20 PM",
                type = MessageType.Text("Vinyl master vs streaming is night and day"),
            ),
        ),
        "req_marcus" to listOf(
            Message(
                id = "rm1",
                conversationId = "req_marcus",
                senderName = "Marcus Reid",
                isFromMe = false,
                dayLabel = "Today",
                timestampLabel = "9:04 AM",
                type = MessageType.Text("Hey! Saw your Midnight City jam room — mind if I hop in next time?"),
            ),
        ),
        "req_kai" to listOf(
            Message(
                id = "rk1",
                conversationId = "req_kai",
                senderName = "Kai Nakamura",
                isFromMe = false,
                dayLabel = "Yesterday",
                timestampLabel = "5:10 PM",
                type = MessageType.Text("Can you share that ambient synth playlist?"),
            ),
        ),
    )
}

interface SessionSettingsNavigator {
    fun openProfilePhotoSettings(context: android.content.Context)
    fun openQrScanner(context: android.content.Context)
    fun openNotifications(context: android.content.Context)
    fun openPrivacy(context: android.content.Context)
    fun openConversations(context: android.content.Context)
    fun openBlockedContacts(context: android.content.Context)
    fun openRecoveryPassword(context: android.content.Context)
    fun openOnionPath(context: android.content.Context)
    fun openHelp(context: android.content.Context)
}

interface VoiceRecordingSession {
    suspend fun stopAndGetUri(): Triple<String, Long, Long>? // uriString, durationMs, lengthBytes
    fun cancel()
}

interface ChatMediaBridge {
    fun createCameraCaptureUri(context: android.content.Context): android.net.Uri?
    fun createGifPickerIntent(context: android.content.Context): android.content.Intent?
    fun startVoiceRecording(
        scope: kotlinx.coroutines.CoroutineScope,
        context: android.content.Context,
    ): VoiceRecordingSession?
    fun observeAudioPlayback(): StateFlow<AudioPlaybackSnapshot> =
        MutableStateFlow(AudioPlaybackSnapshot())
    fun toggleVoicePlayback(
        messageId: String,
        uriString: String,
        attachmentId: Long? = null,
        durationMs: Long = 0L,
    ) {}
    fun seekVoicePlayback(positionMs: Long) {}
    fun setVoicePlaybackSpeed(speed: Float) {}
    suspend fun fetchLinkPreview(url: String): EmbeddedLinkPreview? = null
    suspend fun extractWaveform(uriString: String): List<Float> = emptyList()
}

/**
 * Global chat backend binding so host apps (e.g. Session) can swap in a real
 * [ChatRepository] without altering Pollinate's UI or ViewModels.
 */
object ChatBackend {
    @Volatile
    var repository: ChatRepository = FakeChatRepository()

    @Volatile
    var settingsNavigator: SessionSettingsNavigator? = null

    @Volatile
    var mediaBridge: ChatMediaBridge? = null
}

/**
 * In-memory dummy repository backed by [DummyChatStore].
 */
class FakeChatRepository : ChatRepository {

    private val conversationsFlow = DummyChatStore.conversationsFlow
    private val messagesFlow = DummyChatStore.messagesFlow

    override fun observeConversations(): Flow<List<Conversation>> = conversationsFlow

    override fun observeMessages(conversationId: String): Flow<List<Message>> =
        messagesFlow.map { it[conversationId].orEmpty() }

    override fun observeSettings(): Flow<ChatSettingsState> = DummyChatStore.chatSettings

    override suspend fun updateSettings(transform: (ChatSettingsState) -> ChatSettingsState) {
        DummyChatStore.updateSettings(transform)
    }

    override suspend fun clearAllData() {
        DummyChatStore.clearAllData()
    }

    override suspend fun sendTextMessage(
        conversationId: String,
        text: String,
        replyTo: MessageReply?,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        appendMessage(
            conversationId = conversationId,
            type = MessageType.Text(trimmed),
            summaryText = trimmed,
            replyTo = replyTo,
        )
    }

    override suspend fun sendSongCard(
        conversationId: String,
        title: String,
        artist: String,
        mediaId: String?,
        durationMs: Long,
        thumbUrl: String?,
    ) {
        appendMessage(
            conversationId = conversationId,
            type = MessageType.SongCard(
                title = title,
                artist = artist,
                mediaId = mediaId,
                durationMs = durationMs,
                thumbUrl = thumbUrl,
            ),
            summaryText = "Shared a song: $title",
        )
    }

    override suspend fun sendJamInvite(conversationId: String, title: String) {
        val peerName = conversationsFlow.value.firstOrNull { it.id == conversationId }?.name
        if (!peerName.isNullOrBlank()) {
            DummyChatStore.activeJamPeer.value = peerName
        }
        appendMessage(
            conversationId = conversationId,
            type = MessageType.JamInvite(
                title = title,
                hostName = "You",
                listenerCount = 1,
                inviteCode = "BCH-${100 + (DummyChatStore.nextIdCounter % 900)}",
                isJoined = true,
            ),
            summaryText = "Jam invite: $title",
        )
    }

    override suspend fun markAsRead(conversationId: String) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId && chat.unreadCount > 0) {
                    chat.copy(unreadCount = 0)
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun toggleRead(conversationId: String) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    chat.copy(unreadCount = if (chat.unreadCount > 0) 0 else 1)
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun togglePinned(conversationId: String) {
        conversationsFlow.update { list ->
            val currentPinnedCount = list.count { it.isPinned && !it.isBlocked }
            list.map { chat ->
                if (chat.id == conversationId) {
                    if (chat.isPinned) {
                        chat.copy(isPinned = false)
                    } else if (currentPinnedCount < 9) {
                        chat.copy(isPinned = true)
                    } else {
                        chat
                    }
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun toggleMuted(conversationId: String) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    val muted = !chat.isMuted
                    chat.copy(
                        isMuted = muted,
                        notificationLevel = if (muted) NotificationLevel.MUTED else NotificationLevel.ALL,
                    )
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun deleteConversation(conversationId: String) {
        conversationsFlow.update { list -> list.filterNot { it.id == conversationId } }
        messagesFlow.update { all -> all - conversationId }
    }

    override suspend fun deleteConversations(conversationIds: Set<String>) {
        if (conversationIds.isEmpty()) return
        conversationsFlow.update { list -> list.filterNot { it.id in conversationIds } }
        messagesFlow.update { all -> all - conversationIds }
    }

    override suspend fun markConversationsAsRead(conversationIds: Set<String>) {
        if (conversationIds.isEmpty()) return
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id in conversationIds) chat.copy(unreadCount = 0) else chat
            }
        }
    }

    override suspend fun setReaction(
        conversationId: String,
        messageId: String,
        reaction: MessageReaction,
    ) {
        val emoji = when (reaction) {
            MessageReaction.HEART -> "❤️"
            MessageReaction.THUMBS_UP -> "👍"
            MessageReaction.THUMBS_DOWN -> "👎"
            MessageReaction.HAHA -> "😂"
            MessageReaction.EXCLAMATION -> "❗"
            MessageReaction.QUESTION -> "❓"
        }
        setReaction(conversationId, messageId, emoji)
    }

    override suspend fun setReaction(conversationId: String, messageId: String, emoji: String) {
        messagesFlow.update { all ->
            val thread = all[conversationId] ?: return@update all
            val updated = thread.map { msg ->
                if (msg.id == messageId) {
                    val existing = msg.reactions.toMutableList()
                    val idx = existing.indexOfFirst { it.emoji == emoji && it.isFromMe }
                    if (idx >= 0) {
                        val chip = existing[idx]
                        if (chip.count <= 1) existing.removeAt(idx)
                        else existing[idx] = chip.copy(count = chip.count - 1, isFromMe = false)
                    } else {
                        val anyIdx = existing.indexOfFirst { it.emoji == emoji }
                        if (anyIdx >= 0) {
                            val chip = existing[anyIdx]
                            existing[anyIdx] = chip.copy(count = chip.count + 1, isFromMe = true)
                        } else {
                            existing.add(ReactionChip(emoji = emoji, count = 1, isFromMe = true))
                        }
                    }
                    msg.copy(
                        reactionEmoji = existing.firstOrNull { it.isFromMe }?.emoji,
                        reactions = existing,
                    )
                } else {
                    msg
                }
            }
            all + (conversationId to updated)
        }
    }

    override suspend fun editMessage(conversationId: String, messageId: String, newText: String): Boolean {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return false
        var edited = false
        messagesFlow.update { all ->
            val thread = all[conversationId] ?: return@update all
            val updated = thread.map { msg ->
                if (msg.id == messageId && msg.isFromMe && msg.type is MessageType.Text) {
                    edited = true
                    msg.copy(type = MessageType.Text(trimmed), isEdited = true)
                } else {
                    msg
                }
            }
            all + (conversationId to updated)
        }
        return edited
    }

    override suspend fun forwardMessage(
        sourceConversationId: String,
        messageId: String,
        targetConversationIds: List<String>,
    ) {
        val source = messagesFlow.value[sourceConversationId]?.firstOrNull { it.id == messageId } ?: return
        targetConversationIds.distinct().forEach { targetId ->
            when (val t = source.type) {
                is MessageType.Text -> sendTextMessage(targetId, t.text)
                is MessageType.LinkPreview -> sendTextMessage(targetId, t.url)
                is MessageType.SongCard -> sendSongCard(targetId, t.title, t.artist, t.mediaId, t.durationMs, t.thumbUrl)
                is MessageType.JamInvite -> sendJamInvite(targetId, t.title)
                is MessageType.CommunityInvite -> sendTextMessage(targetId, t.url)
                is MessageType.MediaAlbum -> sendMediaAttachments(
                    conversationId = targetId,
                    attachments = t.items.map { MediaUploadRequest(it.uri, it.mimeType, it.fileName) },
                    caption = t.caption,
                )
                is MessageType.Media -> sendMediaAttachment(
                    conversationId = targetId,
                    uriString = t.uri,
                    mimeType = t.mimeType,
                    fileName = t.fileName,
                    isVoiceNote = t.kind == MediaAttachmentKind.AUDIO,
                    durationMs = t.durationMs,
                    caption = t.caption,
                )
            }
        }
    }

    override suspend fun toggleSaved(conversationId: String, messageId: String) {
        messagesFlow.update { all ->
            val thread = all[conversationId] ?: return@update all
            val updated = thread.map { msg ->
                if (msg.id == messageId) {
                    val next = !(msg.isStarred || msg.isSaved)
                    msg.copy(isSaved = next, isStarred = next)
                } else {
                    msg
                }
            }
            all + (conversationId to updated)
        }
    }

    override fun observeStarredMessages(): Flow<List<StarredMessageItem>> =
        combine(conversationsFlow, messagesFlow) { convs, msgs ->
            val nameMap = convs.associateBy({ it.id }, { it.name })
            msgs.entries.flatMap { (cid, thread) ->
                thread.filter { it.isStarred || it.isSaved }.map { msg ->
                    StarredMessageItem(
                        conversationId = cid,
                        conversationName = nameMap[cid] ?: cid,
                        message = msg,
                    )
                }
            }.sortedByDescending { it.message.timestampMs }
        }

    override suspend fun setConversationWallpaper(conversationId: String, wallpaperId: String) {
        conversationsFlow.update { list ->
            list.map { if (it.id == conversationId) it.copy(wallpaperId = wallpaperId) else it }
        }
    }

    override fun observeConversationMediaTabs(conversationId: String): Flow<ConversationMediaTabs> =
        messagesFlow.map { all ->
            val thread = all[conversationId].orEmpty()
            val media = mutableListOf<ConversationMediaItem>()
            val docs = mutableListOf<ConversationMediaItem>()
            val voice = mutableListOf<ConversationMediaItem>()
            val links = mutableListOf<ConversationLinkItem>()
            thread.forEach { m ->
                when (val t = m.type) {
                    is MessageType.Media -> {
                        val item = ConversationMediaItem(
                            id = m.id,
                            messageId = m.id,
                            uri = t.uri,
                            thumbnailUri = t.thumbnailUri,
                            kind = t.kind,
                            mimeType = t.mimeType,
                            fileName = t.fileName,
                            fileSizeBytes = t.fileSizeBytes,
                            durationMs = t.durationMs,
                            timestampMs = m.timestampMs,
                            dateLabel = m.dayLabel.orEmpty(),
                            senderName = m.senderName,
                            attachmentId = t.attachmentId,
                        )
                        when (t.kind) {
                            MediaAttachmentKind.PHOTO, MediaAttachmentKind.VIDEO, MediaAttachmentKind.GIF -> media.add(item)
                            MediaAttachmentKind.FILE -> docs.add(item)
                            MediaAttachmentKind.AUDIO -> voice.add(item)
                        }
                    }
                    is MessageType.MediaAlbum -> {
                        t.items.forEachIndexed { idx, a ->
                            media.add(
                                ConversationMediaItem(
                                    id = "${m.id}_$idx",
                                    messageId = m.id,
                                    uri = a.uri,
                                    thumbnailUri = a.thumbnailUri,
                                    kind = a.kind,
                                    mimeType = a.mimeType,
                                    fileName = a.fileName,
                                    fileSizeBytes = a.fileSizeBytes,
                                    timestampMs = m.timestampMs,
                                    dateLabel = m.dayLabel.orEmpty(),
                                    senderName = m.senderName,
                                    attachmentId = a.attachmentId,
                                )
                            )
                        }
                    }
                    is MessageType.LinkPreview -> {
                        links.add(
                            ConversationLinkItem(
                                id = m.id,
                                messageId = m.id,
                                url = t.url,
                                title = t.title,
                                domain = t.domain,
                                senderName = m.senderName,
                                timestampMs = m.timestampMs,
                                dateLabel = m.dayLabel.orEmpty(),
                            )
                        )
                    }
                    else -> {
                        m.linkPreview?.let { lp ->
                            links.add(
                                ConversationLinkItem(
                                    id = m.id,
                                    messageId = m.id,
                                    url = lp.url,
                                    title = lp.title,
                                    domain = lp.domain,
                                    senderName = m.senderName,
                                    timestampMs = m.timestampMs,
                                    dateLabel = m.dayLabel.orEmpty(),
                                )
                            )
                        }
                    }
                }
            }
            ConversationMediaTabs(media = media, links = links, docs = docs, voice = voice)
        }

    override suspend fun deleteMessage(conversationId: String, messageId: String, forEveryone: Boolean) {
        messagesFlow.update { all ->
            val thread = all[conversationId] ?: return@update all
            all + (conversationId to thread.filterNot { it.id == messageId })
        }
    }

    override suspend fun sendMediaAttachment(
        conversationId: String,
        uriString: String,
        mimeType: String?,
        fileName: String?,
        isVoiceNote: Boolean,
        durationMs: Long,
        caption: String?,
        replyTo: MessageReply?,
    ) {
        val kind = when {
            isVoiceNote || mimeType?.startsWith("audio/") == true -> MediaAttachmentKind.AUDIO
            mimeType?.contains("gif", ignoreCase = true) == true -> MediaAttachmentKind.GIF
            mimeType?.startsWith("video/") == true -> MediaAttachmentKind.VIDEO
            mimeType?.startsWith("image/") == true -> MediaAttachmentKind.PHOTO
            else -> MediaAttachmentKind.FILE
        }
        appendMessage(
            conversationId = conversationId,
            type = MessageType.Media(
                kind = kind,
                uri = uriString,
                mimeType = mimeType.orEmpty(),
                fileName = fileName ?: kind.name.lowercase(),
                durationMs = durationMs,
                caption = caption,
            ),
            summaryText = caption?.takeIf { it.isNotBlank() } ?: fileName ?: kind.name,
            replyTo = replyTo,
        )
    }

    override suspend fun toggleJamJoined(conversationId: String, messageId: String) {
        messagesFlow.update { all ->
            val thread = all[conversationId] ?: return@update all
            val updated = thread.map { msg ->
                val invite = msg.type as? MessageType.JamInvite
                if (msg.id == messageId && invite != null) {
                    val joining = !invite.isJoined
                    val count = if (joining) invite.listenerCount + 1 else (invite.listenerCount - 1).coerceAtLeast(1)
                    val peer = if (invite.hostName == "You") {
                        conversationsFlow.value.firstOrNull { it.id == conversationId }?.name ?: "Friends"
                    } else {
                        invite.hostName
                    }
                    DummyChatStore.activeJamPeer.value = if (joining) peer else null
                    msg.copy(type = invite.copy(isJoined = joining, listenerCount = count))
                } else {
                    msg
                }
            }
            all + (conversationId to updated)
        }
    }

    override suspend fun createDirectOrOpen(target: String): String {
        val cleaned = target.trim()
        val existing = conversationsFlow.value.firstOrNull {
            it.name.equals(cleaned, ignoreCase = true) ||
                it.accountId.equals(cleaned, ignoreCase = true)
        }
        if (existing != null) {
            if (existing.isMessageRequest || existing.isBlocked) {
                conversationsFlow.update { list ->
                    list.map {
                        if (it.id == existing.id) it.copy(isMessageRequest = false, isBlocked = false)
                        else it
                    }
                }
            }
            return existing.id
        }
        val id = "dm_${DummyChatStore.nextIdCounter++}"
        val displayName = if (cleaned.length > 20 && cleaned.startsWith("05")) {
            "${cleaned.take(6)}…${cleaned.takeLast(4)}"
        } else {
            cleaned.ifEmpty { "New Contact" }
        }
        val conversation = Conversation(
            id = id,
            name = displayName,
            accountId = if (cleaned.startsWith("05") && cleaned.length >= 12) cleaned else dummyAccountId(id),
            lastMessage = "Say hello",
            timestamp = "Now",
        )
        conversationsFlow.update { list -> listOf(conversation) + list }
        messagesFlow.update { all -> all + (id to emptyList()) }
        return id
    }

    override suspend fun createGroup(name: String, members: List<String>): String {
        val id = "grp_${DummyChatStore.nextIdCounter++}"
        val groupName = name.trim().ifEmpty { "New Group" }
        val participants = members.ifEmpty { listOf("Maya Lin", "Devon Brooks") }
        val conversation = Conversation(
            id = id,
            name = groupName,
            lastMessage = "Group created with ${participants.joinToString(", ")}",
            timestamp = "Now",
            isGroup = true,
            participants = participants,
            admins = listOf("You"),
        )
        val initialMessage = Message(
            id = "msg_${DummyChatStore.nextIdCounter++}",
            conversationId = id,
            senderName = "You",
            isFromMe = true,
            dayLabel = "Today",
            timestampLabel = "Now",
            type = MessageType.Text("Created \"$groupName\""),
            deliveryStatus = DeliveryStatus.SENT,
        )
        conversationsFlow.update { list -> listOf(conversation) + list }
        messagesFlow.update { all -> all + (id to listOf(initialMessage)) }
        return id
    }

    override suspend fun joinCommunity(url: String): String {
        val cleaned = url.trim().ifEmpty { "https://pollinate.community/ambient" }
        val slug = cleaned.substringAfterLast('/').substringBefore('?').ifBlank { "community" }
        val id = "comm_${DummyChatStore.nextIdCounter++}"
        val conversation = Conversation(
            id = id,
            name = slug,
            lastMessage = "Joined community",
            timestamp = "Now",
            isGroup = true,
            isCommunity = true,
            participants = listOf("Elena Rostova", "Aria Patel", "Devon Brooks"),
            admins = listOf("Elena Rostova"),
            communityUrl = cleaned,
        )
        val welcome = Message(
            id = "msg_${DummyChatStore.nextIdCounter++}",
            conversationId = id,
            senderName = "Elena Rostova",
            isFromMe = false,
            dayLabel = "Today",
            timestampLabel = "Now",
            type = MessageType.Text("Welcome to #$slug!"),
        )
        conversationsFlow.update { list -> listOf(conversation) + list }
        messagesFlow.update { all -> all + (id to listOf(welcome)) }
        return id
    }

    override suspend fun acceptMessageRequest(conversationId: String) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    chat.copy(isMessageRequest = false, isBlocked = false, unreadCount = 0)
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun blockConversation(conversationId: String) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    chat.copy(isBlocked = true, isPinned = false, isMessageRequest = false, unreadCount = 0)
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun unblockConversation(conversationId: String) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) chat.copy(isBlocked = false) else chat
            }
        }
    }

    override suspend fun setDisappearing(
        conversationId: String,
        mode: DisappearingMode,
        duration: DisappearingDuration,
    ) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    chat.copy(disappearingMode = mode, disappearingDuration = duration)
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun setNotificationLevel(conversationId: String, level: NotificationLevel) {
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    chat.copy(
                        notificationLevel = level,
                        isMuted = level == NotificationLevel.MUTED,
                    )
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun clearMessages(conversationId: String) {
        messagesFlow.update { all -> all + (conversationId to emptyList()) }
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    chat.copy(lastMessage = "No messages", timestamp = "Now", unreadCount = 0)
                } else {
                    chat
                }
            }
        }
    }

    override suspend fun leaveConversation(conversationId: String) {
        deleteConversation(conversationId)
    }

    private fun appendMessage(
        conversationId: String,
        type: MessageType,
        summaryText: String,
        replyTo: MessageReply? = null,
    ) {
        val message = Message(
            id = "msg_${DummyChatStore.nextIdCounter++}",
            conversationId = conversationId,
            senderName = "You",
            isFromMe = true,
            type = type,
            replyTo = replyTo,
            deliveryStatus = DeliveryStatus.SENT,
        )
        messagesFlow.update { all ->
            val current = all[conversationId].orEmpty()
            all + (conversationId to (current + message))
        }
        conversationsFlow.update { list ->
            list.map { chat ->
                if (chat.id == conversationId) {
                    chat.copy(
                        lastMessage = summaryText,
                        timestamp = "Now",
                        unreadCount = 0,
                        isMessageRequest = false,
                    )
                } else {
                    chat
                }
            }
        }
    }
}
