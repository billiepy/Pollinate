package org.thoughtcrime.securesms.listentogether

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import network.loki.messenger.BuildConfig
import network.loki.messenger.R
import org.session.libsession.utilities.Address
import org.thoughtcrime.securesms.FullComposeScreenLockActivity
import org.thoughtcrime.securesms.ui.components.BackAppBar
import org.thoughtcrime.securesms.ui.theme.LocalColors
import org.thoughtcrime.securesms.ui.theme.LocalDimensions
import org.thoughtcrime.securesms.ui.theme.LocalType
import org.thoughtcrime.securesms.ui.theme.bold
import org.thoughtcrime.securesms.ui.theme.monospace
import java.util.Locale

@AndroidEntryPoint
class ListenTogetherActivity : FullComposeScreenLockActivity() {

    private var targetAddress: Address.Conversable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetAddress = IntentCompat.getParcelableExtra(intent, EXTRA_ADDRESS, Address.Conversable::class.java)
        ListenTogetherManager.onScreenOpened(this, targetAddress)
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            ListenTogetherManager.onScreenClosed()
        }
        super.onDestroy()
    }

    @androidx.compose.material3.ExperimentalMaterial3Api
    @Composable
    override fun ComposeContent() {
        val context = LocalContext.current
        val exoPlayer = remember {
            ExoPlayer.Builder(context).build()
        }

        var trackName by remember { mutableStateOf<String?>(null) }
        var trackId by remember { mutableStateOf<String?>(null) }
        var durationMs by remember { mutableLongStateOf(0L) }
        var isPlaying by remember { mutableStateOf(false) }

        DisposableEffect(exoPlayer) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                    ListenTogetherManager.onPlaybackStateChanged(playing)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                        ListenTogetherManager.onPlayerReady()
                    }
                }
            }
            exoPlayer.addListener(listener)
            ListenTogetherManager.attachPlayer(exoPlayer, trackId, targetAddress, context)

            onDispose {
                ListenTogetherManager.detachPlayer(exoPlayer)
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }

        LaunchedEffect(trackId) {
            ListenTogetherManager.currentTrackId = trackId
        }

        val filePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            if (uri != null) {
                val (name, id) = getTrackInfo(context, uri)
                trackName = name
                trackId = id
                ListenTogetherManager.currentTrackId = id
                ListenTogetherManager.onTrackLoading()
                exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                exoPlayer.prepare()
                ListenTogetherManager.addLog("Loaded file: $name ($id)")
            }
        }

        val summary by ListenTogetherManager.summary.collectAsState()
        val summaryFastModeWarning by ListenTogetherManager.summaryFastModeWarning.collectAsState()
        val peerStatus by ListenTogetherManager.peerStatus.collectAsState()
        val testRunning by ListenTogetherManager.testRunning.collectAsState()
        val testStatus by ListenTogetherManager.testStatus.collectAsState()
        val uiScope = rememberCoroutineScope()
        var livePosMs by remember { mutableLongStateOf(0L) }

        LaunchedEffect(exoPlayer) {
            while (true) {
                livePosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                delay(100L)
            }
        }

        Scaffold(
            topBar = {
                BackAppBar(
                    title = "Listen Together (test)",
                    onBack = { finish() }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LocalColors.current.background)
                    .padding(paddingValues)
                    .padding(LocalDimensions.current.spacing),
                verticalArrangement = Arrangement.spacedBy(LocalDimensions.current.smallSpacing)
            ) {
                val peerText = if (peerStatus.reachable) {
                    val rttPart = peerStatus.rttMs?.toString() ?: "--"
                    val agoPart = peerStatus.lastHeardSecondsAgo ?: 0L
                    "Peer: reachable (RTT $rttPart ms, last heard $agoPart s ago)"
                } else {
                    "Peer: NOT reachable"
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = LocalColors.current.backgroundSecondary)
                ) {
                    Text(
                        text = peerText,
                        style = LocalType.current.small.bold(),
                        color = if (peerStatus.reachable) LocalColors.current.accentText else LocalColors.current.danger,
                        modifier = Modifier.padding(
                            horizontal = LocalDimensions.current.smallSpacing,
                            vertical = 6.dp,
                        ),
                    )
                }

                // Live player position in ms (updated every 100ms)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = LocalColors.current.backgroundSecondary)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = LocalDimensions.current.smallSpacing),
                    ) {
                        Text(
                            text = "$livePosMs ms",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = LocalColors.current.text,
                        )
                    }
                }

                // File Picker Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = LocalColors.current.backgroundSecondary)
                ) {
                    Column(modifier = Modifier.padding(LocalDimensions.current.smallSpacing)) {
                        Button(
                            onClick = { filePickerLauncher.launch("audio/*") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (trackName == null) "Select Audio File" else "Change Audio File")
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (trackName != null) "File: $trackName" else "No file selected (both phones pick same file)",
                            style = LocalType.current.small,
                            color = LocalColors.current.text
                        )
                        if (trackId != null) {
                            Text(
                                text = "TrackId: $trackId",
                                style = LocalType.current.extraSmall.monospace(),
                                color = LocalColors.current.textSecondary
                            )
                        }
                    }
                }

                // Player Controls Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = LocalColors.current.backgroundSecondary)
                ) {
                    Column(
                        modifier = Modifier.padding(LocalDimensions.current.smallSpacing),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        var sliderPos by remember { mutableFloatStateOf(0f) }
                        var isDragging by remember { mutableStateOf(false) }

                        LaunchedEffect(exoPlayer, isDragging) {
                            while (true) {
                                if (!isDragging) {
                                    sliderPos = exoPlayer.currentPosition.toFloat()
                                }
                                delay(250L)
                            }
                        }

                        // Time display
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatTime(sliderPos.toLong()),
                                style = LocalType.current.small.monospace(),
                                color = LocalColors.current.text
                            )
                            Text(
                                text = formatTime(durationMs),
                                style = LocalType.current.small.monospace(),
                                color = LocalColors.current.textSecondary
                            )
                        }

                        // Seek Slider - sends only final value on release
                        Slider(
                            value = sliderPos.coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                            onValueChange = {
                                isDragging = true
                                sliderPos = it
                            },
                            onValueChangeFinished = {
                                isDragging = false
                                val target = sliderPos.toLong()
                                exoPlayer.seekTo(target)
                                ListenTogetherManager.onUserSeek(target)
                            },
                            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                            enabled = trackId != null && durationMs > 0,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Playback Buttons: -10s, Play/Pause, +10s
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val newPos = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    exoPlayer.seekTo(newPos)
                                    sliderPos = newPos.toFloat()
                                    ListenTogetherManager.onUserSeek(newPos)
                                },
                                enabled = trackId != null
                            ) {
                                Text("-10s")
                            }

                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        exoPlayer.pause()
                                        ListenTogetherManager.onUserPause(exoPlayer.currentPosition)
                                    } else {
                                        exoPlayer.play()
                                        ListenTogetherManager.onUserPlay(exoPlayer.currentPosition)
                                    }
                                },
                                enabled = trackId != null,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = LocalColors.current.text,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            Button(
                                onClick = {
                                    val newPos = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                                    exoPlayer.seekTo(newPos)
                                    sliderPos = newPos.toFloat()
                                    ListenTogetherManager.onUserSeek(newPos)
                                },
                                enabled = trackId != null
                            ) {
                                Text("+10s")
                            }
                        }

                        if (BuildConfig.DEBUG) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    if (testRunning) {
                                        ListenTogetherManager.stopTestScript()
                                    } else {
                                        ListenTogetherManager.runTestScript()
                                    }
                                },
                                enabled = (trackId != null && durationMs > 0 && peerStatus.reachable) || testRunning,
                                colors = if (testRunning) {
                                    ButtonDefaults.buttonColors(containerColor = LocalColors.current.danger)
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (testRunning) {
                                        "Stop test (${testStatus ?: "Running..."})"
                                    } else {
                                        "Run test script"
                                    }
                                )
                            }
                        }
                    }
                }

                val clipboardManager = LocalClipboardManager.current

                summary?.let { summaryText ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = LocalColors.current.backgroundSecondary)
                    ) {
                        Column(modifier = Modifier.padding(LocalDimensions.current.smallSpacing)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "SUMMARY",
                                    style = LocalType.current.base.bold(),
                                    color = LocalColors.current.text,
                                )
                                Button(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(summaryText))
                                        Toast.makeText(context, "Copied summary to clipboard", Toast.LENGTH_SHORT).show()
                                    },
                                ) {
                                    Text("Copy")
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            if (summaryFastModeWarning) {
                                Text(
                                    text = "WARNING: Session notification mode is Fast (FCM push). Switch to Slow for Listen Together.",
                                    style = LocalType.current.small.bold(),
                                    color = LocalColors.current.danger,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = summaryText,
                                style = LocalType.current.extraSmall.monospace(),
                                color = LocalColors.current.text,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                        }
                    }
                }

                // On-Screen Log Card (Last 50 lines with Copy button)
                val logs by ListenTogetherManager.logs.collectAsState()

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    colors = CardDefaults.cardColors(containerColor = LocalColors.current.backgroundSecondary)
                ) {
                    Column(modifier = Modifier.padding(LocalDimensions.current.smallSpacing)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Logs (${logs.size}/50)",
                                style = LocalType.current.base.bold(),
                                color = LocalColors.current.text
                            )
                            Button(
                                onClick = {
                                    uiScope.launch {
                                        val fullLogs = ListenTogetherManager.readLogFile(context)
                                            .ifEmpty { logs.joinToString("\n") }
                                        clipboardManager.setText(AnnotatedString(fullLogs))
                                        Toast.makeText(context, "Copied logs to clipboard", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Text("Copy")
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        val listState = rememberLazyListState()
                        LaunchedEffect(logs.size) {
                            if (logs.isNotEmpty()) {
                                listState.animateScrollToItem(logs.size - 1)
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(logs) { line ->
                                Text(
                                    text = line,
                                    style = LocalType.current.extraSmall.monospace(),
                                    color = LocalColors.current.textSecondary,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun getTrackInfo(context: Context, uri: Uri): Pair<String, String> {
        var name = "track"
        var size = 0L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex != -1) name = cursor.getString(nameIndex) ?: "track"
                    if (sizeIndex != -1) size = cursor.getLong(sizeIndex)
                }
            }
        } catch (e: Exception) {
            name = uri.lastPathSegment ?: "track"
        }
        val trackId = "${name}_$size"
        return Pair(name, trackId)
    }

    private fun formatTime(millis: Long): String {
        val totalSecs = (millis / 1000).coerceAtLeast(0)
        val mins = totalSecs / 60
        val secs = totalSecs % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    companion object {
        const val EXTRA_ADDRESS = "extra_address"

        fun createIntent(context: Context, address: Address.Conversable?): Intent {
            return Intent(context, ListenTogetherActivity::class.java).apply {
                if (address != null) {
                    putExtra(EXTRA_ADDRESS, address)
                }
            }
        }
    }
}
