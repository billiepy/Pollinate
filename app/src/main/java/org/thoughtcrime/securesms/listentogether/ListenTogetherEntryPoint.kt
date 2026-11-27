package org.thoughtcrime.securesms.listentogether

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.session.libsession.messaging.sending_receiving.MessageSender
import org.session.libsession.network.SnodeClock
import org.thoughtcrime.securesms.auth.LoginStateRepository
import org.thoughtcrime.securesms.database.RecipientRepository
import org.thoughtcrime.securesms.preferences.PreferenceStorage

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ListenTogetherEntryPoint {
    fun snodeClock(): SnodeClock
    fun messageSender(): MessageSender
    fun preferenceStorage(): PreferenceStorage
    fun loginStateRepository(): LoginStateRepository
    fun recipientRepository(): RecipientRepository
}
