package com.music.bitchord.ui.chats

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.data.chat.ConversationMediaItem
import com.music.bitchord.data.chat.ConversationMediaTabs
import com.music.bitchord.data.chat.DEFAULT_CHAT_WALLPAPERS
import com.music.bitchord.data.chat.DisappearingDuration
import com.music.bitchord.data.chat.DisappearingMode
import com.music.bitchord.data.chat.GroupMemberItem
import com.music.bitchord.data.chat.GroupMemberRole
import com.music.bitchord.data.chat.MediaAttachmentKind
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
    mediaTabs: ConversationMediaTabs = ConversationMediaTabs(),
    groupMembers: List<GroupMemberItem> = emptyList(),
    allConversations: List<Conversation> = emptyList(),
    starredCount: Int = 0,
    onDismiss: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePin: () -> Unit,
    onSetDisappearing: (DisappearingMode, DisappearingDuration) -> Unit,
    onSetNotifications: (NotificationLevel) -> Unit,
    onOpenListenTogether: () -> Unit,
    onOpenStarredMessages: () -> Unit = {},
    onOpenWallpaperPicker: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onJumpToMessage: (String) -> Unit = {},
    onUpdateGroupName: (String) -> Unit = {},
    onUpdateGroupPhoto: (String) -> Unit = {},
    onAddGroupMembers: (List<String>) -> Unit = {},
    onRemoveGroupMembers: (List<String>, Boolean) -> Unit = { _, _ -> },
    onPromoteGroupAdmins: (List<String>) -> Unit = {},
    onDemoteGroupAdmins: (List<String>) -> Unit = {},
    onDeleteGroup: () -> Unit = {},
    onInviteToCommunity: (List<String>) -> Unit = {},
    onToggleBlock: () -> Unit,
    onClearMessages: () -> Unit,
    onDeleteConversation: () -> Unit,
    onLeaveConversation: () -> Unit,
) {
    if (conversation == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val blue = imessageBlue()

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showMembersDialog by remember { mutableStateOf(false) }
    var showAddMembersDialog by remember { mutableStateOf(false) }
    var showAdminsDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showCommunityInviteDialog by remember { mutableStateOf(false) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var feedbackLabel by remember { mutableStateOf<String?>(null) }

    val groupPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onUpdateGroupPhoto(uri.toString())
            feedbackLabel = "Updating group photo…"
        }
    }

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
                is MessageType.MediaAlbum -> t.caption.orEmpty().contains(q, ignoreCase = true) || t.items.any { it.fileName.contains(q, ignoreCase = true) }
                is MessageType.CommunityInvite -> t.name.contains(q, ignoreCase = true) || t.url.contains(q, ignoreCase = true)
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
        GroupMembersManageDialog(
            title = "Members (${groupMembers.size.coerceAtLeast(conversation.participants.size + 1)})",
            members = groupMembers.ifEmpty {
                (listOf("You") + conversation.participants).distinct().map { name ->
                    GroupMemberItem(id = name, name = name, isAdmin = name in conversation.admins)
                }
            },
            canManage = conversation.isAdmin,
            onPromote = { id ->
                onPromoteGroupAdmins(listOf(id))
                feedbackLabel = "Promoting admin…"
            },
            onDemote = { id ->
                onDemoteGroupAdmins(listOf(id))
                feedbackLabel = "Demotion not supported in Session Groups v2"
            },
            onRemove = { id ->
                onRemoveGroupMembers(listOf(id), false)
                feedbackLabel = "Removing member…"
            },
            onDismiss = { showMembersDialog = false },
        )
    }

    if (showAdminsDialog) {
        val adminItems = groupMembers.filter { it.isAdmin }.ifEmpty {
            conversation.admins.ifEmpty { listOf("You") }.map { name ->
                GroupMemberItem(id = name, name = name, isAdmin = true)
            }
        }
        GroupMembersManageDialog(
            title = "Admins (${adminItems.size})",
            members = adminItems,
            canManage = conversation.isAdmin,
            onPromote = {},
            onDemote = { id ->
                onDemoteGroupAdmins(listOf(id))
                feedbackLabel = "Demotion not supported in Session Groups v2"
            },
            onRemove = { id ->
                onRemoveGroupMembers(listOf(id), false)
                feedbackLabel = "Removing admin…"
            },
            onDismiss = { showAdminsDialog = false },
        )
    }

    if (showEditNameDialog) {
        EditGroupNameDialog(
            initialName = conversation.name,
            onSave = { updated ->
                onUpdateGroupName(updated)
                showEditNameDialog = false
                feedbackLabel = "Group name updated"
            },
            onDismiss = { showEditNameDialog = false },
        )
    }

    if (showAddMembersDialog) {
        PickContactsForActionDialog(
            title = "Add Members",
            confirmLabel = "Invite",
            conversations = allConversations.filter { !it.isGroup && !it.isCommunity && !it.isBlocked },
            allowManualAccountId = true,
            onConfirm = { ids ->
                onAddGroupMembers(ids)
                showAddMembersDialog = false
                feedbackLabel = "Inviting ${ids.size} member(s)…"
            },
            onDismiss = { showAddMembersDialog = false },
        )
    }

    if (showCommunityInviteDialog) {
        PickContactsForActionDialog(
            title = "Invite Contacts",
            confirmLabel = "Send Invite",
            conversations = allConversations.filter { !it.isCommunity && !it.isBlocked && it.id != conversation.id },
            allowManualAccountId = false,
            onConfirm = { ids ->
                onInviteToCommunity(ids)
                showCommunityInviteDialog = false
                feedbackLabel = "Invited ${ids.size} contact(s)"
            },
            onDismiss = { showCommunityInviteDialog = false },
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
                                    is MessageType.MediaAlbum -> t.caption?.takeIf { it.isNotBlank() } ?: "${t.items.size} items"
                                    is MessageType.CommunityInvite -> "Community: ${t.name}"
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
                DetailsDivider()
                DetailsListRow(
                    icon = SfIcons.StarFill,
                    iconTint = Color(0xFFFFD60A),
                    title = "Starred Messages",
                    value = if (starredCount > 0) starredCount.toString() else "None",
                    onClick = {
                        onDismiss()
                        onOpenStarredMessages()
                    },
                )
                DetailsDivider()
                val wpLabel = remember(conversation.wallpaperId) {
                    DEFAULT_CHAT_WALLPAPERS.firstOrNull { it.id == conversation.wallpaperId }?.label ?: "Default"
                }
                DetailsListRow(
                    icon = SfIcons.Appearance,
                    title = "Chat Wallpaper",
                    value = wpLabel,
                    onClick = {
                        onDismiss()
                        onOpenWallpaperPicker()
                    },
                )
            }

            // Group / Community Specific Options
            if (conversation.isGroup && !conversation.isCommunity) {
                Spacer(Modifier.height(16.dp))
                DetailsCard {
                    if (conversation.isAdmin) {
                        DetailsListRow(
                            icon = SfIcons.Pencil,
                            title = "Edit Group Name",
                            onClick = { showEditNameDialog = true },
                        )
                        DetailsDivider()
                        DetailsListRow(
                            icon = SfIcons.Photos,
                            title = "Change Group Photo",
                            onClick = {
                                groupPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        DetailsDivider()
                    }
                    DetailsListRow(
                        icon = SfIcons.Groups,
                        title = "Members",
                        value = "${groupMembers.size.coerceAtLeast(conversation.participants.size)}",
                        onClick = { showMembersDialog = true },
                    )
                    if (conversation.isAdmin) {
                        DetailsDivider()
                        DetailsListRow(
                            icon = SfIcons.Add,
                            title = "Add Members",
                            onClick = { showAddMembersDialog = true },
                        )
                    }
                    DetailsDivider()
                    DetailsListRow(
                        icon = SfIcons.Shield,
                        title = "Admins",
                        value = "${groupMembers.count { it.isAdmin }.coerceAtLeast(conversation.admins.size.coerceAtLeast(1))}",
                        onClick = { showAdminsDialog = true },
                    )
                }
            } else if (conversation.isCommunity) {
                Spacer(Modifier.height(16.dp))
                DetailsCard {
                    if (!conversation.communityDescription.isNullOrBlank()) {
                        DetailsListRow(
                            icon = SfIcons.Info,
                            title = "About Room",
                            value = conversation.communityDescription,
                            onClick = {},
                        )
                        DetailsDivider()
                    }
                    DetailsListRow(
                        icon = SfIcons.Groups,
                        title = "Room Info",
                        value = buildString {
                            if (conversation.memberCount > 0) append("${conversation.memberCount} active · ")
                            append(if (conversation.isAdmin) "Moderator" else if (conversation.canWrite) "Can post" else "Read-only")
                        },
                        onClick = {},
                    )
                    DetailsDivider()
                    DetailsListRow(
                        icon = SfIcons.Add,
                        title = "Invite Contacts",
                        onClick = { showCommunityInviteDialog = true },
                    )
                    DetailsDivider()
                    DetailsListRow(
                        icon = SfIcons.Link,
                        title = "Copy URL",
                        value = conversation.communityUrl?.removePrefix("https://"),
                        onClick = {
                            val url = conversation.communityUrl ?: "https://pollinate.community/${conversation.id}"
                            clipboard.setText(AnnotatedString(url))
                            feedbackLabel = "Copied community URL"
                        },
                    )
                }
            }

            // Real 4-Tab Attachments Section: Media, Links, Docs, Voice
            Spacer(Modifier.height(18.dp))
            val tabTitles = listOf(
                "Media (${mediaTabs.media.size})",
                "Links (${mediaTabs.links.size})",
                "Docs (${mediaTabs.docs.size})",
                "Voice (${mediaTabs.voice.size})",
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
            ) {
                tabTitles.forEachIndexed { idx, title ->
                    val selected = selectedTabIndex == idx
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) blue else chatSheetCardBackground())
                            .clickable { selectedTabIndex = idx }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                    ) {
                        Text(
                            text = title,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            DetailsCard {
                when (selectedTabIndex) {
                    0 -> { // Media grid
                        if (mediaTabs.media.isEmpty()) {
                            EmptyTabNotice("No photos or videos shared yet")
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(10.dp),
                            ) {
                                mediaTabs.media.chunked(3).forEach { chunk ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        chunk.forEach { item ->
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color.Black.copy(alpha = 0.2f))
                                                    .clickable {
                                                        onDismiss()
                                                        onJumpToMessage(item.messageId)
                                                    },
                                            ) {
                                                val preview = item.thumbnailUri ?: item.uri
                                                if (preview.isNotBlank()) {
                                                    AsyncImage(
                                                        model = preview,
                                                        contentDescription = item.fileName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                } else {
                                                    Icon(SfIcons.Photos, contentDescription = null, tint = blue)
                                                }
                                            }
                                        }
                                        repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                    1 -> { // Links
                        if (mediaTabs.links.isEmpty()) {
                            EmptyTabNotice("No links shared yet")
                        } else {
                            Column {
                                mediaTabs.links.forEachIndexed { idx, link ->
                                    DetailsListRow(
                                        icon = SfIcons.Link,
                                        title = link.title.ifBlank { link.url },
                                        value = "${link.domain} · ${link.dateLabel}",
                                        onClick = { runCatching { uriHandler.openUri(link.url) } },
                                    )
                                    if (idx < mediaTabs.links.lastIndex) DetailsDivider()
                                }
                            }
                        }
                    }
                    2 -> { // Docs
                        if (mediaTabs.docs.isEmpty()) {
                            EmptyTabNotice("No documents shared yet")
                        } else {
                            Column {
                                mediaTabs.docs.forEachIndexed { idx, doc ->
                                    val sizeLabel = when {
                                        doc.fileSizeBytes >= 1_048_576L -> "%.1f MB".format(doc.fileSizeBytes / 1_048_576.0)
                                        doc.fileSizeBytes >= 1024L -> "${doc.fileSizeBytes / 1024L} KB"
                                        else -> "${doc.fileSizeBytes} B"
                                    }
                                    DetailsListRow(
                                        icon = SfIcons.Document,
                                        title = doc.fileName.ifBlank { "Document" },
                                        value = "$sizeLabel · ${doc.dateLabel}",
                                        onClick = {
                                            onDismiss()
                                            onJumpToMessage(doc.messageId)
                                        },
                                    )
                                    if (idx < mediaTabs.docs.lastIndex) DetailsDivider()
                                }
                            }
                        }
                    }
                    else -> { // Voice
                        if (mediaTabs.voice.isEmpty()) {
                            EmptyTabNotice("No voice messages yet")
                        } else {
                            Column {
                                mediaTabs.voice.forEachIndexed { idx, voice ->
                                    val secs = (voice.durationMs / 1000L).coerceAtLeast(0L)
                                    DetailsListRow(
                                        icon = SfIcons.Mic,
                                        title = voice.fileName.ifBlank { "Voice message" },
                                        value = "%d:%02d · %s".format(secs / 60L, secs % 60L, voice.dateLabel),
                                        onClick = {
                                            onDismiss()
                                            onJumpToMessage(voice.messageId)
                                        },
                                    )
                                    if (idx < mediaTabs.voice.lastIndex) DetailsDivider()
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
                    if (conversation.isAdmin) {
                        DetailsDivider()
                        DetailsListRow(
                            icon = SfIcons.Trash,
                            title = "Delete Group for Everyone",
                            titleColor = DETAILS_DESTRUCTIVE_RED,
                            iconTint = DETAILS_DESTRUCTIVE_RED,
                            onClick = {
                                onDismiss()
                                onDeleteGroup()
                            },
                        )
                    }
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
private fun EmptyTabNotice(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun GroupMembersManageDialog(
    title: String,
    members: List<GroupMemberItem>,
    canManage: Boolean,
    onPromote: (String) -> Unit,
    onDemote: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val blue = imessageBlue()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                members.forEach { member ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Avatar(seed = member.id, size = 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val tag = member.statusText ?: if (member.isAdmin) "Admin" else null
                            if (tag != null) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.isAdmin) blue else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (canManage && !member.isMe) {
                            if (!member.isAdmin) {
                                Text(
                                    text = "Promote",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = blue,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onPromote(member.id) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                            } else {
                                Text(
                                    text = "Demote",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onDemote(member.id) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = "Remove",
                                style = MaterialTheme.typography.labelSmall,
                                color = DETAILS_DESTRUCTIVE_RED,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onRemove(member.id) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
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
private fun EditGroupNameDialog(
    initialName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val blue = imessageBlue()
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Group Name") },
        text = {
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(blue),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    .padding(12.dp),
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) {
                Text("Save", color = blue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PickContactsForActionDialog(
    title: String,
    confirmLabel: String,
    conversations: List<Conversation>,
    allowManualAccountId: Boolean,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val blue = imessageBlue()
    var selected by remember { mutableStateOf(setOf<String>()) }
    var manualId by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (allowManualAccountId) {
                    BasicTextField(
                        value = manualId,
                        onValueChange = { manualId = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(blue),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                    .padding(10.dp),
                            ) {
                                if (manualId.isEmpty()) {
                                    Text(
                                        "Or paste Session Account ID (05…)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
                conversations.forEach { contact ->
                    val key = contact.accountId.ifBlank { contact.id }
                    val isChecked = key in selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selected = if (isChecked) selected - key else selected + key
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    ) {
                        Avatar(seed = contact.avatarSeed, size = 30.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isChecked) {
                            Icon(SfIcons.Check, contentDescription = null, tint = blue, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            val allIds = buildList {
                addAll(selected)
                manualId.trim().takeIf { it.isNotBlank() }?.let { add(it) }
            }.distinct()
            TextButton(enabled = allIds.isNotEmpty(), onClick = { onConfirm(allIds) }) {
                Text(confirmLabel, color = blue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
