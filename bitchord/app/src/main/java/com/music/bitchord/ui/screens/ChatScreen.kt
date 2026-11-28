package com.music.bitchord.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.chat.ChatBackend
import com.music.bitchord.data.chat.DeliveryStatus
import com.music.bitchord.data.chat.MediaAttachmentKind
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageReply
import com.music.bitchord.data.chat.MessageType
import com.music.bitchord.data.chat.VoiceRecordingSession
import com.music.bitchord.data.listentogether.SessionJamBridge
import com.music.bitchord.ui.chats.Avatar
import com.music.bitchord.ui.chats.CHAT_CONTROL_SIZE
import com.music.bitchord.ui.chats.ChatCircleGlassButton
import com.music.bitchord.ui.chats.ChatDetailsSheet
import com.music.bitchord.ui.chats.ChatHeaderBlurBackdrop
import com.music.bitchord.ui.chats.ChatsViewModel
import com.music.bitchord.ui.chats.ComposerAttachGlassMenu
import com.music.bitchord.ui.chats.DeleteMessageDialog
import com.music.bitchord.ui.chats.ForwardMessageGlassSheet
import com.music.bitchord.ui.chats.FullEmojiPickerSheet
import com.music.bitchord.ui.chats.ListenTogetherPlaceholderSheet
import com.music.bitchord.ui.chats.MessageInfoDialog
import com.music.bitchord.ui.chats.MessageLongPressOverlay
import com.music.bitchord.ui.chats.MessageReactionCornerPill
import com.music.bitchord.ui.chats.chatGlassContentColor
import com.music.bitchord.ui.chats.chatGlassSurface
import com.music.bitchord.ui.chats.imessageBlue
import com.music.bitchord.ui.chats.isChatDarkTheme
import com.music.bitchord.ui.components.BAR_GUTTER
import com.music.bitchord.ui.components.CoverPlaceholder
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.TopBarContentHeight
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.continuous
import com.music.bitchord.ui.components.topBarHeight
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.AccentRed
import com.music.bitchord.ui.theme.stableStatusBarInsets
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val BUBBLE_TAIL_WIDTH = 6.dp
private val MAX_BUBBLE_WIDTH = 292.dp
private val GROUP_AVATAR_SLOT = 32.dp

/**
 * Full-screen iMessage-style chat thread:
 * - Glass back, centered avatar + name + chevron (Details sheet), Listen Together button (Start a jam sheet)
 * - iMessage blue sent bubbles, neutral gray received bubbles, neutral music cards with red Play/Join
 * - Group chat sender name + small avatar, day separators, Delivered/Read receipts, link previews
 * - Long-press blurred backdrop with tapbacks & context menu
 * - Glass "+" attachment menu and blue send arrow
 */
