package org.thoughtcrime.securesms.bitchord

import android.content.Context
import com.music.bitchord.data.chat.DeliveryStatus
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageType
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import network.loki.messenger.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.session.libsession.database.MessageDataProvider
import org.session.libsession.messaging.sending_receiving.MessageSender
import org.session.libsession.network.SnodeClock
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.database.MmsDatabase
import org.thoughtcrime.securesms.database.MmsSmsDatabase
import org.thoughtcrime.securesms.database.ReactionDatabase
import org.thoughtcrime.securesms.database.RecipientRepository
import org.thoughtcrime.securesms.database.RecipientSettingsDatabase
import org.thoughtcrime.securesms.database.SmsDatabase
import org.thoughtcrime.securesms.database.Storage
import org.thoughtcrime.securesms.database.ThreadDatabase
import org.thoughtcrime.securesms.dependencies.ConfigFactory
import org.thoughtcrime.securesms.pro.ProStatusManager
import org.thoughtcrime.securesms.repository.ConversationRepository
import org.thoughtcrime.securesms.sskenvironment.TypingStatusRepository

class SessionChatRepositoryOrderTest {

    @Test
    fun mergeMessagesSorted_ordersByTimestampAndAppliesStableTieBreak() {
        val convo = "05abcdef"
        val real = listOf(
            Message(
                id = "sms:10",
                conversationId = convo,
                senderName = "Alice",
                isFromMe = false,
                type = MessageType.Text("first real"),
                timestampMs = 1_000L,
            ),
            Message(
                id = "sms:9",
                conversationId = convo,
                senderName = "Alice",
                isFromMe = false,
                type = MessageType.Text("tied real 1"),
                timestampMs = 2_000L,
            ),
            Message(
                id = "sms:11",
                conversationId = convo,
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("tied real 2"),
                timestampMs = 2_000L,
            ),
            Message(
                id = "sms:12",
                conversationId = convo,
                senderName = "Alice",
                isFromMe = false,
                type = MessageType.Text("after song"),
                timestampMs = 3_000L,
            ),
        )
        val local = listOf(
            Message(
                id = "dummy:2500:1",
                conversationId = convo,
                senderName = "You",
                isFromMe = true,
                type = MessageType.SongCard("Track A", "Artist A"),
                timestampMs = 2_500L,
            ),
            Message(
                id = "dummy:2000:2",
                conversationId = convo,
                senderName = "You",
                isFromMe = true,
                type = MessageType.JamInvite("Jam", "You"),
                timestampMs = 2_000L,
            ),
            Message(
                id = "dummy:2000:3",
                conversationId = convo,
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("tied local 2"),
                timestampMs = 2_000L,
            ),
            Message(
                id = "dummy:500:4",
                conversationId = convo,
                senderName = "You",
                isFromMe = true,
                type = MessageType.Text("earliest local"),
                timestampMs = 500L,
            ),
        )

        val merged = SessionChatRepository.mergeMessagesSorted(real, local)

        assertEquals(
            listOf(
                "dummy:500:4",
                "sms:10",
                "sms:9",
                "sms:11",
                "dummy:2000:2",
                "dummy:2000:3",
                "dummy:2500:1",
                "sms:12",
            ),
            merged.map { it.id },
        )
    }

