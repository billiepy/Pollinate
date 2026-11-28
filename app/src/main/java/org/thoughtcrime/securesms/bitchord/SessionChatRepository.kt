package org.thoughtcrime.securesms.bitchord

import android.app.KeyguardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.DateFormat
import androidx.lifecycle.asFlow
import com.music.bitchord.data.chat.ChatRepository
import com.music.bitchord.data.chat.ChatSettingsState
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.data.chat.DeliveryStatus
import com.music.bitchord.data.chat.DisappearingDuration
import com.music.bitchord.data.chat.DisappearingMode
import com.music.bitchord.data.chat.EmojiCategoryPage
import com.music.bitchord.data.chat.MediaAttachmentKind
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageReaction
import com.music.bitchord.data.chat.MessageReply
import com.music.bitchord.data.chat.MessageType
import com.music.bitchord.data.chat.NotificationLevel
import com.music.bitchord.data.chat.ReactionChip
import com.music.bitchord.data.listentogether.SessionJamBridge
import com.music.bitchord.data.listentogether.SessionJamState
import com.music.bitchord.data.settings.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import network.loki.messenger.R
import network.loki.messenger.libsession_util.PRIORITY_HIDDEN
import network.loki.messenger.libsession_util.PRIORITY_VISIBLE
import network.loki.messenger.libsession_util.util.ExpiryMode
import org.session.libsession.database.MessageDataProvider
import org.session.libsession.messaging.messages.ProfileUpdateHandler
import org.session.libsession.messaging.messages.applyExpiryMode
import org.session.libsession.messaging.messages.signal.OutgoingMediaMessage
import org.session.libsession.messaging.messages.signal.OutgoingTextMessage
import org.session.libsession.messaging.messages.visible.Reaction
import org.session.libsession.messaging.messages.visible.VisibleMessage
import org.session.libsession.messaging.open_groups.OpenGroupApi
import org.session.libsession.messaging.open_groups.api.AddReactionApi
import org.session.libsession.messaging.open_groups.api.CommunityApiExecutor
import org.session.libsession.messaging.open_groups.api.CommunityApiRequest
import org.session.libsession.messaging.open_groups.api.DeleteReactionApi
import org.session.libsession.messaging.open_groups.api.execute
import org.session.libsession.messaging.sending_receiving.MessageSender
import org.session.libsession.messaging.sending_receiving.quotes.QuoteModel
import org.session.libsession.network.SnodeClock
import org.session.libsession.network.model.PathStatus
import org.session.libsession.network.onion.PathManager
import org.session.libsession.utilities.Address
import org.session.libsession.utilities.MediaTypes
import org.session.libsession.utilities.TextSecurePreferences
import org.session.libsession.utilities.isCommunity
import org.session.libsession.utilities.isGroupOrCommunity
import org.session.libsession.utilities.isGroupV2
import org.session.libsession.utilities.isLegacyGroup
import org.session.libsession.utilities.observeBooleanKey
import org.session.libsession.utilities.recipients.Recipient
import org.session.libsession.utilities.recipients.RecipientData
import org.session.libsession.utilities.recipients.displayName
import org.session.libsession.utilities.upsertContact
import org.session.libsession.utilities.withMutableUserConfigs
import org.session.libsession.utilities.withUserConfigs
import org.session.libsignal.utilities.AccountId
import org.session.libsignal.utilities.IdPrefix
import org.session.libsignal.utilities.Log
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.components.emoji.EmojiUtil
import org.thoughtcrime.securesms.components.emoji.RecentEmojiPageModel
import org.thoughtcrime.securesms.conversation.disappearingmessages.DisappearingMessages
import org.thoughtcrime.securesms.database.LokiMessageDatabase
import org.thoughtcrime.securesms.database.MmsDatabase
import org.thoughtcrime.securesms.database.MmsSmsDatabase
import org.thoughtcrime.securesms.database.MmsSmsDatabaseExt.getLatestMessageTimestamp
import org.thoughtcrime.securesms.database.MmsSmsDatabaseExt.getUnreadCount
import org.thoughtcrime.securesms.database.ReactionDatabase
import org.thoughtcrime.securesms.database.RecipientRepository
import org.thoughtcrime.securesms.database.RecipientSettingsDatabase
import org.thoughtcrime.securesms.database.SmsDatabase
import org.thoughtcrime.securesms.database.Storage
import org.thoughtcrime.securesms.database.ThreadDatabase
import org.thoughtcrime.securesms.database.deleteThread
import org.thoughtcrime.securesms.database.getOrCreateThreadIdFor
import org.thoughtcrime.securesms.database.getThreadId
import org.thoughtcrime.securesms.database.getThreads
import org.thoughtcrime.securesms.database.model.MessageId
import org.thoughtcrime.securesms.database.model.MessageRecord
import org.thoughtcrime.securesms.database.model.MmsMessageRecord
import org.thoughtcrime.securesms.database.model.NotifyType
import org.thoughtcrime.securesms.database.model.ReactionRecord
import org.thoughtcrime.securesms.database.model.ThreadRecord
import org.thoughtcrime.securesms.dependencies.ConfigFactory
import org.thoughtcrime.securesms.emoji.EmojiCategory
import org.thoughtcrime.securesms.emoji.EmojiSource
import org.thoughtcrime.securesms.listentogether.ListenTogetherPayload
import org.thoughtcrime.securesms.mms.AudioSlide
import org.thoughtcrime.securesms.mms.DocumentSlide
import org.thoughtcrime.securesms.mms.GifSlide
import org.thoughtcrime.securesms.mms.ImageSlide
import org.thoughtcrime.securesms.mms.PartAuthority
import org.thoughtcrime.securesms.mms.Slide
import org.thoughtcrime.securesms.mms.SlideDeck
import org.thoughtcrime.securesms.mms.VideoSlide
import org.thoughtcrime.securesms.notifications.NotificationPreferences
import org.thoughtcrime.securesms.notifications.NotificationPrivacy
import org.thoughtcrime.securesms.preferences.CommunicationPreferences
import org.thoughtcrime.securesms.preferences.PreferenceKey
import org.thoughtcrime.securesms.preferences.PreferenceStorage
import org.thoughtcrime.securesms.pro.ProStatusManager
import org.thoughtcrime.securesms.repository.ConversationRepository
import org.thoughtcrime.securesms.sskenvironment.TypingStatusRepository
import org.thoughtcrime.securesms.util.ClearDataUtils
import org.thoughtcrime.securesms.util.FilenameUtils
import org.thoughtcrime.securesms.util.MediaUtil
import org.thoughtcrime.securesms.util.SaveAttachmentTask
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Host implementation of BitChord's [ChatRepository] backed by Session's existing databases,
 * repositories, ConfigFactory, and [MessageSender] for real 1:1 text messaging.
 *
 * Non-1:1 features (media attachments, reactions, groups, communities, disappearing timers,
 * song cards, jam invites) stay in-memory/dummy and never modify Session's engine or network layer.
 */
