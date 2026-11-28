package org.thoughtcrime.securesms.listentogether

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.session.libsession.messaging.sending_receiving.MessageSender
import org.session.libsession.network.SnodeClock
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.database.MmsSmsDatabase
import org.thoughtcrime.securesms.database.RecipientRepository
import org.thoughtcrime.securesms.database.SmsDatabase
import org.thoughtcrime.securesms.database.Storage
import org.thoughtcrime.securesms.database.ThreadDatabase
import org.thoughtcrime.securesms.preferences.PreferenceStorage
import org.thoughtcrime.securesms.pro.ProStatusManager
import org.thoughtcrime.securesms.repository.ConversationRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ListenTogetherEntryPoint {
    fun snodeClock(): SnodeClock
    fun messageSender(): MessageSender
    fun preferenceStorage(): PreferenceStorage
    fun loginStateRepository(): LoginStateRepository
    fun conversationRepository(): ConversationRepository
    fun recipientRepository(): RecipientRepository
    fun threadDatabase(): ThreadDatabase
    fun smsDatabase(): SmsDatabase
    fun mmsSmsDatabase(): MmsSmsDatabase
    fun storage(): Storage
    fun proStatusManager(): ProStatusManager
}
