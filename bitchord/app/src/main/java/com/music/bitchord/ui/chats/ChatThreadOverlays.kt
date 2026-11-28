package com.music.bitchord.ui.chats

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.music.bitchord.data.chat.ChatWallpaperOption
import com.music.bitchord.data.chat.DEFAULT_CHAT_WALLPAPERS
import com.music.bitchord.data.chat.MediaUploadRequest
import com.music.bitchord.data.chat.StarredMessageItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.data.chat.DEFAULT_QUICK_REACTION_EMOJIS
import com.music.bitchord.data.chat.DeliveryStatus
import com.music.bitchord.data.chat.EmojiCategoryPage
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageReaction
import com.music.bitchord.data.chat.MessageType
import com.music.bitchord.data.chat.ReactionChip
import com.music.bitchord.data.chat.defaultEmojiPickerPages
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosMenuRow
import com.music.bitchord.ui.components.IosMenuSeparator
import com.music.bitchord.ui.components.IosMenuWidth
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.iosMenuColors
import com.music.bitchord.ui.components.iosMenuPanel
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.AccentRed
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

private val DELETE_ACTION_RED = Color(0xFFFF3B30)

/**
 * Full-screen blurred backdrop overlay shown on single tap or long-press of a message:
 * Session emoji reactions row + chevron for full emoji picker above,
 * message preview in the center, and rounded glass options list below.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun MessageLongPressOverlay(
    message: Message?,
    quickEmojis: List<String> = DEFAULT_QUICK_REACTION_EMOJIS,
    canBanCommunityUser: Boolean = false,
    hazeState: HazeState,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSelectEmoji: (String) -> Unit,
    onOpenEmojiPicker: (Message) -> Unit,
    onReply: (Message) -> Unit,
    onCopy: (Message) -> Unit,
    onForward: (Message) -> Unit,
    onEdit: (Message) -> Unit,
    onStar: (Message) -> Unit,
    onSelect: (Message) -> Unit,
    onInfo: (Message) -> Unit,
    onBanUser: (Message, Boolean) -> Unit = { _, _ -> },
    onDelete: (Message) -> Unit,
    bubblePreview: @Composable (Message) -> Unit,
) {
    if (message == null) return

    BackHandler(onBack = onDismiss)

    val dark = isChatDarkTheme()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val scrimColor = when {
        reduceDynamicBlur && dark -> Color.Black.copy(alpha = 0.70f)
        reduceDynamicBlur -> Color.Black.copy(alpha = 0.42f)
        dark -> Color.Black.copy(alpha = 0.44f)
        else -> Color.Black.copy(alpha = 0.22f)
    }
    val selectedEmojis = remember(message.reactions, message.reactionEmoji) {
        buildSet {
            message.reactions.filter { it.isFromMe }.forEach { add(it.emoji) }
            if (isEmpty() && !message.reactionEmoji.isNullOrBlank()) {
                add(message.reactionEmoji)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Blurred backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (reduceDynamicBlur) {
                        Modifier
                    } else {
                        Modifier.optimizedHazeEffect(
                            state = hazeState,
                            style = HazeMaterials.ultraThin(MaterialTheme.colorScheme.background),
                        )
                    },
                )
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = PAGE_GUTTER, vertical = 40.dp),
        ) {
            EmojiReactionBarPill(
                emojis = quickEmojis.ifEmpty { DEFAULT_QUICK_REACTION_EMOJIS }.take(6),
                selectedEmojis = selectedEmojis,
                hazeState = hazeState,
                onSelectEmoji = { emoji ->
                    onSelectEmoji(emoji)
                    onDismiss()
                },
                onOpenMore = {
                    onDismiss()
                    onOpenEmojiPicker(message)
                },
            )

            Spacer(Modifier.height(10.dp))

            // Lifted message preview
            Box(
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                bubblePreview(message)
            }

            Spacer(Modifier.height(10.dp))

            // Context menu below
            Column(
                modifier = Modifier
                    .width(IosMenuWidth)
                    .iosMenuPanel(
                        translucent = true,
                        backdrop = backdrop,
                        hazeState = hazeState,
                    )
                    .padding(vertical = 6.dp),
            ) {
                IosMenuRow(
                    label = "Reply",
                    icon = SfIcons.Reply,
                    onClick = {
                        onReply(message)
                        onDismiss()
                    },
                )
                IosMenuRow(
                    label = "Copy",
                    icon = SfIcons.ContentCopy,
                    onClick = {
                        onCopy(message)
                        onDismiss()
                    },
                )
                IosMenuRow(
                    label = "Forward",
                    icon = SfIcons.Share,
                    onClick = {
                        onForward(message)
                        onDismiss()
                    },
                )
                if (message.canEdit) {
                    IosMenuRow(
                        label = "Edit",
                        icon = SfIcons.Draw,
                        onClick = {
                            onEdit(message)
                            onDismiss()
                        },
                    )
                }
                val starred = message.isStarred || message.isSaved
                IosMenuRow(
                    label = if (starred) "Unstar" else "Star",
                    icon = if (starred) SfIcons.StarFill else SfIcons.Star,
                    iconTint = if (starred) Color(0xFFFFD60A) else Color.Unspecified,
                    onClick = {
                        onStar(message)
                        onDismiss()
                    },
                )
                IosMenuRow(
                    label = "Select",
                    icon = SfIcons.CheckCircleFill,
                    onClick = {
                        onSelect(message)
                        onDismiss()
                    },
                )
                IosMenuRow(
                    label = "Info",
                    icon = SfIcons.Info,
                    onClick = {
                        onInfo(message)
                        onDismiss()
                    },
                )
                if (canBanCommunityUser && !message.isFromMe && !message.senderId.isNullOrBlank()) {
                    IosMenuRow(
                        label = "Ban User",
                        icon = SfIcons.Block,
                        iconTint = DELETE_ACTION_RED,
                        labelColor = DELETE_ACTION_RED,
                        onClick = {
                            onBanUser(message, false)
                            onDismiss()
                        },
                    )
                    IosMenuRow(
                        label = "Ban & Delete All",
                        icon = SfIcons.DeleteSweep,
                        iconTint = DELETE_ACTION_RED,
                        labelColor = DELETE_ACTION_RED,
                        onClick = {
                            onBanUser(message, true)
                            onDismiss()
                        },
                    )
                }
                IosMenuSeparator()
                IosMenuRow(
                    label = "Delete",
                    icon = SfIcons.Trash,
                    iconTint = DELETE_ACTION_RED,
                    labelColor = DELETE_ACTION_RED,
                    onClick = {
                        onDelete(message)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun EmojiReactionBarPill(
    emojis: List<String>,
    selectedEmojis: Set<String>,
    hazeState: HazeState,
    onSelectEmoji: (String) -> Unit,
    onOpenMore: () -> Unit,
) {
    val menuColors = iosMenuColors()
    val blue = imessageBlue()
    val pillShape = remember { RoundedCornerShape(percent = 50) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .shadow(16.dp, pillShape, clip = false)
            .chatGlassSurface(shape = pillShape, hazeState = hazeState)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        emojis.forEach { emoji ->
            val selected = emoji in selectedEmojis
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (selected) blue else Color.Transparent)
                    .clickable { onSelectEmoji(emoji) },
            ) {
                Text(
                    text = emoji,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(menuColors.label.copy(alpha = 0.08f))
                .clickable(onClick = onOpenMore),
        ) {
            Icon(
                imageVector = SfIcons.ChevronRight,
                contentDescription = "More emojis",
                tint = menuColors.label,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Small emoji reaction pills with counts displayed on the bubble corner.
 */