@Singleton
class SessionChatRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val loginStateRepository: LoginStateRepository,
    private val conversationRepository: ConversationRepository,
    private val recipientRepository: RecipientRepository,
    private val recipientSettingsDatabase: RecipientSettingsDatabase,
    private val threadDatabase: ThreadDatabase,
    private val smsDatabase: SmsDatabase,
    private val mmsDatabase: MmsDatabase,
    private val mmsSmsDatabase: MmsSmsDatabase,
    private val reactionDatabase: ReactionDatabase,
    private val storage: Storage,
    private val configFactory: ConfigFactory,
    private val messageDataProvider: MessageDataProvider,
    private val messageSender: MessageSender,
    private val clock: SnodeClock,
    private val proStatusManager: ProStatusManager,
    private val typingStatusRepository: TypingStatusRepository,
    private val textSecurePreferences: TextSecurePreferences,
    private val preferenceStorage: PreferenceStorage,
    private val pathManager: PathManager,
    private val clearDataUtils: ClearDataUtils,
    private val disappearingMessages: DisappearingMessages,
    private val lokiMessageDatabase: LokiMessageDatabase,
    private val recentEmojiPageModel: RecentEmojiPageModel,
    private val communityApiExecutor: CommunityApiExecutor,
    private val addReactionApiFactory: AddReactionApi.Factory,
    private val deleteReactionApiFactory: DeleteReactionApi.Factory,
) : ChatRepository {

    private val localSettings = MutableStateFlow(ChatSettingsState())
    private val openedDirectAddresses = MutableStateFlow<Set<Address.Standard>>(emptySet())
    private val dummyConversations = MutableStateFlow<Map<String, Conversation>>(emptyMap())
    private val dummyMessages = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    private val dummyReactions = MutableStateFlow<Map<String, MessageReaction>>(emptyMap())
    private val dummySavedIds = MutableStateFlow<Set<String>>(emptySet())
    private val dummyDisappearing = MutableStateFlow<Map<String, Pair<DisappearingMode, DisappearingDuration>>>(emptyMap())
    private val recentEmojiTrigger = MutableStateFlow(0L)
    private val editStateVersion = MutableStateFlow(0L)
    private val localMessageSequence = AtomicLong(0L)

    private val typingThreadsFlow: Flow<Set<Long>> = typingStatusRepository
        .typingThreads
        .asFlow()
        .onStart { emit(emptySet()) }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeConversations(): Flow<List<Conversation>> {
        val sessionListFlow = loginStateRepository.flowWithLoggedInState {
            conversationRepository.observeConversationList()
        }.catch { e ->
            Log.w(TAG, "Error observing Session conversations", e)
            emit(emptyList())
        }

        val settingsChangeFlow = loginStateRepository.flowWithLoggedInState {
            recipientSettingsDatabase.changeNotification.map { }.onStart { emit(Unit) }
        }.catch { emit(Unit) }

        val extrasFlow = combine(
            openedDirectAddresses,
            dummyConversations,
            dummyDisappearing,
            settingsChangeFlow,
        ) { opened, dummies, disappearing, _ ->
            Triple(opened, dummies, disappearing)
        }

        return combine(
            sessionListFlow,
            typingThreadsFlow,
            extrasFlow,
        ) { threads, typingThreadIds, extras ->
            val (openedAddresses, dummies, disappearingOverrides) = extras
            buildConversationList(
                threads = threads,
                typingThreadIds = typingThreadIds,
                openedAddresses = openedAddresses,
                dummies = dummies,
                disappearingOverrides = disappearingOverrides,
            )
        }.flowOn(Dispatchers.Default)
    }

    private fun buildConversationList(
        threads: List<ThreadRecord>,
        typingThreadIds: Set<Long>,
        openedAddresses: Set<Address.Standard>,
        dummies: Map<String, Conversation>,
        disappearingOverrides: Map<String, Pair<DisappearingMode, DisappearingDuration>>,
    ): List<Conversation> {
        if (loginStateRepository.peekLoginState() == null) {
            return dummies.values.toList()
        }

        val mapped = ArrayList<Pair<Long, Conversation>>(threads.size + dummies.size + openedAddresses.size)
        val seenIds = HashSet<String>(threads.size + 8)

        for (thread in threads) {
            val recipient = thread.recipient
            if (recipient.priority == PRIORITY_HIDDEN && !recipient.blocked) continue

            val id = recipient.address.address
            seenIds.add(id)
            val conv = mapThreadRecordToConversation(
                thread = thread,
                isTyping = thread.threadId in typingThreadIds,
                disappearing = disappearingOverrides[id],
            )
            mapped.add(thread.date to conv)
        }

        // Include blocked contacts even if Session filtered unapproved blocked requests from observeConversationList.
        runCatching {
            configFactory.withUserConfigs { configs ->
                configs.contacts.all()
                    .asSequence()
                    .filter { it.blocked }
                    .forEach { contact ->
                        val accountId = AccountId.fromStringOrNull(contact.id) ?: return@forEach
                        val addr = Address.Standard(accountId)
                        if (seenIds.add(addr.address)) {
                            val recipient = recipientRepository.getRecipientSync(addr)
                            mapped.add(
                                0L to Conversation(
                                    id = addr.address,
                                    name = recipient.displayName(),
                                    avatarSeed = addr.address,
                                    accountId = addr.address,
                                    lastMessage = "",
                                    timestamp = "",
                                    unreadCount = 0,
                                    isPinned = recipient.isPinned,
                                    isMuted = recipient.isMuted() || recipient.notifyType == NotifyType.NONE,
                                    isBlocked = true,
                                )
                            )
                        }
                    }
            }
        }

        // Include newly opened direct chats started by Account ID before the first message is saved.
        for (addr in openedAddresses) {
            if (seenIds.add(addr.address)) {
                val recipient = runCatching { recipientRepository.getRecipientSync(addr) }.getOrNull()
                val name = recipient?.let {
                    if (it.isLocalNumber) context.getString(R.string.noteToSelf) else it.displayName()
                } ?: addr.accountId.hexString.take(12)
                mapped.add(
                    clock.currentTimeMillis() to Conversation(
                        id = addr.address,
                        name = name,
                        avatarSeed = addr.address,
                        accountId = addr.address,
                        lastMessage = "",
                        timestamp = "",
                        unreadCount = 0,
                        isMessageRequest = false,
                        isBlocked = recipient?.blocked == true,
                    )
                )
            }
        }

        val sortedSession = mapped.sortedWith(
            compareByDescending<Pair<Long, Conversation>> { it.second.isPinned }
                .thenByDescending { it.first }
        ).map { it.second }

        val remainingDummies = dummies.values.filter { it.id !in seenIds }
        return sortedSession + remainingDummies
    }

    private fun mapThreadRecordToConversation(
        thread: ThreadRecord,
        isTyping: Boolean,
        disappearing: Pair<DisappearingMode, DisappearingDuration>?,
    ): Conversation {
        val recipient = thread.recipient
        val address = recipient.address
        val isSelf = recipient.isLocalNumber
        val name = if (isSelf) {
            context.getString(R.string.noteToSelf)
        } else {
            recipient.displayName()
        }
        val isBlocked = recipient.blocked
        val isCommunity = address.isCommunity
        val isGroup = address.isGroupOrCommunity && !isCommunity
        val isMessageRequest = !isSelf && !recipient.approved && !isBlocked
        val unread = if (thread.unreadCount > 0) {
            thread.unreadCount
        } else if (thread.isUnread) {
            1
        } else {
            0
        }
        val isMuted = recipient.isMuted() || recipient.notifyType == NotifyType.NONE
        val notificationLevel = when {
            isMuted -> NotificationLevel.MUTED
            recipient.notifyType == NotifyType.MENTIONS -> NotificationLevel.MENTIONS_ONLY
            else -> NotificationLevel.ALL
        }

        val (resolvedMode, resolvedDuration) = expiryModeToUi(recipient.expiryMode)
            ?: (disappearing?.let { it.first to it.second } ?: (DisappearingMode.OFF to DisappearingDuration.H1))

        return Conversation(
            id = address.address,
            name = name,
            avatarSeed = address.address,
            accountId = (address as? Address.WithAccountId)?.accountId?.hexString ?: address.address,
            lastMessage = formatLastMessagePreview(thread.lastMessage),
            timestamp = formatConversationTimestamp(thread.date),
            unreadCount = unread,
            isPinned = thread.isPinned,
            isTyping = isTyping,
            isMuted = isMuted,
            isGroup = isGroup,
            isCommunity = isCommunity,
            communityUrl = (address as? Address.Community)?.let { "${it.serverUrl}/${it.room}" },
            isMessageRequest = isMessageRequest,
            isBlocked = isBlocked,
            disappearingMode = resolvedMode,
            disappearingDuration = resolvedDuration,
            notificationLevel = notificationLevel,
        )
    }

    internal fun expiryModeToUi(expiryMode: ExpiryMode): Pair<DisappearingMode, DisappearingDuration>? {
        val (uiMode, secs) = when (expiryMode) {
            ExpiryMode.NONE -> return DisappearingMode.OFF to DisappearingDuration.H1
            is ExpiryMode.AfterSend -> DisappearingMode.AFTER_SEND to expiryMode.duration.inWholeSeconds
            is ExpiryMode.AfterRead -> DisappearingMode.AFTER_READ to expiryMode.duration.inWholeSeconds
        }
        val dur = DisappearingDuration.entries.minByOrNull { kotlin.math.abs(durationSeconds(it) - secs) }
            ?: DisappearingDuration.H1
        return uiMode to dur
    }

    private fun durationSeconds(duration: DisappearingDuration): Long = when (duration) {
        DisappearingDuration.S5 -> 5L
        DisappearingDuration.S10 -> 10L
        DisappearingDuration.S30 -> 30L
        DisappearingDuration.M1 -> 60L
        DisappearingDuration.M5 -> 300L
        DisappearingDuration.H1 -> 3600L
        DisappearingDuration.H12 -> 43200L
        DisappearingDuration.D1 -> 86400L
        DisappearingDuration.W1 -> 604800L
    }

    internal fun uiToExpiryMode(mode: DisappearingMode, duration: DisappearingDuration): ExpiryMode {
        val secs = durationSeconds(duration)
        return when (mode) {
            DisappearingMode.OFF -> ExpiryMode.NONE
            DisappearingMode.AFTER_SEND -> ExpiryMode.AfterSend(secs)
            DisappearingMode.AFTER_READ -> ExpiryMode.AfterRead(secs)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMessages(conversationId: String): Flow<List<Message>> {
        val conversable = tryParseConversable(conversationId)
            ?: return combine(
                dummyMessages,
                dummyReactions,
                dummySavedIds,
            ) { dummiesByConvo, reactions, savedIds ->
                val merged = mergeMessagesSorted(emptyList(), dummiesByConvo[conversationId].orEmpty())
                assignHeadersAndLocalState(
                    messages = merged,
                    reactions = reactions,
                    savedIds = savedIds,
                )
            }.flowOn(Dispatchers.Default)

        val dbChangeTrigger = loginStateRepository.flowWithLoggedInState {
            merge(
                threadDatabase.changeNotification.map { },
                smsDatabase.changeNotification.map { },
                mmsDatabase.changeNotification.map { },
                reactionDatabase.changeNotification.map { },
                recipientSettingsDatabase.changeNotification.map { },
            ).onStart { emit(Unit) }
        }.catch { e ->
            Log.w(TAG, "Error observing thread messages for $conversationId", e)
            emit(Unit)
        }

        return combine(
            dbChangeTrigger,
            dummyMessages,
            dummyReactions,
            dummySavedIds,
            SessionJamBridge.state,
            editStateVersion,
        ) { args ->
            val dummiesByConvo = args[1] as Map<String, List<Message>>
            val reactions = args[2] as Map<String, MessageReaction>
            val savedIds = args[3] as Set<String>
            val jamState = args[4] as SessionJamState
            val realMessages = readSessionMessages(conversable, conversationId, jamState)
            val appendedDummies = dummiesByConvo[conversationId].orEmpty()
            val merged = mergeMessagesSorted(realMessages, appendedDummies)
            assignHeadersAndLocalState(
                messages = merged,
                reactions = reactions,
                savedIds = savedIds,
            )
        }.flowOn(Dispatchers.Default)
    }

    private fun assignHeadersAndLocalState(
        messages: List<Message>,
        reactions: Map<String, MessageReaction>,
        savedIds: Set<String>,
    ): List<Message> {
        if (messages.isEmpty()) return emptyList()
        val nowMs = clock.currentTimeMillis()
        var lastDayKey = -1
        var lastHeaderTimestamp = 0L

        return messages.map { msg ->
            val ts = msg.timestampMs
            val (dayLabel, timestampLabel) = if (ts > 0L) {
                val dayKey = calendarDayKey(ts)
                val dayChanged = dayKey != lastDayKey
                val timeGap = lastHeaderTimestamp == 0L || (ts - lastHeaderTimestamp) > MESSAGE_HEADER_GAP_MS
                val computedDay = if (dayChanged) formatDayLabel(ts, nowMs) else null
                val computedTime = if (dayChanged || timeGap) formatTimeLabel(ts) else null
                if (dayChanged) lastDayKey = dayKey
                if (dayChanged || timeGap) lastHeaderTimestamp = ts
                computedDay to computedTime
            } else {
                msg.dayLabel to msg.timestampLabel
            }

            msg.copy(
                dayLabel = dayLabel,
                timestampLabel = timestampLabel,
                reaction = reactions[msg.id] ?: msg.reaction,
                isSaved = msg.id in savedIds || msg.isSaved,
            )
        }
    }

    private fun readSessionMessages(
        address: Address.Conversable,
        conversationId: String,
        jamState: SessionJamState = SessionJamBridge.state.value,
    ): List<Message> {
        if (loginStateRepository.peekLoginState() == null) return emptyList()
        val threadId = threadDatabase.getThreadId(address) ?: return emptyList()
        val myName = context.getString(R.string.you)

        val result = ArrayList<Message>()

        val selfAddress = loginStateRepository.getLocalNumber()
        val threadRecipient = runCatching { recipientRepository.getRecipientSync(address) }.getOrNull()
        val isCommunity = address is Address.Community
        val canModerateCommunity = isCommunity && threadRecipient?.currentUserRole?.canModerate == true
        val blindedSelfAddress = if (address is Address.Community) {
            resolveBlindedSelfKey(address, threadRecipient)
        } else {
            null
        }
        val nowMs = clock.currentTimeMillis()
        mmsSmsDatabase.getConversation(threadId, false).use { cursor ->
            val reader = mmsSmsDatabase.readerFor(cursor)
            var record = reader.next
            while (record != null) {
                val body = record.body
                val mmsRecord = record as? MmsMessageRecord
                val primarySlide = mmsRecord?.slideDeck?.slides?.firstOrNull()
                if (!record.isDeleted &&
                    !record.isControlMessage &&
                    !record.isUnsupportedMessage &&
                    !body.startsWith(ListenTogetherPayload.PREFIX_LT1) &&
                    !body.startsWith(MessageEditProtocol.PREFIX_EDIT1) &&
                    (body.isNotBlank() || primarySlide != null)
                ) {
                    val sentTs = record.dateSent

                    val senderName = if (record.isOutgoing) {
                        myName
                    } else {
                        record.individualRecipient.displayName()
                    }
                    val status = if (record.isOutgoing) {
                        when {
                            record.isRead -> DeliveryStatus.READ
                            record.isDelivered -> DeliveryStatus.DELIVERED
                            record.isSent -> DeliveryStatus.SENT
                            else -> null
                        }
                    } else {
                        null
                    }
                    val msgId = "${if (record.isMms) "mms" else "sms"}:${record.id}"
                    val messageType = if (primarySlide != null) {
                        mapSlideToMessageType(primarySlide, body.takeIf { it.isNotBlank() }, record.isOutgoing)
                    } else {
                        mapBodyToMessageType(
                            body = body,
                            senderName = senderName,
                            jamState = jamState,
                        )
                    }
                    val replyTo = mmsRecord?.quote?.let { quote ->
                        MessageReply(
                            senderName = if (quote.author.isLocalNumber) myName else quote.author.displayName(),
                            preview = quote.text?.takeIf { it.isNotBlank() }
                                ?: quote.attachment.body
                                ?: "Attachment",
                            quotedMessageId = quote.quoteMessageId?.let {
                                "${if (it.mms) "mms" else "sms"}:${it.id}"
                            },
                        )
                    }
                    val reactionChips = buildReactionChips(
                        reactions = record.reactions,
                        isCommunity = isCommunity,
                        selfAddress = selfAddress,
                        blindedAddress = blindedSelfAddress,
                    )
                    val firstOwnReaction = reactionChips.firstOrNull { it.isFromMe }?.emoji
                        ?: reactionChips.firstOrNull()?.emoji
                    val mappedReaction = firstOwnReaction?.let(::emojiToTapback)
                    val mediaSummary = (messageType as? MessageType.Media)?.let { m ->
                        m.fileName.ifBlank { m.kind.name.lowercase() }
                    }
                    val isEdited = EditedMessageStore.isEdited(context, msgId)
                    val canEdit = record.isOutgoing &&
                        primarySlide == null &&
                        messageType is MessageType.Text &&
                        MessageEditProtocol.isWithinEditWindow(sentTs, nowMs)

                    result.add(
                        Message(
                            id = msgId,
                            conversationId = conversationId,
                            senderName = senderName,
                            isFromMe = record.isOutgoing,
                            type = messageType,
                            timestampMs = sentTs,
                            replyTo = replyTo,
                            reaction = mappedReaction,
                            reactionEmoji = firstOwnReaction,
                            reactions = reactionChips,
                            deliveryStatus = status,
                            senderId = record.individualRecipient.address.address,
                            expiresInMs = record.expiresIn,
                            mediaSummary = mediaSummary,
                            canDeleteForEveryone = (record.isOutgoing && !address.isLegacyGroup) || canModerateCommunity,
                            isEdited = isEdited,
                            canEdit = canEdit,
                        )
                    )
                }
                record = reader.next
            }
        }
        return result
    }

    private fun mapSlideToMessageType(
        slide: Slide,
        caption: String?,
        isOutgoing: Boolean,
    ): MessageType.Media {
        val att = slide.asAttachment()
        val kind = when {
            slide is AudioSlide || MediaUtil.isAudioType(slide.contentType) -> MediaAttachmentKind.AUDIO
            slide is GifSlide || MediaUtil.isGif(slide.contentType) -> MediaAttachmentKind.GIF
            slide is VideoSlide || MediaUtil.isVideoType(slide.contentType) -> MediaAttachmentKind.VIDEO
            slide is ImageSlide || MediaUtil.isImageType(slide.contentType) -> MediaAttachmentKind.PHOTO
            else -> MediaAttachmentKind.FILE
        }
        return MessageType.Media(
            kind = kind,
            uri = (slide.uri ?: slide.thumbnailUri)?.toString().orEmpty(),
            thumbnailUri = slide.thumbnailUri?.toString(),
            mimeType = slide.contentType,
            fileName = slide.filename,
            fileSizeBytes = att.size,
            durationMs = att.audioDurationMs,
            caption = caption,
            isPendingDownload = slide.isPendingDownload,
            isUploading = isOutgoing && slide.isInProgress,
        )
    }

    private fun resolveBlindedSelfKey(
        address: Address.Community,
        recipient: Recipient?,
    ): String? {
        val communityData = recipient?.data as? RecipientData.Community ?: return null
        val caps = storage.getServerCapabilities(address.serverUrl)
        if (caps?.contains(OpenGroupApi.Capability.BLIND.name.lowercase(Locale.US)) != true) return null
        return loginStateRepository.peekLoginState()
            ?.getBlindedKeyPair(
                serverUrl = communityData.serverUrl,
                serverPubKeyHex = communityData.serverPubKey,
            )
            ?.pubKey?.data
            ?.let { AccountId(IdPrefix.BLINDED, it).hexString }
    }

    private fun buildReactionChips(
        reactions: List<ReactionRecord>,
        isCommunity: Boolean,
        selfAddress: String?,
        blindedAddress: String?,
    ): List<ReactionChip> {
        if (reactions.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<ReactionRecord>>()
        reactions.forEach { record ->
            val canonical = EmojiUtil.getCanonicalRepresentation(record.emoji)
            grouped.getOrPut(canonical) { ArrayList() }.add(record)
        }
        return grouped.values.map { list ->
            val displayEmoji = list.first().emoji
            val isFromMe = list.any { r ->
                (selfAddress != null && r.author == selfAddress) ||
                    (blindedAddress != null && r.author == blindedAddress)
            }
            val count = if (isCommunity) {
                (list.maxOfOrNull { it.count } ?: list.size.toLong()).toInt().coerceAtLeast(1)
            } else {
                list.size
            }
            ReactionChip(emoji = displayEmoji, count = count, isFromMe = isFromMe)
        }
    }

    internal fun emojiToTapback(emoji: String): MessageReaction? = when (emoji) {
        "❤️", "❤", "♥", "💕", "💗" -> MessageReaction.HEART
        "👍", "👍🏻", "👍🏼", "👍🏽", "👍🏾", "👍🏿" -> MessageReaction.THUMBS_UP
        "👎", "👎🏻", "👎🏼", "👎🏽", "👎🏾", "👎🏿" -> MessageReaction.THUMBS_DOWN
        "😂", "🤣", "😆", "😹" -> MessageReaction.HAHA
        "❗", "‼️", "!", "⁉️" -> MessageReaction.EXCLAMATION
        "❓", "❔", "?" -> MessageReaction.QUESTION
        else -> null
    }

    internal fun tapbackToEmoji(reaction: MessageReaction): String = when (reaction) {
        MessageReaction.HEART -> "❤️"
        MessageReaction.THUMBS_UP -> "👍"
        MessageReaction.THUMBS_DOWN -> "👎"
        MessageReaction.HAHA -> "😂"
        MessageReaction.EXCLAMATION -> "❗"
        MessageReaction.QUESTION -> "❓"
    }

    private fun mapBodyToMessageType(
        body: String,
        senderName: String,
        jamState: SessionJamState,
    ): MessageType {
        ListenTogetherPayload.parseJamInvite(body)?.let { invite ->
            val joined = jamState.active && jamState.jamId == invite.jamId
            return MessageType.JamInvite(
                title = invite.title,
                hostName = senderName,
                listenerCount = if (joined) 2 else 1,
                inviteCode = invite.jamId.take(8),
                jamId = invite.jamId,
                isJoined = joined,
            )
        }
        ListenTogetherPayload.parseSongShare(body)?.let { song ->
            return MessageType.SongCard(
                title = song.title,
                artist = song.artist,
                duration = formatTrackDuration(song.durationMs),
                mediaId = song.mediaId,
                durationMs = song.durationMs,
                thumbUrl = song.thumbUrl,
            )
        }
        return MessageType.Text(body)
    }

    private fun formatTrackDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSec = durationMs / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    private fun <T> observePreference(key: PreferenceKey<T>): Flow<T> =
        preferenceStorage.changes()
            .filter { it == key }
            .onStart { emit(key) }
            .map { preferenceStorage[key] }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSettings(): Flow<ChatSettingsState> {
        val sessionSelfFlow = loginStateRepository.flowWithLoggedInState {
            combine(
                loginStateRepository.loggedInState,
                recipientRepository.observeSelf().onStart {
                    runCatching { recipientRepository.getSelf() }.getOrNull()?.let { emit(it) }
                },
            ) { loggedIn, self ->
                Triple(loggedIn?.accountId?.hexString, extractSelfDisplayName(self), self?.avatar)
            }
        }.catch { e ->
            Log.w(TAG, "Error observing self profile", e)
            emit(Triple(null, null, null))
        }

        val sessionPrefsFlow = combine<Any, SessionPrefsSnapshot>(
            observePreference(NotificationPreferences.PUSH_ENABLED),
            observePreference(NotificationPreferences.PRIVACY),
            observePreference(CommunicationPreferences.READ_RECEIPT_ENABLED),
            textSecurePreferences.observeBooleanKey(TextSecurePreferences.TYPING_INDICATORS, default = false),
            textSecurePreferences.observeBooleanKey(TextSecurePreferences.LINK_PREVIEWS, default = false),
            textSecurePreferences.observeBooleanKey(TextSecurePreferences.SCREEN_LOCK, default = false),
            textSecurePreferences.observeBooleanKey(TextSecurePreferences.SEND_WITH_ENTER, default = false),
            textSecurePreferences.observeBooleanKey(TextSecurePreferences.AUTOPLAY_AUDIO_MESSAGES, default = false),
            textSecurePreferences.observeBooleanKey(TextSecurePreferences.THREAD_TRIM_ENABLED, default = false),
        ) { values ->
            val pushEnabled = values[0] as Boolean
            val notifPrivacy = values[1] as NotificationPrivacy
            val readReceipts = values[2] as Boolean
            val typingIndicators = values[3] as Boolean
            val linkPreviews = values[4] as Boolean
            val screenLock = values[5] as Boolean
            val enterToSend = values[6] as Boolean
            val autoplayAudio = values[7] as Boolean
            val trimThreads = values[8] as Boolean
            SessionPrefsSnapshot(
                pushEnabled = pushEnabled,
                messagePreviews = notifPrivacy != NotificationPrivacy.ShowNoNameOrContent,
                readReceipts = readReceipts,
                typingIndicators = typingIndicators,
                linkPreviews = linkPreviews,
                screenLock = screenLock,
                enterToSend = enterToSend,
                autoplayAudio = autoplayAudio,
                trimThreads = trimThreads,
            )
        }.catch { e ->
            Log.w(TAG, "Error observing Session preferences", e)
            emit(SessionPrefsSnapshot())
        }

        val onionFlow = combine(pathManager.paths, pathManager.status) { paths, status ->
            val hops = paths.firstOrNull()?.size ?: 3
            val label = when (status) {
                PathStatus.READY -> "$hops hops"
                PathStatus.BUILDING -> "Connecting…"
                PathStatus.ERROR -> "Offline"
            }
            hops to label
        }.catch { emit(3 to "3 hops") }

        val keyguardSecure = runCatching {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isKeyguardSecure ?: false
        }.getOrDefault(false)

        return combine(localSettings, sessionSelfFlow, sessionPrefsFlow, onionFlow) { base, (accountId, selfName, avatar), prefs, (hops, pathLabel) ->
            base.copy(
                displayName = selfName ?: base.displayName,
                myAccountId = accountId ?: base.myAccountId,
                avatarModel = avatar,
                fastModeNotifications = prefs.pushEnabled,
                messagePreviews = prefs.messagePreviews,
                readReceipts = prefs.readReceipts,
                typingIndicators = prefs.typingIndicators,
                linkPreviews = prefs.linkPreviews,
                screenLock = prefs.screenLock && keyguardSecure,
                screenLockAvailable = keyguardSecure,
                enterToSend = prefs.enterToSend,
                autoplayAudio = prefs.autoplayAudio,
                trimThreads = prefs.trimThreads,
                onionPathHops = hops,
                onionPathStatusLabel = pathLabel,
            )
        }
    }

    private data class SessionPrefsSnapshot(
        val pushEnabled: Boolean = true,
        val messagePreviews: Boolean = true,
        val readReceipts: Boolean = false,
        val typingIndicators: Boolean = false,
        val linkPreviews: Boolean = false,
        val screenLock: Boolean = false,
        val enterToSend: Boolean = false,
        val autoplayAudio: Boolean = false,
        val trimThreads: Boolean = false,
    )

    private fun extractSelfDisplayName(self: Recipient?): String? {
        if (self == null) return null
        val raw = (self.data as? RecipientData.Self)?.name
        return raw?.takeIf { it.isNotBlank() } ?: self.displayName().takeIf { it.isNotBlank() }
    }

    private fun currentSettingsSnapshot(): ChatSettingsState {
        val base = localSettings.value
        val pushEnabled = runCatching { preferenceStorage[NotificationPreferences.PUSH_ENABLED] }.getOrDefault(base.fastModeNotifications)
        val notifPrivacy = runCatching { preferenceStorage[NotificationPreferences.PRIVACY] }.getOrDefault(NotificationPrivacy.ShowNameAndContent)
        val readReceipts = runCatching { preferenceStorage[CommunicationPreferences.READ_RECEIPT_ENABLED] }.getOrDefault(base.readReceipts)
        val typingIndicators = runCatching { textSecurePreferences.isTypingIndicatorsEnabled() }.getOrDefault(base.typingIndicators)
        val linkPreviews = runCatching { textSecurePreferences.isLinkPreviewsEnabled() }.getOrDefault(base.linkPreviews)
        val screenLock = runCatching { textSecurePreferences.isScreenLockEnabled() }.getOrDefault(base.screenLock)
        val enterToSend = runCatching { textSecurePreferences.isSendWithEnterEnabled() }.getOrDefault(base.enterToSend)
        val autoplayAudio = runCatching { textSecurePreferences.isAutoplayAudioMessagesEnabled() }.getOrDefault(base.autoplayAudio)
        val trimThreads = runCatching { textSecurePreferences.isThreadLengthTrimmingEnabled() }.getOrDefault(base.trimThreads)
        return base.copy(
            fastModeNotifications = pushEnabled,
            messagePreviews = notifPrivacy != NotificationPrivacy.ShowNoNameOrContent,
            readReceipts = readReceipts,
            typingIndicators = typingIndicators,
            linkPreviews = linkPreviews,
            screenLock = screenLock,
            enterToSend = enterToSend,
            autoplayAudio = autoplayAudio,
            trimThreads = trimThreads,
        )
    }

    override suspend fun updateSettings(transform: (ChatSettingsState) -> ChatSettingsState) {
        withContext(Dispatchers.Default) {
            val current = currentSettingsSnapshot()
            val next = transform(current)
            localSettings.value = next

            runCatching {
                if (next.readReceipts != current.readReceipts) {
                    preferenceStorage[CommunicationPreferences.READ_RECEIPT_ENABLED] = next.readReceipts
                }
                if (next.typingIndicators != current.typingIndicators) {
                    textSecurePreferences.setTypingIndicatorsEnabled(next.typingIndicators)
                    if (!next.typingIndicators) typingStatusRepository.clear()
                }
                if (next.linkPreviews != current.linkPreviews) {
                    textSecurePreferences.setLinkPreviewsEnabled(next.linkPreviews)
                }
                if (next.screenLock != current.screenLock) {
                    textSecurePreferences.setScreenLockEnabled(next.screenLock)
                }
                if (next.enterToSend != current.enterToSend) {
                    textSecurePreferences.setSendWithEnterEnabled(next.enterToSend)
                }
                if (next.autoplayAudio != current.autoplayAudio) {
                    textSecurePreferences.setAutoplayAudioMessages(next.autoplayAudio)
                }
                if (next.trimThreads != current.trimThreads) {
                    textSecurePreferences.setThreadLengthTrimmingEnabled(next.trimThreads)
                }
                if (next.messagePreviews != current.messagePreviews) {
                    preferenceStorage[NotificationPreferences.PRIVACY] =
                        if (next.messagePreviews) NotificationPrivacy.ShowNameAndContent
                        else NotificationPrivacy.ShowNoNameOrContent
                }
                if (next.fastModeNotifications != current.fastModeNotifications) {
                    preferenceStorage[NotificationPreferences.PUSH_ENABLED] = next.fastModeNotifications
                }
            }.onFailure {
                Log.w(TAG, "Failed persisting Session preference update", it)
            }
        }
    }

    override suspend fun updateDisplayName(name: String): Result<Unit> = withContext(Dispatchers.Default) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Display name cannot be empty"))
        }
        if (trimmed.toByteArray().size > ProfileUpdateHandler.MAX_PROFILE_NAME_LENGTH) {
            return@withContext Result.failure(IllegalArgumentException("Display name too long"))
        }
        runCatching {
            configFactory.withMutableUserConfigs {
                it.userProfile.setName(trimmed)
            }
            AppSettings.setDisplayName(trimmed)
        }
    }

    override suspend fun clearAccountData(clearNetwork: Boolean): Result<Unit> = runCatching {
        clearAllData()
        clearDataUtils.clearAllDataAndRestart()
    }

    override suspend fun clearAllData() {
        // Intentional no-op on Session identity/keys; only reset volatile dummy state.
        dummyConversations.value = emptyMap()
        dummyMessages.value = emptyMap()
        dummyReactions.value = emptyMap()
        dummySavedIds.value = emptySet()
        dummyDisappearing.value = emptyMap()
    }

    override suspend fun sendTextMessage(conversationId: String, text: String, replyTo: MessageReply?) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val address = tryParseConversable(conversationId)
        if (address == null || loginStateRepository.peekLoginState() == null) {
            appendDummyMessage(
                conversationId = conversationId,
                type = MessageType.Text(trimmed),
                replyTo = replyTo,
            )
            return
        }

        withContext(Dispatchers.Default) {
            val threadRecipient = recipientRepository.getRecipientSync(address)
            if (address is Address.Standard) {
                beforeSendApproveIfNeeded(address, threadRecipient)
            }

            val now = clock.currentTimeMillis()
            val message = VisibleMessage().apply {
                sentTimestamp = now
                this.text = trimmed
                proStatusManager.addProFeatures(this)
                applyExpiryMode(threadRecipient)
            }

            val threadId = threadDatabase.getOrCreateThreadIdFor(address)
            val quotePair = buildQuoteForReply(replyTo, threadRecipient)
            if (quotePair != null) {
                val (networkQuote, localQuote) = quotePair
                val expireStartedAt = if (threadRecipient.expiryMode is ExpiryMode.AfterSend) now else 0L
                val outMsg = OutgoingMediaMessage(
                    message = message,
                    recipient = address,
                    attachments = emptyList(),
                    outgoingQuote = localQuote,
                    linkPreview = null,
                    expiresInMillis = threadRecipient.expiryMode.expiryMillis,
                    expireStartedAt = expireStartedAt,
                )
                val insertedId = mmsDatabase.insertMessageOutbox(outMsg, threadId, false)
                message.id = MessageId(insertedId, true)
                messageSender.send(message, address, networkQuote, null)
            } else {
                val insertedId = smsDatabase.insertMessageOutbox(
                    threadId,
                    OutgoingTextMessage(
                        message,
                        address,
                        threadRecipient.expiryMode.expiryMillis,
                        0L,
                    ),
                    false,
                    now,
                )
                message.id = MessageId(insertedId, false)
                messageSender.send(message, address)
            }
            storage.updateConversationLastSeenIfNeeded(address, now)
            if (address is Address.Standard) {
                openedDirectAddresses.update { it - address }
            }
        }
    }

    private fun buildQuoteForReply(
        replyTo: MessageReply?,
        threadRecipient: Recipient,
    ): Pair<QuoteModel, QuoteModel>? {
        val msgId = parseMessageId(replyTo?.quotedMessageId ?: return null) ?: return null
        val orig = runCatching { mmsSmsDatabase.getMessageById(msgId) }.getOrNull() ?: return null
        val quotedAttachments = (orig as? MmsMessageRecord)?.slideDeck?.asAttachments().orEmpty()
        val localNumber = loginStateRepository.getLocalNumber() ?: return null
        val author = if (orig.isOutgoing) {
            Address.fromSerialized(localNumber)
        } else {
            orig.individualRecipient.address
        }
        val quote = QuoteModel(orig.dateSent, author, orig.body, false, quotedAttachments)
        return quote to quote
    }

    private fun parseMessageId(rawId: String): MessageId? {
        val parts = rawId.split(':', limit = 2)
        if (parts.size != 2) return null
        val id = parts[1].toLongOrNull() ?: return null
        return when (parts[0]) {
            "sms" -> MessageId(id, false)
            "mms" -> MessageId(id, true)
            else -> null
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
        val address = tryParseConversable(conversationId)
        if (address == null || loginStateRepository.peekLoginState() == null) {
            val kind = when {
                isVoiceNote || mimeType?.startsWith("audio/") == true -> MediaAttachmentKind.AUDIO
                mimeType?.contains("gif", ignoreCase = true) == true -> MediaAttachmentKind.GIF
                mimeType?.startsWith("video/") == true -> MediaAttachmentKind.VIDEO
                mimeType?.startsWith("image/") == true -> MediaAttachmentKind.PHOTO
                else -> MediaAttachmentKind.FILE
            }
            appendDummyMessage(
                conversationId = conversationId,
                type = MessageType.Media(
                    kind = kind,
                    uri = uriString,
                    mimeType = mimeType.orEmpty(),
                    fileName = fileName ?: kind.name.lowercase(),
                    durationMs = durationMs,
                    caption = caption?.takeIf { it.isNotBlank() },
                ),
                replyTo = replyTo,
            )
            return
        }

        withContext(Dispatchers.Default) {
            val uri = Uri.parse(uriString)
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() && !it.endsWith("/*") }
                ?: MediaUtil.getMimeType(context, uri)
                ?: "application/octet-stream"
            val resolvedName = fileName?.takeIf { it.isNotBlank() }
                ?: FilenameUtils.getFilenameFromUri(context, uri, resolvedMime)
            val sizeBytes = resolveUriSize(uri)
            val cleanCaption = caption?.takeIf { it.isNotBlank() }

            val slide: Slide = when {
                isVoiceNote || MediaUtil.isAudioType(resolvedMime) -> {
                    AudioSlide(context, uri, resolvedName, sizeBytes, resolvedMime, isVoiceNote, durationMs)
                }
                MediaUtil.isGif(resolvedMime) -> {
                    val dims = runCatching { MediaUtil.getDimensions(context, resolvedMime, uri) }.getOrNull()
                    GifSlide(context, uri, resolvedName, sizeBytes, dims?.first ?: 0, dims?.second ?: 0, cleanCaption)
                }
                MediaUtil.isVideoType(resolvedMime) -> {
                    VideoSlide(context, uri, resolvedName, sizeBytes, cleanCaption)
                }
                MediaUtil.isImageType(resolvedMime) -> {
                    val dims = runCatching { MediaUtil.getDimensions(context, resolvedMime, uri) }.getOrNull()
                    ImageSlide(context, uri, resolvedName, sizeBytes, dims?.first ?: 0, dims?.second ?: 0, cleanCaption)
                }
                else -> {
                    DocumentSlide(context, uri, resolvedName, resolvedMime, sizeBytes)
                }
            }

            val threadRecipient = recipientRepository.getRecipientSync(address)
            if (address is Address.Standard) {
                beforeSendApproveIfNeeded(address, threadRecipient)
            }
            val now = clock.currentTimeMillis()
            val message = VisibleMessage().apply {
                sentTimestamp = now
                text = cleanCaption
                proStatusManager.addProFeatures(this)
                applyExpiryMode(threadRecipient)
            }
            val threadId = threadDatabase.getOrCreateThreadIdFor(address)
            val quotePair = buildQuoteForReply(replyTo, threadRecipient)
            val expireStartedAt = if (threadRecipient.expiryMode is ExpiryMode.AfterSend) now else 0L
            val outgoing = OutgoingMediaMessage(
                message = message,
                recipient = address,
                attachments = listOf(slide.asAttachment()),
                outgoingQuote = quotePair?.second,
                linkPreview = null,
                expiresInMillis = threadRecipient.expiryMode.expiryMillis,
                expireStartedAt = expireStartedAt,
            )
            val mmsRowId = mmsDatabase.insertMessageOutbox(outgoing, threadId, false)
            message.id = MessageId(mmsRowId, true)
            messageSender.send(message, address, quotePair?.first, null)
            storage.updateConversationLastSeenIfNeeded(address, now)
            if (address is Address.Standard) {
                openedDirectAddresses.update { it - address }
            }
        }
    }

    private fun resolveUriSize(uri: Uri): Long {
        if (uri.scheme == "file") {
            val f = uri.path?.let { java.io.File(it) }
            if (f != null && f.exists()) return f.length()
        }
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) c.getLong(idx) else null
                } else null
            }
        }.getOrNull()
        if (queried != null && queried > 0L) return queried

        return runCatching {
            PartAuthority.getAttachmentStream(context, uri)?.use { input ->
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                }
                total
            }
        }.getOrNull() ?: 0L
    }

    private fun beforeSendApproveIfNeeded(address: Address.Standard, recipient: Recipient) {
        if (recipient.isSelf) return
        val existingContact = configFactory.withUserConfigs { it.contacts.get(address.accountId.hexString) }
        if (existingContact?.approved == true && existingContact.priority != PRIORITY_HIDDEN) return

        configFactory.withMutableUserConfigs { configs ->
            configs.contacts.upsertContact(address) {
                if (existingContact?.approved != true) {
                    approved = true
                    if (name.isBlank()) {
                        name = recipient.displayName(attachesBlindedId = false)
                    }
                    priority = PRIORITY_VISIBLE
                    if (createdEpochSeconds <= 0L) {
                        createdEpochSeconds = clock.currentTimeMillis() / 1000L
                    }
                }
                if (priority == PRIORITY_HIDDEN) {
                    priority = PRIORITY_VISIBLE
                }
            }
        }
    }

    override suspend fun sendSongCard(
        conversationId: String,
        title: String,
        artist: String,
        mediaId: String?,
        durationMs: Long,
        thumbUrl: String?,
    ) {
        val address = tryParseConversable(conversationId)
        if (address == null || loginStateRepository.peekLoginState() == null) {
            appendDummyMessage(
                conversationId = conversationId,
                type = MessageType.SongCard(
                    title = title,
                    artist = artist,
                    duration = formatTrackDuration(durationMs),
                    mediaId = mediaId,
                    durationMs = durationMs,
                    thumbUrl = thumbUrl,
                ),
                replyTo = null,
            )
            return
        }

        val wire = ListenTogetherPayload.SongShareMessage(
            mediaId = mediaId.orEmpty(),
            title = title,
            artist = artist,
            durationMs = durationMs.coerceAtLeast(0L),
            thumbUrl = thumbUrl,
        ).toWireMessage()
        sendSessionTextPayload(address, wire)
    }

    override suspend fun sendJamInvite(conversationId: String, title: String) {
        val address = tryParseConversable(conversationId)
        if (address == null || loginStateRepository.peekLoginState() == null) {
            val selfName = localSettings.value.displayName ?: context.getString(R.string.you)
            appendDummyMessage(
                conversationId = conversationId,
                type = MessageType.JamInvite(title = title, hostName = selfName),
                replyTo = null,
            )
            return
        }

        val selfId = loginStateRepository.getLocalNumber().orEmpty()
        val selfName = runCatching {
            recipientRepository.getSelf()?.displayName()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: context.getString(R.string.you)
        val created = SessionJamBridge.createParty(
            conversationIds = listOf(conversationId),
            title = title.ifBlank { "Listen Together" },
            maxMembers = 5,
        )
        if (created.isFailure) {
            val jamId = UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.US)
            val wire = ListenTogetherPayload.JamInviteMessage(
                jamId = jamId,
                title = title.ifBlank { "Listen Together" },
                hostAccountId = selfId,
                hostName = selfName,
            ).toWireMessage()
            sendSessionTextPayload(address, wire)
        }
    }

    private suspend fun sendSessionTextPayload(address: Address.Conversable, payloadText: String) {
        withContext(Dispatchers.Default) {
            val threadRecipient = recipientRepository.getRecipientSync(address)
            if (address is Address.Standard) {
                beforeSendApproveIfNeeded(address, threadRecipient)
            }

            val now = clock.currentTimeMillis()
            val message = VisibleMessage().apply {
                sentTimestamp = now
                this.text = payloadText
                proStatusManager.addProFeatures(this)
                applyExpiryMode(threadRecipient)
            }

            val threadId = threadDatabase.getOrCreateThreadIdFor(address)
            val insertedId = smsDatabase.insertMessageOutbox(
                threadId,
                OutgoingTextMessage(
                    message,
                    address,
                    threadRecipient.expiryMode.expiryMillis,
                    0L,
                ),
                false,
                now,
            )
            message.id = MessageId(insertedId, false)

            messageSender.send(message, address)
            storage.updateConversationLastSeenIfNeeded(address, now)
            if (address is Address.Standard) {
                openedDirectAddresses.update { it - address }
            }
        }
    }

    private fun appendDummyMessage(
        conversationId: String,
        type: MessageType,
        replyTo: MessageReply?,
    ) {
        val now = clock.currentTimeMillis()
        val seq = localMessageSequence.incrementAndGet()
        val msg = Message(
            id = "dummy:${now}:${seq}",
            conversationId = conversationId,
            senderName = context.getString(R.string.you),
            isFromMe = true,
            type = type,
            timestampMs = now,
            timestampLabel = formatTimeLabel(now),
            replyTo = replyTo,
            deliveryStatus = DeliveryStatus.SENT,
        )
        dummyMessages.update { current ->
            current + (conversationId to (current[conversationId].orEmpty() + msg))
        }
    }

    override suspend fun markAsRead(conversationId: String) {
        val address = tryParseConversable(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        withContext(Dispatchers.Default) {
            val latestMsg = runCatching { mmsSmsDatabase.getLatestMessageTimestamp(address) }.getOrDefault(0L)
            val latestReaction = runCatching { reactionDatabase.getLatestReactionTimestamp(address) ?: 0L }.getOrDefault(0L)
            val lastSeen = max(latestReaction, latestMsg)
            if (lastSeen > 0L) {
                storage.updateConversationLastSeenIfNeeded(address, lastSeen)
            } else {
                storage.updateConversationLastSeenIfNeeded(address, clock.currentTimeMillis())
            }
        }
    }

    override suspend fun markConversationsAsRead(conversationIds: Set<String>) {
        for (id in conversationIds) {
            markAsRead(id)
        }
    }

    override suspend fun toggleRead(conversationId: String) {
        val address = tryParseConversable(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        withContext(Dispatchers.Default) {
            val threadId = threadDatabase.getThreadId(address) ?: return@withContext
            val latestMsg = runCatching { mmsSmsDatabase.getLatestMessageTimestamp(address) }.getOrDefault(0L)
            val recipient = recipientRepository.getRecipientSync(address)
            val unreadCount = runCatching {
                mmsSmsDatabase.getUnreadCount(address)
            }.getOrDefault(0)
            val isMarkedUnread = runCatching {
                threadDatabase.getThreads(listOf(address)).firstOrNull()?.isUnread == true
            }.getOrDefault(false)
            if (unreadCount > 0 || isMarkedUnread) {
                storage.updateConversationLastSeenIfNeeded(address, max(latestMsg, clock.currentTimeMillis()))
            } else if (!recipient.isCommunityInboxRecipient) {
                storage.markConversationAsUnread(threadId)
            }
        }
    }

    override suspend fun togglePinned(conversationId: String) {
        val address = tryParseConversable(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        withContext(Dispatchers.Default) {
            val recipient = recipientRepository.getRecipientSync(address)
            storage.setPinned(address, !recipient.isPinned)
        }
    }

    override suspend fun toggleMuted(conversationId: String) {
        val address = tryParseConversable(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        withContext(Dispatchers.Default) {
            val recipient = recipientRepository.getRecipientSync(address)
            val currentlyMuted = recipient.isMuted() || recipient.notifyType == NotifyType.NONE
            recipientSettingsDatabase.save(address) {
                it.copy(
                    muteUntil = if (currentlyMuted) null else java.time.Instant.ofEpochMilli(Long.MAX_VALUE / 2),
                    notifyType = if (currentlyMuted) NotifyType.ALL else NotifyType.NONE,
                )
            }
        }
    }

    override suspend fun setNotificationLevel(conversationId: String, level: NotificationLevel) {
        val address = tryParseConversable(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        withContext(Dispatchers.Default) {
            val (muteUntil, notifyType) = when (level) {
                NotificationLevel.ALL -> null to NotifyType.ALL
                NotificationLevel.MENTIONS_ONLY -> null to NotifyType.MENTIONS
                NotificationLevel.MUTED -> java.time.Instant.ofEpochMilli(Long.MAX_VALUE / 2) to NotifyType.NONE
            }
            recipientSettingsDatabase.save(address) {
                it.copy(muteUntil = muteUntil, notifyType = notifyType)
            }
        }
    }

    override suspend fun acceptMessageRequest(conversationId: String) {
        val address = tryParseStandardAddress(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        conversationRepository.acceptMessageRequest(address)
    }

    override suspend fun blockConversation(conversationId: String) {
        val address = tryParseStandardAddress(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        withContext(Dispatchers.Default) {
            conversationRepository.setBlocked(address, true)
        }
    }

    override suspend fun unblockConversation(conversationId: String) {
        val address = tryParseStandardAddress(conversationId) ?: return
        if (loginStateRepository.peekLoginState() == null) return

        withContext(Dispatchers.Default) {
            conversationRepository.setBlocked(address, false)
        }
    }

    override suspend fun deleteConversation(conversationId: String) {
        val address = tryParseStandardAddress(conversationId)
        if (address == null || loginStateRepository.peekLoginState() == null) {
            dummyConversations.update { it - conversationId }
            dummyMessages.update { it - conversationId }
            return
        }

        withContext(Dispatchers.Default) {
            val recipient = recipientRepository.getRecipientSync(address)
            val threadId = threadDatabase.getThreadId(address)

            if (recipient.isLocalNumber) {
                if (threadId != null) {
                    conversationRepository.clearAllMessages(threadId, null)
                }
            } else {
                if (!recipient.approved) {
                    conversationRepository.declineMessageRequest(address)
                } else {
                    configFactory.removeContactOrBlindedContact(address)
                }
                if (threadId != null) {
                    runCatching { storage.clearAllMessages(threadId) }
                    runCatching { threadDatabase.deleteThread(threadId) }
                }
            }
            openedDirectAddresses.update { it - address }
            dummyMessages.update { it - conversationId }
        }
    }

    override suspend fun deleteConversations(conversationIds: Set<String>) {
        for (id in conversationIds) {
            deleteConversation(id)
        }
    }

    override suspend fun clearMessages(conversationId: String) {
        val address = tryParseConversable(conversationId)
        if (address == null || loginStateRepository.peekLoginState() == null) {
            dummyMessages.update { it - conversationId }
            return
        }

        withContext(Dispatchers.Default) {
            val threadId = threadDatabase.getThreadId(address)
            if (threadId != null) {
                conversationRepository.clearAllMessages(threadId, null)
            }
            dummyMessages.update { it - conversationId }
        }
    }

    override suspend fun deleteMessage(conversationId: String, messageId: String, forEveryone: Boolean) {
        val parsedId = parseMessageId(messageId)
        val address = tryParseConversable(conversationId)
        if (parsedId != null && address != null && loginStateRepository.peekLoginState() != null) {
            withContext(Dispatchers.Default) {
                val record = runCatching { mmsSmsDatabase.getMessageById(parsedId) }.getOrNull()
                if (record == null) {
                    runCatching { messageDataProvider.deleteMessage(parsedId) }
                    return@withContext
                }
                if (forEveryone) {
                    runCatching {
                        conversationRepository.markAsDeletedLocally(
                            setOf(record),
                            context.getString(R.string.deleteMessageDeletedLocally),
                        )
                        val recipient = recipientRepository.getRecipientSync(address)
                        when {
                            recipient.isLocalNumber -> conversationRepository.deleteNoteToSelfMessagesRemotely(address, setOf(record))
                            address is Address.Standard -> conversationRepository.delete1on1MessagesRemotely(address, setOf(record))
                            address.isGroupV2 -> conversationRepository.deleteGroupV2MessagesRemotely(address, setOf(record))
                            address.isLegacyGroup -> conversationRepository.deleteLegacyGroupMessagesRemotely(address, setOf(record))
                            address is Address.Community -> conversationRepository.deleteCommunityMessagesRemotely(address, setOf(record))
                        }
                    }.onFailure {
                        Log.w(TAG, "Failed to delete message for everyone $messageId", it)
                    }
                } else {
                    runCatching {
                        conversationRepository.deleteMessages(setOf(record))
                    }.onFailure {
                        Log.w(TAG, "Failed to delete message $messageId", it)
                    }
                }
            }
            return
        }

        dummyMessages.update { current ->
            current + (conversationId to current[conversationId].orEmpty().filterNot { it.id == messageId })
        }
    }

    override suspend fun createDirectOrOpen(target: String): String {
        val trimmed = target.trim()
        val accountId = AccountId.fromStringOrNull(trimmed)
            ?.takeIf { it.prefix == IdPrefix.STANDARD }
        if (accountId != null && loginStateRepository.peekLoginState() != null) {
            val address = Address.Standard(accountId)
            withContext(Dispatchers.Default) {
                threadDatabase.getOrCreateThreadIdFor(address)
                openedDirectAddresses.update { it + address }
            }
            return address.address
        }

        // Match existing contact by name/displayName if the user typed a contact name.
        if (loginStateRepository.peekLoginState() != null && trimmed.isNotBlank()) {
            val matchedAddress = withContext(Dispatchers.Default) {
                configFactory.withUserConfigs { configs ->
                    configs.contacts.all().firstOrNull {
                        it.name.equals(trimmed, ignoreCase = true) ||
                            it.nickname?.equals(trimmed, ignoreCase = true) == true
                    }?.let { contact ->
                        AccountId.fromStringOrNull(contact.id)?.takeIf { it.prefix == IdPrefix.STANDARD }
                    }
                }?.let { Address.Standard(it) }
            }
            if (matchedAddress != null) {
                withContext(Dispatchers.Default) {
                    threadDatabase.getOrCreateThreadIdFor(matchedAddress)
                    openedDirectAddresses.update { it + matchedAddress }
                }
                return matchedAddress.address
            }
        }

        // Safe dummy fallback so invalid/arbitrary input never crashes.
        val id = "dummy-direct:${trimmed.lowercase(Locale.US)}"
        dummyConversations.update { current ->
            if (id in current) current else current + (id to Conversation(
                id = id,
                name = trimmed.ifBlank { "New Chat" },
                avatarSeed = trimmed.ifBlank { id },
                lastMessage = "",
                timestamp = "Now",
            ))
        }
        return id
    }

    // --- Dummy-only / safe no-op implementations for features outside Stage B 1:1 text ---

    override fun observeQuickReactionEmojis(): Flow<List<String>> =
        recentEmojiTrigger.map { recentEmojiPageModel.emoji }

    override suspend fun getEmojiPickerPages(): List<EmojiCategoryPage> = withContext(Dispatchers.Default) {
        val source = EmojiSource.latest
        val recentPage = EmojiCategoryPage(
            title = "Recently used",
            emojis = recentEmojiPageModel.emoji,
        )
        val categories = source.displayPages
            .mapNotNull { page ->
                val titleRes = runCatching { EmojiCategory.getCategoryLabel(page.iconAttr) }.getOrNull()
                    ?: return@mapNotNull null
                EmojiCategoryPage(
                    title = context.getString(titleRes),
                    emojis = page.displayEmoji.map { it.value },
                )
            }
            .filter { it.emojis.isNotEmpty() }
        listOf(recentPage) + categories
    }

    override suspend fun setReaction(conversationId: String, messageId: String, reaction: MessageReaction) {
        setReaction(conversationId, messageId, tapbackToEmoji(reaction))
    }

    override suspend fun setReaction(conversationId: String, messageId: String, emoji: String) {
        val parsedId = parseMessageId(messageId)
        val address = tryParseConversable(conversationId)
        if (parsedId != null && address != null && loginStateRepository.peekLoginState() != null) {
            withContext(Dispatchers.Default) {
                val author = loginStateRepository.getLocalNumber() ?: return@withContext
                val record = runCatching { mmsSmsDatabase.getMessageById(parsedId) }.getOrNull() ?: return@withContext
                val threadRecipient = recipientRepository.getRecipientSync(address)
                val blindedAuthor = if (address is Address.Community) {
                    resolveBlindedSelfKey(address, threadRecipient)
                } else {
                    null
                }
                val now = clock.currentTimeMillis()
                val originalAuthor = if (record.isOutgoing) {
                    blindedAuthor ?: author
                } else {
                    record.individualRecipient.address.address
                }
                val selfKeyForRecord = blindedAuthor ?: author
                val existingOwn = record.reactions.filter {
                    it.author == author || (blindedAuthor != null && it.author == blindedAuthor)
                }
                val alreadyHasSame = existingOwn.any { it.emoji == emoji }

                if (address is Address.Community) {
                    val serverId = lokiMessageDatabase.getServerID(record.messageId)
                    if (alreadyHasSame) {
                        reactionDatabase.deleteReaction(emoji, record.messageId, author)
                        reactionDatabase.updateAllCountFor(record.messageId, emoji, -1)
                        if (serverId != null) {
                            runCatching {
                                communityApiExecutor.execute(
                                    CommunityApiRequest(
                                        serverBaseUrl = address.serverUrl,
                                        api = deleteReactionApiFactory.create(
                                            room = address.room,
                                            messageId = serverId,
                                            emoji = emoji,
                                        ),
                                    )
                                )
                            }
                        }
                    } else {
                        val existingCount = record.reactions.firstOrNull {
                            it.messageId == record.messageId && it.emoji == emoji
                        }?.count ?: 0L
                        val addRecord = ReactionRecord(
                            messageId = record.messageId,
                            author = author,
                            emoji = emoji,
                            count = existingCount,
                            dateSent = now,
                            dateReceived = now,
                        )
                        reactionDatabase.addReaction(addRecord)
                        reactionDatabase.updateAllCountFor(record.messageId, emoji, 1)
                        recentEmojiPageModel.onEmojiUsed(emoji)
                        recentEmojiTrigger.update { it + 1 }
                        if (serverId != null) {
                            runCatching {
                                communityApiExecutor.execute(
                                    CommunityApiRequest(
                                        serverBaseUrl = address.serverUrl,
                                        api = addReactionApiFactory.create(
                                            room = address.room,
                                            messageId = serverId,
                                            emoji = emoji,
                                        ),
                                    )
                                )
                            }
                        }
                    }
                    return@withContext
                }

                existingOwn.forEach { prev ->
                    reactionDatabase.deleteReaction(prev.emoji, record.messageId, prev.author)
                    val removeMsg = VisibleMessage().apply {
                        sentTimestamp = now
                        this.reaction = Reaction.from(record.timestamp, originalAuthor, prev.emoji, false)
                    }
                    runCatching { messageSender.send(removeMsg, address) }
                }

                if (!alreadyHasSame) {
                    val addRecord = ReactionRecord(
                        messageId = record.messageId,
                        author = selfKeyForRecord,
                        emoji = emoji,
                        count = 1L,
                        dateSent = now,
                        dateReceived = now,
                    )
                    reactionDatabase.addReaction(addRecord)
                    recentEmojiPageModel.onEmojiUsed(emoji)
                    recentEmojiTrigger.update { it + 1 }
                    val addMsg = VisibleMessage().apply {
                        sentTimestamp = now
                        this.reaction = Reaction.from(record.timestamp, originalAuthor, emoji, true)
                    }
                    runCatching { messageSender.send(addMsg, address) }
                }
            }
            return
        }

        tapback@ run {
            emojiToTapback(emoji)?.let { tap ->
                dummyReactions.update { current ->
                    if (current[messageId] == tap) current - messageId else current + (messageId to tap)
                }
            }
        }
    }

    override suspend fun editMessage(conversationId: String, messageId: String, newText: String): Boolean {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return false
        val parsedId = parseMessageId(messageId)
        val address = tryParseConversable(conversationId)
        if (parsedId != null && address != null && loginStateRepository.peekLoginState() != null) {
            return withContext(Dispatchers.Default) {
                val record = runCatching { mmsSmsDatabase.getMessageById(parsedId) }.getOrNull() ?: return@withContext false
                val hasSlides = (record as? MmsMessageRecord)?.slideDeck?.slides?.isNotEmpty() == true
                val now = clock.currentTimeMillis()
                if (!record.isOutgoing || hasSlides || record.body.startsWith("\u2063")) return@withContext false
                if (!MessageEditProtocol.isWithinEditWindow(record.dateSent, now)) return@withContext false

                if (parsedId.mms) {
                    mmsDatabase.updateMessageBody(parsedId.id, trimmed)
                } else {
                    smsDatabase.updateMessageBody(parsedId.id, trimmed)
                }
                EditedMessageStore.markEdited(context, EditedMessageStore.keyFor(parsedId.mms, parsedId.id))
                editStateVersion.update { it + 1 }

                val editMsg = VisibleMessage().apply {
                    sentTimestamp = now
                    text = MessageEditProtocol.encode(record.dateSent, trimmed)
                    proStatusManager.addProFeatures(this)
                }
                runCatching { messageSender.send(editMsg, address) }
                true
            }
        }

        var edited = false
        dummyMessages.update { map ->
            val current = map[conversationId] ?: return@update map
            val updated = current.map { msg ->
                if (msg.id == messageId && msg.isFromMe && msg.type is MessageType.Text) {
                    edited = true
                    msg.copy(type = MessageType.Text(trimmed), isEdited = true)
                } else {
                    msg
                }
            }
            map + (conversationId to updated)
        }
        return edited
    }

    override suspend fun forwardMessage(
        sourceConversationId: String,
        messageId: String,
        targetConversationIds: List<String>,
    ) {
        if (targetConversationIds.isEmpty()) return
        val targets = targetConversationIds.distinct()
        val parsedId = parseMessageId(messageId)
        val sourceAddress = tryParseConversable(sourceConversationId)
        if (parsedId != null && sourceAddress != null && loginStateRepository.peekLoginState() != null) {
            val content = withContext(Dispatchers.Default) {
                val record = runCatching { mmsSmsDatabase.getMessageById(parsedId) }.getOrNull() ?: return@withContext null
                val slide = (record as? MmsMessageRecord)?.slideDeck?.slides?.firstOrNull()
                if (slide != null && slide.uri != null) {
                    val att = slide.asAttachment()
                    ForwardPayload.Media(
                        uriString = slide.uri.toString(),
                        mimeType = slide.contentType.takeIf { it.isNotBlank() },
                        fileName = slide.filename.takeIf { it.isNotBlank() },
                        isVoiceNote = att.isVoiceNote,
                        durationMs = att.audioDurationMs,
                        caption = record.body.takeIf { it.isNotBlank() },
                    )
                } else {
                    val mapped = mapBodyToMessageType(record.body, "", SessionJamBridge.state.value)
                    ForwardPayload.Typed(mapped)
                }
            }
            if (content != null) {
                targets.forEach { targetId ->
                    when (content) {
                        is ForwardPayload.Media -> sendMediaAttachment(
                            conversationId = targetId,
                            uriString = content.uriString,
                            mimeType = content.mimeType,
                            fileName = content.fileName,
                            isVoiceNote = content.isVoiceNote,
                            durationMs = content.durationMs,
                            caption = content.caption,
                        )
                        is ForwardPayload.Typed -> when (val t = content.type) {
                            is MessageType.Text -> sendTextMessage(targetId, t.text)
                            is MessageType.LinkPreview -> sendTextMessage(targetId, t.url)
                            is MessageType.SongCard -> sendSongCard(targetId, t.title, t.artist, t.mediaId, t.durationMs, t.thumbUrl)
                            is MessageType.JamInvite -> sendJamInvite(targetId, t.title)
                            is MessageType.Media -> Unit
                        }
                    }
                }
                return
            }
        }

        val dummySource = dummyMessages.value[sourceConversationId]?.firstOrNull { it.id == messageId } ?: return
        targets.forEach { targetId ->
            when (val t = dummySource.type) {
                is MessageType.Text -> sendTextMessage(targetId, t.text)
                is MessageType.LinkPreview -> sendTextMessage(targetId, t.url)
                is MessageType.SongCard -> sendSongCard(targetId, t.title, t.artist, t.mediaId, t.durationMs, t.thumbUrl)
                is MessageType.JamInvite -> sendJamInvite(targetId, t.title)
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

    override suspend fun saveMediaAttachment(conversationId: String, messageId: String): Boolean {
        val parsedId = parseMessageId(messageId) ?: return false
        return withContext(Dispatchers.IO) {
            val record = runCatching { mmsSmsDatabase.getMessageById(parsedId) }.getOrNull() as? MmsMessageRecord
                ?: return@withContext false
            val slide = record.slideDeck.slides.firstOrNull() ?: return@withContext false
            val uri = slide.uri ?: return@withContext false
            val contentType = slide.contentType.takeIf { it.isNotBlank() }
                ?: MediaUtil.getMimeType(context, uri)
                ?: "application/octet-stream"
            val filename = slide.filename.takeIf { it.isNotBlank() }
                ?: "attachment_${record.dateSent}"
            val savedDir = runCatching {
                SaveAttachmentTask.saveAttachment(
                    context,
                    SaveAttachmentTask.Attachment(uri, contentType, record.dateSent, filename),
                )
            }.getOrNull()
            if (savedDir != null) {
                dummySavedIds.update { it + messageId }
                true
            } else {
                false
            }
        }
    }

    private sealed interface ForwardPayload {
        data class Media(
            val uriString: String,
            val mimeType: String?,
            val fileName: String?,
            val isVoiceNote: Boolean,
            val durationMs: Long,
            val caption: String?,
        ) : ForwardPayload

        data class Typed(val type: MessageType) : ForwardPayload
    }

    override suspend fun toggleSaved(conversationId: String, messageId: String) {
        dummySavedIds.update { current ->
            if (messageId in current) current - messageId else current + messageId
        }
    }

    override suspend fun toggleJamJoined(conversationId: String, messageId: String) {
        val address = tryParseConversable(conversationId)
        if (address != null && loginStateRepository.peekLoginState() != null) {
            val invite = withContext(Dispatchers.Default) {
                val target = readSessionMessages(address, conversationId)
                    .firstOrNull { it.id == messageId }
                    ?.type as? MessageType.JamInvite
                if (target != null) {
                    val peerName = runCatching {
                        recipientRepository.getRecipientSync(address).displayName()
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: target.hostName
                    target to peerName
                } else {
                    null
                }
            }
            if (invite != null) {
                val (jamInvite, peerName) = invite
                val current = SessionJamBridge.state.value
                if (current.active && current.jamId == jamInvite.jamId) {
                    SessionJamBridge.endJam()
                } else {
                    SessionJamBridge.joinJam(
                        conversationId = conversationId,
                        jamId = jamInvite.jamId,
                        title = jamInvite.title,
                        peerName = peerName,
                    )
                }
                return
            }
        }

        dummyMessages.update { map ->
            val updated = map[conversationId]?.map { msg ->
                if (msg.id == messageId && msg.type is MessageType.JamInvite) {
                    val jam = msg.type as MessageType.JamInvite
                    val nowJoined = !jam.isJoined
                    msg.copy(
                        type = jam.copy(
                            isJoined = nowJoined,
                            listenerCount = max(1, jam.listenerCount + if (nowJoined) 1 else -1),
                        )
                    )
                } else {
                    msg
                }
            }
            if (updated == null) map else map + (conversationId to updated)
        }
    }

    override suspend fun createGroup(name: String, members: List<String>): String {
        val clean = name.trim().ifBlank { "New Group" }
        val id = "dummy-group:${clock.currentTimeMillis()}"
        dummyConversations.update { current ->
            current + (id to Conversation(
                id = id,
                name = clean,
                avatarSeed = clean,
                lastMessage = "Group created",
                timestamp = "Now",
                isGroup = true,
                participants = listOf(context.getString(R.string.you)) + members,
                admins = listOf(context.getString(R.string.you)),
            ))
        }
        return id
    }

    override suspend fun joinCommunity(url: String): String {
        val clean = url.trim().ifBlank { "https://session.community" }
        val name = clean.substringAfterLast('/').ifBlank { "Community" }
        val id = "dummy-community:${clean.hashCode()}"
        dummyConversations.update { current ->
            if (id in current) current else current + (id to Conversation(
                id = id,
                name = name,
                avatarSeed = clean,
                lastMessage = "Joined community",
                timestamp = "Now",
                isCommunity = true,
                communityUrl = clean,
            ))
        }
        return id
    }

    override suspend fun setDisappearing(
        conversationId: String,
        mode: DisappearingMode,
        duration: DisappearingDuration,
    ) {
        val address = tryParseConversable(conversationId)
        if (address != null && loginStateRepository.peekLoginState() != null) {
            withContext(Dispatchers.Default) {
                disappearingMessages.set(
                    address = address,
                    mode = uiToExpiryMode(mode, duration),
                    isGroup = address.isGroupOrCommunity,
                )
            }
            return
        }
        dummyDisappearing.update { it + (conversationId to (mode to duration)) }
    }

    override suspend fun leaveConversation(conversationId: String) {
        dummyConversations.update { it - conversationId }
        dummyMessages.update { it - conversationId }
    }

    // --- Helpers ---

    private fun tryParseConversable(raw: String): Address.Conversable? {
        return runCatching { Address.fromSerialized(raw) as? Address.Conversable }.getOrNull()
    }

    private fun tryParseStandardAddress(raw: String): Address.Standard? {
        val accountId = AccountId.fromStringOrNull(raw)?.takeIf { it.prefix == IdPrefix.STANDARD }
            ?: return tryParseConversable(raw) as? Address.Standard
        return Address.Standard(accountId)
    }

    private fun formatLastMessagePreview(lastMessage: MessageRecord?): String {
        if (lastMessage == null) return ""
        if (lastMessage.isDeleted) return context.getString(R.string.deleteMessageDeletedLocally)
        ListenTogetherPayload.formatFriendlyMessagePreview(lastMessage.body)?.let { return it }
        if (lastMessage.body.isNotBlank()) return lastMessage.body
        if (lastMessage.isOpenGroupInvitation) return "Community invitation"
        val firstSlide = (lastMessage as? MmsMessageRecord)?.slideDeck?.slides?.firstOrNull()
        if (firstSlide != null) {
            return firstSlide.body ?: "Attachment"
        }
        if (lastMessage.isMms) return "Attachment"
        return ""
    }

    private fun formatConversationTimestamp(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return if (
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        ) {
            formatTimeLabel(timestampMs)
        } else {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
        }
    }

    private fun calendarDayKey(timestampMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun formatDayLabel(timestampMs: Long, nowMs: Long = clock.currentTimeMillis()): String {
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return when {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Today"
            yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
            else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(timestampMs))
        }
    }

    private fun formatTimeLabel(timestampMs: Long): String {
        return runCatching { DateFormat.getTimeFormat(context).format(Date(timestampMs)) }
            .getOrElse { SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs)) }
    }

    private data class IndexedMessage(
        val message: Message,
        val isLocal: Boolean,
        val originalIndex: Int,
    )

    companion object {
        private const val TAG = "SessionChatRepository"
        private const val MESSAGE_HEADER_GAP_MS = 15 * 60 * 1000L

        /**
         * Merges Session DB messages and locally created non-Session messages sorted by
         * SnodeClock timestamp, with a stable tie-break (Session messages before local ones
         * at the exact same timestamp, preserving each source's original order).
         */
        internal fun mergeMessagesSorted(
            realMessages: List<Message>,
            localMessages: List<Message>,
        ): List<Message> {
            if (localMessages.isEmpty()) {
                return realMessages.withIndex()
                    .sortedWith(compareBy<IndexedValue<Message>> { it.value.timestampMs }.thenBy { it.index })
                    .map { it.value }
            }
            if (realMessages.isEmpty()) {
                return localMessages.withIndex()
                    .sortedWith(compareBy<IndexedValue<Message>> { it.value.timestampMs }.thenBy { it.index })
                    .map { it.value }
            }

            val combined = ArrayList<IndexedMessage>(realMessages.size + localMessages.size)
            realMessages.forEachIndexed { idx, msg ->
                combined.add(IndexedMessage(message = msg, isLocal = false, originalIndex = idx))
            }
            localMessages.forEachIndexed { idx, msg ->
                combined.add(IndexedMessage(message = msg, isLocal = true, originalIndex = idx))
            }
            return combined
                .sortedWith(
                    compareBy<IndexedMessage> { it.message.timestampMs }
                        .thenBy { it.isLocal }
                        .thenBy { it.originalIndex }
                )
                .map { it.message }
        }
    }
}
