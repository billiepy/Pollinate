package com.music.bitchord.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.chat.ChatFilter
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.ui.chats.Avatar
import com.music.bitchord.ui.chats.ChatsFilterMenuPopover
import com.music.bitchord.ui.chats.ChatsSelectionBottomBar
import com.music.bitchord.ui.chats.ChatsTopHeader
import com.music.bitchord.ui.chats.ChatsViewModel
import com.music.bitchord.ui.chats.ConversationRowContent
import com.music.bitchord.ui.chats.MessageRequestsSheet
import com.music.bitchord.ui.chats.NewMessageSheet
import com.music.bitchord.ui.chats.PinnedConversationsGrid
import com.music.bitchord.ui.chats.SwipeableConversationRow
import com.music.bitchord.ui.chats.imessageBlue
import com.music.bitchord.ui.components.HeldContextMenu
import com.music.bitchord.ui.components.HeldItem
import com.music.bitchord.ui.components.IosMenuRow
import com.music.bitchord.ui.components.IosMenuSeparator
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.ui.components.TabBadge
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.topBarHeight
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.SfIcons
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private val DESTRUCTIVE_RED = Color(0xFFFF3B30)

/**
 * iMessage-style conversation list:
 * - Frosted blur header with glass Edit (selection mode), "..." filter menu, and Compose button
 * - Non-overlapping collapsing "Chats" title and Search field
 * - 3-column Pinned grid (max 9) with unread dots & new-message preview bubbles
 * - Swipeable & long-pressable rows, plus group and community threads
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(
    title: String,
    viewModel: ChatsViewModel,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onOpenConversation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.filter.collectAsStateWithLifecycle()
    val messageRequestCount by viewModel.messageRequestCount.collectAsStateWithLifecycle()
    val messageRequests by viewModel.messageRequests.collectAsStateWithLifecycle()
    val pinnedConversations by viewModel.pinnedConversations.collectAsStateWithLifecycle()
    val filteredConversations by viewModel.filteredConversations.collectAsStateWithLifecycle()
    val allConversations by viewModel.conversations.collectAsStateWithLifecycle()

    var showComposeSheet by remember { mutableStateOf(false) }
    var showRequestsSheet by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var filterAnchor by remember { mutableStateOf<Rect?>(null) }

    var isEditMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var swipedConversationId by remember { mutableStateOf<String?>(null) }

    var heldConversation by remember { mutableStateOf<Pair<Conversation, HeldItem>?>(null) }

    val pageHaze = remember { HazeState() }
    val windowBackground = MaterialTheme.colorScheme.background
    val paintBackdrop: ContentDrawScope.() -> Unit = remember(windowBackground) {
        {
            drawRect(windowBackground)
            drawContent()
        }
    }
    val pageBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)

    val collapseFraction by remember(listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                val titleHeight = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.key == "title" }?.size?.toFloat() ?: 96f
                (listState.firstVisibleItemScrollOffset / (titleHeight * 0.72f)).coerceIn(0f, 1f)
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && swipedConversationId != null) {
            swipedConversationId = null
        }
    }

    BackHandler(enabled = isEditMode) {
        isEditMode = false
        selectedIds = emptySet()
    }

    if (showComposeSheet) {
        NewMessageSheet(
            conversations = allConversations,
            onDismiss = { showComposeSheet = false },
            onSelectConversation = { id ->
                showComposeSheet = false
                onOpenConversation(id)
            },
            onStartDirect = { target ->
                viewModel.createDirectOrOpen(target) { id ->
                    showComposeSheet = false
                    onOpenConversation(id)
                }
            },
            onCreateGroup = { name, members ->
                viewModel.createGroup(name, members) { id ->
                    showComposeSheet = false
                    onOpenConversation(id)
                }
            },
            onJoinCommunity = { url ->
                viewModel.joinCommunity(url) { id ->
                    showComposeSheet = false
                    onOpenConversation(id)
                }
            },
        )
    }

    if (showRequestsSheet) {
        MessageRequestsSheet(
            requests = messageRequests,
            onAccept = { req ->
                haptics.play(Haptic.Select)
                viewModel.acceptMessageRequest(req.id)
                showRequestsSheet = false
                onOpenConversation(req.id)
            },
            onDelete = { req ->
                haptics.play(Haptic.Tap)
                viewModel.deleteConversation(req.id)
            },
            onBlock = { req ->
                haptics.play(Haptic.Select)
                viewModel.blockConversation(req.id)
            },
            onDismiss = { showRequestsSheet = false },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = topBarHeight() + 6.dp,
                bottom = contentPadding.calculateBottomPadding() + if (isEditMode) 76.dp else 0.dp,
            ),
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(pageHaze)
                .layerBackdrop(pageBackdrop),
        ) {
            item(key = "title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = PAGE_GUTTER,
                            end = PAGE_GUTTER,
                            top = 4.dp,
                            bottom = 10.dp,
                        )
                        .graphicsLayer {
                            alpha = (1f - collapseFraction * 1.15f).coerceIn(0f, 1f)
                        },
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptics.play(Haptic.Tap)
                                showRequestsSheet = true
                            }
                            .padding(start = 8.dp),
                    ) {
                        Text(
                            text = "Requests",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = imessageBlue(),
                            maxLines = 1,
                        )
                        if (messageRequestCount > 0) {
                            TabBadge(count = messageRequestCount)
                        }
                    }
                }
            }

            item(key = "search") {
                SearchField(
                    query = searchQuery,
                    onQueryChange = viewModel::onSearchQueryChange,
                    onSubmit = {},
                    placeholder = "Search",
                    modifier = Modifier
                        .padding(horizontal = PAGE_GUTTER)
                        .padding(bottom = 14.dp),
                )
            }

            if (activeFilter != ChatFilter.ALL) {
                item(key = "active_filter") {
                    ActiveFilterChipBar(
                        filter = activeFilter,
                        onClear = { viewModel.setFilter(ChatFilter.ALL) },
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
                    )
                }
            }

            if (pinnedConversations.isNotEmpty() && !isEditMode) {
                item(key = "pinned_grid") {
                    PinnedConversationsGrid(
                        pinned = pinnedConversations,
                        onOpenConversation = { id ->
                            swipedConversationId = null
                            onOpenConversation(id)
                        },
                        onLongPressConversation = { chat, held ->
                            if (held != null) heldConversation = chat to held
                        },
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }

            if (filteredConversations.isEmpty()) {
                item(key = "empty") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER, vertical = 48.dp),
                    ) {
                        Text(
                            text = when (activeFilter) {
                                ChatFilter.UNREAD -> "No unread conversations"
                                ChatFilter.MESSAGE_REQUESTS -> "No message requests"
                                ChatFilter.COMMUNITIES -> "No communities"
                                ChatFilter.ALL -> "No matching conversations"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredConversations,
                    key = { _, chat -> chat.id },
                ) { index, chat ->
                    SwipeableConversationRow(
                        conversation = chat,
                        isEditMode = isEditMode,
                        isSelected = chat.id in selectedIds,
                        isSwipedOpen = swipedConversationId == chat.id,
                        onSwipeOpenChange = { open ->
                            swipedConversationId = if (open) chat.id else if (swipedConversationId == chat.id) null else swipedConversationId
                        },
                        onClick = {
                            swipedConversationId = null
                            onOpenConversation(chat.id)
                        },
                        onToggleSelect = {
                            haptics.play(Haptic.Tick)
                            selectedIds = if (chat.id in selectedIds) selectedIds - chat.id else selectedIds + chat.id
                        },
                        onLongPress = { held ->
                            if (held != null) heldConversation = chat to held
                        },
                        onPin = { viewModel.togglePinned(chat.id) },
                        onToggleRead = { viewModel.toggleRead(chat.id) },
                        onMute = { viewModel.toggleMuted(chat.id) },
                        onDelete = { viewModel.deleteConversation(chat.id) },
                    )
                    if (index < filteredConversations.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ROW_DIVIDER_INSET + 10.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }

        // Top glass header & overlays sit outside the backdrop-recording LazyColumn
        CompositionLocalProvider(LocalAppBackdrop provides pageBackdrop) {
            ChatsTopHeader(
                title = title,
                collapseFraction = collapseFraction,
                isEditMode = isEditMode,
                hazeState = pageHaze,
                onToggleEdit = {
                    haptics.play(Haptic.Tap)
                    swipedConversationId = null
                    isEditMode = !isEditMode
                    if (!isEditMode) selectedIds = emptySet()
                },
                onOpenFilterMenu = {
                    haptics.play(Haptic.Tap)
                    swipedConversationId = null
                    showFilterMenu = true
                },
                onFilterAnchorPositioned = { filterAnchor = it },
                onOpenCompose = {
                    haptics.play(Haptic.Tap)
                    swipedConversationId = null
                    showComposeSheet = true
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            ChatsSelectionBottomBar(
                visible = isEditMode,
                selectedCount = selectedIds.size,
                bottomPadding = contentPadding,
                hazeState = pageHaze,
                onMarkRead = {
                    haptics.play(Haptic.Select)
                    viewModel.markConversationsAsRead(selectedIds)
                    isEditMode = false
                    selectedIds = emptySet()
                },
                onDelete = {
                    haptics.play(Haptic.Select)
                    viewModel.deleteConversations(selectedIds)
                    isEditMode = false
                    selectedIds = emptySet()
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            ChatsFilterMenuPopover(
                visible = showFilterMenu,
                anchor = filterAnchor,
                activeFilter = activeFilter,
                messageRequestCount = messageRequestCount,
                hazeState = pageHaze,
                backdrop = pageBackdrop,
                onSelectFilter = { selected ->
                    haptics.play(Haptic.Select)
                    if (selected == ChatFilter.MESSAGE_REQUESTS) {
                        showRequestsSheet = true
                    } else {
                        viewModel.setFilter(selected)
                    }
                },
                onDismiss = { showFilterMenu = false },
            )

            HeldContextMenu(
                item = heldConversation?.first,
                held = heldConversation?.second,
                hazeState = pageHaze,
                onDismiss = { heldConversation = null },
                onPreviewClick = { chat ->
                    heldConversation = null
                    onOpenConversation(chat.id)
                },
                preview = { chat ->
                    ConversationRowContent(
                        conversation = chat,
                        isEditMode = false,
                        isSelected = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    )
                },
            ) { chat ->
                IosMenuRow(
                    label = if (chat.isPinned) "Unpin" else "Pin",
                    icon = if (chat.isPinned) SfIcons.PinFill else SfIcons.Pin,
                    onClick = {
                        haptics.play(Haptic.Tap)
                        viewModel.togglePinned(chat.id)
                        heldConversation = null
                    },
                )
                IosMenuRow(
                    label = if (chat.unreadCount > 0) "Mark as Read" else "Mark as Unread",
                    icon = SfIcons.CheckCircleFill,
                    onClick = {
                        haptics.play(Haptic.Tap)
                        viewModel.toggleRead(chat.id)
                        heldConversation = null
                    },
                )
                IosMenuRow(
                    label = if (chat.isMuted) "Unmute" else "Mute",
                    icon = if (chat.isMuted) SfIcons.Bell else SfIcons.BellSlash,
                    onClick = {
                        haptics.play(Haptic.Tap)
                        viewModel.toggleMuted(chat.id)
                        heldConversation = null
                    },
                )
                IosMenuSeparator()
                IosMenuRow(
                    label = "Delete",
                    icon = SfIcons.Trash,
                    iconTint = DESTRUCTIVE_RED,
                    labelColor = DESTRUCTIVE_RED,
                    onClick = {
                        haptics.play(Haptic.Select)
                        viewModel.deleteConversation(chat.id)
                        heldConversation = null
                    },
                )
            }
        }
    }
}

@Composable
private fun ActiveFilterChipBar(
    filter: ChatFilter,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (filter) {
        ChatFilter.ALL -> return
        ChatFilter.UNREAD -> "Unread"
        ChatFilter.MESSAGE_REQUESTS -> "Message requests"
        ChatFilter.COMMUNITIES -> "Communities"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(imessageBlue().copy(alpha = 0.14f))
                .clickable(onClick = onClear)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = imessageBlue(),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = SfIcons.Close,
                contentDescription = "Clear filter",
                tint = imessageBlue(),
                modifier = Modifier.size(12.dp),
            )
        }
    }
}
