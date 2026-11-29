package com.music.bitchord.ui.screens

import com.music.bitchord.AppBrand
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.music.bitchord.data.chat.AudioPlaybackSnapshot
import com.music.bitchord.data.chat.ChatBackend
import com.music.bitchord.data.chat.DEFAULT_CHAT_WALLPAPERS
import com.music.bitchord.data.chat.DeliveryStatus
import com.music.bitchord.data.chat.EmbeddedLinkPreview
import com.music.bitchord.data.chat.MediaAlbumItem
import com.music.bitchord.data.chat.MediaAttachmentKind
import com.music.bitchord.data.chat.MediaUploadRequest
import com.music.bitchord.data.chat.MentionCandidate
import com.music.bitchord.data.chat.Message
import com.music.bitchord.data.chat.MessageReply
import com.music.bitchord.data.chat.MessageType
import com.music.bitchord.data.chat.UnreadOpenSnapshot
import com.music.bitchord.data.chat.VoiceRecordingSession
import com.music.bitchord.data.listentogether.SessionJamBridge
import com.music.bitchord.ui.chats.Avatar
import com.music.bitchord.ui.chats.CHAT_CONTROL_SIZE
import com.music.bitchord.ui.chats.ChatCircleGlassButton
import com.music.bitchord.ui.chats.ChatDetailsSheet
import com.music.bitchord.ui.chats.ChatHeaderBlurBackdrop
import com.music.bitchord.ui.chats.ChatHeaderMenuPopover
import com.music.bitchord.ui.chats.ChatsViewModel
import com.music.bitchord.ui.chats.ComposerAttachGlassMenu
import com.music.bitchord.ui.chats.DeleteMessageDialog
import com.music.bitchord.ui.chats.ForwardMessageGlassSheet
import com.music.bitchord.ui.chats.FullEmojiPickerSheet
import com.music.bitchord.ui.chats.ListenTogetherPlaceholderSheet
import com.music.bitchord.ui.chats.MessageBubbleFooter
import com.music.bitchord.ui.chats.MessageInfoDialog
import com.music.bitchord.ui.chats.MessageLongPressOverlay
import com.music.bitchord.ui.chats.MultiMediaCaptionSheet
import com.music.bitchord.ui.chats.StarredMessagesSheet
import com.music.bitchord.ui.chats.WallpaperPickerSheet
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
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeSearchMatchPos by remember { mutableIntStateOf(0) }
    var showStarredSheet by remember { mutableStateOf(false) }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    val selectedMessageIds = remember { mutableStateListOf<String>() }
    var isSelectionMode by remember { mutableStateOf(false) }
    var pendingMultiForwardIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingGalleryItems by remember { mutableStateOf<List<MediaUploadRequest>>(emptyList()) }
    val mentionReplacements = remember { mutableStateMapOf<String, String>() }

    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var replyingTo by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var menuMessage by remember { mutableStateOf<Message?>(null) }
    var emojiPickerMessage by remember { mutableStateOf<Message?>(null) }
    var forwardMessageTarget by remember { mutableStateOf<Message?>(null) }
    var deleteCandidateMessage by remember { mutableStateOf<Message?>(null) }
    var infoMessage by remember { mutableStateOf<Message?>(null) }
    var viewerItems by remember { mutableStateOf<List<ViewerMediaEntry>>(emptyList()) }
    var viewerInitialIndex by remember { mutableIntStateOf(0) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showJamSheet by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    val playbackSnapshot by SessionJamBridge.playbackSnapshot.collectAsStateWithLifecycle()
    val voicePlayback by remember {
        ChatBackend.mediaBridge?.observeAudioPlayback()
            ?: kotlinx.coroutines.flow.MutableStateFlow(AudioPlaybackSnapshot())
    }.collectAsStateWithLifecycle()
    val chatSettings by remember {
        ChatBackend.repository.observeSettings()
    }.collectAsStateWithLifecycle(initialValue = com.music.bitchord.data.chat.ChatSettingsState())
    val starredMessages by viewModel.starredMessages.collectAsStateWithLifecycle()
    val unreadSnapshot by remember(conversationId, viewModel) {
        viewModel.observeInitialUnreadSnapshot(conversationId)
    }.collectAsStateWithLifecycle(initialValue = UnreadOpenSnapshot())
    val quickReactionEmojis by viewModel.quickReactionEmojis.collectAsStateWithLifecycle()
    val allConversations by viewModel.conversations.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var voiceSession by remember { mutableStateOf<VoiceRecordingSession?>(null) }
    var voiceLocked by remember { mutableStateOf(false) }
    var voiceElapsedSec by remember { mutableIntStateOf(0) }
    var composerLinkPreview by remember { mutableStateOf<EmbeddedLinkPreview?>(null) }
    var linkPreviewDismissed by remember { mutableStateOf(false) }

    LaunchedEffect(voiceSession != null) {
        if (voiceSession != null) {
            voiceElapsedSec = 0
            while (voiceSession != null) {
                delay(1_000L)
                voiceElapsedSec += 1
            }
        } else {
            voiceLocked = false
        }
    }
    DisposableEffect(conversationId) {
        onDispose {
            voiceSession?.cancel()
            viewModel.onTypingStopped(conversationId)
        }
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
        ActivityResultContracts.PickMultipleVisualMedia(4),
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingGalleryItems = uris.map { uri ->
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                MediaUploadRequest(uriString = uri.toString(), mimeType = mime)
            }
        }
    }

    val singleVisualLauncher = rememberLauncherForActivityResult(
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
    val activeWallpaper = remember(conversation?.wallpaperId) {
        DEFAULT_CHAT_WALLPAPERS.firstOrNull { it.id == conversation?.wallpaperId }
            ?: DEFAULT_CHAT_WALLPAPERS.first()
    }
    val windowBackground = MaterialTheme.colorScheme.background
    val wallpaperBrush = remember(activeWallpaper, windowBackground) {
        if (activeWallpaper.id == "default") null
        else {
            val cols = activeWallpaper.colorsHex.map { Color(it.toInt() or (0xFF shl 24)) }
            if (cols.size >= 2 && !activeWallpaper.isSolid) Brush.verticalGradient(cols)
            else SolidColor(cols.first())
        }
    }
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
    val isGroupThread = conversation?.isGroup == true || conversation?.isCommunity == true

    // Search state in chat
    val searchMatchIndices = remember(messages, searchQuery) {
        val needle = searchQuery.trim()
        if (needle.isEmpty()) emptyList()
        else messages.mapIndexedNotNull { idx, msg ->
            if (messageSearchableText(msg).contains(needle, ignoreCase = true)) idx else null
        }
    }
    LaunchedEffect(searchMatchIndices) {
        if (searchMatchIndices.isEmpty()) {
            activeSearchMatchPos = 0
        } else {
            val lastIdx = searchMatchIndices.lastIndex
            activeSearchMatchPos = lastIdx
            listState.animateScrollToItem(searchMatchIndices[lastIdx])
        }
    }

    // Active @mention token in draft
    val activeMentionQuery = remember(draft) { extractActiveMentionQuery(draft) }
    val mentionCandidates by remember(conversationId, activeMentionQuery) {
        if (activeMentionQuery != null) {
            viewModel.observeMentionCandidates(conversationId, activeMentionQuery)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    // Link preview while typing (respects Session privacy setting)
    LaunchedEffect(draft, chatSettings.linkPreviews) {
        if (!chatSettings.linkPreviews) {
            composerLinkPreview = null
            return@LaunchedEffect
        }
        val m = android.util.Patterns.WEB_URL.matcher(draft)
        val firstUrl = if (m.find()) {
            val raw = m.group()
            if (raw.startsWith("http", ignoreCase = true)) raw else "https://$raw"
        } else null
        if (firstUrl == null) {
            composerLinkPreview = null
            linkPreviewDismissed = false
            return@LaunchedEffect
        }
        if (linkPreviewDismissed || composerLinkPreview?.url == firstUrl) return@LaunchedEffect
        delay(350L)
        composerLinkPreview = ChatBackend.mediaBridge?.fetchLinkPreview(firstUrl)
    }

    // Typing sender trigger
    LaunchedEffect(draft) {
        if (draft.isNotEmpty() && editingMessage == null) {
            viewModel.onTypingStarted(conversationId)
        } else if (draft.isEmpty()) {
            viewModel.onTypingStopped(conversationId)
        }
    }

    // Highlight decay after quote or search jump
    LaunchedEffect(highlightedMessageId) {
        if (highlightedMessageId != null) {
            delay(1_600L)
            highlightedMessageId = null
        }
    }

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2000)
            statusNotice = null
        }
    }

    val sendDraft: () -> Unit = {
        val rawText = draft.trim()
        if (rawText.isNotEmpty()) {
            haptics.play(Haptic.Tap)
            viewModel.onTypingStopped(conversationId)
            val editing = editingMessage
            if (editing != null) {
                viewModel.editMessage(conversationId, editing.id, rawText)
                editingMessage = null
                draft = ""
                mentionReplacements.clear()
                showAttachMenu = false
            } else {
                var wireText = rawText
                mentionReplacements.forEach { (displayName, accountId) ->
                    if (!accountId.equals("all", ignoreCase = true) && accountId.length == 66) {
                        wireText = wireText.replace("@$displayName", "@$accountId")
                    }
                }
                val reply = replyingTo?.let { target ->
                    MessageReply(
                        senderName = target.senderName,
                        preview = messagePreviewText(target),
                        quotedMessageId = target.id,
                    )
                }
                viewModel.sendMessage(conversationId, wireText, replyTo = reply)
                draft = ""
                mentionReplacements.clear()
                composerLinkPreview = null
                replyingTo = null
                showAttachMenu = false
            }
        }
    }

    // Initial unread scroll-to-first-unread (or bottom) + keep pinned when near bottom
    val firstUnreadIdx = remember(messages, unreadSnapshot) {
        if (unreadSnapshot.unreadCount <= 0 || messages.isEmpty()) -1
        else unreadSnapshot.firstUnreadMessageId?.let { id ->
            messages.indexOfFirst { it.id == id }
        }?.takeIf { it >= 0 } ?: (messages.size - unreadSnapshot.unreadCount).coerceAtLeast(0)
    }
    var didInitialScroll by remember(conversationId) { mutableStateOf(false) }
    var lastSeenMessageCount by remember(conversationId) { mutableIntStateOf(0) }
    val isNearBottom by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val total = layout.totalItemsCount
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            total == 0 || lastVisible >= total - 3
        }
    }

    LaunchedEffect(messages.size, firstUnreadIdx) {
        if (!didInitialScroll && messages.isNotEmpty()) {
            didInitialScroll = true
            lastSeenMessageCount = messages.size
            if (firstUnreadIdx >= 0) {
                listState.scrollToItem(firstUnreadIdx)
            } else {
                listState.scrollToItem(messages.lastIndex)
            }
        } else if (messages.size > lastSeenMessageCount) {
            lastSeenMessageCount = messages.size
            if (isNearBottom) {
                val targetIndex = (messages.size + if (conversation?.isTyping == true) 1 else 0) - 1
                if (targetIndex >= 0) listState.animateScrollToItem(targetIndex)
            }
        }
    }

    LaunchedEffect(isImeVisible, inputBarHeightPx) {
        if (isImeVisible && isNearBottom) {
            val targetIndex = (messages.size + if (conversation?.isTyping == true) 1 else 0) - 1
            if (targetIndex >= 0) {
                listState.scrollToItem(targetIndex)
            }
        }
    }

    if (showDetailsSheet) {
        val mediaTabs by remember(conversationId, viewModel) {
            viewModel.observeConversationMediaTabs(conversationId)
        }.collectAsStateWithLifecycle(initialValue = com.music.bitchord.data.chat.ConversationMediaTabs())
        val groupMembers by remember(conversationId, viewModel) {
            viewModel.observeGroupMembers(conversationId)
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        ChatDetailsSheet(
            conversation = conversation,
            messages = messages,
            mediaTabs = mediaTabs,
            groupMembers = groupMembers,
            allConversations = allConversations,
            starredCount = starredMessages.size,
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
            onOpenStarredMessages = { showStarredSheet = true },
            onOpenWallpaperPicker = { showWallpaperSheet = true },
            onOpenSearch = { showSearchBar = true },
            onJumpToMessage = { msgId ->
                val idx = messages.indexOfFirst { it.id == msgId }
                if (idx >= 0) {
                    highlightedMessageId = msgId
                    scope.launch { listState.animateScrollToItem(idx) }
                }
            },
            onUpdateGroupName = { newName ->
                viewModel.updateGroupName(conversationId, newName) { res ->
                    statusNotice = res.exceptionOrNull()?.message ?: "Group name updated"
                }
            },
            onUpdateGroupPhoto = { uri ->
                viewModel.updateGroupPhoto(conversationId, uri) { res ->
                    statusNotice = if (res.isSuccess) "Group photo updated" else (res.exceptionOrNull()?.message ?: "Photo update failed")
                }
            },
            onAddGroupMembers = { ids ->
                viewModel.addGroupMembers(conversationId, ids) { res ->
                    statusNotice = if (res.isSuccess) "Invited members" else (res.exceptionOrNull()?.message ?: "Invite failed")
                }
            },
            onRemoveGroupMembers = { ids, removeMsgs ->
                viewModel.removeGroupMembers(conversationId, ids, removeMsgs) { res ->
                    statusNotice = if (res.isSuccess) "Removed member" else (res.exceptionOrNull()?.message ?: "Remove failed")
                }
            },
            onPromoteGroupAdmins = { ids ->
                viewModel.promoteGroupAdmins(conversationId, ids) { res ->
                    statusNotice = if (res.isSuccess) "Promoted admin" else (res.exceptionOrNull()?.message ?: "Promote failed")
                }
            },
            onDemoteGroupAdmins = { ids ->
                viewModel.demoteGroupAdmins(conversationId, ids) { res ->
                    statusNotice = res.exceptionOrNull()?.message ?: "Demotion unsupported in Groups v2"
                }
            },
            onDeleteGroup = {
                viewModel.deleteGroup(conversationId) { onBack() }
            },
            onInviteToCommunity = { ids ->
                viewModel.inviteToCommunity(conversationId, ids) { res ->
                    statusNotice = if (res.isSuccess) "Invited to community" else (res.exceptionOrNull()?.message ?: "Invite failed")
                }
            },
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

    val allViewerEntries = remember(messages) {
        messages.flatMap { msg ->
            when (val t = msg.type) {
                is MessageType.Media -> if (t.kind != MediaAttachmentKind.AUDIO && t.kind != MediaAttachmentKind.FILE) {
                    listOf(ViewerMediaEntry(msg.id, t))
                } else emptyList()
                is MessageType.MediaAlbum -> t.items.map { item ->
                    ViewerMediaEntry(
                        msg.id,
                        MessageType.Media(
                            kind = item.kind,
                            uri = item.uri,
                            thumbnailUri = item.thumbnailUri,
                            mimeType = item.mimeType,
                            fileName = item.fileName,
                            fileSizeBytes = item.fileSizeBytes,
                            caption = t.caption,
                            attachmentId = item.attachmentId,
                        ),
                    )
                }
                else -> emptyList()
            }
        }
    }

    ForwardMessageGlassSheet(
        message = forwardMessageTarget,
        selectedCount = if (pendingMultiForwardIds.isNotEmpty()) pendingMultiForwardIds.size else if (forwardMessageTarget != null) 1 else 0,
        conversations = allConversations,
        hazeState = chatHaze,
        backdrop = chatBackdrop,
        onForward = { targetIds ->
            haptics.play(Haptic.Select)
            if (pendingMultiForwardIds.isNotEmpty()) {
                viewModel.forwardMessages(conversationId, pendingMultiForwardIds, targetIds)
                pendingMultiForwardIds = emptyList()
                isSelectionMode = false
                selectedMessageIds.clear()
            } else {
                val target = forwardMessageTarget ?: return@ForwardMessageGlassSheet
                viewModel.forwardMessage(conversationId, target.id, targetIds)
            }
            statusNotice = if (targetIds.size == 1) "Forwarded" else "Forwarded to ${targetIds.size} chats"
        },
        onDismiss = {
            forwardMessageTarget = null
            pendingMultiForwardIds = emptyList()
        },
    )

    if (pendingGalleryItems.isNotEmpty()) {
        MultiMediaCaptionSheet(
            attachments = pendingGalleryItems,
            hazeState = chatHaze,
            backdrop = chatBackdrop,
            onRemoveAt = { idx ->
                pendingGalleryItems = pendingGalleryItems.toMutableList().apply {
                    if (idx in indices) removeAt(idx)
                }
            },
            onSend = { caption ->
                val items = pendingGalleryItems
                pendingGalleryItems = emptyList()
                viewModel.sendMediaAttachments(
                    conversationId = conversationId,
                    attachments = items,
                    caption = caption,
                    replyTo = activeReply(),
                )
                replyingTo = null
            },
            onDismiss = { pendingGalleryItems = emptyList() },
        )
    }

    if (showStarredSheet) {
        StarredMessagesSheet(
            starredItems = starredMessages,
            hazeState = chatHaze,
            backdrop = chatBackdrop,
            onUnstar = { cid, mid -> viewModel.toggleStarred(cid, mid) },
            onOpenMessage = { cid, mid ->
                if (cid == conversationId) {
                    val idx = messages.indexOfFirst { it.id == mid }
                    if (idx >= 0) {
                        highlightedMessageId = mid
                        scope.launch { listState.animateScrollToItem(idx) }
                    }
                } else {
                    statusNotice = "Open that chat to view starred message"
                }
            },
            onDismiss = { showStarredSheet = false },
        )
    }

    if (showWallpaperSheet) {
        WallpaperPickerSheet(
            currentWallpaperId = conversation?.wallpaperId ?: "default",
            hazeState = chatHaze,
            backdrop = chatBackdrop,
            onSelect = { opt -> viewModel.setConversationWallpaper(conversationId, opt.id) },
            onDismiss = { showWallpaperSheet = false },
        )
    }

    if (viewerItems.isNotEmpty()) {
        MediaLightboxDialog(
            entries = viewerItems,
            initialIndex = viewerInitialIndex.coerceIn(0, viewerItems.lastIndex),
            onSave = { entry ->
                scope.launch {
                    val saved = viewModel.saveMediaAttachment(conversationId, entry.messageId)
                    statusNotice = if (saved) "Saved to device" else "Unable to save media"
                }
            },
            onForward = { entry ->
                viewerItems = emptyList()
                forwardMessageTarget = messages.firstOrNull { it.id == entry.messageId }
            },
            onDelete = { entry ->
                viewerItems = emptyList()
                deleteCandidateMessage = messages.firstOrNull { it.id == entry.messageId }
            },
            onDismiss = { viewerItems = emptyList() },
        )
    }

    val stickyDateText by remember {
        derivedStateOf {
            val firstIdx = listState.firstVisibleItemIndex
            messages.getOrNull(firstIdx)?.let { formatStickyDateLabel(it.timestampMs) }
        }
    }
    val isScrolledUp by remember {
        derivedStateOf { listState.canScrollForward && !isNearBottom }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (wallpaperBrush != null) Modifier.background(wallpaperBrush)
                else Modifier.background(MaterialTheme.colorScheme.background),
            ),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = topBarHeight() + (if (showSearchBar) 56.dp else 14.dp),
                bottom = (if (inputBarHeightDp > 0.dp) inputBarHeightDp + 16.dp else 108.dp),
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
                val prevSameWindow = prev != null &&
                    prev.isFromMe == msg.isFromMe &&
                    prev.senderName == msg.senderName &&
                    msg.dayLabel == null &&
                    (msg.timestampMs <= 0L || prev.timestampMs <= 0L || kotlin.math.abs(msg.timestampMs - prev.timestampMs) <= 5 * 60 * 1000L)
                val nextSameWindow = next != null &&
                    next.isFromMe == msg.isFromMe &&
                    next.senderName == msg.senderName &&
                    next.dayLabel == null &&
                    (next.timestampMs <= 0L || msg.timestampMs <= 0L || kotlin.math.abs(next.timestampMs - msg.timestampMs) <= 5 * 60 * 1000L)
                val isFirstInGroup = !prevSameWindow
                val isLastInGroup = !nextSameWindow

                if (index == firstUnreadIdx && unreadSnapshot.unreadCount > 0) {
                    UnreadMessagesDivider(
                        unreadCount = unreadSnapshot.unreadCount,
                        hazeState = chatHaze,
                    )
                }

                if (msg.dayLabel != null) {
                    DayAndTimeHeader(
                        dayLabel = msg.dayLabel,
                        timestampLabel = null,
                        isFirstItem = index == 0,
                    )
                }

                val isSelected = msg.id in selectedMessageIds
                val isHighlighted = highlightedMessageId == msg.id
                val activeSearchQuery = if (showSearchBar) searchQuery.trim() else ""

                MessageBubbleRow(
                    message = msg,
                    isGroupThread = isGroupThread,
                    isFirstInGroup = isFirstInGroup,
                    isLastInGroup = isLastInGroup,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected,
                    isHighlighted = isHighlighted,
                    highlightQuery = activeSearchQuery,
                    voicePlayback = voicePlayback,
                    isSongPlaying = (msg.type as? MessageType.SongCard)?.let { card ->
                        !card.mediaId.isNullOrBlank() &&
                            playbackSnapshot.mediaId == card.mediaId &&
                            playbackSnapshot.isPlaying
                    } ?: (playingMessageId == msg.id),
                    onTap = {
                        if (isSelectionMode) {
                            haptics.play(Haptic.Tap)
                            if (isSelected) {
                                selectedMessageIds.remove(msg.id)
                                if (selectedMessageIds.isEmpty()) isSelectionMode = false
                            } else {
                                selectedMessageIds.add(msg.id)
                            }
                        } else {
                            haptics.play(Haptic.Tap)
                            showAttachMenu = false
                            showHeaderMenu = false
                            menuMessage = msg
                        }
                    },
                    onLongPress = {
                        haptics.play(Haptic.Select)
                        showAttachMenu = false
                        showHeaderMenu = false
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
                            haptics.play(Haptic.Tap)
                            highlightedMessageId = quotedId
                            scope.launch { listState.animateScrollToItem(targetIdx) }
                        } else {
                            statusNotice = "Original message not loaded"
                        }
                    },
                    onToggleReactionChip = { emoji ->
                        haptics.play(Haptic.Select)
                        viewModel.setReaction(conversationId, msg.id, emoji)
                    },
                    onResendFailed = {
                        haptics.play(Haptic.Tap)
                        viewModel.resendMessage(conversationId, msg.id)
                        statusNotice = "Resending…"
                    },
                    onRetryDownload = { attId ->
                        haptics.play(Haptic.Tap)
                        viewModel.retryMediaDownload(conversationId, msg.id, attId)
                        statusNotice = "Retrying download…"
                    },
                    onToggleVoice = { m ->
                        haptics.play(Haptic.Tap)
                        ChatBackend.mediaBridge?.toggleVoicePlayback(msg.id, m.uri, m.attachmentId, m.durationMs)
                    },
                    onSeekVoice = { posMs -> ChatBackend.mediaBridge?.seekVoicePlayback(posMs) },
                    onCycleVoiceSpeed = { current ->
                        val nextSpeed = when (current) {
                            1.0f -> 1.5f
                            1.5f -> 2.0f
                            else -> 1.0f
                        }
                        ChatBackend.mediaBridge?.setVoicePlaybackSpeed(nextSpeed)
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
                    onJoinCommunityInvite = { invite ->
                        haptics.play(Haptic.Select)
                        viewModel.joinCommunity(invite.url) {
                            statusNotice = "Joined ${invite.name}"
                        }
                    },
                    onMediaClick = { media ->
                        if (media.isDownloadFailed) {
                            viewModel.retryMediaDownload(conversationId, msg.id, media.attachmentId)
                        } else if (media.kind == MediaAttachmentKind.FILE) {
                            if (media.uri.isNotBlank()) {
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
                        } else if (media.uri.isNotBlank() || media.thumbnailUri != null) {
                            val idx = allViewerEntries.indexOfFirst {
                                it.messageId == msg.id && it.media.uri == media.uri
                            }.coerceAtLeast(0)
                            viewerItems = allViewerEntries.ifEmpty { listOf(ViewerMediaEntry(msg.id, media)) }
                            viewerInitialIndex = idx
                        }
                    },
                    onAlbumItemClick = { item, albumIndex ->
                        if (item.isDownloadFailed) {
                            viewModel.retryMediaDownload(conversationId, msg.id, item.attachmentId)
                        } else {
                            val idx = allViewerEntries.indexOfFirst {
                                it.messageId == msg.id && it.media.uri == item.uri
                            }.takeIf { it >= 0 } ?: albumIndex
                            viewerItems = allViewerEntries
                            viewerInitialIndex = idx
                        }
                    },
                    onLinkClick = { link ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                        }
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

            Column(modifier = Modifier.align(Alignment.TopCenter)) {
                if (isSelectionMode) {
                    SelectionTopBar(
                        selectedCount = selectedMessageIds.size,
                        hazeState = chatHaze,
                        onClose = {
                            isSelectionMode = false
                            selectedMessageIds.clear()
                        },
                        onReply = {
                            val singleId = selectedMessageIds.singleOrNull()
                            val target = messages.firstOrNull { it.id == singleId }
                            if (target != null) {
                                replyingTo = target
                                isSelectionMode = false
                                selectedMessageIds.clear()
                            }
                        },
                        onCopy = {
                            val selectedMsgs = messages.filter { it.id in selectedMessageIds }
                            if (selectedMsgs.isNotEmpty()) {
                                val text = selectedMsgs.joinToString("\n") { messagePreviewText(it) }
                                clipboard.setText(AnnotatedString(text))
                                statusNotice = "Copied ${selectedMsgs.size}"
                            }
                            isSelectionMode = false
                            selectedMessageIds.clear()
                        },
                        onForward = {
                            pendingMultiForwardIds = selectedMessageIds.toList()
                        },
                        onDelete = {
                            val targets = selectedMessageIds.toList()
                            targets.forEach { mid -> viewModel.deleteMessage(conversationId, mid, forEveryone = false) }
                            isSelectionMode = false
                            selectedMessageIds.clear()
                        },
                    )
                } else {
                    ChatTopBar(
                        name = conversation?.name.orEmpty(),
                        avatarSeed = conversation?.avatarSeed ?: conversationId,
                        isCommunity = conversation?.isCommunity == true,
                        isTyping = conversation?.isTyping == true,
                        participants = conversation?.participants.orEmpty(),
                        hazeState = chatHaze,
                        onBack = onBack,
                        onHeaderTap = {
                            haptics.play(Haptic.Tap)
                            showHeaderMenu = false
                            showDetailsSheet = true
                        },
                        onListenTogetherTap = {
                            haptics.play(Haptic.Tap)
                            showHeaderMenu = false
                            showJamSheet = true
                        },
                        onMenuTap = {
                            haptics.play(Haptic.Tap)
                            showHeaderMenu = !showHeaderMenu
                        },
                    )
                }

                if (showSearchBar) {
                    InChatSearchBar(
                        query = searchQuery,
                        matchCount = searchMatchIndices.size,
                        activeMatchPosition = if (searchMatchIndices.isEmpty()) 0 else activeSearchMatchPos + 1,
                        hazeState = chatHaze,
                        onQueryChange = { searchQuery = it },
                        onPrevMatch = {
                            if (searchMatchIndices.isNotEmpty()) {
                                activeSearchMatchPos = (activeSearchMatchPos - 1 + searchMatchIndices.size) % searchMatchIndices.size
                                scope.launch { listState.animateScrollToItem(searchMatchIndices[activeSearchMatchPos]) }
                            }
                        },
                        onNextMatch = {
                            if (searchMatchIndices.isNotEmpty()) {
                                activeSearchMatchPos = (activeSearchMatchPos + 1) % searchMatchIndices.size
                                scope.launch { listState.animateScrollToItem(searchMatchIndices[activeSearchMatchPos]) }
                            }
                        },
                        onClose = {
                            showSearchBar = false
                            searchQuery = ""
                        },
                    )
                }

                val sticky = stickyDateText
                if (sticky != null && !showSearchBar && !isSelectionMode && listState.firstVisibleItemIndex > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        StickyDateChip(label = sticky, hazeState = chatHaze)
                    }
                }
            }

            ChatHeaderMenuPopover(
                visible = showHeaderMenu,
                hazeState = chatHaze,
                backdrop = chatBackdrop,
                onSearchInChat = {
                    showHeaderMenu = false
                    showSearchBar = true
                },
                onDetails = {
                    showHeaderMenu = false
                    showDetailsSheet = true
                },
                onStarredMessages = {
                    showHeaderMenu = false
                    showStarredSheet = true
                },
                onWallpaper = {
                    showHeaderMenu = false
                    showWallpaperSheet = true
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topBarHeight() + 6.dp, end = BAR_GUTTER),
            )

            AnimatedVisibility(
                visible = isScrolledUp && messages.isNotEmpty(),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = PAGE_GUTTER,
                        bottom = (if (inputBarHeightDp > 0.dp) inputBarHeightDp + 16.dp else 112.dp),
                    ),
            ) {
                ScrollToBottomButton(
                    unreadCount = conversation?.unreadCount ?: 0,
                    hazeState = chatHaze,
                    onClick = {
                        haptics.play(Haptic.Tap)
                        val target = (messages.size + if (conversation?.isTyping == true) 1 else 0) - 1
                        if (target >= 0) {
                            scope.launch { listState.animateScrollToItem(target) }
                        }
                    },
                )
            }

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

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { inputBarHeightPx = it.height },
            ) {
                if (conversation?.isMessageRequest == true) {
                    MessageRequestThreadBanner(
                        conversation = conversation!!,
                        hazeState = chatHaze,
                        onAccept = {
                            haptics.play(Haptic.Select)
                            viewModel.acceptMessageRequest(conversationId)
                        },
                        onDecline = {
                            haptics.play(Haptic.Select)
                            if (conversation?.isGroup == true) {
                                viewModel.declineGroupInvite(conversationId) { onBack() }
                            } else {
                                viewModel.deleteConversation(conversationId)
                                onBack()
                            }
                        },
                        onBlock = {
                            haptics.play(Haptic.Select)
                            viewModel.blockConversation(conversationId)
                            onBack()
                        },
                    )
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
                    mentionCandidates = mentionCandidates,
                    onSelectMention = { candidate ->
                        haptics.play(Haptic.Tap)
                        val atPos = draft.lastIndexOf('@')
                        if (atPos >= 0) {
                            val prefix = draft.substring(0, atPos)
                            val inserted = "@${candidate.displayName} "
                            draft = prefix + inserted
                            if (!candidate.isAllMention) {
                                mentionReplacements[candidate.displayName] = candidate.accountId
                            }
                        }
                    },
                    composerLinkPreview = composerLinkPreview,
                    onDismissLinkPreview = {
                        composerLinkPreview = null
                        linkPreviewDismissed = true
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
                            singleVisualLauncher.launch(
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
                            statusNotice = "Play a song in ${AppBrand.NAME} to share it"
                        }
                        showAttachMenu = false
                    },
                    onAttachJam = {
                        haptics.play(Haptic.Select)
                        viewModel.sendJamInvite(conversationId, "Weekend Listening Party")
                        showAttachMenu = false
                    },
                    isRecordingVoice = voiceSession != null,
                    isVoiceLocked = voiceLocked,
                    voiceElapsedSec = voiceElapsedSec,
                    onVoiceHoldStart = {
                        haptics.play(Haptic.Tap)
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            beginVoiceRecording()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onVoiceLock = {
                        haptics.play(Haptic.Select)
                        voiceLocked = true
                    },
                    onCancelVoiceRecording = {
                        voiceSession?.cancel()
                        voiceSession = null
                        voiceLocked = false
                    },
                    onSendVoiceRecording = {
                        val active = voiceSession
                        voiceSession = null
                        voiceLocked = false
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
                )
            }

            MessageLongPressOverlay(
                message = menuMessage,
                quickEmojis = quickReactionEmojis,
                canBanCommunityUser = conversation?.canBanUsers == true,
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
                onStar = { target ->
                    haptics.play(Haptic.Tap)
                    val wasStarred = target.isStarred || target.isSaved
                    viewModel.toggleStarred(conversationId, target.id)
                    statusNotice = if (wasStarred) "Removed star" else "Starred"
                },
                onSelect = { target ->
                    haptics.play(Haptic.Select)
                    isSelectionMode = true
                    if (target.id !in selectedMessageIds) selectedMessageIds.add(target.id)
                },
                onInfo = { target ->
                    haptics.play(Haptic.Tap)
                    infoMessage = target
                },
                onBanUser = { target, deleteAll ->
                    val senderId = target.senderId ?: return@MessageLongPressOverlay
                    viewModel.banCommunityUser(conversationId, senderId, deleteAllMessages = deleteAll) { res ->
                        statusNotice = if (res.isSuccess) {
                            if (deleteAll) "Banned user and deleted messages" else "Banned user"
                        } else {
                            res.exceptionOrNull()?.message ?: "Unable to ban user"
                        }
                    }
                },
                onDelete = { target ->
                    haptics.play(Haptic.Select)
                    deleteCandidateMessage = target
                },
                bubblePreview = { msg ->
                    MessageBubbleContentBox(
                        message = msg,
                        isLastInGroup = true,
                        isHighlighted = false,
                        highlightQuery = "",
                        voicePlayback = voicePlayback,
                        isSongPlaying = playingMessageId == msg.id,
                        onTap = {},
                        onLongPress = {},
                        onToggleReactionChip = {},
                        onResendFailed = {},
                        onRetryDownload = {},
                        onToggleVoice = {},
                        onSeekVoice = {},
                        onCycleVoiceSpeed = {},
                        onToggleSongPlay = {},
                        onToggleJamJoin = {},
                        onJoinCommunityInvite = {},
                        onMediaClick = {},
                        onAlbumItemClick = { _, _ -> },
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
    isTyping: Boolean,
    participants: List<String>,
    hazeState: HazeState,
    onBack: () -> Unit,
    onHeaderTap: () -> Unit,
    onListenTogetherTap: () -> Unit,
    onMenuTap: () -> Unit,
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
                .padding(horizontal = CHAT_CONTROL_SIZE * 2 + 12.dp)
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
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isTyping) {
                    Text(
                        text = "typing…",
                        style = MaterialTheme.typography.labelSmall,
                        color = imessageBlue(),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = SfIcons.ChevronRight,
                contentDescription = "Details",
                tint = contentColor.copy(alpha = 0.65f),
                modifier = Modifier.size(12.dp),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            ChatCircleGlassButton(
                icon = SfIcons.Headphones,
                contentDescription = "Listen Together",
                hazeState = hazeState,
                tint = AccentRed,
                onClick = onListenTogetherTap,
            )
            ChatCircleGlassButton(
                icon = SfIcons.Ellipsis,
                contentDescription = "Menu",
                hazeState = hazeState,
                onClick = onMenuTap,
            )
        }
    }
}

@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    hazeState: HazeState,
    onClose: () -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onDelete: () -> Unit,
) {
    val contentColor = chatGlassContentColor()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(stableStatusBarInsets())
            .height(TopBarContentHeight)
            .padding(horizontal = BAR_GUTTER),
    ) {
        ChatCircleGlassButton(
            icon = SfIcons.Close,
            contentDescription = "Cancel selection",
            hazeState = hazeState,
            onClick = onClose,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "$selectedCount",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selectedCount == 1) {
                ChatCircleGlassButton(
                    icon = SfIcons.Reply,
                    contentDescription = "Reply",
                    hazeState = hazeState,
                    onClick = onReply,
                )
            }
            ChatCircleGlassButton(
                icon = SfIcons.ContentCopy,
                contentDescription = "Copy",
                hazeState = hazeState,
                onClick = onCopy,
            )
            ChatCircleGlassButton(
                icon = SfIcons.Share,
                contentDescription = "Forward",
                hazeState = hazeState,
                onClick = onForward,
            )
            ChatCircleGlassButton(
                icon = SfIcons.Trash,
                contentDescription = "Delete",
                hazeState = hazeState,
                tint = Color(0xFFFF453A),
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun InChatSearchBar(
    query: String,
    matchCount: Int,
    activeMatchPosition: Int,
    hazeState: HazeState,
    onQueryChange: (String) -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
) {
    val contentColor = chatGlassContentColor()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BAR_GUTTER, vertical = 4.dp)
            .chatGlassSurface(shape = CircleShape, hazeState = hazeState)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = SfIcons.Search,
            contentDescription = null,
            tint = contentColor.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search in conversation",
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.45f),
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentColor),
                cursorBrush = SolidColor(imessageBlue()),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotBlank()) {
            Text(
                text = if (matchCount == 0) "0/0" else "$activeMatchPosition/$matchCount",
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.72f),
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Previous",
                tint = contentColor,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(enabled = matchCount > 0, onClick = onPrevMatch)
                    .padding(2.dp),
            )
            Icon(
                imageVector = SfIcons.ChevronDown,
                contentDescription = "Next",
                tint = contentColor,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable(enabled = matchCount > 0, onClick = onNextMatch)
                    .padding(2.dp),
            )
        }
        Icon(
            imageVector = SfIcons.Close,
            contentDescription = "Close search",
            tint = contentColor.copy(alpha = 0.75f),
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .padding(3.dp),
        )
    }
}

