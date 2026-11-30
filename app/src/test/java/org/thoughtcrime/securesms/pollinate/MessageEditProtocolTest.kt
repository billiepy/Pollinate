package org.thoughtcrime.securesms.pollinate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageEditProtocolTest {

    @Test
    fun `encode and parse round-trip EDIT1 payload`() {
        val originalTs = 1_760_000_123_456L
        val updatedText = "Updated lyrics on track #2"
        val wire = MessageEditProtocol.encode(originalTs, updatedText)

        assertTrue(wire.startsWith(MessageEditProtocol.PREFIX_EDIT1))
        val parsed = MessageEditProtocol.parse(wire)
        assertNotNull(parsed)
        assertEquals(originalTs, parsed?.targetSentTimestamp)
        assertEquals(updatedText, parsed?.text)
    }

    @Test
    fun `parse rejects non-edit or malformed payloads`() {
        assertNull(MessageEditProtocol.parse(null))
        assertNull(MessageEditProtocol.parse("Hello world"))
        assertNull(MessageEditProtocol.parse("${MessageEditProtocol.PREFIX_EDIT1}not-json"))
        assertNull(MessageEditProtocol.parse("${MessageEditProtocol.PREFIX_EDIT1}{\"targetSentTimestamp\":0,\"text\":\"hi\"}"))
        assertNull(MessageEditProtocol.parse("${MessageEditProtocol.PREFIX_EDIT1}{\"targetSentTimestamp\":12345,\"text\":\"   \"}"))
    }

    @Test
    fun `canApplyEdit rejects edits from anyone other than the original sender`() {
        val originalTs = 1_760_000_000_000L
        val withinWindow = originalTs + 60_000L

        assertFalse(
            MessageEditProtocol.canApplyEdit(
                editSender = "05bbbbbbbbbbbbbbbb",
                originalSender = "05aaaaaaaaaaaaaaaa",
                isOutgoingOriginal = false,
                isEditFromSelf = false,
                targetSentTimestamp = originalTs,
                nowMs = withinWindow,
                isEligibleTextMessage = true,
            ),
        )

        assertFalse(
            MessageEditProtocol.canApplyEdit(
                editSender = "05bbbbbbbbbbbbbbbb",
                originalSender = "05self",
                isOutgoingOriginal = true,
                isEditFromSelf = false,
                targetSentTimestamp = originalTs,
                nowMs = withinWindow,
                isEligibleTextMessage = true,
            ),
        )

        assertFalse(
            MessageEditProtocol.canApplyEdit(
                editSender = "05self",
                originalSender = "05aaaaaaaaaaaaaaaa",
                isOutgoingOriginal = false,
                isEditFromSelf = true,
                targetSentTimestamp = originalTs,
                nowMs = withinWindow,
                isEligibleTextMessage = true,
            ),
        )
    }

    @Test
    fun `canApplyEdit enforces 24 hour window and accepts original sender`() {
        val originalTs = 1_760_000_000_000L
        val at23Hours = originalTs + 23L * 60L * 60L * 1000L
        val after25Hours = originalTs + 25L * 60L * 60L * 1000L

        assertTrue(
            MessageEditProtocol.canApplyEdit(
                editSender = "05aaaaaaaaaaaaaaaa",
                originalSender = "05AAAAAAAAAAAAAAAA",
                isOutgoingOriginal = false,
                isEditFromSelf = false,
                targetSentTimestamp = originalTs,
                nowMs = at23Hours,
                isEligibleTextMessage = true,
            ),
        )

        assertTrue(
            MessageEditProtocol.canApplyEdit(
                editSender = "05self",
                originalSender = "05self",
                isOutgoingOriginal = true,
                isEditFromSelf = true,
                targetSentTimestamp = originalTs,
                nowMs = at23Hours,
                isEligibleTextMessage = true,
            ),
        )

        assertFalse(
            MessageEditProtocol.canApplyEdit(
                editSender = "05aaaaaaaaaaaaaaaa",
                originalSender = "05aaaaaaaaaaaaaaaa",
                isOutgoingOriginal = false,
                isEditFromSelf = false,
                targetSentTimestamp = originalTs,
                nowMs = after25Hours,
                isEligibleTextMessage = true,
            ),
        )
    }
}
