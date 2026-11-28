package com.music.bitchord.ui.chats

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
    hazeState: HazeState,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSelectEmoji: (String) -> Unit,
    onOpenEmojiPicker: (Message) -> Unit,
    onReply: (Message) -> Unit,
    onCopy: (Message) -> Unit,
    onForward: (Message) -> Unit,
    onEdit: (Message) -> Unit,
    onSave: (Message) -> Unit,
    onInfo: (Message) -> Unit,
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
                if (message.type is MessageType.Media) {
                    IosMenuRow(
                        label = "Save",
                        icon = SfIcons.Download,
                        onClick = {
                            onSave(message)
                            onDismiss()
                        },
                    )
                }
                IosMenuRow(
                    label = "Info",
                    icon = SfIcons.Info,
                    onClick = {
                        onInfo(message)
                        onDismiss()
                    },
                )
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

/**
 * Glass attachment menu opened from the composer's "+" button:
 * Camera, Photos, GIF, Files, Audio, Share Song, Jam Invite.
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
                .width(224.dp)
                .padding(bottom = 10.dp)
                .iosMenuPanel(
                    translucent = true,
                    backdrop = backdrop,
                    hazeState = hazeState,
                )
                .padding(vertical = 6.dp),
        ) {
            IosMenuRow(label = "Camera", icon = SfIcons.Camera, onClick = onCamera)
            IosMenuRow(label = "Photos", icon = SfIcons.Photos, onClick = onPhotos)
            IosMenuRow(label = "GIF", icon = SfIcons.Gif, onClick = onGif)
            IosMenuRow(label = "Files", icon = SfIcons.Document, onClick = onFiles)
            IosMenuRow(label = "Audio", icon = SfIcons.Mic, onClick = onAudio)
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
    conversations: List<Conversation>,
    hazeState: HazeState,
    backdrop: Backdrop,
    onForward: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    if (message == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIds = remember(message.id) { mutableStateListOf<String>() }
    var search by remember(message.id) { mutableStateOf("") }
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
                    text = "Forward to",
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
        DeliveryStatus.DELIVERED -> "Delivered"
        DeliveryStatus.SENT -> "Sent"
        null -> if (message.isFromMe) "Delivered" else "Received"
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
