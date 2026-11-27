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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.chat.Conversation
import com.music.bitchord.data.chat.DeliveryStatus
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageReaction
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
 * Full-screen blurred backdrop overlay shown on long-press of a message:
 * Tapback pill above (heart, thumbs up, thumbs down, haha, !!, ?),
 * message preview in the center, and glass menu below (Reply, Copy, Save, Info, Delete).
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun MessageLongPressOverlay(
    message: Message?,
    hazeState: HazeState,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSelectReaction: (MessageReaction) -> Unit,
    onReply: (Message) -> Unit,
    onCopy: (Message) -> Unit,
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
            // Tapback pill above
            TapbackPickerPill(
                selectedReaction = message.reaction,
                hazeState = hazeState,
                backdrop = backdrop,
                onSelect = { reaction ->
                    onSelectReaction(reaction)
                    onDismiss()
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
                    label = if (message.isSaved) "Unsave" else "Save",
                    icon = SfIcons.Bookmark,
                    onClick = {
                        onSave(message)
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
private fun TapbackPickerPill(
    selectedReaction: MessageReaction?,
    hazeState: HazeState,
    backdrop: Backdrop,
    onSelect: (MessageReaction) -> Unit,
) {
    val menuColors = iosMenuColors()
    val blue = imessageBlue()
    val pillShape = remember { RoundedCornerShape(percent = 50) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .shadow(16.dp, pillShape, clip = false)
            .chatGlassSurface(shape = pillShape, hazeState = hazeState)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        TapbackOption(
            selected = selectedReaction == MessageReaction.HEART,
            selectedBg = blue,
            defaultColor = menuColors.label,
            onClick = { onSelect(MessageReaction.HEART) },
        ) { tint ->
            Icon(
                imageVector = SfIcons.HeartFill,
                contentDescription = "Heart",
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        TapbackOption(
            selected = selectedReaction == MessageReaction.THUMBS_UP,
            selectedBg = blue,
            defaultColor = menuColors.label,
            onClick = { onSelect(MessageReaction.THUMBS_UP) },
        ) { tint ->
            Icon(
                imageVector = SfIcons.ThumbsUp,
                contentDescription = "Thumbs up",
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        TapbackOption(
            selected = selectedReaction == MessageReaction.THUMBS_DOWN,
            selectedBg = blue,
            defaultColor = menuColors.label,
            onClick = { onSelect(MessageReaction.THUMBS_DOWN) },
        ) { tint ->
            Icon(
                imageVector = SfIcons.ThumbsDown,
                contentDescription = "Thumbs down",
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        TapbackOption(
            selected = selectedReaction == MessageReaction.HAHA,
            selectedBg = blue,
            defaultColor = menuColors.label,
            onClick = { onSelect(MessageReaction.HAHA) },
        ) { tint ->
            Text(
                text = "HA\nHA",
                color = tint,
                fontSize = 9.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
        }
        TapbackOption(
            selected = selectedReaction == MessageReaction.EXCLAMATION,
            selectedBg = blue,
            defaultColor = menuColors.label,
            onClick = { onSelect(MessageReaction.EXCLAMATION) },
        ) { tint ->
            Text(
                text = "!!",
                color = tint,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
            )
        }
        TapbackOption(
            selected = selectedReaction == MessageReaction.QUESTION,
            selectedBg = blue,
            defaultColor = menuColors.label,
            onClick = { onSelect(MessageReaction.QUESTION) },
        ) { tint ->
            Text(
                text = "?",
                color = tint,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun TapbackOption(
    selected: Boolean,
    selectedBg: Color,
    defaultColor: Color,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        content(if (selected) Color.White else defaultColor)
    }
}

/**
 * Small tapback reaction badge displayed on the bubble corner.
 */
@Composable
internal fun MessageReactionCornerPill(
    reaction: MessageReaction? = null,
    reactionEmoji: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (reaction == null && reactionEmoji.isNullOrBlank()) return
    val blue = imessageBlue()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(24.dp)
            .widthIn(min = 26.dp)
            .clip(CircleShape)
            .background(blue)
            .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
    ) {
        when (reaction) {
            MessageReaction.HEART -> Icon(
                imageVector = SfIcons.HeartFill,
                contentDescription = "Heart",
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
            MessageReaction.THUMBS_UP -> Icon(
                imageVector = SfIcons.ThumbsUp,
                contentDescription = "Thumbs up",
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
            MessageReaction.THUMBS_DOWN -> Icon(
                imageVector = SfIcons.ThumbsDown,
                contentDescription = "Thumbs down",
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
            MessageReaction.HAHA -> Text(
                text = "HAHA",
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.2.sp,
            )
            MessageReaction.EXCLAMATION -> Text(
                text = "!!",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
            )
            MessageReaction.QUESTION -> Text(
                text = "?",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
            )
            null -> Text(
                text = reactionEmoji.orEmpty(),
                color = Color.White,
                fontSize = 12.sp,
            )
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

@Composable
internal fun DeleteMessageDialog(
    message: Message?,
    onDeleteForMe: (Message) -> Unit,
    onDeleteForEveryone: (Message) -> Unit,
    onDismiss: () -> Unit,
) {
    if (message == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Delete Message?",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (message.canDeleteForEveryone) {
                        "Delete only on this device, or delete for everyone in this conversation."
                    } else {
                        "This removes the message from this device."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (message.canDeleteForEveryone) {
                    TextButton(
                        onClick = {
                            onDeleteForEveryone(message)
                            onDismiss()
                        },
                    ) {
                        Text(
                            text = "Delete for Everyone",
                            color = DELETE_ACTION_RED,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                TextButton(
                    onClick = {
                        onDeleteForMe(message)
                        onDismiss()
                    },
                ) {
                    Text(
                        text = "Delete for Me",
                        color = DELETE_ACTION_RED,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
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
                if (!message.reactionEmoji.isNullOrBlank()) {
                    Text("Reaction: ${message.reactionEmoji}", style = MaterialTheme.typography.bodyMedium)
                }
                if (message.isSaved) {
                    Text("Saved: Yes", style = MaterialTheme.typography.bodyMedium)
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
