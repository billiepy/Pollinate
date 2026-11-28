package org.thoughtcrime.securesms.bitchord

import com.music.bitchord.data.chat.EmbeddedLinkPreview
import com.music.bitchord.data.chat.FakeChatRepository
import com.music.bitchord.data.chat.ForwardAndStarLogic
import com.music.bitchord.data.chat.MediaAlbumItem
import com.music.bitchord.data.chat.MediaAttachmentKind
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForwardAndStarLogicTest {

    @Test
    fun `buildForwardPayloads extracts text links media and albums cleanly`() {
        val messages = listOf(
            Message(
                id = "m1",
                conversationId = "c1",
                senderName = "A",
                isFromMe = false,
                type = MessageType.Text("Hello world"),
            ),
            Message(
                id = "m2",
                conversationId = "c1",
                senderName = "A",
                isFromMe = false,
                type = MessageType.MediaAlbum(
                    items = listOf(
                        MediaAlbumItem(MediaAttachmentKind.PHOTO, "content://1"),
                        MediaAlbumItem(MediaAttachmentKind.PHOTO, "content://2"),
                    ),
                    caption = "Trip photos",
                ),
            ),
            Message(
                id = "m3",
                conversationId = "c1",
                senderName = "A",
                isFromMe = false,
                type = MessageType.CommunityInvite("Music", "https://example.org/music"),
            ),
        )
        assertEquals(
            listOf("Hello world", "Trip photos", "Join community Music: https://example.org/music"),
            ForwardAndStarLogic.buildForwardPayloads(messages),
        )
    }

    @Test
    fun `toggleStar flips membership idempotently`() {
        val (s1, added) = ForwardAndStarLogic.toggleStar(emptySet(), "mms:10")
        assertTrue(added)
        assertTrue("mms:10" in s1)

        val (s2, removed) = ForwardAndStarLogic.toggleStar(s1, "mms:10")
        assertFalse(removed)
        assertFalse("mms:10" in s2)
    }

    @Test
    fun `fake repository star forward wallpaper and tabs work end to end`() = runBlocking {
        val repo = FakeChatRepository()
        val convs = repo.observeConversations().first()
        val targetA = convs[0].id
        val targetB = convs[1].id

        repo.sendTextMessage(targetA, "Star this text")
        val msgsA = repo.observeMessages(targetA).first()
        val lastId = msgsA.last().id

        repo.toggleStarred(targetA, lastId)
        val starred = repo.observeStarredMessages().first()
        assertTrue(starred.any { it.message.id == lastId && it.message.isStarred })

        repo.toggleStarred(targetA, lastId)
        assertFalse(repo.observeStarredMessages().first().any { it.message.id == lastId })

        val beforeCountB = repo.observeMessages(targetB).first().size
        repo.forwardMessages(targetA, listOf(lastId), listOf(targetB))
        val afterB = repo.observeMessages(targetB).first()
        assertEquals(beforeCountB + 1, afterB.size)
        assertEquals("Star this text", (afterB.last().type as MessageType.Text).text)

        repo.setConversationWallpaper(targetA, "emerald_depth")
        assertEquals(
            "emerald_depth",
            repo.observeConversations().first().first { it.id == targetA }.wallpaperId,
        )
    }
}
