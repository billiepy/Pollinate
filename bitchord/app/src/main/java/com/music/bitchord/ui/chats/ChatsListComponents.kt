package com.music.bitchord.ui.chats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.chat.ChatFilter
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.ui.components.BAR_GUTTER
import com.music.bitchord.ui.components.HeldItem
import com.music.bitchord.ui.components.IosMenuPopover
import com.music.bitchord.ui.components.IosMenuRow
import com.music.bitchord.ui.components.IosMenuSeparator
import com.music.bitchord.ui.components.LongPressOrigin
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.TopBarContentHeight
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.stableStatusBarInsets
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SWIPE_BUTTON_WIDTH = 72.dp
private val SWIPE_REVEAL_WIDTH = SWIPE_BUTTON_WIDTH * 2
private val SWIPE_MUTE_COLOR = Color(0xFF5856D6)
private val SWIPE_DELETE_COLOR = Color(0xFFFF3B30)
private val SWIPE_PIN_COLOR = Color(0xFFFF9F0A)

@Composable
internal fun ChatsTopHeader(
    title: String,
    collapseFraction: Float,
    isEditMode: Boolean,
    hazeState: HazeState,
    onToggleEdit: () -> Unit,
    onOpenFilterMenu: () -> Unit,
    onFilterAnchorPositioned: (Rect) -> Unit,
    onOpenCompose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barTitleAlpha = ((collapseFraction - 0.55f) / 0.45f).coerceIn(0f, 1f)
    val isScrolled = collapseFraction > 0.02f

    Box(modifier = modifier.fillMaxWidth()) {
        ChatHeaderBlurBackdrop(
            hazeState = hazeState,
            isScrolled = isScrolled,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(stableStatusBarInsets())
                .height(TopBarContentHeight)
                .padding(horizontal = BAR_GUTTER),
        ) {
            ChatPillGlassButton(
                text = if (isEditMode) "Done" else "Edit",
                hazeState = hazeState,
                onClick = onToggleEdit,
                textColor = if (isEditMode) imessageBlue() else chatGlassContentColor(),
                modifier = Modifier.align(Alignment.CenterStart),
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = 78.dp, end = 104.dp)
                    .graphicsLayer { alpha = barTitleAlpha },
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                ChatCircleGlassButton(
                    icon = SfIcons.Ellipsis,
                    contentDescription = "Filter chats",
                    hazeState = hazeState,
                    onClick = onOpenFilterMenu,
                    modifier = Modifier.onGloballyPositioned {
                        onFilterAnchorPositioned(it.boundsInWindow())
                    },
                )
                ChatCircleGlassButton(
                    icon = SfIcons.Compose,
                    contentDescription = "New message",
                    hazeState = hazeState,
                    onClick = onOpenCompose,
                )
            }
        }
    }
}

