package com.music.bitchord.ui.chats

import com.music.bitchord.AppBrand
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.chat.ChatBackend
import com.music.bitchord.data.chat.ChatSettingsState
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.QrCode
import com.music.bitchord.ui.icons.SfIcons

private enum class ComposeSheetStep {
    MAIN,
    NEW_GROUP,
    JOIN_COMMUNITY,
    QR_SCANNER,
    INVITE_FRIEND,
}

/**
 * Compose ("New Message") sheet with Cancel, "To:" field ("Account ID or ONS name"),
 * QR scan placeholder, New Group, Join Community, Invite a Friend, and recent contacts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewMessageSheet(
    conversations: List<Conversation>,
    onDismiss: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onStartDirect: (String) -> Unit,
    onCreateGroup: (name: String, members: List<String>) -> Unit,
    onJoinCommunity: (url: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val blue = imessageBlue()
    val clipboard = LocalClipboardManager.current
    val chatRepo = ChatBackend.repository
    val chatSettings by remember(chatRepo) {
        chatRepo.observeSettings()
    }.collectAsStateWithLifecycle(initialValue = ChatSettingsState())

    var step by remember { mutableStateOf(ComposeSheetStep.MAIN) }
    var toQuery by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
    var pickedMembers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var communityUrl by remember { mutableStateOf("") }
    var copiedInvite by remember { mutableStateOf(false) }

    val directContacts = remember(conversations) {
        conversations.filter { !it.isGroup && !it.isCommunity && !it.isMessageRequest && !it.isBlocked }
    }
    val recentContacts = remember(conversations, toQuery) {
        val visible = conversations.filter { !it.isMessageRequest && !it.isBlocked }
        val q = toQuery.trim()
        if (q.isEmpty()) visible
        else visible.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.accountId.contains(q, ignoreCase = true)
        }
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
                .padding(bottom = 24.dp),
        ) {
            when (step) {
                ComposeSheetStep.MAIN -> {
                    SheetTopBar(
                        leftLabel = "Cancel",
                        title = "New Message",
                        onLeftClick = onDismiss,
                    )
                    Spacer(Modifier.height(10.dp))

                    // "To:" field + QR scan placeholder button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chatSheetCardBackground())
                            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    ) {
                        Text(
                            text = "To:",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (toQuery.isEmpty()) {
                                Text(
                                    text = "Account ID or ONS name",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = toQuery,
                                onValueChange = { toQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(blue),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(chatSheetInnerFieldBackground())
                                .clickable { step = ComposeSheetStep.QR_SCANNER },
                        ) {
                            Icon(
                                imageVector = SfIcons.QrScanner,
                                contentDescription = "Scan QR Code",
                                tint = blue,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (toQuery.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PAGE_GUTTER)
                                .clip(RoundedCornerShape(14.dp))
                                .background(blue.copy(alpha = 0.12f))
                                .clickable { onStartDirect(toQuery.trim()) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                imageVector = SfIcons.Add,
                                contentDescription = null,
                                tint = blue,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Message \"${toQuery.trim()}\"",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = blue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Action rows: New Group, Join Community, Invite a Friend
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chatSheetCardBackground()),
                    ) {
                        ComposeOptionRow(
                            icon = SfIcons.Groups,
                            title = "New Group",
                            accent = blue,
                            onClick = { step = ComposeSheetStep.NEW_GROUP },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 52.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        ComposeOptionRow(
                            icon = SfIcons.Hash,
                            title = "Join Community",
                            accent = blue,
                            onClick = { step = ComposeSheetStep.JOIN_COMMUNITY },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 52.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        ComposeOptionRow(
                            icon = SfIcons.Share,
                            title = "Invite a Friend",
                            accent = blue,
                            onClick = {
                                copiedInvite = false
                                step = ComposeSheetStep.INVITE_FRIEND
                            },
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "RECENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER + 4.dp, vertical = 6.dp),
                    )

                    recentContacts.forEach { contact ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectConversation(contact.id) }
                                .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                        ) {
                            Avatar(
                                seed = contact.avatarSeed,
                                size = 42.dp,
                                isCommunity = contact.isCommunity,
                                participants = contact.participants,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${contact.accountId.take(10)}…${contact.accountId.takeLast(6)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Icon(
                                imageVector = SfIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                ComposeSheetStep.NEW_GROUP -> {
                    val canCreate = groupName.isNotBlank() && pickedMembers.isNotEmpty()
                    SheetTopBar(
                        leftLabel = "Back",
                        title = "New Group",
                        rightLabel = "Create",
                        rightEnabled = canCreate,
                        onLeftClick = { step = ComposeSheetStep.MAIN },
                        onRightClick = { onCreateGroup(groupName, pickedMembers.toList()) },
                    )
                    Spacer(Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chatSheetCardBackground())
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        if (groupName.isEmpty()) {
                            Text(
                                text = "Group Name",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                        BasicTextField(
                            value = groupName,
                            onValueChange = { groupName = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(blue),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "PICK MEMBERS (${pickedMembers.size} SELECTED)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER + 4.dp, vertical = 6.dp),
                    )

                    directContacts.forEach { contact ->
                        val memberKey = contact.accountId.ifBlank { contact.id }
                        val selected = memberKey in pickedMembers
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pickedMembers = if (selected) {
                                        pickedMembers - memberKey
                                    } else {
                                        pickedMembers + memberKey
                                    }
                                }
                                .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                        ) {
                            Avatar(seed = contact.avatarSeed, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = contact.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) blue else Color.Transparent)
                                    .border(
                                        width = if (selected) 0.dp else 1.5.dp,
                                        color = if (selected) Color.Transparent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        shape = CircleShape,
                                    ),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = SfIcons.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                ComposeSheetStep.JOIN_COMMUNITY -> {
                    val canJoin = communityUrl.isNotBlank()
                    SheetTopBar(
                        leftLabel = "Back",
                        title = "Join Community",
                        rightLabel = "Join",
                        rightEnabled = canJoin,
                        onLeftClick = { step = ComposeSheetStep.MAIN },
                        onRightClick = { onJoinCommunity(communityUrl) },
                    )
                    Spacer(Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chatSheetCardBackground())
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        if (communityUrl.isEmpty()) {
                            Text(
                                text = "Community URL",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                        BasicTextField(
                            value = communityUrl,
                            onValueChange = { communityUrl = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(blue),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Enter a ${AppBrand.NAME} community URL to join.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER + 4.dp),
                    )

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "SUGGESTED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER + 4.dp, vertical = 6.dp),
                    )
                    listOf(
                        "https://pollinate.community/vinyl-masters",
                        "https://pollinate.community/ambient-crate",
                    ).forEach { sample ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { communityUrl = sample }
                                .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
                        ) {
                            Avatar(seed = sample, size = 38.dp, isCommunity = true)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = sample,
                                style = MaterialTheme.typography.bodyMedium,
                                color = blue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                ComposeSheetStep.QR_SCANNER -> {
                    SheetTopBar(
                        leftLabel = "Back",
                        title = "Scan QR Code",
                        onLeftClick = { step = ComposeSheetStep.MAIN },
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER, vertical = 32.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(200.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(chatSheetCardBackground())
                                .border(2.dp, blue.copy(alpha = 0.6f), RoundedCornerShape(24.dp)),
                        ) {
                            Icon(
                                imageVector = SfIcons.QrScanner,
                                contentDescription = null,
                                tint = blue,
                                modifier = Modifier.size(64.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "QR Scanner Placeholder",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Point your camera at another listener's Account ID QR code.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                ComposeSheetStep.INVITE_FRIEND -> {
                    SheetTopBar(
                        leftLabel = "Back",
                        title = "Invite a Friend",
                        onLeftClick = { step = ComposeSheetStep.MAIN },
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER, vertical = 20.dp),
                    ) {
                        QrCode(
                            content = "pollinate://id/${chatSettings.myAccountId}",
                            size = 180.dp,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Your Account ID",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = chatSettings.myAccountId,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(Modifier.height(18.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(blue)
                                .clickable {
                                    clipboard.setText(AnnotatedString(chatSettings.myAccountId))
                                    copiedInvite = true
                                },
                        ) {
                            Text(
                                text = if (copiedInvite) "Copied Account ID" else "Copy Account ID",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetTopBar(
    leftLabel: String,
    title: String,
    rightLabel: String? = null,
    rightEnabled: Boolean = true,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit = {},
) {
    val blue = imessageBlue()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
    ) {
        Text(
            text = leftLabel,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = blue,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onLeftClick)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.Center),
        )
        if (rightLabel != null) {
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (rightEnabled) blue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = rightEnabled, onClick = onRightClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ComposeOptionRow(
    icon: ImageVector,
    title: String,
    accent: Color,
    onClick: () -> Unit,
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
            tint = accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = SfIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(14.dp),
        )
    }
}
