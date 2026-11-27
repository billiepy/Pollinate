package com.music.bitchord.ui.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.data.chat.DisappearingDuration
import com.music.bitchord.data.chat.DisappearingMode
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageType
import com.music.bitchord.data.chat.NotificationLevel
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.AccentRed

private val DETAILS_DESTRUCTIVE_RED = Color(0xFFFF3B30)

private val SharedMediaGradients = listOf(
    listOf(Color(0xFF5E5CE6), Color(0xFF32ADE6)),
    listOf(Color(0xFF30D158), Color(0xFF0A84FF)),
    listOf(Color(0xFFBF5AF2), Color(0xFF5E5CE6)),
    listOf(Color(0xFF2C2C34), Color(0xFF48485A)),
    listOf(Color(0xFF0A84FF), Color(0xFF64D2FF)),
    listOf(Color(0xFF434354), Color(0xFF1E2233)),
)

/**
 * Full Details sheet opened by tapping the Chat header pill.
 * Supports DM, Group (Members, Invite, Admins, Leave Group), and Community (Copy URL, Leave).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatDetailsSheet(
    conversation: Conversation?,
    messages: List<Message>,
    onDismiss: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePin: () -> Unit,
    onSetDisappearing: (DisappearingMode, DisappearingDuration) -> Unit,
    onSetNotifications: (NotificationLevel) -> Unit,
    onOpenListenTogether: () -> Unit,
    onToggleBlock: () -> Unit,
    onClearMessages: () -> Unit,
    onDeleteConversation: () -> Unit,
    onLeaveConversation: () -> Unit,
) {
    if (conversation == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val blue = imessageBlue()

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showMembersDialog by remember { mutableStateOf(false) }
    var showAdminsDialog by remember { mutableStateOf(false) }
    var feedbackLabel by remember { mutableStateOf<String?>(null) }

    val matchingMessages = remember(messages, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else messages.filter { msg ->
            when (val t = msg.type) {
                is MessageType.Text -> t.text.contains(q, ignoreCase = true)
                is MessageType.SongCard -> t.title.contains(q, ignoreCase = true) || t.artist.contains(q, ignoreCase = true)
                is MessageType.JamInvite -> t.title.contains(q, ignoreCase = true)
                is MessageType.LinkPreview -> t.title.contains(q, ignoreCase = true) || t.domain.contains(q, ignoreCase = true)
                is MessageType.Media -> t.fileName.contains(q, ignoreCase = true) || t.caption.orEmpty().contains(q, ignoreCase = true)
            }
        }
    }

    if (showDisappearingDialog) {
        DisappearingMessagesDialog(
            currentMode = conversation.disappearingMode,
            currentDuration = conversation.disappearingDuration,
            onConfirm = { mode, duration ->
                onSetDisappearing(mode, duration)
                showDisappearingDialog = false
            },
            onDismiss = { showDisappearingDialog = false },
        )
    }

    if (showNotificationsDialog) {
        NotificationsPickerDialog(
            current = conversation.notificationLevel,
            onSelect = { level ->
                onSetNotifications(level)
                showNotificationsDialog = false
            },
            onDismiss = { showNotificationsDialog = false },
        )
    }

    if (showMembersDialog) {
        MembersListDialog(
            title = "Members",
            names = listOf("You") + conversation.participants,
            admins = conversation.admins,
            onDismiss = { showMembersDialog = false },
        )
    }

    if (showAdminsDialog) {
        MembersListDialog(
            title = "Admins",
            names = conversation.admins.ifEmpty { listOf("You") },
            admins = conversation.admins.ifEmpty { listOf("You") },
            onDismiss = { showAdminsDialog = false },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = chatSheetBackground(),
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
                    .padding(horizontal = PAGE_GUTTER),
            ) {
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

            // Centered Avatar + Name + Account ID with copy
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER),
            ) {
                Avatar(
                    seed = conversation.avatarSeed,
                    size = 84.dp,
                    isCommunity = conversation.isCommunity,
                    participants = conversation.participants,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = conversation.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(chatSheetCardBackground())
                        .clickable {
                            clipboard.setText(AnnotatedString(conversation.accountId))
                            feedbackLabel = "Copied Account ID"
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${conversation.accountId.take(12)}…${conversation.accountId.takeLast(8)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = SfIcons.ContentCopy,
                        contentDescription = "Copy Account ID",
                        tint = blue,
                        modifier = Modifier.size(13.dp),
                    )
                }

                if (feedbackLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = feedbackLabel.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = blue,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Button row: Search, Mute, Listen Together
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER),
            ) {
                DetailsActionButton(
                    icon = SfIcons.Search,
                    label = "Search",
                    tint = if (showSearchBar) blue else MaterialTheme.colorScheme.onSurface,
                    onClick = { showSearchBar = !showSearchBar },
                    modifier = Modifier.weight(1f),
                )
                DetailsActionButton(
                    icon = if (conversation.isMuted) SfIcons.BellSlash else SfIcons.Bell,
                    label = if (conversation.isMuted) "Unmute" else "Mute",
                    tint = if (conversation.isMuted) blue else MaterialTheme.colorScheme.onSurface,
                    onClick = onToggleMute,
                    modifier = Modifier.weight(1f),
                )
                DetailsActionButton(
                    icon = SfIcons.Headphones,
                    label = "Listen Together",
                    tint = AccentRed,
                    onClick = {
                        onDismiss()
                        onOpenListenTogether()
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (showSearchBar) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAGE_GUTTER)
                        .clip(RoundedCornerShape(14.dp))
                        .background(chatSheetCardBackground())
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = SfIcons.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search in conversation",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(blue),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (searchQuery.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        if (matchingMessages.isEmpty()) {
                            Text(
                                text = "No matching messages",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            matchingMessages.take(4).forEach { m ->
                                val preview = when (val t = m.type) {
                                    is MessageType.Text -> t.text
                                    is MessageType.SongCard -> "${t.title} — ${t.artist}"
                                    is MessageType.JamInvite -> t.title
                                    is MessageType.LinkPreview -> t.title
                                    is MessageType.Media -> t.caption?.takeIf { it.isNotBlank() } ?: t.fileName.ifBlank { "Attachment" }
                                }
                                Text(
                                    text = "${m.senderName}: $preview",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Grouped Preferences
            DetailsCard {
                val disappearingLabel = when (conversation.disappearingMode) {
                    DisappearingMode.OFF -> "Off"
                    DisappearingMode.AFTER_SEND -> "After send · ${conversation.disappearingDuration.label}"
                    DisappearingMode.AFTER_READ -> "After read · ${conversation.disappearingDuration.label}"
                }
                DetailsListRow(
                    icon = SfIcons.Timer,
                    title = "Disappearing Messages",
                    value = disappearingLabel,
                    onClick = { showDisappearingDialog = true },
                )
                DetailsDivider()
                DetailsListRow(
                    icon = SfIcons.Bell,
                    title = "Notifications",
                    value = conversation.notificationLevel.label,
                    onClick = { showNotificationsDialog = true },
                )
                DetailsDivider()
                DetailsListRow(
                    icon = SfIcons.Pin,
                    title = "Pin",
                    onClick = onTogglePin,
                    trailing = {
                        IosSwitch(
                            checked = conversation.isPinned,
                            onCheckedChange = { onTogglePin() },
                        )
                    },
                )
            }

            // Group / Community Specific Options
            if (conversation.isGroup && !conversation.isCommunity) {
                Spacer(Modifier.height(16.dp))
                DetailsCard {
                    DetailsListRow(
                        icon = SfIcons.Groups,
                        title = "Members",
                        value = "${conversation.participants.size + 1}",
                        onClick = { showMembersDialog = true },
                    )
                    DetailsDivider()
                    DetailsListRow(
                        icon = SfIcons.Add,
                        title = "Invite",
                        onClick = {
                            clipboard.setText(AnnotatedString(conversation.accountId))
                            feedbackLabel = "Copied group invite"
                        },
                    )
                    DetailsDivider()
                    DetailsListRow(
                        icon = SfIcons.Shield,
                        title = "Admins",
                        value = "${conversation.admins.size.coerceAtLeast(1)}",
                        onClick = { showAdminsDialog = true },
                    )
                }
            } else if (conversation.isCommunity) {
                Spacer(Modifier.height(16.dp))
                DetailsCard {
                    DetailsListRow(
                        icon = SfIcons.Link,
                        title = "Copy URL",
                        value = conversation.communityUrl?.removePrefix("https://"),
                        onClick = {
                            val url = conversation.communityUrl ?: "https://bitchord.community/${conversation.id}"
                            clipboard.setText(AnnotatedString(url))
                            feedbackLabel = "Copied community URL"
                        },
                    )
                }
            }

            // Shared Media Grid
            Spacer(Modifier.height(18.dp))
            Text(
                text = "SHARED MEDIA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = PAGE_GUTTER + 4.dp, vertical = 6.dp),
            )
            DetailsCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(10.dp),
                ) {
                    val mediaItems = listOf(
                        "Midnight City" to SfIcons.MusicNote,
                        "Synths" to SfIcons.GraphicEq,
                        "Crate Art" to SfIcons.Photos,
                        "Resonance" to SfIcons.MusicNote,
                        "Live Cut" to SfIcons.Video,
                        "Nights" to SfIcons.MusicNote,
                    )
                    mediaItems.chunked(3).forEachIndexed { rowIdx, chunk ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            chunk.forEachIndexed { colIdx, (label, icon) ->
                                val gradient = SharedMediaGradients[(rowIdx * 3 + colIdx) % SharedMediaGradients.size]
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.linearGradient(gradient)),
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Moderation & Destructive Actions
            DetailsCard {
                DetailsListRow(
                    icon = SfIcons.Block,
                    title = if (conversation.isBlocked) "Unblock" else "Block",
                    titleColor = if (conversation.isBlocked) blue else MaterialTheme.colorScheme.onSurface,
                    iconTint = if (conversation.isBlocked) blue else MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        onToggleBlock()
                        feedbackLabel = if (conversation.isBlocked) "Unblocked" else "Blocked"
                    },
                )
                DetailsDivider()
                DetailsListRow(
                    icon = SfIcons.DeleteSweep,
                    title = "Clear Messages",
                    onClick = {
                        onClearMessages()
                        feedbackLabel = "Messages cleared"
                    },
                )
                if (conversation.isGroup && !conversation.isCommunity) {
                    DetailsDivider()
                    DetailsListRow(
                        icon = SfIcons.Leave,
                        title = "Leave Group",
                        titleColor = DETAILS_DESTRUCTIVE_RED,
                        iconTint = DETAILS_DESTRUCTIVE_RED,
                        onClick = {
                            onDismiss()
                            onLeaveConversation()
                        },
                    )
                } else if (conversation.isCommunity) {
                    DetailsDivider()
                    DetailsListRow(
                        icon = SfIcons.Leave,
                        title = "Leave",
                        titleColor = DETAILS_DESTRUCTIVE_RED,
                        iconTint = DETAILS_DESTRUCTIVE_RED,
                        onClick = {
                            onDismiss()
                            onLeaveConversation()
                        },
                    )
                }
                DetailsDivider()
                DetailsListRow(
                    icon = SfIcons.Trash,
                    title = "Delete Conversation",
                    titleColor = DETAILS_DESTRUCTIVE_RED,
                    iconTint = DETAILS_DESTRUCTIVE_RED,
                    onClick = {
                        onDismiss()
                        onDeleteConversation()
                    },
                )
            }
        }
    }
}

@Composable
private fun DetailsActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(chatSheetCardBackground())
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER)
            .clip(RoundedCornerShape(14.dp))
            .background(chatSheetCardBackground()),
    ) {
        content()
    }
}

@Composable
private fun DetailsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

@Composable
private fun DetailsListRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = titleColor,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            trailing()
        } else {
            if (value != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = SfIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun DisappearingMessagesDialog(
    currentMode: DisappearingMode,
    currentDuration: DisappearingDuration,
    onConfirm: (DisappearingMode, DisappearingDuration) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf(currentMode) }
    var duration by remember { mutableStateOf(currentDuration) }
    val blue = imessageBlue()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Disappearing Messages") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DisappearingMode.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { mode = option }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (mode == option) {
                            Icon(
                                imageVector = SfIcons.Check,
                                contentDescription = null,
                                tint = blue,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (mode != DisappearingMode.OFF) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "TIMER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DisappearingDuration.entries.chunked(3).forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            row.forEach { opt ->
                                val selected = opt == duration
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) blue else MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { duration = opt }
                                        .padding(vertical = 8.dp),
                                ) {
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mode, duration) }) {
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

@Composable
private fun NotificationsPickerDialog(
    current: NotificationLevel,
    onSelect: (NotificationLevel) -> Unit,
    onDismiss: () -> Unit,
) {
    val blue = imessageBlue()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notifications") },
        text = {
            Column {
                NotificationLevel.entries.forEach { level ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(level) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                    ) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (level == current) {
                            Icon(
                                imageVector = SfIcons.Check,
                                contentDescription = null,
                                tint = blue,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = blue)
            }
        },
    )
}

@Composable
private fun MembersListDialog(
    title: String,
    names: List<String>,
    admins: List<String>,
    onDismiss: () -> Unit,
) {
    val blue = imessageBlue()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                names.distinct().forEach { member ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Avatar(seed = member, size = 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = member,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (member in admins) {
                            Text(
                                text = "Admin",
                                style = MaterialTheme.typography.labelSmall,
                                color = blue,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = blue)
            }
        },
    )
}
