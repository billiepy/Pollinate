package com.music.bitchord.ui.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.GLASS_EDGE_COLOR
import com.music.bitchord.ui.components.GLASS_EDGE_WIDTH
import com.music.bitchord.ui.components.LocalLiquidGlassEnabled
import com.music.bitchord.ui.components.glassContentColor
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.liquidGlass
import com.music.bitchord.ui.components.menuFrost
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.components.topBarHeight
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlin.math.abs

private val AvatarGradients = listOf(
    listOf(Color(0xFF5E5CE6), Color(0xFF32ADE6)),
    listOf(Color(0xFF30D158), Color(0xFF0A84FF)),
    listOf(Color(0xFFBF5AF2), Color(0xFF5E5CE6)),
    listOf(Color(0xFF64D2FF), Color(0xFF007AFF)),
    listOf(Color(0xFFFF9F0A), Color(0xFFFF6B00)),
    listOf(Color(0xFF34C759), Color(0xFF30B0C7)),
)

internal val CHAT_CONTROL_SIZE = 44.dp

internal val IMessageBlueLight = Color(0xFF007AFF)
internal val IMessageBlueDark = Color(0xFF0A84FF)

@Composable
internal fun isChatDarkTheme(): Boolean =
    MaterialTheme.colorScheme.surface.luminance() <= 0.5f

@Composable
internal fun imessageBlue(): Color =
    if (isChatDarkTheme()) IMessageBlueDark else IMessageBlueLight

@Composable
internal fun chatSheetBackground(): Color =
    if (isChatDarkTheme()) MaterialTheme.colorScheme.surface else Color(0xFFF2F2F7)

@Composable
internal fun chatSheetCardBackground(): Color =
    if (isChatDarkTheme()) MaterialTheme.colorScheme.surfaceVariant else Color.White

@Composable
internal fun chatSheetInnerFieldBackground(): Color =
    if (isChatDarkTheme()) MaterialTheme.colorScheme.surface else Color(0xFFE5E5EA)

/**
 * Deterministic avatar circle:
 * - Community (`#` badge) when [isCommunity] is true
 * - Clustered 3-person group avatars when [participants] has >= 2 members
 * - Single gradient circle with initials otherwise
 */
@Composable
fun Avatar(
    seed: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    isCommunity: Boolean = false,
    participants: List<String> = emptyList(),
) {
    when {
        isCommunity -> CommunityAvatar(seed = seed, size = size, modifier = modifier)
        participants.size >= 2 -> GroupClusterAvatar(participants = participants, size = size, modifier = modifier)
        else -> BlobAvatar(seed = seed, size = size, modifier = modifier)
    }
}

@Composable
private fun CommunityAvatar(
    seed: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val gradient = remember(seed) {
        listOf(Color(0xFF2C2C34), Color(0xFF48485A))
    }
    val fontSize = remember(size) { (size.value * 0.46f).coerceIn(14f, 34f).sp }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(gradient))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape),
    ) {
        Text(
            text = "#",
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun GroupClusterAvatar(
    participants: List<String>,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = isChatDarkTheme()
    val containerBg = if (dark) Color(0xFF1E1E22) else Color(0xFFE5E5EA)
    val ringColor = MaterialTheme.colorScheme.background
    val members = remember(participants) { participants.take(3) }
    val subA = size * 0.54f
    val subB = size * 0.46f
    val subC = size * 0.40f

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerBg)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
    ) {
        if (members.isNotEmpty()) {
            BlobAvatar(
                seed = members[0],
                size = subA,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = size * 0.08f, y = size * 0.08f)
                    .border(1.2.dp, ringColor, CircleShape),
            )
        }
        if (members.size >= 2) {
            BlobAvatar(
                seed = members[1],
                size = subB,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = -size * 0.06f, y = size * 0.16f)
                    .border(1.2.dp, ringColor, CircleShape),
            )
        }
        if (members.size >= 3) {
            BlobAvatar(
                seed = members[2],
                size = subC,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(x = -size * 0.02f, y = -size * 0.06f)
                    .border(1.2.dp, ringColor, CircleShape),
            )
        }
    }
}

/**
 * Reuses Pollinate's Liquid Glass / Haze surface treatment for floating chat controls.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun Modifier.chatGlassSurface(
    shape: CornerBasedShape,
    hazeState: HazeState?,
): Modifier {
    val container = MaterialTheme.colorScheme.surface
    val dark = isChatDarkTheme()
    val edgeColor = if (dark) GLASS_EDGE_COLOR else Color.Black.copy(alpha = 0.08f)
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported()

    return clip(shape)
        .then(
            when {
                useLiquidGlass -> Modifier.liquidGlass(shape)
                reduceDynamicBlur || hazeState == null -> Modifier.background(container)
                else -> Modifier.optimizedHazeEffect(
                    state = hazeState,
                    style = HazeMaterials.regular(container),
                )
            },
        )
        .border(GLASS_EDGE_WIDTH, edgeColor, shape)
}

@Composable
internal fun chatGlassContentColor(): Color {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    return if (useLiquidGlass && !reduceDynamicBlur) {
        glassContentColor()
    } else {
        MaterialTheme.colorScheme.onSurface
    }
}

@Composable
internal fun ChatCircleGlassButton(
    icon: ImageVector,
    contentDescription: String,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(CHAT_CONTROL_SIZE)
            .chatGlassSurface(shape = CircleShape, hazeState = hazeState),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: chatGlassContentColor(),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun ChatPillGlassButton(
    text: String,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color? = null,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = CHAT_CONTROL_SIZE, minHeight = CHAT_CONTROL_SIZE)
            .height(CHAT_CONTROL_SIZE)
            .chatGlassSurface(shape = CircleShape, hazeState = hazeState)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = textColor ?: chatGlassContentColor(),
            maxLines = 1,
        )
    }
}

/**
 * Real frosted blur header backdrop so scrolled content never bleeds through.
 */
@Composable
internal fun ChatHeaderBlurBackdrop(
    hazeState: HazeState,
    isScrolled: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val pageColor = MaterialTheme.colorScheme.background
    val frostAlpha = if (isScrolled) 0.88f else 0.72f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(topBarHeight())
            .then(
                if (reduceDynamicBlur) {
                    Modifier.background(pageColor)
                } else {
                    Modifier.optimizedHazeEffect(
                        state = hazeState,
                        style = menuFrost(fill = pageColor, alpha = frostAlpha),
                    )
                },
            ),
    ) {
        if (isScrolled) {
            HorizontalDivider(
                modifier = Modifier.align(Alignment.BottomCenter),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
            )
        }
    }
}