@Composable
internal fun ChatsFilterMenuPopover(
    visible: Boolean,
    anchor: Rect?,
    activeFilter: ChatFilter,
    messageRequestCount: Int,
    hazeState: HazeState,
    backdrop: Backdrop,
    onSelectFilter: (ChatFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val blue = imessageBlue()
    IosMenuPopover(
        item = if (visible) activeFilter else null,
        anchor = anchor,
        onDismiss = onDismiss,
        backdrop = backdrop,
        hazeState = hazeState,
    ) { current ->
        FilterMenuRow(
            label = "All",
            icon = SfIcons.Bubble,
            selected = current == ChatFilter.ALL,
            accent = blue,
            onClick = {
                onSelectFilter(ChatFilter.ALL)
                onDismiss()
            },
        )
        FilterMenuRow(
            label = "Unread",
            icon = SfIcons.CheckCircleFill,
            selected = current == ChatFilter.UNREAD,
            accent = blue,
            onClick = {
                onSelectFilter(ChatFilter.UNREAD)
                onDismiss()
            },
        )
        IosMenuSeparator()
        FilterMenuRow(
            label = "Message requests ($messageRequestCount)",
            icon = SfIcons.Person,
            selected = current == ChatFilter.MESSAGE_REQUESTS,
            accent = blue,
            onClick = {
                onSelectFilter(ChatFilter.MESSAGE_REQUESTS)
                onDismiss()
            },
        )
        FilterMenuRow(
            label = "Communities",
            icon = SfIcons.Hash,
            selected = current == ChatFilter.COMMUNITIES,
            accent = blue,
            onClick = {
                onSelectFilter(ChatFilter.COMMUNITIES)
                onDismiss()
            },
        )
    }
}

@Composable
private fun FilterMenuRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    IosMenuRow(
        label = label,
        icon = icon,
        iconTint = if (selected) accent else null,
        labelColor = if (selected) accent else null,
        onClick = onClick,
        trailing = if (selected) {
            {
                Icon(
                    imageVector = SfIcons.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else null,
    )
}

/**
 * 3-column grid (max 9) of big avatars with name below, blue unread dot before the name,
 * and a small preview bubble above an avatar with a new message.
 */
@Composable
internal fun PinnedConversationsGrid(
    pinned: List<Conversation>,
    onOpenConversation: (String) -> Unit,
    onLongPressConversation: (Conversation, HeldItem?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(pinned) { pinned.take(9).chunked(3) }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER),
    ) {
        rows.forEach { rowChats ->
            val rowHasBubble = rowChats.any { it.unreadCount > 0 || it.isTyping }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (col in 0 until 3) {
                    val chat = rowChats.getOrNull(col)
                    if (chat != null) {
                        PinnedGridTile(
                            conversation = chat,
                            reserveBubbleSpace = rowHasBubble,
                            onClick = { onOpenConversation(chat.id) },
                            onLongPress = { held -> onLongPressConversation(chat, held) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedGridTile(
    conversation: Conversation,
    reserveBubbleSpace: Boolean,
    onClick: () -> Unit,
    onLongPress: (HeldItem?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isChatDarkTheme()
    val hasNew = conversation.unreadCount > 0 || conversation.isTyping
    val haptics = rememberHaptics()
    val previewSurface = if (dark) Color(0xFF2C2C2E) else Color.White

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .longPressMenuClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.play(Haptic.Select)
                    onLongPress(LongPressOrigin.consume())
                },
            )
            .padding(vertical = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (reserveBubbleSpace) 26.dp else 2.dp),
        ) {
            Avatar(
                seed = conversation.avatarSeed,
                size = 76.dp,
                isCommunity = conversation.isCommunity,
                participants = conversation.participants,
            )
            if (hasNew) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-24).dp),
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 104.dp)
                            .shadow(4.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(previewSurface)
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                RoundedCornerShape(12.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (conversation.isTyping) "Typing…" else conversation.lastMessage,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .offset(y = (-2).dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(previewSurface)
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                CircleShape,
                            ),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            if (conversation.unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(imessageBlue()),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = conversation.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Conversation row supporting:
 * - Left blue unread dot (or Edit-mode selection checkbox)
 * - Swipe right -> Pin & Mark read
 * - Swipe left -> Mute & Delete
 * - Long-press -> glass menu with the same actions
 */
@Composable
internal fun SwipeableConversationRow(
    conversation: Conversation,
    isEditMode: Boolean,
    isSelected: Boolean,
    isSwipedOpen: Boolean,
    onSwipeOpenChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onLongPress: (HeldItem?) -> Unit,
    onPin: () -> Unit,
    onToggleRead: () -> Unit,
    onMute: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxRevealPx = with(density) { SWIPE_REVEAL_WIDTH.toPx() }
    val offsetX = remember(conversation.id) { Animatable(0f) }

    LaunchedEffect(isSwipedOpen, isEditMode) {
        if ((!isSwipedOpen || isEditMode) && offsetX.value != 0f) {
            offsetX.animateTo(0f, tween(180))
        }
    }

    val closeSwipeAndRun: (() -> Unit) -> Unit = { action ->
        scope.launch {
            offsetX.animateTo(0f, tween(160))
            onSwipeOpenChange(false)
            action()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds(),
    ) {
        // Revealed background actions when swiped
        if (!isEditMode && offsetX.value != 0f) {
            Row(modifier = Modifier.matchParentSize()) {
                if (offsetX.value > 0f) {
                    Row(modifier = Modifier.width(SWIPE_REVEAL_WIDTH).fillMaxHeight()) {
                        SwipeActionTile(
                            label = if (conversation.isPinned) "Unpin" else "Pin",
                            icon = if (conversation.isPinned) SfIcons.PinFill else SfIcons.Pin,
                            color = SWIPE_PIN_COLOR,
                            onClick = { closeSwipeAndRun(onPin) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        SwipeActionTile(
                            label = if (conversation.unreadCount > 0) "Read" else "Unread",
                            icon = SfIcons.CheckCircleFill,
                            color = imessageBlue(),
                            onClick = { closeSwipeAndRun(onToggleRead) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                    Row(modifier = Modifier.width(SWIPE_REVEAL_WIDTH).fillMaxHeight()) {
                        SwipeActionTile(
                            label = if (conversation.isMuted) "Unmute" else "Mute",
                            icon = if (conversation.isMuted) SfIcons.Bell else SfIcons.BellSlash,
                            color = SWIPE_MUTE_COLOR,
                            onClick = { closeSwipeAndRun(onMute) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        SwipeActionTile(
                            label = "Delete",
                            icon = SfIcons.Trash,
                            color = SWIPE_DELETE_COLOR,
                            onClick = { closeSwipeAndRun(onDelete) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }

        // Foreground row content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.background)
                .then(
                    if (isEditMode) {
                        Modifier.clickable(onClick = onToggleSelect)
                    } else {
                        Modifier
                            .draggable(
                                orientation = Orientation.Horizontal,
                                state = rememberDraggableState { delta ->
                                    scope.launch {
                                        val next = (offsetX.value + delta).coerceIn(-maxRevealPx, maxRevealPx)
                                        offsetX.snapTo(next)
                                    }
                                },
                                onDragStopped = { velocity ->
                                    scope.launch {
                                        val cur = offsetX.value
                                        val threshold = maxRevealPx * 0.42f
                                        val target = when {
                                            cur > threshold || (cur > 24f && velocity > 700f) -> maxRevealPx
                                            cur < -threshold || (cur < -24f && velocity < -700f) -> -maxRevealPx
                                            else -> 0f
                                        }
                                        if (target != 0f) haptics.play(Haptic.Tick)
                                        onSwipeOpenChange(target != 0f)
                                        offsetX.animateTo(target, tween(180))
                                    }
                                },
                            )
                            .longPressMenuClickable(
                                onClick = {
                                    if (offsetX.value != 0f) {
                                        scope.launch {
                                            offsetX.animateTo(0f, tween(160))
                                            onSwipeOpenChange(false)
                                        }
                                    } else {
                                        onClick()
                                    }
                                },
                                onLongClick = {
                                    if (offsetX.value == 0f) {
                                        haptics.play(Haptic.Select)
                                        onLongPress(LongPressOrigin.consume())
                                    } else {
                                        LongPressOrigin.consume()
                                    }
                                },
                            )
                    },
                ),
        ) {
            ConversationRowContent(
                conversation = conversation,
                isEditMode = isEditMode,
                isSelected = isSelected,
            )
        }
    }
}

@Composable
internal fun ConversationRowContent(
    conversation: Conversation,
    isEditMode: Boolean,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val hasUnread = conversation.unreadCount > 0
    val blue = imessageBlue()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = PAGE_GUTTER, top = 11.dp, bottom = 11.dp),
    ) {
        if (isEditMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(start = 6.dp, end = 8.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) blue else Color.Transparent)
                    .border(
                        width = if (isSelected) 0.dp else 1.5.dp,
                        color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        shape = CircleShape,
                    ),
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = SfIcons.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.width(16.dp),
            ) {
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(blue),
                    )
                }
            }
        }

        Avatar(
            seed = conversation.avatarSeed,
            size = 54.dp,
            isCommunity = conversation.isCommunity,
            participants = conversation.participants,
        )
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (conversation.isPinned) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = SfIcons.PinFill,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(12.dp),
                    )
                }
                if (conversation.isMuted) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = SfIcons.BellSlash,
                        contentDescription = "Muted",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(12.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = conversation.timestamp,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = SfIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(13.dp),
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (conversation.isTyping) "Typing…" else conversation.lastMessage,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (hasUnread) FontWeight.Medium else FontWeight.Normal,
                color = if (conversation.isTyping) {
                    blue
                } else if (hasUnread) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                lineHeight = 18.sp,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SwipeActionTile(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .background(color)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ChatsSelectionBottomBar(
    visible: Boolean,
    selectedCount: Int,
    bottomPadding: PaddingValues,
    hazeState: HazeState,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
        exit = fadeOut(tween(120)) + slideOutVertically(tween(140)) { it / 2 },
        modifier = modifier,
    ) {
        val enabled = selectedCount > 0
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = BAR_GUTTER,
                    end = BAR_GUTTER,
                    bottom = bottomPadding.calculateBottomPadding() + 8.dp,
                )
                .chatGlassSurface(shape = RoundedCornerShape(24.dp), hazeState = hazeState)
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Read",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) imessageBlue() else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled, onClick = onMarkRead)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Text(
                text = if (selectedCount > 0) "$selectedCount Selected" else "Select Chats",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Delete",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) SWIPE_DELETE_COLOR else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled, onClick = onDelete)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}
