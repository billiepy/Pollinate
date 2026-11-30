package com.music.bitchord.ui.chats

import com.music.bitchord.AppBrand
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.data.chat.ChatBackend
import com.music.bitchord.data.chat.ChatSettingsState
import com.music.bitchord.data.chat.Conversation
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.QrCode
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.screens.GROUP_INSET
import com.music.bitchord.ui.screens.GroupShape
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsRow

enum class ChatSettingsDestination {
    STARRED_MESSAGES,
    NOTIFICATIONS,
    PRIVACY,
    CONVERSATIONS,
    BLOCKED_CONTACTS,
    RECOVERY_PASSWORD,
    ONION_PATH,
    HELP,
}

/**
 * Profile Card at the top of the merged Settings screen:
 * photo, name, Account ID (tap to copy), Edit Profile, and QR button.
 */
@Composable
fun ProfileSettingsCard(
    signedIn: Boolean,
    account: Account?,
    accountId: String,
    displayNameOverride: String? = null,
    avatarModel: Any? = null,
    onEditProfile: () -> Unit = {},
    onShowQr: () -> Unit,
    onCopyId: () -> Unit,
) {
    val savedDisplayName by AppSettings.displayName.collectAsStateWithLifecycle()
    val displayName = displayNameOverride?.takeIf { it.isNotBlank() }
        ?: account?.name?.takeIf { it.isNotBlank() }
        ?: savedDisplayName.takeIf { it.isNotBlank() }
        ?: "${AppBrand.NAME} Listener"
    val blue = imessageBlue()
    val photoModel = avatarModel ?: account?.thumbnailUrl

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onEditProfile)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (photoModel != null) {
            AsyncImage(
                model = photoModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .thumbnailBorder(CircleShape),
            )
        } else {
            Avatar(
                seed = displayName,
                size = 56.dp,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "ID: ${accountId.take(10)}…${accountId.takeLast(6)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onCopyId),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onEditProfile),
        ) {
            Icon(
                imageVector = SfIcons.Compose,
                contentDescription = "Edit Profile",
                tint = blue,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(blue.copy(alpha = 0.14f))
                .clickable(onClick = onShowQr),
        ) {
            Icon(
                imageVector = SfIcons.QrCode,
                contentDescription = "Account QR Code",
                tint = blue,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun EditProfileDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSaveName: (String) -> Unit,
    onEditPhotoInSession: () -> Unit,
) {
    var nameText by remember(initialName) { mutableStateOf(initialName) }
    val blue = imessageBlue()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    singleLine = true,
                    label = { Text("Display name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                            onDismiss()
                            onEditPhotoInSession()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = SfIcons.Camera,
                        contentDescription = null,
                        tint = blue,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Change or Remove Profile Photo",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nameText.trim().isNotEmpty(),
                onClick = {
                    val trimmed = nameText.trim()
                    if (trimmed.isNotEmpty()) {
                        onSaveName(trimmed)
                    }
                    onDismiss()
                },
            ) {
                Text("Save", color = blue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

/**
 * Chat section in the merged Settings screen:
 * Notifications, Privacy, Conversations, Blocked Contacts, Recovery Password, Onion Path.
 */
@Composable
fun MergedChatSettingsSection(
    blockedCount: Int,
    starredCount: Int = 0,
    settings: ChatSettingsState = ChatSettingsState(),
    onOpenDestination: (ChatSettingsDestination) -> Unit,
) {
    SettingsGroup(header = "Chat") {
        SettingsRow(
            icon = SfIcons.StarFill,
            title = "Starred Messages",
            value = if (starredCount > 0) starredCount.toString() else "None",
            onClick = { onOpenDestination(ChatSettingsDestination.STARRED_MESSAGES) },
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Bell,
            title = "Notifications",
            value = when {
                !settings.notificationsEnabled -> "Off"
                settings.fastModeNotifications -> "Instant"
                else -> "Standard"
            },
            onClick = { onOpenDestination(ChatSettingsDestination.NOTIFICATIONS) },
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Lock,
            title = "Privacy",
            onClick = { onOpenDestination(ChatSettingsDestination.PRIVACY) },
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Chats,
            title = "Conversations",
            onClick = { onOpenDestination(ChatSettingsDestination.CONVERSATIONS) },
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Block,
            title = "Blocked Contacts",
            value = if (blockedCount > 0) blockedCount.toString() else "None",
            onClick = { onOpenDestination(ChatSettingsDestination.BLOCKED_CONTACTS) },
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Key,
            title = "Recovery Password",
            onClick = { onOpenDestination(ChatSettingsDestination.RECOVERY_PASSWORD) },
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Network,
            title = "Onion Path",
            value = settings.onionPathStatusLabel,
            onClick = { onOpenDestination(ChatSettingsDestination.ONION_PATH) },
        )
    }
}

/**
 * App section in the merged Settings screen: Appearance, Help, Clear Data.
 */
@Composable
fun MergedAppSettingsSection(
    onOpenAppearance: () -> Unit,
    onOpenHelp: () -> Unit,
    onClearData: () -> Unit,
) {
    SettingsGroup(header = "App") {
        SettingsRow(
            icon = SfIcons.Appearance,
            title = "Appearance",
            onClick = onOpenAppearance,
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Help,
            title = "Help",
            onClick = onOpenHelp,
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.DeleteSweep,
            title = "Clear Data",
            onClick = onClearData,
        )
    }
}

@Composable
fun AccountQrDialog(
    displayName: String,
    accountId: String,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val blue = imessageBlue()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = displayName,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                QrCode(
                    content = accountId,
                    size = 190.dp,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = accountId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (ChatBackend.settingsNavigator != null) {
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = {
                        onDismiss()
                        ChatBackend.settingsNavigator?.openQrScanner(context)
                    }) {
                        Text("Open Full QR / Scanner", color = blue)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = blue)
            }
        },
        dismissButton = {
            TextButton(onClick = { clipboard.setText(AnnotatedString(accountId)) }) {
                Text("Copy ID", color = blue)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSettingsSubSheet(
    destination: ChatSettingsDestination?,
    settings: ChatSettingsState,
    blockedContacts: List<Conversation>,
    starredMessages: List<com.music.bitchord.data.chat.StarredMessageItem> = emptyList(),
    appVersion: String,
    onUnblock: (String) -> Unit,
    onUnstar: (conversationId: String, messageId: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    if (destination == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val chatRepo = ChatBackend.repository
    val blue = imessageBlue()
    var revealPhrase by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isChatDarkTheme()) MaterialTheme.colorScheme.surface else Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
            ) {
                Text(
                    text = when (destination) {
                        ChatSettingsDestination.STARRED_MESSAGES -> "Starred Messages"
                        ChatSettingsDestination.NOTIFICATIONS -> "Notifications"
                        ChatSettingsDestination.PRIVACY -> "Privacy"
                        ChatSettingsDestination.CONVERSATIONS -> "Conversations"
                        ChatSettingsDestination.BLOCKED_CONTACTS -> "Blocked Contacts"
                        ChatSettingsDestination.RECOVERY_PASSWORD -> "Recovery Password"
                        ChatSettingsDestination.ONION_PATH -> "Onion Path"
                        ChatSettingsDestination.HELP -> "Help"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = blue,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            Spacer(Modifier.height(12.dp))

            when (destination) {
                ChatSettingsDestination.STARRED_MESSAGES -> {
                    if (starredMessages.isEmpty()) {
                        Text(
                            text = "No starred messages yet. Tap & hold any message to Star it locally.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 18.dp),
                        )
                    } else {
                        SettingsGroup(topSpacing = 0.dp) {
                            starredMessages.forEachIndexed { idx, item ->
                                val preview = when (val t = item.message.type) {
                                    is com.music.bitchord.data.chat.MessageType.Text -> t.text
                                    is com.music.bitchord.data.chat.MessageType.LinkPreview -> t.url
                                    is com.music.bitchord.data.chat.MessageType.SongCard -> "${t.title} — ${t.artist}"
                                    is com.music.bitchord.data.chat.MessageType.JamInvite -> "Jam: ${t.title}"
                                    is com.music.bitchord.data.chat.MessageType.CommunityInvite -> "Community: ${t.name}"
                                    is com.music.bitchord.data.chat.MessageType.Media -> t.caption?.takeIf { it.isNotBlank() } ?: t.fileName.ifBlank { t.kind.name.lowercase() }
                                    is com.music.bitchord.data.chat.MessageType.MediaAlbum -> t.caption?.takeIf { it.isNotBlank() } ?: "${t.items.size} items"
                                }
                                SettingsRow(
                                    icon = SfIcons.StarFill,
                                    title = "${item.message.senderName} · ${item.conversationName}",
                                    subtitle = preview,
                                    trailing = {
                                        Text(
                                            text = "Unstar",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = blue,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onUnstar(item.conversationId, item.message.id) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    },
                                    onClick = {
                                        clipboard.setText(AnnotatedString(preview))
                                    },
                                )
                                if (idx < starredMessages.lastIndex) RowDivider()
                            }
                        }
                    }
                }
                ChatSettingsDestination.NOTIFICATIONS -> {
                    SettingsGroup(topSpacing = 0.dp) {
                        SettingsRow(
                            icon = SfIcons.Bell,
                            title = "Message Notifications",
                            trailing = {
                                IosSwitch(
                                    checked = settings.notificationsEnabled,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(notificationsEnabled = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(notificationsEnabled = !it.notificationsEnabled) }
                                }
                            },
                        )
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.Bubble,
                            title = "Show Previews",
                            trailing = {
                                IosSwitch(
                                    checked = settings.messagePreviews,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(messagePreviews = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(messagePreviews = !it.messagePreviews) }
                                }
                            },
                        )
                    }
                }

                ChatSettingsDestination.PRIVACY -> {
                    val context = LocalContext.current
                    SettingsGroup(topSpacing = 0.dp) {
                        SettingsRow(
                            icon = SfIcons.CheckCircleFill,
                            title = "Read Receipts",
                            trailing = {
                                IosSwitch(
                                    checked = settings.readReceipts,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(readReceipts = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(readReceipts = !it.readReceipts) }
                                }
                            },
                        )
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.Compose,
                            title = "Typing Indicators",
                            trailing = {
                                IosSwitch(
                                    checked = settings.typingIndicators,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(typingIndicators = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(typingIndicators = !it.typingIndicators) }
                                }
                            },
                        )
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.Link,
                            title = "Link Previews",
                            trailing = {
                                IosSwitch(
                                    checked = settings.linkPreviews,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(linkPreviews = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(linkPreviews = !it.linkPreviews) }
                                }
                            },
                        )
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.Lock,
                            title = "Screen Lock",
                            subtitle = if (settings.screenLockAvailable) null else "Set a device PIN or biometric lock first",
                            enabled = settings.screenLockAvailable,
                            trailing = {
                                IosSwitch(
                                    checked = settings.screenLock && settings.screenLockAvailable,
                                    enabled = settings.screenLockAvailable,
                                    onCheckedChange = { v ->
                                        if (settings.screenLockAvailable) {
                                            scope.launch { chatRepo.updateSettings { it.copy(screenLock = v) } }
                                        }
                                    },
                                )
                            },
                            onClick = {
                                if (settings.screenLockAvailable) {
                                    scope.launch {
                                        chatRepo.updateSettings { it.copy(screenLock = !it.screenLock) }
                                    }
                                }
                            },
                        )
                    }
                    if (ChatBackend.settingsNavigator != null) {
                        SettingsGroup {
                            SettingsRow(
                                icon = SfIcons.Settings,
                                title = "More Privacy Settings",
                                onClick = {
                                    onDismiss()
                                    ChatBackend.settingsNavigator?.openPrivacy(context)
                                },
                            )
                        }
                    }
                }

                ChatSettingsDestination.CONVERSATIONS -> {
                    val context = LocalContext.current
                    SettingsGroup(topSpacing = 0.dp) {
                        SettingsRow(
                            icon = SfIcons.SendUp,
                            title = "Enter Key Sends",
                            trailing = {
                                IosSwitch(
                                    checked = settings.enterToSend,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(enterToSend = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(enterToSend = !it.enterToSend) }
                                }
                            },
                        )
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.Mic,
                            title = "Auto-Play Audio Messages",
                            trailing = {
                                IosSwitch(
                                    checked = settings.autoplayAudio,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(autoplayAudio = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(autoplayAudio = !it.autoplayAudio) }
                                }
                            },
                        )
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.DeleteSweep,
                            title = "Trim Old Conversations",
                            trailing = {
                                IosSwitch(
                                    checked = settings.trimThreads,
                                    onCheckedChange = { v ->
                                        scope.launch { chatRepo.updateSettings { it.copy(trimThreads = v) } }
                                    },
                                )
                            },
                            onClick = {
                                scope.launch {
                                    chatRepo.updateSettings { it.copy(trimThreads = !it.trimThreads) }
                                }
                            },
                        )
                    }
                    if (ChatBackend.settingsNavigator != null) {
                        SettingsGroup {
                            SettingsRow(
                                icon = SfIcons.Settings,
                                title = "More Conversation Settings",
                                onClick = {
                                    onDismiss()
                                    ChatBackend.settingsNavigator?.openConversations(context)
                                },
                            )
                        }
                    }
                }

                ChatSettingsDestination.BLOCKED_CONTACTS -> {
                    val context = LocalContext.current
                    if (blockedContacts.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PAGE_GUTTER, vertical = 40.dp),
                        ) {
                            Text(
                                text = "No blocked contacts",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        SettingsGroup(topSpacing = 0.dp) {
                            blockedContacts.forEachIndexed { idx, contact ->
                                if (idx > 0) RowDivider()
                                SettingsRow(
                                    iconContent = { Avatar(seed = contact.avatarSeed, size = 34.dp) },
                                    title = contact.name,
                                    trailing = {
                                        Text(
                                            text = "Unblock",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = blue,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onUnblock(contact.id) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                    if (ChatBackend.settingsNavigator != null) {
                        SettingsGroup {
                            SettingsRow(
                                icon = SfIcons.Block,
                                title = "Manage Blocked Contacts in Session",
                                onClick = {
                                    onDismiss()
                                    ChatBackend.settingsNavigator?.openBlockedContacts(context)
                                },
                            )
                        }
                    }
                }

                ChatSettingsDestination.RECOVERY_PASSWORD -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER)
                            .clip(GroupShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(16.dp),
                    ) {
                        Text(
                            text = if (revealPhrase) settings.recoveryPhrase else "•••• •••• •••• •••• •••• •••• •••• ••••",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .clickable { revealPhrase = !revealPhrase },
                            ) {
                                Text(
                                    text = if (revealPhrase) "Hide" else "Reveal",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(blue)
                                    .clickable { clipboard.setText(AnnotatedString(settings.recoveryPhrase)) },
                            ) {
                                Text(
                                    text = "Copy",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                ChatSettingsDestination.ONION_PATH -> {
                    SettingsGroup(
                        topSpacing = 0.dp,
                        footer = "Traffic is routed through three independent relays in this demo view.",
                    ) {
                        SettingsRow(icon = SfIcons.Network, title = "Device", value = "Connected")
                        RowDivider()
                        SettingsRow(icon = SfIcons.Shield, title = "Entry Node", value = "Frankfurt")
                        RowDivider()
                        SettingsRow(icon = SfIcons.Shield, title = "Middle Node", value = "Zurich")
                        RowDivider()
                        SettingsRow(icon = SfIcons.Shield, title = "Exit Node", value = "Helsinki")
                        RowDivider()
                        SettingsRow(icon = SfIcons.Dns, title = "Swarm", value = "${AppBrand.NAME} Relay")
                    }
                }

                ChatSettingsDestination.HELP -> {
                    val context = LocalContext.current
                    SettingsGroup(topSpacing = 0.dp) {
                        SettingsRow(icon = SfIcons.Info, title = "Version", value = appVersion)
                        RowDivider()
                        SettingsRow(icon = SfIcons.Help, title = "FAQ & Support", value = "pollinate.in")
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.Notes,
                            title = "Session Help & Debug Logs",
                            onClick = {
                                ChatBackend.settingsNavigator?.let { nav ->
                                    onDismiss()
                                    nav.openHelp(context)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