@Composable
fun ChatScreen(
    conversationId: String,
    viewModel: ChatsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val clipboard = LocalClipboardManager.current
    val conversation by remember(conversationId, viewModel) {
        viewModel.observeConversation(conversationId)
    }.collectAsStateWithLifecycle(initialValue = null)
    val messages by remember(conversationId, viewModel) {
        viewModel.observeMessages(conversationId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    var draft by remember { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var replyingTo by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var menuMessage by remember { mutableStateOf<Message?>(null) }
    var emojiPickerMessage by remember { mutableStateOf<Message?>(null) }
    var forwardMessageTarget by remember { mutableStateOf<Message?>(null) }
    var deleteCandidateMessage by remember { mutableStateOf<Message?>(null) }
    var infoMessage by remember { mutableStateOf<Message?>(null) }
    var fullscreenMedia by remember { mutableStateOf<MessageType.Media?>(null) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showJamSheet by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    val playbackSnapshot by SessionJamBridge.playbackSnapshot.collectAsStateWithLifecycle()
    val quickReactionEmojis by viewModel.quickReactionEmojis.collectAsStateWithLifecycle()
    val allConversations by viewModel.conversations.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var voiceSession by remember { mutableStateOf<VoiceRecordingSession?>(null) }
    var voiceElapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(voiceSession != null) {
        if (voiceSession != null) {
            voiceElapsedSec = 0
            while (voiceSession != null) {
                delay(1_000L)
                voiceElapsedSec += 1
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { voiceSession?.cancel() }
    }

    val activeReply: () -> MessageReply? = {
        replyingTo?.let { target ->
            MessageReply(
                senderName = target.senderName,
                preview = messagePreviewText(target),
                quotedMessageId = target.id,
            )
        }
    }

    val sendUriAttachment: (Uri, String?) -> Unit = { uri, forcedMime ->
        val reply = activeReply()
        val mime = forcedMime ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
        viewModel.sendMediaAttachment(
            conversationId = conversationId,
            uriString = uri.toString(),
            mimeType = mime,
            caption = draft.trim().takeIf { it.isNotEmpty() },
            replyTo = reply,
        )
        draft = ""
        replyingTo = null
        showAttachMenu = false
    }

    val visualMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) sendUriAttachment(uri, null)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            sendUriAttachment(uri, "image/jpeg")
        }
    }

    val launchCameraCapture = {
        val uri = ChatBackend.mediaBridge?.createCameraCaptureUri(context)
        if (uri != null) {
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            statusNotice = "Camera unavailable"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchCameraCapture() else statusNotice = "Camera permission needed"
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) sendUriAttachment(uri, null)
    }

    val audioFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) sendUriAttachment(uri, "audio/*")
    }

    val gifPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            sendUriAttachment(uri, "image/gif")
        }
    }

    val beginVoiceRecording = {
        val session = ChatBackend.mediaBridge?.startVoiceRecording(scope, context)
        if (session != null) {
            voiceSession = session
        } else {
            statusNotice = "Microphone unavailable"
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) beginVoiceRecording() else statusNotice = "Microphone permission needed"
    }

    val listState = rememberLazyListState()
    val chatHaze = remember { HazeState() }
    val windowBackground = MaterialTheme.colorScheme.background
    val paintBackdrop: ContentDrawScope.() -> Unit = remember(windowBackground) {
        {
            drawRect(windowBackground)
            drawContent()
        }
    }
    val chatBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)

    val density = LocalDensity.current
    var inputBarHeightPx by remember { mutableStateOf(0) }
    val inputBarHeightDp = with(density) { inputBarHeightPx.toDp() }
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val lastSentMessageId = remember(messages) {
        messages.lastOrNull { it.isFromMe }?.id
    }
    val isGroupThread = conversation?.isGroup == true || conversation?.isCommunity == true

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2000)
            statusNotice = null
        }
    }

    val sendDraft: () -> Unit = {
        val text = draft.trim()
        if (text.isNotEmpty()) {
            haptics.play(Haptic.Tap)
            val editing = editingMessage
            if (editing != null) {
                viewModel.editMessage(conversationId, editing.id, text)
                editingMessage = null
                draft = ""
                showAttachMenu = false
            } else {
                val reply = replyingTo?.let { target ->
                    MessageReply(
                        senderName = target.senderName,
                        preview = messagePreviewText(target),
                        quotedMessageId = target.id,
                    )
                }
                viewModel.sendMessage(conversationId, text, replyTo = reply)
                draft = ""
                replyingTo = null
                showAttachMenu = false
            }
        }
    }

    LaunchedEffect(messages.size, conversation?.isTyping) {
        val targetIndex = (messages.size + if (conversation?.isTyping == true) 1 else 0) - 1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    LaunchedEffect(isImeVisible, inputBarHeightPx) {
        if (isImeVisible) {
            val targetIndex = (messages.size + if (conversation?.isTyping == true) 1 else 0) - 1
            if (targetIndex >= 0) {
                listState.scrollToItem(targetIndex)
            }
        }
    }

    if (showDetailsSheet) {
        ChatDetailsSheet(
            conversation = conversation,
            messages = messages,
            onDismiss = { showDetailsSheet = false },
            onToggleMute = {
                haptics.play(Haptic.Tap)
                viewModel.toggleMuted(conversationId)
            },
            onTogglePin = {
                haptics.play(Haptic.Tap)
                viewModel.togglePinned(conversationId)
            },
            onSetDisappearing = { mode, duration ->
                haptics.play(Haptic.Select)
                viewModel.setDisappearing(conversationId, mode, duration)
            },
            onSetNotifications = { level ->
                haptics.play(Haptic.Select)
                viewModel.setNotificationLevel(conversationId, level)
            },
            onOpenListenTogether = { showJamSheet = true },
            onToggleBlock = {
                haptics.play(Haptic.Select)
                if (conversation?.isBlocked == true) {
                    viewModel.unblockConversation(conversationId)
                } else {
                    viewModel.blockConversation(conversationId)
                }
            },
            onClearMessages = {
                haptics.play(Haptic.Select)
                viewModel.clearMessages(conversationId)
            },
            onDeleteConversation = {
                haptics.play(Haptic.Select)
                viewModel.deleteConversation(conversationId)
                onBack()
            },
            onLeaveConversation = {
                haptics.play(Haptic.Select)
                viewModel.leaveConversation(conversationId)
                onBack()
            },
        )
    }

    if (showJamSheet) {
        ListenTogetherPlaceholderSheet(
            conversationName = conversation?.name.orEmpty(),
            onStartJam = {
                haptics.play(Haptic.Select)
                viewModel.sendJamInvite(conversationId, "Listen Together Session")
            },
            onDismiss = { showJamSheet = false },
        )
    }

    MessageInfoDialog(
        message = infoMessage,
        onDismiss = { infoMessage = null },
    )

    DeleteMessageDialog(
        message = deleteCandidateMessage,
        hazeState = chatHaze,
        backdrop = chatBackdrop,
        onDeleteForMe = { target ->
            haptics.play(Haptic.Select)
            viewModel.deleteMessage(conversationId, target.id, forEveryone = false)
        },
        onDeleteForEveryone = { target ->
            haptics.play(Haptic.Select)
            viewModel.deleteMessage(conversationId, target.id, forEveryone = true)
        },
        onDismiss = { deleteCandidateMessage = null },
    )

    FullEmojiPickerSheet(
        visible = emojiPickerMessage != null,
        hazeState = chatHaze,
        backdrop = chatBackdrop,
        loadPages = { viewModel.getEmojiPickerPages() },
        onSelectEmoji = { emoji ->
            val target = emojiPickerMessage ?: return@FullEmojiPickerSheet
            haptics.play(Haptic.Select)
            viewModel.setReaction(conversationId, target.id, emoji)
        },
        onDismiss = { emojiPickerMessage = null },
    )

    ForwardMessageGlassSheet(
        message = forwardMessageTarget,
        conversations = allConversations,
        hazeState = chatHaze,
        backdrop = chatBackdrop,
        onForward = { targetIds ->
            val target = forwardMessageTarget ?: return@ForwardMessageGlassSheet
            haptics.play(Haptic.Select)
            viewModel.forwardMessage(conversationId, target.id, targetIds)
            statusNotice = if (targetIds.size == 1) "Forwarded" else "Forwarded to ${targetIds.size} chats"
        },
        onDismiss = { forwardMessageTarget = null },
    )

    fullscreenMedia?.let { media ->
        MediaLightboxDialog(
            media = media,
            onDismiss = { fullscreenMedia = null },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = topBarHeight() + 12.dp,
                bottom = (if (inputBarHeightDp > 0.dp) inputBarHeightDp + 14.dp else 104.dp),
                start = PAGE_GUTTER,
                end = PAGE_GUTTER,
            ),
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(chatHaze)
                .layerBackdrop(chatBackdrop),
        ) {
            itemsIndexed(
                items = messages,
                key = { _, msg -> msg.id },
            ) { index, msg ->
                val prev = messages.getOrNull(index - 1)
                val next = messages.getOrNull(index + 1)
                val isFirstInGroup = prev == null ||
                    prev.isFromMe != msg.isFromMe ||
                    prev.senderName != msg.senderName ||
                    msg.dayLabel != null ||
                    msg.timestampLabel != null
                val isLastInGroup = next == null ||
                    next.isFromMe != msg.isFromMe ||
                    next.senderName != msg.senderName ||
                    next.dayLabel != null ||
                    next.timestampLabel != null

                if (msg.dayLabel != null || msg.timestampLabel != null) {
                    DayAndTimeHeader(
                        dayLabel = msg.dayLabel,
                        timestampLabel = msg.timestampLabel,
                        isFirstItem = index == 0,
                    )
                }

                MessageBubbleRow(
                    message = msg,
                    isGroupThread = isGroupThread,
                    isFirstInGroup = isFirstInGroup,
                    isLastInGroup = isLastInGroup,
                    receiptLabel = if (msg.id == lastSentMessageId) {
                        when (msg.deliveryStatus) {
                            DeliveryStatus.READ -> "Read"
                            DeliveryStatus.DELIVERED -> "Delivered"
                            DeliveryStatus.SENT -> "Sent"
                            null -> "Delivered"
                        }
                    } else null,
                    isSongPlaying = (msg.type as? MessageType.SongCard)?.let { card ->
                        !card.mediaId.isNullOrBlank() &&
                            playbackSnapshot.mediaId == card.mediaId &&
                            playbackSnapshot.isPlaying
                    } ?: (playingMessageId == msg.id),
                    onTap = {
                        haptics.play(Haptic.Tap)
                        showAttachMenu = false
                        menuMessage = msg
                    },
                    onLongPress = {
                        haptics.play(Haptic.Select)
                        showAttachMenu = false
                        menuMessage = msg
                    },
                    onSwipeReply = {
                        haptics.play(Haptic.Select)
                        editingMessage = null
                        replyingTo = msg
                    },
                    onSwipeThresholdHaptic = {
                        haptics.play(Haptic.Select)
                    },
                    onQuoteClick = { quotedId ->
                        val targetIdx = messages.indexOfFirst { it.id == quotedId }
                        if (targetIdx >= 0) {
                            scope.launch { listState.animateScrollToItem(targetIdx) }
                        }
                    },
                    onReactionTap = {
                        haptics.play(Haptic.Tap)
                        menuMessage = msg
                    },
                    onToggleSongPlay = {
                        haptics.play(Haptic.Tap)
                        val card = msg.type as? MessageType.SongCard
                        if (card != null && !card.mediaId.isNullOrBlank()) {
                            SessionJamBridge.playSongCard(
                                mediaId = card.mediaId,
                                title = card.title,
                                artist = card.artist,
                                durationMs = card.durationMs,
                                thumbUrl = card.thumbUrl,
                            )
                        } else {
                            playingMessageId = if (playingMessageId == msg.id) null else msg.id
                        }
                    },
                    onToggleJamJoin = {
                        haptics.play(Haptic.Select)
                        viewModel.toggleJamJoined(conversationId, msg.id)
                    },
                    onMediaClick = { media ->
                        when (media.kind) {
                            MediaAttachmentKind.PHOTO,
                            MediaAttachmentKind.GIF,
                            MediaAttachmentKind.VIDEO,
                            -> fullscreenMedia = media
                            MediaAttachmentKind.FILE -> {
                                runCatching {
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(Uri.parse(media.uri), media.mimeType.ifBlank { "*/*" })
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(viewIntent)
                                }.onFailure {
                                    statusNotice = "No viewer available for ${media.fileName.ifBlank { "file" }}"
                                }
                            }
                            MediaAttachmentKind.AUDIO -> Unit
                        }
                    },
                    onLinkClick = { link ->
                        clipboard.setText(AnnotatedString(link.url))
                        statusNotice = "Copied ${link.domain}"
                    },
                )
            }

            if (conversation?.isTyping == true) {
                item(key = "typing_indicator") {
                    Spacer(Modifier.height(6.dp))
                    TypingIndicatorBubble(
                        modifier = if (isGroupThread) Modifier.padding(start = GROUP_AVATAR_SLOT) else Modifier,
                    )
                }
            }
        }

        // Glass top bar + glass input bar sample chatBackdrop / chatHaze cleanly as siblings.
        CompositionLocalProvider(LocalAppBackdrop provides chatBackdrop) {
            ChatHeaderBlurBackdrop(
                hazeState = chatHaze,
                isScrolled = true,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            ChatTopBar(
                name = conversation?.name.orEmpty(),
                avatarSeed = conversation?.avatarSeed ?: conversationId,
                isCommunity = conversation?.isCommunity == true,
                participants = conversation?.participants.orEmpty(),
                hazeState = chatHaze,
                onBack = onBack,
                onHeaderTap = {
                    haptics.play(Haptic.Tap)
                    showDetailsSheet = true
                },
                onListenTogetherTap = {
                    haptics.play(Haptic.Tap)
                    showJamSheet = true
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            AnimatedVisibility(
                visible = statusNotice != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (if (inputBarHeightDp > 0.dp) inputBarHeightDp + 12.dp else 96.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .chatGlassSurface(shape = CircleShape, hazeState = chatHaze)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = statusNotice.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = chatGlassContentColor(),
                    )
                }
            }

            ChatInputArea(
                draft = draft,
                onDraftChange = { draft = it },
                onSend = sendDraft,
                replyingTo = replyingTo,
                onClearReply = { replyingTo = null },
                editingMessage = editingMessage,
                onClearEdit = {
                    editingMessage = null
                    draft = ""
                },
                showAttachMenu = showAttachMenu,
                onToggleAttachMenu = {
                    haptics.play(Haptic.Tap)
                    showAttachMenu = !showAttachMenu
                },
                onAttachCamera = {
                    haptics.play(Haptic.Tap)
                    showAttachMenu = false
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        launchCameraCapture()
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onAttachPhotos = {
                    haptics.play(Haptic.Tap)
                    showAttachMenu = false
                    visualMediaLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                    )
                },
                onAttachGif = {
                    haptics.play(Haptic.Tap)
                    showAttachMenu = false
                    val intent = ChatBackend.mediaBridge?.createGifPickerIntent(context)
                    if (intent != null) {
                        gifPickerLauncher.launch(intent)
                    } else {
                        visualMediaLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.SingleMimeType("image/gif")),
                        )
                    }
                },
                onAttachFiles = {
                    haptics.play(Haptic.Tap)
                    showAttachMenu = false
                    fileLauncher.launch(arrayOf("*/*"))
                },
                onAttachAudio = {
                    haptics.play(Haptic.Tap)
                    showAttachMenu = false
                    audioFileLauncher.launch(arrayOf("audio/*"))
                },
                onAttachSong = {
                    haptics.play(Haptic.Select)
                    val activeMediaId = playbackSnapshot.mediaId
                    val activeTitle = playbackSnapshot.title
                    if (!activeMediaId.isNullOrBlank() && !activeTitle.isNullOrBlank()) {
                        viewModel.sendSongCard(
                            conversationId = conversationId,
                            title = activeTitle,
                            artist = playbackSnapshot.artist.orEmpty(),
                            mediaId = activeMediaId,
                            durationMs = playbackSnapshot.durationMs,
                            thumbUrl = playbackSnapshot.thumbUrl,
                        )
                    } else {
                        statusNotice = "Play a song in BitChord to share it"
                    }
                    showAttachMenu = false
                },
                onAttachJam = {
                    haptics.play(Haptic.Select)
                    viewModel.sendJamInvite(conversationId, "Weekend Listening Party")
                    showAttachMenu = false
                },
                isRecordingVoice = voiceSession != null,
                voiceElapsedSec = voiceElapsedSec,
                onMicTap = {
                    haptics.play(Haptic.Tap)
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        beginVoiceRecording()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onCancelVoiceRecording = {
                    voiceSession?.cancel()
                    voiceSession = null
                },
                onSendVoiceRecording = {
                    val active = voiceSession
                    voiceSession = null
                    if (active != null) {
                        scope.launch {
                            val result = active.stopAndGetUri()
                            if (result != null) {
                                val (uriStr, durMs, _) = result
                                viewModel.sendMediaAttachment(
                                    conversationId = conversationId,
                                    uriString = uriStr,
                                    mimeType = "audio/mp4",
                                    isVoiceNote = true,
                                    durationMs = durMs,
                                    replyTo = activeReply(),
                                )
                                replyingTo = null
                            } else {
                                statusNotice = "Voice recording too short"
                            }
                        }
                    }
                },
                hazeState = chatHaze,
                backdrop = chatBackdrop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { inputBarHeightPx = it.height },
            )

            MessageLongPressOverlay(
                message = menuMessage,
                quickEmojis = quickReactionEmojis,
                hazeState = chatHaze,
                backdrop = chatBackdrop,
                onDismiss = { menuMessage = null },
                onSelectEmoji = { emoji ->
                    val target = menuMessage ?: return@MessageLongPressOverlay
                    haptics.play(Haptic.Select)
                    viewModel.setReaction(conversationId, target.id, emoji)
                },
                onOpenEmojiPicker = { target ->
                    haptics.play(Haptic.Tap)
                    emojiPickerMessage = target
                },
                onReply = { target ->
                    haptics.play(Haptic.Tap)
                    editingMessage = null
                    replyingTo = target
                },
                onCopy = { target ->
                    haptics.play(Haptic.Tap)
                    clipboard.setText(AnnotatedString(messagePreviewText(target)))
                    statusNotice = "Copied"
                },
                onForward = { target ->
                    haptics.play(Haptic.Tap)
                    forwardMessageTarget = target
                },
                onEdit = { target ->
                    haptics.play(Haptic.Tap)
                    replyingTo = null
                    editingMessage = target
                    draft = (target.type as? MessageType.Text)?.text.orEmpty()
                },
                onSave = { target ->
                    haptics.play(Haptic.Tap)
                    scope.launch {
                        val saved = viewModel.saveMediaAttachment(conversationId, target.id)
                        statusNotice = if (saved) "Saved" else "Unable to save attachment"
                    }
                },
                onInfo = { target ->
                    haptics.play(Haptic.Tap)
                    infoMessage = target
                },
                onDelete = { target ->
                    haptics.play(Haptic.Select)
                    deleteCandidateMessage = target
                },
                bubblePreview = { msg ->
                    MessageBubbleContentBox(
                        message = msg,
                        isLastInGroup = true,
                        isSongPlaying = playingMessageId == msg.id,
                        onTap = {},
                        onLongPress = {},
                        onReactionTap = {},
                        onToggleSongPlay = {},
                        onToggleJamJoin = {},
                        onMediaClick = {},
                        onLinkClick = {},
                        onQuoteClick = {},
                    )
                },
            )
        }
    }
}

