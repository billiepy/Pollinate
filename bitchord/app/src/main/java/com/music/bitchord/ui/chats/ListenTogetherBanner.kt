package com.music.bitchord.ui.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.listentogether.SessionJamBridge
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.AccentRed
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/**
 * Resolves the active Session Listen Together peer name from [SessionJamBridge].
 */
@Composable
fun rememberListeningWithPeer(): String? {
    val jam by SessionJamBridge.state.collectAsStateWithLifecycle()
    return if (jam.active) jam.peerName?.takeIf { it.isNotBlank() } else null
}

/**
 * Compact opaque-glass banner on the Now Playing screen: "Listening with <name>" with an End jam button.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun NowPlayingListeningWithBanner(
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val peerName = rememberListeningWithPeer() ?: return
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val borderColor = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
    val contentColor = MaterialTheme.colorScheme.onSurface

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(22.dp)
            .clip(CircleShape)
            .then(
                if (reduceDynamicBlur || hazeState == null) {
                    Modifier.background(MaterialTheme.colorScheme.surface)
                } else {
                    Modifier
                        .optimizedHazeEffect(
                            state = hazeState,
                            style = HazeMaterials.thin(MaterialTheme.colorScheme.surface),
                        )
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                },
            )
            .border(0.5.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 4.dp),
    ) {
        Avatar(seed = peerName, size = 15.dp)
        Spacer(Modifier.width(5.dp))
        Icon(
            imageVector = SfIcons.GraphicEq,
            contentDescription = null,
            tint = AccentRed,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "Listening with $peerName",
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "End jam",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(CircleShape)
                .background(AccentRed)
                .clickable { SessionJamBridge.endJam() }
                .padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}
