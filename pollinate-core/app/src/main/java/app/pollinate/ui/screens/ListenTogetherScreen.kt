package app.pollinate.ui.screens

import app.pollinate.AppBrand
import android.content.Intent
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pollinate.R
import app.pollinate.data.chat.ChatBackend
import app.pollinate.data.chat.ChatSettingsState
import app.pollinate.data.listentogether.PartyActivity
import app.pollinate.data.listentogether.PartyMember
import app.pollinate.data.listentogether.SessionJamBridge
import app.pollinate.data.listentogether.SessionJamState
import app.pollinate.ui.chats.Avatar
import app.pollinate.ui.components.IosSwitch
import app.pollinate.ui.icons.SfIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Listen Together screen backed by Session (`LT1` / `JAM1`), keeping Pollinate's
 * original landing ("Create a party", "Join existing") and active party layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListenTogetherScreen(
    inviteCode: String? = null,
    onInviteHandled: () -> Unit = {},
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val jamState by SessionJamBridge.state.collectAsStateWithLifecycle()
    val receivedInvites by SessionJamBridge.receivedInvites.collectAsStateWithLifecycle()
    val activity by SessionJamBridge.activity.collectAsStateWithLifecycle()
    val bridgeError by SessionJamBridge.error.collectAsStateWithLifecycle()
    val playbackSnapshot by SessionJamBridge.playbackSnapshot.collectAsStateWithLifecycle()
    val conversations by remember { ChatBackend.repository.observeConversations() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val chatSettings by remember { ChatBackend.repository.observeSettings() }
        .collectAsStateWithLifecycle(initialValue = ChatSettingsState())

    var codeInput by remember(inviteCode) { mutableStateOf(inviteCode.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var maxMembers by remember { mutableIntStateOf(5) }
    var sheet by remember { mutableStateOf<PartySheet?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val shareCode: () -> Unit = {
        val codeToShare = jamState.inviteCode ?: jamState.jamId
        if (!codeToShare.isNullOrBlank()) {
            val message = "Join my ${AppBrand.NAME} Listen Together jam:\n$codeToShare"
            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    },
                    null,
                ),
            )
        }
    }

    LaunchedEffect(Unit) {
        SessionJamBridge.refreshInvites()
    }

    LaunchedEffect(inviteCode) {
        val code = inviteCode ?: return@LaunchedEffect
        if (busy) return@LaunchedEffect
        busy = true
        failure = null
        SessionJamBridge.joinByCode(code)
            .onFailure { failure = it.message }
        busy = false
        onInviteHandled()
    }

    sheet?.let { open ->
        ModalBottomSheet(
            onDismissRequest = {
                sheet = null
                failure = null
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            when (open) {
                PartySheet.Create -> CreatePartySheet(
                    conversations = conversations,
                    maxMembers = maxMembers,
                    onMaxMembersChange = { maxMembers = it.coerceIn(2, 10) },
                    busy = busy,
                    error = failure,
                    onCreate = { selectedIds, title ->
                        busy = true
                        failure = null
                        scope.launch {
                            val result = SessionJamBridge.createParty(
                                conversationIds = selectedIds,
                                title = title,
                                maxMembers = maxMembers,
                            )
                            busy = false
                            if (result.isSuccess) {
                                runCatching { sheetState.hide() }
                                sheet = null
                            } else {
                                failure = result.exceptionOrNull()?.message ?: "Could not create party"
                            }
                        }
                    },
                )

                PartySheet.JoinCode -> JoinPartySheet(
                    receivedInvites = receivedInvites,
                    code = codeInput,
                    onCodeChange = { typed ->
                        codeInput = typed
                        failure = null
                    },
                    busy = busy,
                    error = failure,
                    onAcceptInvite = { invite ->
                        busy = true
                        failure = null
                        scope.launch {
                            val res = SessionJamBridge.acceptInvite(invite)
                            busy = false
                            if (res.isSuccess) {
                                codeInput = ""
                                runCatching { sheetState.hide() }
                                sheet = null
                            } else {
                                failure = res.exceptionOrNull()?.message ?: "Could not join jam"
                            }
                        }
                    },
                    onSubmitCode = {
                        busy = true
                        failure = null
                        scope.launch {
                            val res = SessionJamBridge.joinByCode(codeInput)
                            busy = false
                            if (res.isSuccess) {
                                codeInput = ""
                                runCatching { sheetState.hide() }
                                sheet = null
                            } else {
                                failure = res.exceptionOrNull()?.message ?: "Invalid code"
                            }
                        }
                    },
                )

                PartySheet.Invite -> InviteSheet(
                    code = jamState.inviteCode ?: jamState.jamId.orEmpty(),
                    shortId = jamState.jamId.orEmpty(),
                    onShareCode = {
                        sheet = null
                        shareCode()
                    },
                    onCopyCode = {
                        val copyVal = jamState.inviteCode ?: jamState.jamId.orEmpty()
                        clipboard.setText(AnnotatedString(copyVal))
                        Toast.makeText(
                            context,
                            context.getString(R.string.copy_code),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(R.string.listen_together))

        if (!jamState.active) {
            PartyLanding(
                avatarSeed = chatSettings.myAccountId.ifBlank { chatSettings.displayName.orEmpty() },
                enabled = !busy,
                onCreate = {
                    failure = null
                    sheet = PartySheet.Create
                },
                onJoin = {
                    SessionJamBridge.refreshInvites()
                    failure = null
                    sheet = PartySheet.JoinCode
                },
            )
        } else {
            InAParty(
                state = jamState,
                playbackTitle = playbackSnapshot.title,
                playbackArtist = playbackSnapshot.artist,
                playbackDurationMs = playbackSnapshot.durationMs,
                onCopy = {
                    val copyVal = jamState.inviteCode ?: jamState.jamId.orEmpty()
                    clipboard.setText(AnnotatedString(copyVal))
                    Toast.makeText(
                        context,
                        context.getString(R.string.copy_code),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onShare = { sheet = PartySheet.Invite },
                onLeave = { SessionJamBridge.endJam() },
                onSetCapacity = SessionJamBridge::setMaxMembers,
                onSetHostOnlyControl = SessionJamBridge::setHostOnlyControl,
                onKick = SessionJamBridge::kickMember,
            )
            PartyActivityList(activity)
        }

        if (sheet == null) {
            (failure ?: bridgeError)?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = GROUP_INSET + 4.dp, end = GROUP_INSET + 4.dp, top = 12.dp),
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun InAParty(
    state: SessionJamState,
    playbackTitle: String?,
    playbackArtist: String?,
    playbackDurationMs: Long,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onLeave: () -> Unit,
    onSetCapacity: (Int) -> Unit,
    onSetHostOnlyControl: (Boolean) -> Unit,
    onKick: (String) -> Unit,
) {
    val fullCode = state.inviteCode ?: state.jamId.orEmpty()
    val shortId = state.jamId.orEmpty()

    SettingsGroup(
        header = stringResource(R.string.listen_together_code),
        footer = "Share this code or chat invite so friends on Session can join.",
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ROW_INSET, vertical = 14.dp),
        ) {
            Text(
                text = shortId,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                letterSpacing = 6.sp,
            )
            if (fullCode != shortId && fullCode.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = fullCode,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        RowDivider()
        SettingsRow(
            icon = SfIcons.ContentCopy,
            title = stringResource(R.string.copy_code),
            onClick = onCopy,
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.Share,
            title = stringResource(R.string.bc_share),
            onClick = onShare,
        )
    }

    NowPlayingInTheParty(
        state = state,
        title = playbackTitle,
        artist = playbackArtist,
        durationMs = playbackDurationMs,
    )

    SettingsGroup(
        header = stringResource(
            R.string.listen_together_listening,
            state.members.size.coerceAtLeast(1),
            state.maxMembers,
        ),
        footer = stringResource(R.string.listen_together_members_footer, state.maxMembers),
    ) {
        if (state.isHost) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ROW_INSET, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.listen_together_party_size),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.listen_together_host_controls),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { onSetCapacity(state.maxMembers - 1) },
                    enabled = state.maxMembers > maxOf(2, state.members.size),
                ) {
                    Text("−", color = MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    "${state.maxMembers}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center,
                )
                TextButton(
                    onClick = { onSetCapacity(state.maxMembers + 1) },
                    enabled = state.maxMembers < 10,
                ) {
                    Text("+", color = MaterialTheme.colorScheme.onSurface)
                }
            }
            RowDivider()
            SettingsRow(
                icon = SfIcons.Lock,
                title = stringResource(R.string.listen_together_host_only),
                subtitle = stringResource(R.string.listen_together_host_only_subtitle),
                trailing = {
                    IosSwitch(
                        checked = state.hostOnlyControl,
                        onCheckedChange = onSetHostOnlyControl,
                    )
                },
                onClick = { onSetHostOnlyControl(!state.hostOnlyControl) },
            )
            RowDivider()
        }
        state.members.forEachIndexed { index, member ->
            if (index > 0) RowDivider()
            MemberRow(
                member = member,
                isYou = member.memberId == state.myAccountId,
                canKick = state.isHost && !member.isHost,
                onKick = { onKick(member.memberId) },
            )
        }
    }

    SettingsGroup {
        SettingsRow(
            icon = SfIcons.Logout,
            title = stringResource(R.string.listen_together_leave),
            subtitle = stringResource(R.string.listen_together_leave_subtitle),
            onClick = onLeave,
        )
    }
}

@Composable
private fun NowPlayingInTheParty(
    state: SessionJamState,
    title: String?,
    artist: String?,
    durationMs: Long,
) {
    val activeTrack = state.queue.items.getOrNull(state.queue.index)
    val trackTitle = title?.takeIf { it.isNotBlank() }
        ?: activeTrack?.title?.takeIf { it.isNotBlank() }
        ?: state.currentTrackId?.takeIf { it.isNotBlank() }
    val trackArtist = artist?.takeIf { it.isNotBlank() } ?: activeTrack?.artist.orEmpty()
    val effectiveDuration = if (durationMs > 0L) durationMs else (activeTrack?.durationMs ?: 0L)

    val nothingPlaying = stringResource(R.string.listen_together_nothing_playing)
    val connection = when {
        state.hostLeft -> "Host left"
        state.waitingForNextTrack -> "Next track…"
        else -> state.rttMs?.let { stringResource(R.string.listen_together_in_sync, it) }
            ?: "Connected over Session"
    }

    SettingsGroup(header = stringResource(R.string.listen_together_now_playing)) {
        SettingsRow(
            icon = SfIcons.MusicNote,
            title = trackTitle ?: nothingPlaying,
            subtitle = if (trackTitle == null) {
                connection
            } else {
                buildString {
                    if (trackArtist.isNotBlank()) {
                        append(trackArtist)
                        append(" · ")
                    }
                    if (effectiveDuration > 0L) {
                        append(elapsed(effectiveDuration))
                        append("\n")
                    }
                    append(connection)
                }
            },
        )
    }
}

@Composable
private fun MemberRow(
    member: PartyMember,
    isYou: Boolean,
    canKick: Boolean = false,
    onKick: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = ROW_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            seed = member.userId.ifBlank { member.displayName },
            size = 32.dp,
            modifier = Modifier.clip(CircleShape),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = member.displayName.ifBlank { member.memberId.take(10) },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isYou) {
                    Spacer(Modifier.width(8.dp))
                    Badge(stringResource(R.string.listen_together_you))
                }
            }
        }
        if (member.isHost) {
            Spacer(Modifier.width(8.dp))
            Badge(stringResource(R.string.listen_together_host))
        } else if (canKick) {
            TextButton(onClick = onKick) {
                Text(stringResource(R.string.listen_together_remove))
            }
        }
    }
}

@Composable
private fun PartyActivityList(entries: List<PartyActivity>) {
    if (entries.isEmpty()) return
    SettingsGroup(
        header = stringResource(R.string.listen_together_activity),
        footer = stringResource(R.string.listen_together_activity_footer),
    ) {
        val logScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(logScroll)
                .padding(horizontal = ROW_INSET, vertical = 8.dp),
        ) {
            entries.forEach { entry ->
                val timestamp = DateFormat.format("HH:mm:ss", entry.atMs)
                Text(
                    text = "[$timestamp] ${entry.by}: ${entry.detail.ifBlank { entry.action }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun elapsed(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val minutes = total / 60
    val seconds = total % 60
    return "%d:%02d".format(minutes, seconds)
}