@Composable
internal fun MessageReactionCornerPill(
    reactions: List<ReactionChip> = emptyList(),
    reaction: MessageReaction? = null,
    reactionEmoji: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chips = remember(reactions, reaction, reactionEmoji) {
        if (reactions.isNotEmpty()) {
            reactions
        } else {
            val fallback = reactionEmoji?.takeIf { it.isNotBlank() } ?: when (reaction) {
                MessageReaction.HEART -> "❤️"
                MessageReaction.THUMBS_UP -> "👍"
                MessageReaction.THUMBS_DOWN -> "👎"
                MessageReaction.HAHA -> "😂"
                MessageReaction.EXCLAMATION -> "‼️"
                MessageReaction.QUESTION -> "❓"
                null -> null
            }
            if (fallback != null) listOf(ReactionChip(emoji = fallback, count = 1, isFromMe = false))
            else emptyList()
        }
    }
    if (chips.isEmpty()) return

    val blue = imessageBlue()
    val dark = isChatDarkTheme()
    val neutralBg = if (dark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val neutralFg = if (dark) Color.White else Color.Black

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        chips.take(4).forEach { chip ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .height(23.dp)
                    .widthIn(min = 30.dp)
                    .clip(CircleShape)
                    .background(if (chip.isFromMe) blue else neutralBg)
                    .border(1.2.dp, MaterialTheme.colorScheme.background, CircleShape)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 7.dp),
            ) {
                Text(
                    text = chip.emoji,
                    fontSize = 12.sp,
                )
                Text(
                    text = chip.count.toString(),
                    color = if (chip.isFromMe) Color.White else neutralFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (chips.size > 4) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(23.dp)
                    .clip(CircleShape)
                    .background(neutralBg)
                    .border(1.2.dp, MaterialTheme.colorScheme.background, CircleShape)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 6.dp),
            ) {
                Text(
                    text = "+${chips.size - 4}",
                    color = neutralFg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private val READ_BLUE_CHECK = Color(0xFF34B7F1)

/**
 * Telegram/WhatsApp-style single-row bubble footer inside the bubble:
 * reaction chips on the left (mine highlighted, tap toggles directly),
 * then "edited" (never edit time), time, and outgoing status icon on the right.
 */
@Composable
internal fun MessageBubbleFooter(
    message: Message,
    secondaryColor: Color,
    isOnPrimaryBubble: Boolean,
    onToggleReactionChip: (String) -> Unit,
    onResendFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chips = remember(message.reactions, message.reaction, message.reactionEmoji) {
        if (message.reactions.isNotEmpty()) {
            message.reactions
        } else {
            val fallback = message.reactionEmoji?.takeIf { it.isNotBlank() } ?: when (message.reaction) {
                MessageReaction.HEART -> "❤️"
                MessageReaction.THUMBS_UP -> "👍"
                MessageReaction.THUMBS_DOWN -> "👎"
                MessageReaction.HAHA -> "😂"
                MessageReaction.EXCLAMATION -> "‼️"
                MessageReaction.QUESTION -> "❓"
                null -> null
            }
            if (fallback != null) listOf(ReactionChip(emoji = fallback, count = 1, isFromMe = false))
            else emptyList()
        }
    }
    val timeText = message.timestampLabel.orEmpty()
    val hasFooterRight = message.isEdited || timeText.isNotEmpty() || message.isFromMe
    if (chips.isEmpty() && !hasFooterRight) return

    val blue = imessageBlue()
    val dark = isChatDarkTheme()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (chips.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .horizontalScroll(rememberScrollState()),
            ) {
                chips.take(5).forEach { chip ->
                    val chipBg = when {
                        chip.isFromMe && isOnPrimaryBubble -> Color.White.copy(alpha = 0.28f)
                        chip.isFromMe -> blue.copy(alpha = 0.22f)
                        isOnPrimaryBubble -> Color.Black.copy(alpha = 0.16f)
                        dark -> Color.White.copy(alpha = 0.09f)
                        else -> Color.Black.copy(alpha = 0.06f)
                    }
                    val chipBorder = when {
                        chip.isFromMe && isOnPrimaryBubble -> Color.White.copy(alpha = 0.72f)
                        chip.isFromMe -> blue
                        else -> Color.Transparent
                    }
                    val countColor = when {
                        chip.isFromMe && isOnPrimaryBubble -> Color.White
                        chip.isFromMe -> if (dark) Color.White else blue
                        isOnPrimaryBubble -> Color.White.copy(alpha = 0.90f)
                        else -> secondaryColor
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .height(21.dp)
                            .clip(CircleShape)
                            .background(chipBg)
                            .then(
                                if (chipBorder != Color.Transparent) {
                                    Modifier.border(1.dp, chipBorder, CircleShape)
                                } else Modifier
                            )
                            .clickable { onToggleReactionChip(chip.emoji) }
                            .padding(horizontal = 6.dp),
                    ) {
                        Text(text = chip.emoji, fontSize = 11.sp)
                        Text(
                            text = chip.count.toString(),
                            color = countColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (message.isEdited) {
                Text(
                    text = "edited",
                    color = secondaryColor,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                )
            }
            if (timeText.isNotEmpty()) {
                Text(
                    text = timeText,
                    color = secondaryColor,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                )
            }
            if (message.isFromMe) {
                val status = message.deliveryStatus ?: DeliveryStatus.SENT
                when (status) {
                    DeliveryStatus.SENDING -> {
                        Icon(
                            imageVector = SfIcons.Clock,
                            contentDescription = "Sending",
                            tint = secondaryColor,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    DeliveryStatus.SENT -> {
                        Icon(
                            imageVector = SfIcons.Check,
                            contentDescription = "Sent",
                            tint = secondaryColor,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    DeliveryStatus.READ -> {
                        Box(modifier = Modifier.width(17.dp).height(13.dp)) {
                            Icon(
                                imageVector = SfIcons.Check,
                                contentDescription = "Read",
                                tint = READ_BLUE_CHECK,
                                modifier = Modifier.size(13.dp).align(Alignment.CenterStart),
                            )
                            Icon(
                                imageVector = SfIcons.Check,
                                contentDescription = null,
                                tint = READ_BLUE_CHECK,
                                modifier = Modifier
                                    .size(13.dp)
                                    .align(Alignment.CenterEnd)
                                    .offset(x = (-1).dp),
                            )
                        }
                    }
                    DeliveryStatus.FAILED -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(DELETE_ACTION_RED)
                                .clickable(onClick = onResendFailed),
                        ) {
                            Text(
                                text = "!",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Glass attachment menu opened from the composer's "+" button:
 * Camera, Photos & video, Files, Audio, GIF, Share Song, Jam Invite.
 */
@Composable
internal fun ComposerAttachGlassMenu(
    visible: Boolean,
    hazeState: HazeState,
    backdrop: Backdrop,
    onCamera: () -> Unit,
    onPhotos: () -> Unit,
    onGif: () -> Unit,
    onFiles: () -> Unit,
    onAudio: () -> Unit,
    onShareSong: () -> Unit,
    onJamInvite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)) + slideInVertically(tween(160)) { it / 3 } + scaleIn(
            tween(160),
            initialScale = 0.92f,
        ),
        exit = fadeOut(tween(110)) + slideOutVertically(tween(120)) { it / 3 },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .width(232.dp)
                .padding(bottom = 10.dp)
                .iosMenuPanel(
                    translucent = true,
                    backdrop = backdrop,
                    hazeState = hazeState,
                )
                .padding(vertical = 6.dp),
        ) {
            IosMenuRow(label = "Camera", icon = SfIcons.Camera, onClick = onCamera)
            IosMenuRow(label = "Photos & video", icon = SfIcons.Photos, onClick = onPhotos)
            IosMenuRow(label = "Files", icon = SfIcons.Document, onClick = onFiles)
            IosMenuRow(label = "Audio", icon = SfIcons.Mic, onClick = onAudio)
            IosMenuRow(label = "GIF", icon = SfIcons.Gif, onClick = onGif)
            IosMenuSeparator()
            IosMenuRow(
                label = "Share Song",
                icon = SfIcons.MusicNote,
                iconTint = AccentRed,
                onClick = onShareSong,
            )
            IosMenuRow(
                label = "Jam Invite",
                icon = SfIcons.GraphicEq,
                iconTint = AccentRed,
                onClick = onJamInvite,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListenTogetherPlaceholderSheet(
    conversationName: String,
    onStartJam: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = chatSheetBackground(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PAGE_GUTTER, vertical = 20.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(AccentRed.copy(alpha = 0.14f)),
            ) {
                Icon(
                    imageVector = SfIcons.Headphones,
                    contentDescription = null,
                    tint = AccentRed,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Start a jam",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Listen in real time with $conversationName",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(AccentRed)
                    .clickable {
                        onStartJam()
                        onDismiss()
                    },
            ) {
                Text(
                    text = "Start a jam",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeleteMessageDialog(
    message: Message?,
    hazeState: HazeState,
    backdrop: Backdrop,
    onDeleteForMe: (Message) -> Unit,
    onDeleteForEveryone: (Message) -> Unit,
    onDismiss: () -> Unit,
) {
    if (message == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val contentColor = chatGlassContentColor()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.38f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PAGE_GUTTER, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .iosMenuPanel(
                        translucent = true,
                        backdrop = backdrop,
                        hazeState = hazeState,
                    )
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    text = if (message.canDeleteForEveryone) {
                        "Delete for me removes it from this device. Delete for everyone sends an unsend request."
                    } else {
                        "Delete this message from this device?"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
                IosMenuSeparator()
                if (message.canDeleteForEveryone) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDeleteForEveryone(message)
                                onDismiss()
                            }
                            .padding(vertical = 14.dp),
                    ) {
                        Text(
                            text = "Delete for everyone",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = DELETE_ACTION_RED,
                        )
                    }
                    IosMenuSeparator()
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDeleteForMe(message)
                            onDismiss()
                        }
                        .padding(vertical = 14.dp),
                ) {
                    Text(
                        text = "Delete for me",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = DELETE_ACTION_RED,
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .iosMenuPanel(
                        translucent = true,
                        backdrop = backdrop,
                        hazeState = hazeState,
                    )
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 14.dp),
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = imessageBlue(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FullEmojiPickerSheet(
    visible: Boolean,
    hazeState: HazeState,
    backdrop: Backdrop,
    loadPages: suspend () -> List<EmojiCategoryPage>,
    onSelectEmoji: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pages by remember { mutableStateOf(defaultEmojiPickerPages()) }
    var selectedCategory by remember { mutableStateOf(0) }
    val contentColor = chatGlassContentColor()

    LaunchedEffect(visible) {
        val loaded = runCatching { loadPages() }.getOrNull()
        if (!loaded.isNullOrEmpty()) {
            pages = loaded
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PAGE_GUTTER, vertical = 12.dp)
                .iosMenuPanel(
                    translucent = true,
                    backdrop = backdrop,
                    hazeState = hazeState,
                )
                .padding(top = 14.dp, bottom = 10.dp),
        ) {
            Text(
                text = "Reactions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
            ) {
                pages.forEachIndexed { idx, page ->
                    val selected = idx == selectedCategory
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else contentColor.copy(alpha = 0.8f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) imessageBlue() else contentColor.copy(alpha = 0.1f))
                            .clickable { selectedCategory = idx }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            IosMenuSeparator()

            val currentEmojis = pages.getOrNull(selectedCategory)?.emojis.orEmpty()
            val rows = remember(currentEmojis) { currentEmojis.chunked(7) }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 340.dp),
            ) {
                items(rows) { rowEmojis ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (i in 0 until 7) {
                            val emoji = rowEmojis.getOrNull(i)
                            if (emoji != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            onSelectEmoji(emoji)
                                            onDismiss()
                                        },
                                ) {
                                    Text(text = emoji, fontSize = 24.sp)
                                }
                            } else {
                                Spacer(Modifier.size(40.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ForwardMessageGlassSheet(
    message: Message?,
    selectedCount: Int = if (message != null) 1 else 0,
    conversations: List<Conversation>,
    hazeState: HazeState,
    backdrop: Backdrop,
    onForward: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    if (message == null && selectedCount <= 0) return
    val sheetKey = message?.id ?: "multi_$selectedCount"
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIds = remember(sheetKey) { mutableStateListOf<String>() }
    var search by remember(sheetKey) { mutableStateOf("") }
    val contentColor = chatGlassContentColor()
    val blue = imessageBlue()
    val visibleChats = remember(conversations, search) {
        val needle = search.trim()
        conversations
            .filter { !it.isBlocked }
            .filter { needle.isEmpty() || it.name.contains(needle, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PAGE_GUTTER, vertical = 12.dp)
                .iosMenuPanel(
                    translucent = true,
                    backdrop = backdrop,
                    hazeState = hazeState,
                )
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (selectedCount > 1) "Forward $selectedCount messages to" else "Forward to",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor.copy(alpha = 0.72f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = SfIcons.Search,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.55f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (search.isEmpty()) {
                        Text(
                            text = "Search chats",
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor.copy(alpha = 0.45f),
                        )
                    }
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentColor),
                        cursorBrush = SolidColor(blue),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 300.dp),
            ) {
                items(visibleChats, key = { it.id }) { chat ->
                    val isSelected = chat.id in selectedIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (isSelected) selectedIds.remove(chat.id) else selectedIds.add(chat.id)
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Avatar(seed = chat.avatarSeed, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = chat.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    chat.isCommunity -> "Community"
                                    chat.isGroup -> "Group"
                                    else -> "Direct message"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.62f),
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) blue else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) blue else contentColor.copy(alpha = 0.35f),
                                    shape = CircleShape,
                                ),
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = SfIcons.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            val count = selectedIds.size
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(if (count > 0) blue else contentColor.copy(alpha = 0.14f))
                    .clickable(enabled = count > 0) {
                        onForward(selectedIds.toList())
                        onDismiss()
                    },
            ) {
                Text(
                    text = if (count <= 1) "Forward" else "Forward ($count)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (count > 0) Color.White else contentColor.copy(alpha = 0.45f),
                )
            }
        }
    }
}

@Composable
internal fun MessageInfoDialog(
    message: Message?,
    onDismiss: () -> Unit,
) {
    if (message == null) return
    val statusText = when (message.deliveryStatus) {
        DeliveryStatus.READ -> "Read"
        DeliveryStatus.SENT -> "Sent"
        DeliveryStatus.SENDING -> "Sending"
        DeliveryStatus.FAILED -> "Failed"
        null -> if (message.isFromMe) "Sent" else "Received"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Message Info",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("From: ${message.senderName}", style = MaterialTheme.typography.bodyMedium)
                if (!message.senderId.isNullOrBlank()) {
                    Text(
                        "Account ID: ${message.senderId.take(12)}…${message.senderId.takeLast(6)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val timestampText = remember(message.timestampMs, message.dayLabel, message.timestampLabel) {
                    if (message.timestampMs > 0L) {
                        java.text.SimpleDateFormat("MMM d, yyyy · h:mm:ss a", java.util.Locale.getDefault())
                            .format(java.util.Date(message.timestampMs))
                    } else {
                        listOfNotNull(message.dayLabel, message.timestampLabel).joinToString(" · ").ifBlank { "Just now" }
                    }
                }
                Text("Sent: $timestampText", style = MaterialTheme.typography.bodyMedium)
                Text("Status: $statusText", style = MaterialTheme.typography.bodyMedium)
                if (message.isEdited) {
                    Text("Edited: Yes", style = MaterialTheme.typography.bodyMedium)
                }
                if (message.expiresInMs > 0L) {
                    val secs = message.expiresInMs / 1000L
                    val expLabel = when {
                        secs < 60 -> "${secs}s"
                        secs < 3600 -> "${secs / 60}m"
                        secs < 86400 -> "${secs / 3600}h"
                        else -> "${secs / 86400}d"
                    }
                    Text("Disappearing timer: $expLabel", style = MaterialTheme.typography.bodyMedium)
                }
                if (!message.mediaSummary.isNullOrBlank()) {
                    Text("Attachment: ${message.mediaSummary}", style = MaterialTheme.typography.bodyMedium)
                }
                val reactionSummary = if (message.reactions.isNotEmpty()) {
                    message.reactions.joinToString("  ") { "${it.emoji} ${it.count}" }
                } else {
                    message.reactionEmoji.orEmpty()
                }
                if (reactionSummary.isNotBlank()) {
                    Text("Reactions: $reactionSummary", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = imessageBlue())
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MultiMediaCaptionSheet(
    attachments: List<MediaUploadRequest>,
    hazeState: HazeState,
    backdrop: Backdrop,
    onRemoveAt: (Int) -> Unit,
    onSend: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    if (attachments.isEmpty()) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var caption by remember { mutableStateOf("") }
    val contentColor = chatGlassContentColor()
    val blue = imessageBlue()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PAGE_GUTTER, vertical = 12.dp)
                .iosMenuPanel(translucent = true, backdrop = backdrop, hazeState = hazeState)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (attachments.size == 1) "Send attachment" else "Send ${attachments.size} items",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor.copy(alpha = 0.72f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(attachments) { idx, item ->
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(contentColor.copy(alpha = 0.08f)),
                    ) {
                        if (item.mimeType?.startsWith("image/") == true || item.mimeType?.startsWith("video/") == true || item.mimeType == null) {
                            AsyncImage(
                                model = item.uriString,
                                contentDescription = item.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = SfIcons.Document,
                                contentDescription = item.fileName,
                                tint = contentColor,
                                modifier = Modifier.align(Alignment.Center).size(30.dp),
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable { onRemoveAt(idx) },
                        ) {
                            Text("×", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(contentColor.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (caption.isEmpty()) {
                        Text(
                            text = "Add a caption…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor.copy(alpha = 0.45f),
                        )
                    }
                    BasicTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentColor),
                        cursorBrush = SolidColor(blue),
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(blue)
                        .clickable { onSend(caption.trim().takeIf { it.isNotBlank() }) },
                ) {
                    Icon(
                        imageVector = SfIcons.SendUp,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesSheet(
    starredItems: List<StarredMessageItem>,
    hazeState: HazeState,
    backdrop: Backdrop,
    onUnstar: (conversationId: String, messageId: String) -> Unit,
    onOpenMessage: (conversationId: String, messageId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val contentColor = chatGlassContentColor()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PAGE_GUTTER, vertical = 12.dp)
                .iosMenuPanel(translucent = true, backdrop = backdrop, hazeState = hazeState)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = SfIcons.StarFill,
                    contentDescription = null,
                    tint = Color(0xFFFFD60A),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Starred Messages",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    color = imessageBlue(),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            if (starredItems.isEmpty()) {
                Text(
                    text = "No starred messages yet. Tap & hold any message to Star it locally.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    items(starredItems, key = { "${it.conversationId}:${it.message.id}" }) { item ->
                        val preview = when (val t = item.message.type) {
                            is MessageType.Text -> t.text
                            is MessageType.LinkPreview -> t.url
                            is MessageType.SongCard -> "${t.title} — ${t.artist}"
                            is MessageType.JamInvite -> "Jam: ${t.title}"
                            is MessageType.CommunityInvite -> "Community: ${t.name}"
                            is MessageType.Media -> t.caption?.takeIf { it.isNotBlank() } ?: t.fileName.ifBlank { t.kind.name.lowercase() }
                            is MessageType.MediaAlbum -> t.caption?.takeIf { it.isNotBlank() } ?: "${t.items.size} media items"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(contentColor.copy(alpha = 0.06f))
                                .clickable {
                                    onDismiss()
                                    onOpenMessage(item.conversationId, item.message.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "${item.message.senderName} · ${item.conversationName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor.copy(alpha = 0.8f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                item.message.timestampLabel?.let { lbl ->
                                    Text(
                                        text = listOfNotNull(item.message.dayLabel, lbl).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor.copy(alpha = 0.5f),
                                    )
                                }
                            }
                            Icon(
                                imageVector = SfIcons.StarFill,
                                contentDescription = "Unstar",
                                tint = Color(0xFFFFD60A),
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { onUnstar(item.conversationId, item.message.id) }
                                    .padding(4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WallpaperPickerSheet(
    currentWallpaperId: String,
    hazeState: HazeState,
    backdrop: Backdrop,
    onSelect: (ChatWallpaperOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val contentColor = chatGlassContentColor()
    val blue = imessageBlue()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PAGE_GUTTER, vertical = 12.dp)
                .iosMenuPanel(translucent = true, backdrop = backdrop, hazeState = hazeState)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Chat Wallpaper",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    color = blue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DEFAULT_CHAT_WALLPAPERS.chunked(5).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        row.forEach { option ->
                            val selected = option.id == currentWallpaperId
                            val colors = option.colorsHex.map { Color(it.toInt() or (0xFF shl 24)) }
                            val bgModifier = if (option.isSolid || colors.size < 2) {
                                Modifier.background(colors.first())
                            } else {
                                Modifier.background(Brush.verticalGradient(colors))
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelect(option) },
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(bgModifier)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) blue else contentColor.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(12.dp),
                                        ),
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = SfIcons.Check,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatHeaderMenuPopover(
    visible: Boolean,
    hazeState: HazeState,
    backdrop: Backdrop,
    onSearchInChat: () -> Unit,
    onDetails: () -> Unit,
    onStarredMessages: () -> Unit,
    onWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(130)) + scaleIn(tween(150), initialScale = 0.92f),
        exit = fadeOut(tween(100)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .width(210.dp)
                .iosMenuPanel(translucent = true, backdrop = backdrop, hazeState = hazeState)
                .padding(vertical = 6.dp),
        ) {
            IosMenuRow(label = "Search in Chat", icon = SfIcons.Search, onClick = onSearchInChat)
            IosMenuRow(label = "Starred Messages", icon = SfIcons.Star, onClick = onStarredMessages)
            IosMenuRow(label = "Wallpaper", icon = SfIcons.Appearance, onClick = onWallpaper)
            IosMenuRow(label = "Details", icon = SfIcons.Info, onClick = onDetails)
        }
    }
}
