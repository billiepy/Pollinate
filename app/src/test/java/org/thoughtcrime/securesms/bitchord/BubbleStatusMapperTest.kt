package org.thoughtcrime.securesms.bitchord

import com.music.bitchord.data.chat.BubbleStatusMapper
import com.music.bitchord.data.chat.DeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BubbleStatusMapperTest {

    @Test
    fun `no invented delivered state exists`() {
        val names = DeliveryStatus.entries.map { it.name }
        assertFalse(names.contains("DELIVERED"))
        assertEquals(listOf("SENDING", "SENT", "READ", "FAILED"), names)
    }

    @Test
    fun `failed or syncFailed always maps to FAILED`() {
        assertEquals(
            DeliveryStatus.FAILED,
            BubbleStatusMapper.mapOutgoingStatus(
                isFailed = true,
                isSyncFailed = false,
                isPending = false,
                isSending = false,
                isSent = true,
                isRead = true,
                ourReadReceiptsEnabled = true,
            ),
        )
        assertEquals(
            DeliveryStatus.FAILED,
            BubbleStatusMapper.mapOutgoingStatus(
                isFailed = false,
                isSyncFailed = true,
                isPending = true,
                isSending = false,
                isSent = false,
                isRead = false,
                ourReadReceiptsEnabled = false,
            ),
        )
    }

    @Test
    fun `pending or sending maps to SENDING`() {
        assertEquals(
            DeliveryStatus.SENDING,
            BubbleStatusMapper.mapOutgoingStatus(
                isFailed = false,
                isSyncFailed = false,
                isPending = true,
                isSending = false,
                isSent = false,
                isRead = false,
                ourReadReceiptsEnabled = true,
            ),
        )
        assertEquals(
            DeliveryStatus.SENDING,
            BubbleStatusMapper.mapOutgoingStatus(
                isFailed = false,
                isSyncFailed = false,
                isPending = false,
                isSending = true,
                isSent = false,
                isRead = false,
                ourReadReceiptsEnabled = false,
            ),
        )
    }

    @Test
    fun `read requires both sides read receipts enabled otherwise shows SENT`() {
        assertEquals(
            DeliveryStatus.READ,
            BubbleStatusMapper.mapOutgoingStatus(
                isFailed = false,
                isSyncFailed = false,
                isPending = false,
                isSending = false,
                isSent = true,
                isRead = true,
                ourReadReceiptsEnabled = true,
            ),
        )
        assertEquals(
            DeliveryStatus.SENT,
            BubbleStatusMapper.mapOutgoingStatus(
                isFailed = false,
                isSyncFailed = false,
                isPending = false,
                isSending = false,
                isSent = true,
                isRead = true,
                ourReadReceiptsEnabled = false,
            ),
        )
        assertEquals(
            DeliveryStatus.SENT,
            BubbleStatusMapper.mapOutgoingStatus(
                isFailed = false,
                isSyncFailed = false,
                isPending = false,
                isSending = false,
                isSent = true,
                isRead = false,
                ourReadReceiptsEnabled = true,
            ),
        )
    }
}