@Composable
private fun StickyDateChip(
    label: String,
    hazeState: HazeState,
) {
    Box(
        modifier = Modifier
            .chatGlassSurface(shape = CircleShape, hazeState = hazeState)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = chatGlassContentColor(),
        )
    }
}

@Composable
private fun UnreadMessagesDivider(
    unreadCount: Int,
    hazeState: HazeState,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .chatGlassSurface(shape = CircleShape, hazeState = hazeState)
                .padding(horizontal = 14.dp, vertical = 5.dp),
        ) {
            Text(
                text = if (unreadCount == 1) "1 unread message" else "$unreadCount unread messages",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = imessageBlue(),
            )
        }
    }
}

@Composable
private fun ScrollToBottomButton(
    unreadCount: Int,
    hazeState: HazeState,
    onClick: () -> Unit,
) {
    val contentColor = chatGlassContentColor()
    Box(contentAlignment = Alignment.TopEnd) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .chatGlassSurface(shape = CircleShape, hazeState = hazeState)
                .clickable(onClick = onClick),
        ) {
            Icon(
                imageVector = SfIcons.ChevronDown,
                contentDescription = "Scroll to bottom",
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        if (unreadCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = 4.dp, y = (-4).dp)
                    .height(18.dp)
                    .widthIn(min = 18.dp)
                    .clip(CircleShape)
                    .background(imessageBlue())
                    .padding(horizontal = 5.dp),
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun MessageRequestThreadBanner(
    conversation: com.music.bitchord.data.chat.Conversation,
    hazeState: HazeState,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onBlock: () -> Unit,
) {
    val contentColor = chatGlassContentColor()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BAR_GUTTER, vertical = 4.dp)
            .chatGlassSurface(shape = RoundedCornerShape(18.dp), hazeState = hazeState)
            .padding(12.dp),
    ) {
        Text(
            text = if (conversation.isGroup) "Group invitation from ${conversation.name}" else "Message request from ${conversation.name}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(imessageBlue())
                    .clickable(onClick = onAccept),
            ) {
                Text("Accept", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.10f))
                    .clickable(onClick = onDecline),
            ) {
                Text("Decline", color = contentColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            if (!conversation.isGroup) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF453A).copy(alpha = 0.16f))
                        .clickable(onClick = onBlock)
                        .padding(horizontal = 14.dp),
                ) {
                    Text("Block", color = Color(0xFFFF453A), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleRow(
    message: Message,
    isGroupThread: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isHighlighted: Boolean,
    highlightQuery: String,
    voicePlayback: AudioPlaybackSnapshot,
    isSongPlaying: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onSwipeThresholdHaptic: () -> Unit,
    onQuoteClick: (String) -> Unit,
    onToggleReactionChip: (String) -> Unit,
    onResendFailed: () -> Unit,
    onRetryDownload: (Long?) -> Unit,
    onToggleVoice: (MessageType.Media) -> Unit,
    onSeekVoice: (Long) -> Unit,
    onCycleVoiceSpeed: (Float) -> Unit,
    onToggleSongPlay: () -> Unit,
    onToggleJamJoin: () -> Unit,
    onJoinCommunityInvite: (MessageType.CommunityInvite) -> Unit,
    onMediaClick: (MessageType.Media) -> Unit,
    onAlbumItemClick: (MediaAlbumItem, Int) -> Unit,
    onLinkClick: (MessageType.LinkPreview) -> Unit,
) {
    val showGroupSender = isGroupThread && !message.isFromMe
    val topSpacing = if (isFirstInGroup) 8.dp else 3.dp
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val swipeOffset = remember(message.id) { Animatable(0f) }
    val maxDragPx = with(density) { 74.dp.toPx() }
    val triggerPx = with(density) { 48.dp.toPx() }
    var thresholdReached by remember(message.id) { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isHighlighted) {
                    Modifier.background(imessageBlue().copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                } else Modifier,
            )
            .padding(top = topSpacing)
            .pointerInput(message.id, isSelectionMode) {
                if (isSelectionMode) return@pointerInput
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
        if (isSelectionMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) imessageBlue() else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (isSelected) imessageBlue() else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        shape = CircleShape,
                    )
                    .clickable(onClick = onTap),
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
        }

        Box(modifier = Modifier.weight(1f)) {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = GROUP_AVATAR_SLOT + BUBBLE_TAIL_WIDTH + 6.dp, bottom = 3.dp),
                    ) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = senderDisplayColor(message.senderId ?: message.senderName),
                        )
                        if (message.isSenderAdmin) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(imessageBlue().copy(alpha = 0.18f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "Admin",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = imessageBlue(),
                                )
                            }
                        }
                    }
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
                                    seed = message.senderId ?: message.senderName,
                                    size = 26.dp,
                                )
                            }
                        }
                    }

                    MessageBubbleContentBox(
                        message = message,
                        isLastInGroup = isLastInGroup,
                        isHighlighted = isHighlighted,
                        highlightQuery = highlightQuery,
                        voicePlayback = voicePlayback,
                        isSongPlaying = isSongPlaying,
                        onTap = onTap,
                        onLongPress = onLongPress,
                        onToggleReactionChip = onToggleReactionChip,
                        onResendFailed = onResendFailed,
                        onRetryDownload = onRetryDownload,
                        onToggleVoice = onToggleVoice,
                        onSeekVoice = onSeekVoice,
                        onCycleVoiceSpeed = onCycleVoiceSpeed,
                        onToggleSongPlay = onToggleSongPlay,
                        onToggleJamJoin = onToggleJamJoin,
                        onJoinCommunityInvite = onJoinCommunityInvite,
                        onMediaClick = onMediaClick,
                        onAlbumItemClick = onAlbumItemClick,
                        onLinkClick = onLinkClick,
                        onQuoteClick = onQuoteClick,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleContentBox(
    message: Message,
    isLastInGroup: Boolean,
    isHighlighted: Boolean,
    highlightQuery: String,
    voicePlayback: AudioPlaybackSnapshot,
    isSongPlaying: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onToggleReactionChip: (String) -> Unit,
    onResendFailed: () -> Unit,
    onRetryDownload: (Long?) -> Unit,
    onToggleVoice: (MessageType.Media) -> Unit,
    onSeekVoice: (Long) -> Unit,
    onCycleVoiceSpeed: (Float) -> Unit,
    onToggleSongPlay: () -> Unit,
    onToggleJamJoin: () -> Unit,
    onJoinCommunityInvite: (MessageType.CommunityInvite) -> Unit,
    onMediaClick: (MessageType.Media) -> Unit,
    onAlbumItemClick: (MediaAlbumItem, Int) -> Unit,
    onLinkClick: (MessageType.LinkPreview) -> Unit,
    onQuoteClick: (String) -> Unit,
) {
    val dark = isChatDarkTheme()
    val isNeutralCard = message.type is MessageType.SongCard ||
        message.type is MessageType.JamInvite ||
        message.type is MessageType.CommunityInvite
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
        textColor.copy(alpha = 0.78f)
    }
    val linkColor = if (message.isFromMe && !isNeutralCard) Color.White else blue
    val bubbleShape = remember(message.isFromMe, isLastInGroup) {
        MessageBubbleShape(isFromMe = message.isFromMe, isLastInGroup = isLastInGroup)
    }

    Box(
        modifier = Modifier.widthIn(max = MAX_BUBBLE_WIDTH),
    ) {
        Box(
            modifier = Modifier
                .clip(bubbleShape)
                .background(bubbleColor)
                .then(
                    if (isHighlighted) {
                        Modifier.border(1.5.dp, Color(0xFFFFD60A), bubbleShape)
                    } else if (isNeutralCard) {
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
                    start = if (message.isFromMe) 12.dp else 12.dp + BUBBLE_TAIL_WIDTH,
                    end = if (message.isFromMe) 12.dp + BUBBLE_TAIL_WIDTH else 12.dp,
                    top = 8.dp,
                    bottom = 7.dp,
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
                        val linked = remember(content.text, linkColor, highlightQuery) {
                            buildLinkifiedText(
                                raw = content.text,
                                linkColor = linkColor,
                                mentionColor = if (message.isFromMe) Color(0xFFD6F0FF) else blue,
                                highlightQuery = highlightQuery,
                                onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
                            )
                        }
                        SelectionContainer {
                            Text(
                                text = linked,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor,
                                lineHeight = 20.sp,
                            )
                        }
                        message.linkPreview?.let { lp ->
                            Spacer(Modifier.height(6.dp))
                            EmbeddedLinkPreviewCard(
                                preview = lp,
                                isFromMe = message.isFromMe,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                onClick = { runCatching { uriHandler.openUri(lp.url) } },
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
                        messageId = message.id,
                        media = content,
                        isFromMe = message.isFromMe,
                        textColor = textColor,
                        secondaryColor = secondaryColor,
                        voicePlayback = voicePlayback,
                        onToggleVoice = { onToggleVoice(content) },
                        onSeekVoice = onSeekVoice,
                        onCycleVoiceSpeed = onCycleVoiceSpeed,
                        onRetryDownload = { onRetryDownload(content.attachmentId) },
                        onClick = { onMediaClick(content) },
                    )
                    is MessageType.MediaAlbum -> MediaAlbumBubbleContent(
                        album = content,
                        textColor = textColor,
                        secondaryColor = secondaryColor,
                        onItemClick = onAlbumItemClick,
                        onRetryItem = { item -> onRetryDownload(item.attachmentId) },
                    )
                    is MessageType.CommunityInvite -> CommunityInviteBubbleContent(
                        invite = content,
                        textColor = textColor,
                        secondaryColor = secondaryColor,
                        onJoin = { onJoinCommunityInvite(content) },
                    )
                }

                MessageBubbleFooter(
                    message = message,
                    secondaryColor = secondaryColor,
                    isOnPrimaryBubble = message.isFromMe && !isNeutralCard,
                    onToggleReactionChip = onToggleReactionChip,
                    onResendFailed = onResendFailed,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

private val SENDER_NAME_PALETTE = listOf(
    Color(0xFF5AC8FA),
    Color(0xFF30D158),
    Color(0xFFFF9F0A),
    Color(0xFFFF6482),
    Color(0xFFBF5AF2),
    Color(0xFF64D2FF),
    Color(0xFFFFD60A),
)

private fun senderDisplayColor(seed: String): Color {
    val idx = kotlin.math.abs(seed.hashCode()) % SENDER_NAME_PALETTE.size
    return SENDER_NAME_PALETTE[idx]
}

private val MENTION_INLINE_REGEX = Regex("@[A-Za-z0-9_.-]+(?:\\s[A-Za-z0-9_.-]+)?")

private fun buildLinkifiedText(
    raw: String,
    linkColor: Color,
    mentionColor: Color,
    highlightQuery: String,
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

    // Style @mentions
    MENTION_INLINE_REGEX.findAll(raw).forEach { match ->
        addStyle(
            style = SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold),
            start = match.range.first,
            end = (match.range.last + 1).coerceAtMost(raw.length),
        )
    }

    // Highlight in-chat search matches
    if (highlightQuery.isNotBlank()) {
        var idx = raw.indexOf(highlightQuery, ignoreCase = true)
        while (idx >= 0) {
            val endIdx = (idx + highlightQuery.length).coerceAtMost(raw.length)
            addStyle(
                style = SpanStyle(
                    background = Color(0xFFFFD60A),
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                ),
                start = idx,
                end = endIdx,
            )
            idx = raw.indexOf(highlightQuery, startIndex = endIdx, ignoreCase = true)
        }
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
    isVoiceLocked: Boolean,
    voiceElapsedSec: Int,
    onVoiceHoldStart: () -> Unit,
    onVoiceLock: () -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onSendVoiceRecording: () -> Unit,
    mentionCandidates: List<MentionCandidate> = emptyList(),
    onSelectMention: (MentionCandidate) -> Unit = {},
    composerLinkPreview: EmbeddedLinkPreview? = null,
    onDismissLinkPreview: () -> Unit = {},
    hazeState: HazeState,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val pillShape = remember { RoundedCornerShape(24.dp) }
    val contentColor = chatGlassContentColor()
    val blue = imessageBlue()
    var dragCancelProgress by remember { mutableFloatStateOf(0f) }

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

        if (mentionCandidates.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .chatGlassSurface(shape = RoundedCornerShape(16.dp), hazeState = hazeState)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                items(mentionCandidates, key = { it.accountId }) { cand ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(contentColor.copy(alpha = 0.08f))
                            .clickable { onSelectMention(cand) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "@${cand.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                        )
                        if (cand.isAdmin) {
                            Text(
                                text = "Admin",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = blue,
                            )
                        }
                    }
                }
            }
        }

        if (composerLinkPreview != null) {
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
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(blue),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = composerLinkPreview.title.ifBlank { composerLinkPreview.domain },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = composerLinkPreview.domain,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.65f),
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = SfIcons.Close,
                    contentDescription = "Remove link preview",
                    tint = contentColor.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismissLinkPreview)
                        .padding(2.dp),
                )
            }
        }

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
                    text = if (isVoiceLocked) {
                        "Locked · %d:%02d".format(voiceElapsedSec / 60, voiceElapsedSec % 60)
                    } else {
                        "%d:%02d · ← Slide to cancel · ↑ Lock".format(voiceElapsedSec / 60, voiceElapsedSec % 60)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (dragCancelProgress > 0.6f) Color(0xFFFF453A) else contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isVoiceLocked) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFF453A),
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
            val density = LocalDensity.current
            if (canSend) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(blue)
                        .clickable(onClick = onSend),
                ) {
                    Icon(
                        imageVector = SfIcons.SendUp,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                val cancelThreshPx = with(density) { 88.dp.toPx() }
                val lockThreshPx = with(density) { 68.dp.toPx() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isRecordingVoice) AccentRed.copy(alpha = 0.2f) else Color.Transparent)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                onVoiceHoldStart()
                                var cancelled = false
                                var locked = false
                                var totalDx = 0f
                                var totalDy = 0f
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val delta = change.position - change.previousPosition
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        dragCancelProgress = (-totalDx / cancelThreshPx).coerceIn(0f, 1f)
                                        if (-totalDx >= cancelThreshPx) {
                                            cancelled = true
                                            onCancelVoiceRecording()
                                            break
                                        }
                                        if (-totalDy >= lockThreshPx && !locked) {
                                            locked = true
                                            onVoiceLock()
                                        }
                                        change.consume()
                                    }
                                } finally {
                                    dragCancelProgress = 0f
                                    if (!cancelled && !locked) {
                                        onSendVoiceRecording()
                                    }
                                }
                            }
                        },
                ) {
                    Icon(
                        imageVector = SfIcons.Mic,
                        contentDescription = "Hold for voice message",
                        tint = if (isRecordingVoice) AccentRed else contentColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaBubbleContent(
    messageId: String,
    media: MessageType.Media,
    isFromMe: Boolean,
    textColor: Color,
    secondaryColor: Color,
    voicePlayback: AudioPlaybackSnapshot,
    onToggleVoice: () -> Unit,
    onSeekVoice: (Long) -> Unit,
    onCycleVoiceSpeed: (Float) -> Unit,
    onRetryDownload: () -> Unit,
    onClick: () -> Unit,
) {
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
                        .clickable(enabled = media.uri.isNotBlank() || media.thumbnailUri != null || media.isDownloadFailed, onClick = onClick),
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
                    if (media.isDownloadFailed || media.isExpired) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.72f))
                                .clickable(enabled = !media.isExpired, onClick = onRetryDownload)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = if (media.isExpired) SfIcons.Warning else SfIcons.Download,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (media.isExpired) "Expired" else "Retry download",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else if (media.isPendingDownload || media.isUploading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(12.dp),
                            )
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
                val isThisActive = voicePlayback.activeMessageId == messageId ||
                    (voicePlayback.uri != null && voicePlayback.uri == media.uri && media.uri.isNotBlank())
                val isPlayingAudio = isThisActive && voicePlayback.isPlaying
                val totalDurMs = if (isThisActive && voicePlayback.durationMs > 0L) voicePlayback.durationMs else media.durationMs.coerceAtLeast(1L)
                val posMs = if (isThisActive) voicePlayback.positionMs.coerceIn(0L, totalDurMs) else 0L
                val progress = if (totalDurMs > 0L) (posMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f) else 0f
                val bars = remember(messageId, media.waveform) {
                    if (media.waveform.isNotEmpty()) media.waveform
                    else List(26) { i ->
                        val h = kotlin.math.abs(kotlin.math.sin((i + (messageId.hashCode() % 11)) * 0.65))
                        (0.24f + 0.72f * h.toFloat()).coerceIn(0.2f, 1.0f)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .widthIn(min = 216.dp, max = 252.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isFromMe) Color.White.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isFromMe) Color.White else imessageBlue())
                            .clickable(enabled = media.uri.isNotBlank() && !media.isPendingDownload) {
                                if (media.isDownloadFailed) onRetryDownload() else onToggleVoice()
                            },
                    ) {
                        if (media.isPendingDownload) {
                            CircularProgressIndicator(
                                color = if (isFromMe) imessageBlue() else Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (media.isDownloadFailed) SfIcons.Download else if (isPlayingAudio) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlayingAudio) "Pause voice message" else "Play voice message",
                                tint = if (isFromMe) imessageBlue() else Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val activeWaveColor = if (isFromMe) Color.White else imessageBlue()
                        val inactiveWaveColor = secondaryColor.copy(alpha = 0.42f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .pointerInput(messageId, totalDurMs) {
                                    detectTapGestures { offset ->
                                        if (isThisActive && size.width > 0) {
                                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            onSeekVoice((frac * totalDurMs).toLong())
                                        } else if (media.uri.isNotBlank() && !media.isPendingDownload) {
                                            onToggleVoice()
                                        }
                                    }
                                },
                        ) {
                            val barCount = bars.size
                            val barWidth = (size.width / (barCount * 1.65f)).coerceAtLeast(2f)
                            val gap = (size.width - barWidth * barCount) / (barCount - 1).coerceAtLeast(1)
                            bars.forEachIndexed { idx, amp ->
                                val x = idx * (barWidth + gap)
                                val bh = (size.height * amp).coerceAtLeast(4f)
                                val top = (size.height - bh) / 2f
                                val lit = (idx.toFloat() / barCount.toFloat()) <= progress
                                drawRoundRect(
                                    color = if (lit) activeWaveColor else inactiveWaveColor,
                                    topLeft = androidx.compose.ui.geometry.Offset(x, top),
                                    size = Size(barWidth, bh),
                                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val shownSec = ((if (isThisActive && posMs > 0L) posMs else media.durationMs) / 1000L).coerceAtLeast(0L)
                            Text(
                                text = when {
                                    media.isDownloadFailed -> "Tap to retry"
                                    media.isPendingDownload -> "Downloading…"
                                    else -> "%d:%02d".format(shownSec / 60L, shownSec % 60L)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryColor,
                            )
                            val speedLabel = when (voicePlayback.speed) {
                                1.5f -> "1.5x"
                                2.0f -> "2x"
                                else -> "1x"
                            }
                            if (isThisActive) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isFromMe) Color.White.copy(alpha = 0.22f) else imessageBlue().copy(alpha = 0.18f))
                                        .clickable { onCycleVoiceSpeed(voicePlayback.speed) }
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = speedLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isFromMe) Color.White else imessageBlue(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            MediaAttachmentKind.FILE -> {
                val ext = remember(media.fileName, media.mimeType) {
                    media.fileName.substringAfterLast('.', "").uppercase()
                        .ifBlank { media.mimeType.substringAfterLast('/').uppercase() }
                        .take(4)
                        .ifBlank { "FILE" }
                }
                val badgeColor = when (ext) {
                    "PDF" -> Color(0xFFE53935)
                    "DOC", "DOCX" -> Color(0xFF1E88E5)
                    "XLS", "XLSX" -> Color(0xFF43A047)
                    "ZIP", "RAR", "7Z" -> Color(0xFFFB8C00)
                    else -> Color(0xFF8E8E93)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .widthIn(min = 200.dp, max = 244.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isFromMe) Color.White.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        )
                        .clickable(enabled = media.uri.isNotBlank() || media.isDownloadFailed) {
                            if (media.isDownloadFailed) onRetryDownload() else onClick()
                        }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeColor),
                    ) {
                        if (media.isPendingDownload) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text(
                                text = if (media.isDownloadFailed) "!" else ext,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = media.fileName.ifBlank { "Document" },
                            style = MaterialTheme.typography.labelLarge,
                            color = textColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sizeText = when {
                            media.isDownloadFailed -> "Download failed · Tap to retry"
                            media.isExpired -> "Expired"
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
private fun MediaAlbumBubbleContent(
    album: MessageType.MediaAlbum,
    textColor: Color,
    secondaryColor: Color,
    onItemClick: (MediaAlbumItem, Int) -> Unit,
    onRetryItem: (MediaAlbumItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val visible = album.items.take(4)
        val rows = visible.chunked(2)
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .widthIn(min = 210.dp, max = 248.dp)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            rows.forEachIndexed { rowIdx, rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    rowItems.forEachIndexed { colIdx, item ->
                        val flatIdx = rowIdx * 2 + colIdx
                        val isOverflowLast = flatIdx == 3 && album.items.size > 4
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.25f))
                                .clickable {
                                    if (item.isDownloadFailed) onRetryItem(item)
                                    else onItemClick(item, flatIdx)
                                },
                        ) {
                            val preview = item.thumbnailUri?.takeIf { it.isNotBlank() } ?: item.uri.takeIf { it.isNotBlank() }
                            if (preview != null) {
                                AsyncImage(
                                    model = preview,
                                    contentDescription = item.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = SfIcons.Photos,
                                    contentDescription = null,
                                    tint = secondaryColor,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            if (item.kind == MediaAttachmentKind.VIDEO) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Video",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .padding(4.dp),
                                )
                            }
                            if (item.isPendingDownload) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else if (item.isDownloadFailed) {
                                Text(
                                    text = "Retry",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.7f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            if (isOverflowLast) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.55f)),
                                ) {
                                    Text(
                                        text = "+${album.items.size - 4}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!album.caption.isNullOrBlank()) {
            Text(
                text = album.caption,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun EmbeddedLinkPreviewCard(
    preview: EmbeddedLinkPreview,
    isFromMe: Boolean,
    textColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isFromMe) Color.Black.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        if (!preview.thumbnailUri.isNullOrBlank()) {
            AsyncImage(
                model = preview.thumbnailUri,
                contentDescription = preview.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            if (preview.domain.isNotBlank()) {
                Text(
                    text = preview.domain,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryColor,
                    maxLines = 1,
                )
            }
            Text(
                text = preview.title.ifBlank { preview.url },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CommunityInviteBubbleContent(
    invite: MessageType.CommunityInvite,
    textColor: Color,
    secondaryColor: Color,
    onJoin: () -> Unit,
) {
    Column(modifier = Modifier.widthIn(min = 210.dp)) {
        Text(
            text = "COMMUNITY INVITE",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = imessageBlue(),
            letterSpacing = 0.4.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = invite.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = invite.url,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(CircleShape)
                .background(imessageBlue())
                .clickable(onClick = onJoin),
        ) {
            Text("Join Community", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

private data class ViewerMediaEntry(
    val messageId: String,
    val media: MessageType.Media,
)

@Composable
private fun MediaLightboxDialog(
    entries: List<ViewerMediaEntry>,
    initialIndex: Int,
    onSave: (ViewerMediaEntry) -> Unit,
    onForward: (ViewerMediaEntry) -> Unit,
    onDelete: (ViewerMediaEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { entries.size })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val currentEntry = entries.getOrNull(pagerState.currentPage)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val media = entries[page].media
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
                    var scale by remember(page) { mutableFloatStateOf(1f) }
                    var offsetX by remember(page) { mutableFloatStateOf(0f) }
                    var offsetY by remember(page) { mutableFloatStateOf(0f) }
                    AsyncImage(
                        model = media.uri.ifBlank { media.thumbnailUri },
                        contentDescription = media.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            }
                            .pointerInput(page) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f; offsetX = 0f; offsetY = 0f
                                        } else {
                                            scale = 2.4f
                                        }
                                    },
                                )
                            }
                            .pointerInput(page) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = newScale
                                    if (newScale > 1.01f) {
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            },
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
            ) {
                Text(
                    text = if (entries.size > 1) "${pagerState.currentPage + 1} / ${entries.size}" else "",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (currentEntry != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { onSave(currentEntry) },
                        ) {
                            Icon(SfIcons.Download, contentDescription = "Save", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { onForward(currentEntry) },
                        ) {
                            Icon(SfIcons.Share, contentDescription = "Forward", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { onDelete(currentEntry) },
                        ) {
                            Icon(SfIcons.Trash, contentDescription = "Delete", tint = Color(0xFFFF6961), modifier = Modifier.size(18.dp))
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                            .clickable(onClick = onDismiss),
                    ) {
                        Icon(SfIcons.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private fun extractActiveMentionQuery(draft: String): String? {
    val at = draft.lastIndexOf('@')
    if (at < 0) return null
    if (at > 0 && !draft[at - 1].isWhitespace()) return null
    val after = draft.substring(at + 1)
    if (after.contains('\n')) return null
    return after
}

private fun messageSearchableText(message: Message): String = buildString {
    append(messagePreviewText(message))
    message.linkPreview?.let {
        append(' ').append(it.title).append(' ').append(it.url)
    }
}

private fun formatStickyDateLabel(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Today"
    val now = java.util.Calendar.getInstance()
    val target = java.util.Calendar.getInstance().apply { timeInMillis = timestampMs }
    val yesterday = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    return when {
        now.get(java.util.Calendar.YEAR) == target.get(java.util.Calendar.YEAR) &&
            now.get(java.util.Calendar.DAY_OF_YEAR) == target.get(java.util.Calendar.DAY_OF_YEAR) -> "Today"
        yesterday.get(java.util.Calendar.YEAR) == target.get(java.util.Calendar.YEAR) &&
            yesterday.get(java.util.Calendar.DAY_OF_YEAR) == target.get(java.util.Calendar.DAY_OF_YEAR) -> "Yesterday"
        else -> java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault()).format(java.util.Date(timestampMs))
    }
}

private fun messagePreviewText(message: Message): String = when (val type = message.type) {
    is MessageType.Text -> type.text
    is MessageType.SongCard -> "${type.title} — ${type.artist}"
    is MessageType.JamInvite -> "Jam: ${type.title}"
    is MessageType.LinkPreview -> type.title
    is MessageType.Media -> type.caption?.takeIf { it.isNotBlank() } ?: type.fileName.ifBlank { type.kind.name.lowercase() }
    is MessageType.MediaAlbum -> type.caption?.takeIf { it.isNotBlank() } ?: "${type.items.size} items"
    is MessageType.CommunityInvite -> "Community: ${type.name}"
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