    @Test
    fun locallyCreatedNonSessionMessages_useSnodeClockAndEmitInSortedOrder() = runTest {
        val context: Context = mockk(relaxed = true) {
            every { getString(R.string.you) } returns "You"
        }
        var snodeNow = 2_000_000_000_000L
        val clock = mockk<SnodeClock> {
            every { currentTimeMillis() } answers { snodeNow }
        }
        val loginStateRepository = mockk<LoginStateRepository> {
            every { peekLoginState() } returns null
        }
        val typingStatusRepository = mockk<TypingStatusRepository> {
            every { typingThreads } returns androidx.lifecycle.MutableLiveData(emptySet())
        }
        val repo = SessionChatRepository(
            context = context,
            loginStateRepository = loginStateRepository,
            conversationRepository = mockk(relaxed = true),
            recipientRepository = mockk(relaxed = true),
            recipientSettingsDatabase = mockk {
                every { changeNotification } returns MutableSharedFlow()
            },
            threadDatabase = mockk {
                every { changeNotification } returns MutableSharedFlow()
            },
            smsDatabase = mockk {
                every { changeNotification } returns MutableSharedFlow()
            },
            mmsDatabase = mockk {
                every { changeNotification } returns MutableSharedFlow()
            },
            mmsSmsDatabase = mockk(relaxed = true),
            reactionDatabase = mockk(relaxed = true),
            storage = mockk(relaxed = true),
            configFactory = mockk(relaxed = true),
            messageDataProvider = mockk(relaxed = true),
            messageSender = mockk(relaxed = true),
            clock = clock,
            proStatusManager = mockk(relaxed = true),
            typingStatusRepository = typingStatusRepository,
            textSecurePreferences = mockk(relaxed = true),
            preferenceStorage = mockk(relaxed = true),
            pathManager = mockk(relaxed = true),
            clearDataUtils = mockk(relaxed = true),
            disappearingMessages = mockk(relaxed = true),
            lokiMessageDatabase = mockk(relaxed = true),
            recentEmojiPageModel = mockk(relaxed = true),
            communityApiExecutor = mockk(relaxed = true),
            addReactionApiFactory = mockk(relaxed = true),
            deleteReactionApiFactory = mockk(relaxed = true),
            resendMessageUtilities = mockk(relaxed = true),
            attachmentDownloadHandlerFactory = mockk(relaxed = true),
            groupManagerV2 = mockk(relaxed = true),
            openGroupManager = mockk(relaxed = true),
            mediaDatabase = mockk(relaxed = true),
            typingStatusSender = mockk(relaxed = true),
            groupDatabase = mockk(relaxed = true),
            attachmentProcessor = mockk(relaxed = true),
            serverApiExecutor = mockk(relaxed = true),
            fileUploadApiFactory = mockk(relaxed = true),
            localEncryptedFileOutputStreamFactory = mockk(relaxed = true),
            json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true },
        )

        val convoId = "dummy-direct:test"
        snodeNow = 2_000_000_002_000L
        repo.sendSongCard(convoId, "Song B", "Artist B", durationMs = 222_000L)
        snodeNow = 2_000_000_001_000L
        repo.sendJamInvite(convoId, "Jam A")
        snodeNow = 2_000_000_002_000L
        repo.sendTextMessage(convoId, "Same-ms text")

        val messages = repo.observeMessages(convoId).first()
        assertEquals(3, messages.size)
        assertEquals(2_000_000_001_000L, messages[0].timestampMs)
        assertEquals(MessageType.JamInvite("Jam A", "You"), messages[0].type)
        assertEquals(2_000_000_002_000L, messages[1].timestampMs)
        assertEquals(MessageType.SongCard("Song B", "Artist B", "3:42", durationMs = 222_000L), messages[1].type)
        assertEquals(2_000_000_002_000L, messages[2].timestampMs)
        assertEquals(MessageType.Text("Same-ms text"), messages[2].type)
        assertEquals(DeliveryStatus.SENT, messages[2].deliveryStatus)

        // Verify tapback <-> Session emoji mapping and Disappearing <-> ExpiryMode round-trips
        for (tapback in com.music.bitchord.data.chat.MessageReaction.entries) {
            val emoji = repo.tapbackToEmoji(tapback)
            assertEquals(tapback, repo.emojiToTapback(emoji))
        }
        val mode = repo.uiToExpiryMode(
            com.music.bitchord.data.chat.DisappearingMode.AFTER_READ,
            com.music.bitchord.data.chat.DisappearingDuration.M5,
        )
        assertEquals(
            com.music.bitchord.data.chat.DisappearingMode.AFTER_READ to com.music.bitchord.data.chat.DisappearingDuration.M5,
            repo.expiryModeToUi(mode),
        )
    }
}
