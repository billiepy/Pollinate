package org.thoughtcrime.securesms.pollinate

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.session.libsession.network.SnodeClock
import org.session.libsession.utilities.Address
import org.session.libsignal.utilities.Log
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.database.MmsDatabase
import org.thoughtcrime.securesms.database.MmsSmsDatabase
import org.thoughtcrime.securesms.database.SmsDatabase
import org.thoughtcrime.securesms.database.ThreadDatabase
import org.thoughtcrime.securesms.database.getThreadId
import org.thoughtcrime.securesms.database.model.MmsMessageRecord

/**
 * App-level message editing wire format and validation rules:
 * `"\u2063EDIT1:" + JSON { targetSentTimestamp, text }`.
 */
object MessageEditProtocol {
    const val PREFIX_EDIT1 = "\u2063EDIT1:"
    const val EDIT_WINDOW_MS = 24L * 60L * 60L * 1000L
    private const val ALLOWED_CLOCK_SKEW_MS = 5L * 60L * 1000L

    private val json = Json { ignoreUnknownKeys = true }

    data class EditPayload(
        val targetSentTimestamp: Long,
        val text: String,
    )

    fun encode(targetSentTimestamp: Long, text: String): String {
        val obj = buildJsonObject {
            put("targetSentTimestamp", targetSentTimestamp)
            put("text", text)
        }
        return PREFIX_EDIT1 + obj.toString()
    }

    fun parse(body: String?): EditPayload? {
        if (body == null || !body.startsWith(PREFIX_EDIT1)) return null
        val rawJson = body.removePrefix(PREFIX_EDIT1)
        return try {
            val obj = json.parseToJsonElement(rawJson) as? JsonObject ?: return null
            val targetTs = (obj["targetSentTimestamp"] as? JsonPrimitive)?.longOrNull ?: return null
            val text = (obj["text"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (targetTs <= 0L || text.isEmpty()) return null
            EditPayload(targetSentTimestamp = targetTs, text = text)
        } catch (_: Exception) {
            null
        }
    }

    fun isWithinEditWindow(targetSentTimestamp: Long, nowMs: Long): Boolean {
        if (targetSentTimestamp <= 0L) return false
        val age = nowMs - targetSentTimestamp
        return age in -ALLOWED_CLOCK_SKEW_MS..EDIT_WINDOW_MS
    }

    fun canApplyEdit(
        editSender: String?,
        originalSender: String?,
        isOutgoingOriginal: Boolean,
        isEditFromSelf: Boolean,
        targetSentTimestamp: Long,
        nowMs: Long,
        isEligibleTextMessage: Boolean,
    ): Boolean {
        if (!isEligibleTextMessage) return false
        if (!isWithinEditWindow(targetSentTimestamp, nowMs)) return false
        return if (isEditFromSelf) {
            isOutgoingOriginal
        } else {
            if (isOutgoingOriginal) return false
            val e = editSender?.trim().orEmpty()
            val o = originalSender?.trim().orEmpty()
            e.isNotEmpty() && o.isNotEmpty() && e.equals(o, ignoreCase = true)
        }
    }
}

/**
 * Persists edited message markers (`"sms:<id>"` / `"mms:<id>"`) without altering Session's DB schema.
 */
object EditedMessageStore {
    private const val PREFS_NAME = "pollinate_edited_messages"
    private const val KEY_IDS = "edited_ids"
    private val lock = Any()

    @Volatile
    private var cachedIds: Set<String>? = null

    fun keyFor(isMms: Boolean, rowId: Long): String =
        "${if (isMms) "mms" else "sms"}:$rowId"

    fun markEdited(context: Context, key: String) {
        synchronized(lock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val current = cachedIds ?: prefs.getStringSet(KEY_IDS, emptySet()).orEmpty()
            if (key in current) return
            val updated = current + key
            cachedIds = updated
            prefs.edit().putStringSet(KEY_IDS, updated).apply()
        }
    }

    fun isEdited(context: Context, key: String): Boolean {
        val current = cachedIds ?: synchronized(lock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().also { cachedIds = it }
        }
        return key in current
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MessageEditEntryPoint {
    fun threadDatabase(): ThreadDatabase
    fun mmsSmsDatabase(): MmsSmsDatabase
    fun smsDatabase(): SmsDatabase
    fun mmsDatabase(): MmsDatabase
    fun snodeClock(): SnodeClock
    fun loginStateRepository(): LoginStateRepository
}

object MessageEditHandler {
    private const val TAG = "MessageEditHandler"

    fun onEditReceived(
        context: Context,
        threadAddress: Address.Conversable,
        sender: String?,
        isSenderSelf: Boolean,
        body: String,
    ) {
        val payload = MessageEditProtocol.parse(body) ?: return
        try {
            val ep = EntryPoints.get(context.applicationContext, MessageEditEntryPoint::class.java)
            val threadId = ep.threadDatabase().getThreadId(threadAddress) ?: return
            val mmsSmsDb = ep.mmsSmsDatabase()
            val nowMs = ep.snodeClock().currentTimeMillis()

            val targetRecord = (sender?.let {
                mmsSmsDb.getMessageFor(threadId, payload.targetSentTimestamp, it, false)
            } ?: if (isSenderSelf) {
                mmsSmsDb.getMessageForTimestamp(threadId, payload.targetSentTimestamp)
            } else {
                null
            }) ?: return

            val hasAttachments = (targetRecord as? MmsMessageRecord)?.slideDeck?.slides?.isNotEmpty() == true
            val isEligibleText = !targetRecord.isDeleted &&
                !targetRecord.isControlMessage &&
                !targetRecord.isUnsupportedMessage &&
                !hasAttachments &&
                !targetRecord.body.startsWith("\u2063")

            val originalSender = if (targetRecord.isOutgoing) {
                ep.loginStateRepository().getLocalNumber()
            } else {
                targetRecord.individualRecipient.address.address
            }

            val allowed = MessageEditProtocol.canApplyEdit(
                editSender = sender,
                originalSender = originalSender,
                isOutgoingOriginal = targetRecord.isOutgoing,
                isEditFromSelf = isSenderSelf,
                targetSentTimestamp = payload.targetSentTimestamp,
                nowMs = nowMs,
                isEligibleTextMessage = isEligibleText,
            )
            if (!allowed) {
                Log.w(TAG, "Ignoring unauthorized or expired edit for ts=${payload.targetSentTimestamp}")
                return
            }

            EditedMessageStore.markEdited(
                context = context,
                key = EditedMessageStore.keyFor(targetRecord.isMms, targetRecord.id),
            )
            if (targetRecord.isMms) {
                ep.mmsDatabase().updateMessageBody(targetRecord.id, payload.text)
            } else {
                ep.smsDatabase().updateMessageBody(targetRecord.id, payload.text)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed handling incoming edit", t)
        }
    }
}