@Composable
private fun DayAndTimeHeader(
    dayLabel: String?,
    timestampLabel: String?,
    isFirstItem: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstItem) 2.dp else 14.dp, bottom = 8.dp),
    ) {
        if (dayLabel != null) {
            Text(
                text = dayLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (timestampLabel != null) {
            Text(
                text = timestampLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChatTopBar(
    name: String,
    avatarSeed: String,
    isCommunity: Boolean,
    participants: List<String>,
    hazeState: HazeState,
    onBack: () -> Unit,
    onHeaderTap: () -> Unit,
    onListenTogetherTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val contentColor = chatGlassContentColor()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(stableStatusBarInsets())
            .height(TopBarContentHeight)
            .padding(horizontal = BAR_GUTTER),
    ) {
        ChatCircleGlassButton(
            icon = SfIcons.ArrowBack,
            contentDescription = stringResource(R.string.bc_back),
            hazeState = hazeState,
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = CHAT_CONTROL_SIZE + 12.dp)
                .height(CHAT_CONTROL_SIZE)
                .chatGlassSurface(shape = pillShape, hazeState = hazeState)
                .clickable(onClick = onHeaderTap)
                .padding(start = 6.dp, end = 12.dp),
        ) {
            Avatar(
                seed = avatarSeed,
                size = 30.dp,
                isCommunity = isCommunity,
                participants = participants,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = SfIcons.ChevronRight,
                contentDescription = "Details",
                tint = contentColor.copy(alpha = 0.65f),
                modifier = Modifier.size(12.dp),
            )
        }

        ChatCircleGlassButton(
            icon = SfIcons.Headphones,
            contentDescription = "Listen Together",
            hazeState = hazeState,
            tint = AccentRed,
            onClick = onListenTogetherTap,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun MessageBubbleRow(
    message: Message,
    isGroupThread: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    receiptLabel: String?,
    isSongPlaying: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onSwipeThresholdHaptic: () -> Unit,
    onQuoteClick: (String) -> Unit,
    onReactionTap: () -> Unit,
    onToggleSongPlay: () -> Unit,
    onToggleJamJoin: () -> Unit,
    onMediaClick: (MessageType.Media) -> Unit,
    onLinkClick: (MessageType.LinkPreview) -> Unit,
) {
    val showGroupSender = isGroupThread && !message.isFromMe
    val hasReactions = message.reactions.isNotEmpty() ||
        message.reaction != null ||
        !message.reactionEmoji.isNullOrBlank()
    val topSpacing = when {
        hasReactions -> 16.dp
        isFirstInGroup -> 8.dp
        else -> 3.dp
    }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val swipeOffset = remember(message.id) { Animatable(0f) }
    val maxDragPx = with(density) { 74.dp.toPx() }
    val triggerPx = with(density) { 48.dp.toPx() }
    var thresholdReached by remember(message.id) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topSpacing)
            .pointerInput(message.id) {
                detectHorizontalDragGestures(
                    onDragStart = { thresholdReached = false },
                    onDragEnd = {
                        val shouldReply = thresholdReached || swipeOffset.value >= triggerPx
                        thresholdReached = false
                        if (shouldReply) onSwipeReply()
                        scope.launch { swipeOffset.animateTo(0f, tween(180)) }
                    },
                    onDragCancel = {
                        thresholdReached = false
                        scope.launch { swipeOffset.animateTo(0f, tween(180)) }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val next = (swipeOffset.value + dragAmount).coerceIn(0f, maxDragPx)
                        if (next > 0f || swipeOffset.value > 0f) {
                            change.consume()
                            scope.launch { swipeOffset.snapTo(next) }
                        }
                        if (!thresholdReached && next >= triggerPx) {
                            thresholdReached = true
                            onSwipeThresholdHaptic()
                        } else if (thresholdReached && next < triggerPx * 0.7f) {
                            thresholdReached = false
                        }
                    },
                )
            },
    ) {
        val swipeProgress = (swipeOffset.value / triggerPx).coerceIn(0f, 1f)
        if (swipeOffset.value > 2f) {
            val blue = imessageBlue()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(32.dp)
                    .graphicsLayer {
                        val scale = 0.65f + (0.40f * swipeProgress)
                        scaleX = scale
                        scaleY = scale
                        alpha = swipeProgress
                    }
                    .clip(CircleShape)
                    .background(
                        if (swipeProgress >= 1f) blue
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                    ),
            ) {
                Icon(
                    imageVector = SfIcons.Reply,
                    contentDescription = "Reply",
                    tint = if (swipeProgress >= 1f) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(
            horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffset.value.toInt(), 0) },
        ) {
            if (showGroupSender && isFirstInGroup) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = GROUP_AVATAR_SLOT + BUBBLE_TAIL_WIDTH + 6.dp, bottom = 3.dp),
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = if (message.isFromMe) Arrangement.End else Arrangement.Start,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (showGroupSender) {
                    Box(
                        contentAlignment = Alignment.BottomStart,
                        modifier = Modifier.width(GROUP_AVATAR_SLOT),
                    ) {
                        if (isLastInGroup) {
                            Avatar(
                                seed = message.senderName,
                                size = 26.dp,
                            )
                        }
                    }
                }

                MessageBubbleContentBox(
                    message = message,
                    isLastInGroup = isLastInGroup,
                    isSongPlaying = isSongPlaying,
                    onTap = onTap,
                    onLongPress = onLongPress,
                    onReactionTap = onReactionTap,
                    onToggleSongPlay = onToggleSongPlay,
                    onToggleJamJoin = onToggleJamJoin,
                    onMediaClick = onMediaClick,
                    onLinkClick = onLinkClick,
                    onQuoteClick = onQuoteClick,
                )
            }

            if (receiptLabel != null) {
                Text(
                    text = receiptLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp, end = BUBBLE_TAIL_WIDTH + 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleContentBox(
    message: Message,
    isLastInGroup: Boolean,
    isSongPlaying: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onReactionTap: () -> Unit,
    onToggleSongPlay: () -> Unit,
    onToggleJamJoin: () -> Unit,
    onMediaClick: (MessageType.Media) -> Unit,
    onLinkClick: (MessageType.LinkPreview) -> Unit,
    onQuoteClick: (String) -> Unit,
) {
    val dark = isChatDarkTheme()
    val isNeutralCard = message.type is MessageType.SongCard || message.type is MessageType.JamInvite
    val blue = imessageBlue()
    val uriHandler = LocalUriHandler.current
    val receivedNeutralBg = if (dark) Color(0xFF262629) else Color(0xFFE9E9EB)
    val cardNeutralBg = if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)

    val bubbleColor = when {
        isNeutralCard -> cardNeutralBg
        message.isFromMe -> blue
        else -> receivedNeutralBg
    }
    val textColor = when {
        isNeutralCard -> MaterialTheme.colorScheme.onSurface
        message.isFromMe -> Color.White
        dark -> Color.White
        else -> Color.Black
    }
    val secondaryColor = if (isNeutralCard) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        textColor.copy(alpha = 0.76f)
    }
    val linkColor = if (message.isFromMe && !isNeutralCard) Color.White else blue
    val bubbleShape = remember(message.isFromMe, isLastInGroup) {
        MessageBubbleShape(isFromMe = message.isFromMe, isLastInGroup = isLastInGroup)
    }
    val hasReactions = message.reactions.isNotEmpty() ||
        message.reaction != null ||
        !message.reactionEmoji.isNullOrBlank()

    Box(
        modifier = Modifier.widthIn(max = MAX_BUBBLE_WIDTH),
    ) {
        Box(
            modifier = Modifier
                .clip(bubbleShape)
                .background(bubbleColor)
                .then(
                    if (isNeutralCard) {
                        Modifier.border(
                            width = 0.8.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = bubbleShape,
                        )
                    } else Modifier,
                )
                .combinedClickable(
                    onClick = onTap,
                    onLongClick = onLongPress,
                )
                .padding(
                    start = if (message.isFromMe) 13.dp else 13.dp + BUBBLE_TAIL_WIDTH,
                    end = if (message.isFromMe) 13.dp + BUBBLE_TAIL_WIDTH else 13.dp,
                    top = 9.dp,
                    bottom = 9.dp,
                ),
        ) {
            Column {
                if (message.replyTo != null) {
                    val quotedId = message.replyTo.quotedMessageId
                    QuotedReplyHeader(
                        reply = message.replyTo,
                        isFromMe = message.isFromMe && !isNeutralCard,
                        textColor = textColor,
                        onClick = if (quotedId != null) {
                            { onQuoteClick(quotedId) }
                        } else null,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                when (val content = message.type) {
                    is MessageType.Text -> {
                        val linked = remember(content.text, linkColor) {
                            buildLinkifiedText(content.text, linkColor) { url ->
                                runCatching { uriHandler.openUri(url) }
                            }
                        }
                        Text(
                            text = linked,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            lineHeight = 20.sp,
                        )
                        if (message.isEdited) {
                            Text(
                                text = "Edited",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = secondaryColor,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    is MessageType.SongCard -> SongCardBubbleContent(
                        card = content,
                        isPlaying = isSongPlaying,
                        textColor = textColor,
                        secondaryColor = secondaryColor,
                        onTogglePlay = onToggleSongPlay,
                    )
                    is MessageType.JamInvite -> JamInviteBubbleContent(
                        invite = content,
                        textColor = textColor,
                        secondaryColor = secondaryColor,
                        onToggleJoin = onToggleJamJoin,
                    )
                    is MessageType.LinkPreview -> LinkPreviewBubbleContent(
                        preview = content,
                        isFromMe = message.isFromMe,
                        textColor = textColor,
                        secondaryColor = secondaryColor,
                        onClick = { onLinkClick(content) },
                    )
                    is MessageType.Media -> MediaBubbleContent(
                        media = content,
                        isFromMe = message.isFromMe,
                        textColor = textColor,
                        secondaryColor = secondaryColor,
                        onClick = { onMediaClick(content) },
                    )
                }
            }
        }

        if (hasReactions) {
            MessageReactionCornerPill(
                reactions = message.reactions,
                reaction = message.reaction,
                reactionEmoji = message.reactionEmoji,
                onClick = onReactionTap,
                modifier = Modifier
                    .align(if (message.isFromMe) Alignment.TopStart else Alignment.TopEnd)
                    .offset(
                        x = if (message.isFromMe) (-6).dp else 6.dp,
                        y = (-12).dp,
                    ),
            )
        }
    }
}

private fun buildLinkifiedText(
    raw: String,
    linkColor: Color,
    onOpenUrl: (String) -> Unit,
): AnnotatedString = buildAnnotatedString {
    val matcher = android.util.Patterns.WEB_URL.matcher(raw)
    var lastEnd = 0
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline,
        ),
    )
    while (matcher.find()) {
        val start = matcher.start()
        val end = matcher.end()
        if (start > lastEnd) {
            append(raw.substring(lastEnd, start))
        }
        val token = raw.substring(start, end)
        val url = if (token.startsWith("http://", ignoreCase = true) || token.startsWith("https://", ignoreCase = true)) {
            token
        } else {
            "https://$token"
        }
        withLink(
            LinkAnnotation.Url(
                url = url,
                styles = linkStyle,
                linkInteractionListener = { onOpenUrl(url) },
            ),
        ) {
            append(token)
        }
        lastEnd = end
    }
    if (lastEnd < raw.length) {
        append(raw.substring(lastEnd))
    }
}

@Composable
private fun QuotedReplyHeader(
    reply: MessageReply,
    isFromMe: Boolean,
    textColor: Color,
    onClick: (() -> Unit)? = null,
) {
    val containerColor = if (isFromMe) {
        Color.White.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    }
    val barColor = if (isFromMe) Color.White.copy(alpha = 0.85f) else imessageBlue()

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(barColor),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = reply.senderName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = reply.preview,
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Neutral card with music red artwork accent and red Play/Pause button.
 */
@Composable
private fun SongCardBubbleContent(
    card: MessageType.SongCard,
    isPlaying: Boolean,
    textColor: Color,
    secondaryColor: Color,
    onTogglePlay: () -> Unit,
) {
    val coverShape = remember { RoundedCornerShape(10.dp).continuous() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.widthIn(min = 216.dp),
    ) {
        CoverPlaceholder(
            icon = SfIcons.MusicNote,
            base = AccentRed.copy(alpha = 0.14f),
            tint = AccentRed,
            iconFraction = 0.46f,
            modifier = Modifier
                .size(50.dp)
                .clip(coverShape),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${card.artist} · ${card.duration}",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(AccentRed)
                .clickable(onClick = onTogglePlay),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else SfIcons.PlayFill,
                contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Neutral card with music red icon and red Join button.
 */
@Composable
private fun JamInviteBubbleContent(
    invite: MessageType.JamInvite,
    textColor: Color,
    secondaryColor: Color,
    onToggleJoin: () -> Unit,
) {
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val joinBg = if (invite.isJoined) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    } else {
        AccentRed
    }
    val joinTextColor = if (invite.isJoined) textColor else Color.White

    Column(modifier = Modifier.widthIn(min = 216.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = SfIcons.GraphicEq,
                contentDescription = null,
                tint = AccentRed,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "LISTEN TOGETHER · ${invite.inviteCode}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = secondaryColor,
                letterSpacing = 0.4.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = invite.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Hosted by ${invite.hostName} · ${invite.listenerCount} listening",
            style = MaterialTheme.typography.bodySmall,
            color = secondaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(pillShape)
                .background(joinBg)
                .clickable(onClick = onToggleJoin),
        ) {
            Text(
                text = if (invite.isJoined) "Joined" else "Join",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = joinTextColor,
            )
        }
    }
}

@Composable
private fun LinkPreviewBubbleContent(
    preview: MessageType.LinkPreview,
    isFromMe: Boolean,
    textColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
) {
    val dark = isChatDarkTheme()
    val cardBg = if (isFromMe) {
        Color.White.copy(alpha = 0.16f)
    } else if (dark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
    } else {
        Color.White
    }
    Column(
        modifier = Modifier
            .widthIn(min = 220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF3A3A48),
                            Color(0xFF1F2A40),
                        ),
                    ),
                ),
        ) {
            Icon(
                imageVector = SfIcons.Link,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(26.dp),
            )
        }
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = preview.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = preview.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = SfIcons.Link,
                    contentDescription = null,
                    tint = secondaryColor,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = preview.domain,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(modifier: Modifier = Modifier) {
    val dark = isChatDarkTheme()
    val bubbleColor = if (dark) Color(0xFF262629) else Color(0xFFE9E9EB)
    val dotBaseColor = if (dark) Color.White else Color.Black
    val bubbleShape = remember { MessageBubbleShape(isFromMe = false, isLastInGroup = true) }

    val transition = rememberInfiniteTransition(label = "typingDots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "typingPhase",
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(bubbleShape)
            .background(bubbleColor)
            .padding(
                start = 14.dp + BUBBLE_TAIL_WIDTH,
                end = 14.dp,
                top = 12.dp,
                bottom = 12.dp,
            ),
    ) {
        repeat(3) { idx ->
            val wave = ((sin(phase - idx * 0.9f) + 1f) * 0.5f)
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        alpha = 0.35f + 0.65f * wave
                        translationY = -wave * 3f
                    }
                    .clip(CircleShape)
                    .background(dotBaseColor),
            )
        }
    }
}

@Composable
private fun ChatInputArea(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    replyingTo: Message?,
    onClearReply: () -> Unit,
    editingMessage: Message?,
    onClearEdit: () -> Unit,
    showAttachMenu: Boolean,
    onToggleAttachMenu: () -> Unit,
    onAttachCamera: () -> Unit,
    onAttachPhotos: () -> Unit,
    onAttachGif: () -> Unit,
    onAttachFiles: () -> Unit,
    onAttachAudio: () -> Unit,
    onAttachSong: () -> Unit,
    onAttachJam: () -> Unit,
    isRecordingVoice: Boolean,
    voiceElapsedSec: Int,
    onMicTap: () -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onSendVoiceRecording: () -> Unit,
    hazeState: HazeState,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val pillShape = remember { RoundedCornerShape(24.dp) }
    val contentColor = chatGlassContentColor()
    val blue = imessageBlue()

    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = BAR_GUTTER, vertical = 10.dp),
    ) {
        ComposerAttachGlassMenu(
            visible = showAttachMenu,
            hazeState = hazeState,
            backdrop = backdrop,
            onCamera = onAttachCamera,
            onPhotos = onAttachPhotos,
            onGif = onAttachGif,
            onFiles = onAttachFiles,
            onAudio = onAttachAudio,
            onShareSong = onAttachSong,
            onJamInvite = onAttachJam,
        )

        if (isRecordingVoice) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .chatGlassSurface(shape = CircleShape, hazeState = hazeState)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(AccentRed),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Recording voice · %d:%02d".format(voiceElapsedSec / 60, voiceElapsedSec % 60),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor.copy(alpha = 0.72f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onCancelVoiceRecording)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(blue)
                        .clickable(onClick = onSendVoiceRecording),
                ) {
                    Icon(
                        imageVector = SfIcons.SendUp,
                        contentDescription = "Send voice message",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (editingMessage != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .chatGlassSurface(shape = RoundedCornerShape(16.dp), hazeState = hazeState)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(blue),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Editing message",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = blue,
                        maxLines = 1,
                    )
                    Text(
                        text = messagePreviewText(editingMessage),
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = SfIcons.Close,
                    contentDescription = "Cancel edit",
                    tint = contentColor.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClearEdit)
                        .padding(2.dp),
                )
            }
        } else if (replyingTo != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .chatGlassSurface(shape = RoundedCornerShape(16.dp), hazeState = hazeState)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(blue),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Replying to ${replyingTo.senderName}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = blue,
                        maxLines = 1,
                    )
                    Text(
                        text = messagePreviewText(replyingTo),
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = SfIcons.Close,
                    contentDescription = "Cancel reply",
                    tint = contentColor.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClearReply)
                        .padding(2.dp),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .chatGlassSurface(shape = pillShape, hazeState = hazeState)
                .padding(horizontal = 7.dp, vertical = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.12f))
                    .clickable(onClick = onToggleAttachMenu),
            ) {
                Icon(
                    imageVector = if (showAttachMenu) SfIcons.Close else SfIcons.Add,
                    contentDescription = "Attach",
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(Modifier.width(10.dp))

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp),
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = "Message",
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor.copy(alpha = 0.5f),
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                    cursorBrush = SolidColor(blue),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.width(8.dp))

            val canSend = draft.isNotBlank()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (canSend) blue else Color.Transparent)
                    .clickable(onClick = if (canSend) onSend else onMicTap),
            ) {
                Icon(
                    imageVector = if (canSend) SfIcons.SendUp else SfIcons.Mic,
                    contentDescription = if (canSend) "Send" else "Voice message",
                    tint = if (canSend) Color.White else contentColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MediaBubbleContent(
    media: MessageType.Media,
    isFromMe: Boolean,
    textColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (media.kind) {
            MediaAttachmentKind.PHOTO,
            MediaAttachmentKind.GIF,
            MediaAttachmentKind.VIDEO,
            -> {
                val previewModel = media.thumbnailUri?.takeIf { it.isNotBlank() } ?: media.uri.takeIf { it.isNotBlank() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .widthIn(min = 180.dp, max = 236.dp)
                        .heightIn(min = 130.dp, max = 240.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.2f))
                        .clickable(enabled = media.uri.isNotBlank() || media.thumbnailUri != null, onClick = onClick),
                ) {
                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = media.fileName.ifBlank { "Media" },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.2f),
                        )
                    } else {
                        Icon(
                            imageVector = SfIcons.Photos,
                            contentDescription = null,
                            tint = secondaryColor,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    if (media.kind == MediaAttachmentKind.VIDEO) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    } else if (media.kind == MediaAttachmentKind.GIF) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.58f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "GIF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    if (media.isPendingDownload || media.isUploading) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.58f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (media.isUploading) "Sending…" else "Downloading…",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            MediaAttachmentKind.AUDIO -> {
                var isPlayingAudio by remember(media.uri) { mutableStateOf(false) }
                var audioPlayer by remember(media.uri) { mutableStateOf<MediaPlayer?>(null) }
                DisposableEffect(media.uri) {
                    onDispose {
                        runCatching {
                            audioPlayer?.stop()
                            audioPlayer?.release()
                        }
                        audioPlayer = null
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .widthIn(min = 190.dp, max = 236.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isFromMe) Color.White.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        )
                        .clickable(enabled = media.uri.isNotBlank()) {
                            val current = audioPlayer
                            if (isPlayingAudio && current != null) {
                                runCatching { current.pause() }
                                isPlayingAudio = false
                            } else {
                                runCatching {
                                    val player = current ?: MediaPlayer().apply {
                                        setDataSource(context, Uri.parse(media.uri))
                                        prepare()
                                        setOnCompletionListener { isPlayingAudio = false }
                                    }
                                    audioPlayer = player
                                    player.start()
                                    isPlayingAudio = true
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isFromMe) Color.White else imessageBlue()),
                    ) {
                        Icon(
                            imageVector = if (isPlayingAudio) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlayingAudio) "Pause voice message" else "Play voice message",
                            tint = if (isFromMe) imessageBlue() else Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (media.fileName.isNotBlank()) media.fileName else "Voice Message",
                            style = MaterialTheme.typography.labelLarge,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val durSec = (media.durationMs / 1000L).coerceAtLeast(0L)
                        Text(
                            text = if (media.isPendingDownload) {
                                "Downloading…"
                            } else if (durSec > 0L) {
                                "%d:%02d".format(durSec / 60L, durSec % 60L)
                            } else {
                                "Audio"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryColor,
                        )
                    }
                }
            }

            MediaAttachmentKind.FILE -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .widthIn(min = 190.dp, max = 236.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isFromMe) Color.White.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        )
                        .clickable(enabled = media.uri.isNotBlank(), onClick = onClick)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = SfIcons.Document,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = media.fileName.ifBlank { "File" },
                            style = MaterialTheme.typography.labelLarge,
                            color = textColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sizeText = when {
                            media.isPendingDownload -> "Downloading…"
                            media.fileSizeBytes >= 1_048_576L -> "%.1f MB".format(media.fileSizeBytes / 1_048_576.0)
                            media.fileSizeBytes >= 1024L -> "${media.fileSizeBytes / 1024L} KB"
                            media.fileSizeBytes > 0L -> "${media.fileSizeBytes} B"
                            else -> media.mimeType.ifBlank { "Document" }
                        }
                        Text(
                            text = sizeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (!media.caption.isNullOrBlank()) {
            Text(
                text = media.caption,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun MediaLightboxDialog(
    media: MessageType.Media,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (media.kind == MediaAttachmentKind.VIDEO && media.uri.isNotBlank()) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(media.uri))
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                start()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center),
                )
            } else {
                AsyncImage(
                    model = media.uri.ifBlank { media.thumbnailUri },
                    contentDescription = media.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .clickable(onClick = onDismiss),
            ) {
                Icon(
                    imageVector = SfIcons.Close,
                    contentDescription = "Close",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun messagePreviewText(message: Message): String = when (val type = message.type) {
    is MessageType.Text -> type.text
    is MessageType.SongCard -> "${type.title} — ${type.artist}"
    is MessageType.JamInvite -> "Jam: ${type.title}"
    is MessageType.LinkPreview -> type.title
    is MessageType.Media -> type.caption?.takeIf { it.isNotBlank() } ?: type.fileName.ifBlank { type.kind.name.lowercase() }
}

/**
 * Rounded iMessage bubble with a curved bottom-corner tail on the last bubble of a group.
 */
private class MessageBubbleShape(
    private val isFromMe: Boolean,
    private val isLastInGroup: Boolean,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val tailW = with(density) { BUBBLE_TAIL_WIDTH.toPx() }.coerceAtMost(w * 0.25f)
        val radius = with(density) { 18.dp.toPx() }.coerceAtMost(minOf(w - tailW, h) / 2f)
        val innerCorner = with(density) { 6.dp.toPx() }.coerceAtMost(radius)

        val bodyPath = Path().apply {
            val left = if (isFromMe) 0f else tailW
            val right = if (isFromMe) w - tailW else w
            val topLeft = CornerRadius(if (!isFromMe && !isLastInGroup) innerCorner else radius)
            val topRight = CornerRadius(if (isFromMe && !isLastInGroup) innerCorner else radius)
            val bottomRight = CornerRadius(
                when {
                    isFromMe -> innerCorner
                    else -> radius
                },
            )
            val bottomLeft = CornerRadius(
                when {
                    !isFromMe -> innerCorner
                    else -> radius
                },
            )
            addRoundRect(
                RoundRect(
                    rect = Rect(left, 0f, right, h),
                    topLeft = topLeft,
                    topRight = topRight,
                    bottomRight = bottomRight,
                    bottomLeft = bottomLeft,
                ),
            )
        }

        if (!isLastInGroup) return Outline.Generic(bodyPath)

        val tailPath = Path().apply {
            if (isFromMe) {
                val edgeX = w - tailW
                moveTo(edgeX - radius * 0.6f, h)
                lineTo(edgeX, h - radius * 0.85f)
                cubicTo(
                    edgeX, h - radius * 0.25f,
                    w - tailW * 0.2f, h - 1f,
                    w, h,
                )
                cubicTo(
                    w - tailW * 0.65f, h + 0.5f,
                    edgeX - radius * 0.1f, h,
                    edgeX - radius * 0.6f, h,
                )
                close()
            } else {
                val edgeX = tailW
                moveTo(edgeX + radius * 0.6f, h)
                lineTo(edgeX, h - radius * 0.85f)
                cubicTo(
                    edgeX, h - radius * 0.25f,
                    tailW * 0.2f, h - 1f,
                    0f, h,
                )
                cubicTo(
                    tailW * 0.65f, h + 0.5f,
                    edgeX + radius * 0.1f, h,
                    edgeX + radius * 0.6f, h,
                )
                close()
            }
        }

        return Outline.Generic(Path.combine(PathOperation.Union, bodyPath, tailPath))
    }
}
