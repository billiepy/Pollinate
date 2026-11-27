package com.music.bitchord.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.chat.DummyChatStore
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_logo
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.player.MESH_CYCLE_MILLIS
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.MeshPalette
import com.music.bitchord.ui.player.WelcomeMeshPalettes
import com.music.bitchord.ui.player.cyclingMeshPalette
import org.jetbrains.compose.resources.painterResource

/**
 * Single one-time onboarding flow:
 * 1. Welcome: Create account or I have an account
 * 2. Recovery password (when "I have an account" is picked)
 * 3. Display name (asked ONCE across BitChord)
 * 4. Notifications: Instant vs Standard (stored in AppSettings)
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun OnboardingScreen(
    signedIn: Boolean,
    initialName: String,
    /** Saves the display name. Called before finishing. */
    onNameChosen: (String) -> Unit,
    onSignIn: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_WELCOME) }
    var hasExistingAccount by rememberSaveable { mutableStateOf(false) }
    var recoveryPassword by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf(initialName) }
    var notificationMode by rememberSaveable {
        mutableStateOf(AppSettings.chatNotificationMode.value)
    }
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = page > PAGE_WELCOME) {
        page = when (page) {
            PAGE_RECOVERY -> PAGE_WELCOME
            PAGE_NAME -> if (hasExistingAccount) PAGE_RECOVERY else PAGE_WELCOME
            PAGE_NOTIFICATIONS -> PAGE_NAME
            else -> PAGE_WELCOME
        }
    }

    val palette = cyclingMeshPalette(
        if (page == PAGE_NOTIFICATIONS) NotificationsPalettes else WelcomeMeshPalettes,
    )

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
    ) {
        MeshGradientBackground(
            palette = palette,
            trackKey = page,
            continuous = true,
            driftMillis = 6_000,
            colorFadeMillis = MESH_CYCLE_MILLIS,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.08f),
                        0.55f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.48f),
                    ),
                ),
        )

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState > initialState
                val slide = tween<IntOffset>(420)
                (slideInHorizontally(slide) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(320, 100)))
                    .togetherWith(
                        slideOutHorizontally(slide) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(200)),
                    )
            },
            label = "onboardingPage",
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
        ) { shown ->
            OnboardingPage {
                when (shown) {
                    PAGE_WELCOME -> WelcomePage(
                        onCreateAccount = {
                            hasExistingAccount = false
                            page = PAGE_NAME
                        },
                        onHaveAccount = {
                            hasExistingAccount = true
                            page = PAGE_RECOVERY
                        },
                    )
                    PAGE_RECOVERY -> RecoveryPage(
                        recoveryPassword = recoveryPassword,
                        onRecoveryChange = { recoveryPassword = it },
                        onBack = { page = PAGE_WELCOME },
                        onContinue = {
                            focusManager.clearFocus()
                            val trimmed = recoveryPassword.trim()
                            if (trimmed.isNotEmpty()) {
                                DummyChatStore.updateSettings { it.copy(recoveryPhrase = trimmed) }
                            }
                            page = PAGE_NAME
                        },
                    )
                    PAGE_NAME -> NamePage(
                        name = name,
                        onNameChange = { name = it.take(NAME_LIMIT) },
                        onBack = { page = if (hasExistingAccount) PAGE_RECOVERY else PAGE_WELCOME },
                        onNext = next@{
                            val chosen = name.trim()
                            if (chosen.isEmpty()) return@next
                            focusManager.clearFocus()
                            onNameChosen(chosen)
                            AppSettings.setDisplayName(chosen)
                            page = PAGE_NOTIFICATIONS
                        },
                    )
                    else -> NotificationsPage(
                        selected = notificationMode,
                        onSelect = { notificationMode = it },
                        onBack = { page = PAGE_NAME },
                        onFinish = {
                            AppSettings.setChatNotificationMode(notificationMode)
                            DummyChatStore.updateSettings {
                                it.copy(notificationsEnabled = true)
                            }
                            onFinish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 28.dp),
            content = content,
        )
    }
}

@Composable
private fun ColumnScope.WelcomePage(
    onCreateAccount: () -> Unit,
    onHaveAccount: () -> Unit,
) {
    Spacer(Modifier.height(64.dp))
    Image(
        painter = painterResource(Res.drawable.ic_logo),
        contentDescription = null,
        modifier = Modifier.size(width = 50.dp, height = 34.dp),
    )
    Spacer(Modifier.height(24.dp))
    Title("Welcome to\nBitChord")
    Spacer(Modifier.height(14.dp))
    Text(
        text = "Lossless music and private chats, together.",
        style = MaterialTheme.typography.bodyLarge,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        color = Color.White.copy(alpha = 0.78f),
    )

    Spacer(Modifier.weight(1f))

    PillButton(
        label = "Create account",
        onClick = onCreateAccount,
        primary = true,
    )
    Spacer(Modifier.height(12.dp))
    PillButton(
        label = "I have an account",
        onClick = onHaveAccount,
        primary = false,
    )
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun ColumnScope.RecoveryPage(
    recoveryPassword: String,
    onRecoveryChange: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    BackButton(onBack)
    Spacer(Modifier.height(20.dp))
    Title("Recovery\npassword")
    Spacer(Modifier.height(12.dp))
    Text(
        text = "Enter your recovery password to restore your account.",
        style = MaterialTheme.typography.bodyLarge,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = Color.White.copy(alpha = 0.76f),
    )

    Spacer(Modifier.weight(1f))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 108.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (recoveryPassword.isEmpty()) {
            Text(
                text = "12-word recovery password",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.42f),
            )
        }
        BasicTextField(
            value = recoveryPassword,
            onValueChange = onRecoveryChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = Color.White,
                lineHeight = 22.sp,
            ),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = {
                if (recoveryPassword.isNotBlank()) onContinue()
            }),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Spacer(Modifier.height(24.dp))
    PillButton(
        label = "Continue",
        onClick = onContinue,
        enabled = recoveryPassword.isNotBlank(),
        primary = true,
    )
    Spacer(Modifier.height(18.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.NamePage(
    name: String,
    onNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val keyboardUp = WindowInsets.isImeVisible
    Spacer(Modifier.height(16.dp))
    BackButton(onBack)
    AnimatedVisibility(
        visible = !keyboardUp,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Column {
            Spacer(Modifier.height(20.dp))
            Image(
                painter = painterResource(Res.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier.size(width = 44.dp, height = 28.dp),
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    Title("Display name")

    Spacer(Modifier.weight(1f))

    Text(
        text = "How should friends see you?",
        style = MaterialTheme.typography.titleMedium,
        fontSize = 17.sp,
        color = Color.White.copy(alpha = 0.80f),
        modifier = Modifier.padding(start = 4.dp),
    )
    Spacer(Modifier.height(12.dp))
    NameField(value = name, onValueChange = onNameChange, onDone = onNext)
    Spacer(Modifier.height(10.dp))
    Text(
        text = "Shown in Chats and Listen Together sessions.",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.58f),
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    Spacer(Modifier.height(28.dp))
    PillButton(
        label = stringResource(R.string.onboarding_next),
        onClick = onNext,
        enabled = name.isNotBlank(),
        primary = true,
    )
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun ColumnScope.NotificationsPage(
    selected: AppSettings.ChatNotificationMode,
    onSelect: (AppSettings.ChatNotificationMode) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    BackButton(onBack)
    Spacer(Modifier.height(20.dp))
    Title("Notifications")
    Spacer(Modifier.height(12.dp))
    Text(
        text = "Choose how BitChord checks for new messages.",
        style = MaterialTheme.typography.bodyLarge,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = Color.White.copy(alpha = 0.76f),
    )

    Spacer(Modifier.weight(1f))

    NotificationOptionCard(
        title = "Instant (stays connected in the background)",
        selected = selected == AppSettings.ChatNotificationMode.INSTANT,
        onClick = { onSelect(AppSettings.ChatNotificationMode.INSTANT) },
    )
    Spacer(Modifier.height(12.dp))
    NotificationOptionCard(
        title = "Standard (checks occasionally)",
        selected = selected == AppSettings.ChatNotificationMode.STANDARD,
        onClick = { onSelect(AppSettings.ChatNotificationMode.STANDARD) },
    )

    Spacer(Modifier.height(28.dp))
    PillButton(
        label = "Continue",
        onClick = onFinish,
        primary = true,
    )
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun NotificationOptionCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f),
            )
            .border(
                width = if (selected) 1.5.dp else 0.8.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) Color.White else Color.Transparent)
                .border(
                    width = if (selected) 0.dp else 1.5.dp,
                    color = Color.White.copy(alpha = 0.6f),
                    shape = CircleShape,
                ),
        ) {
            if (selected) {
                Icon(
                    imageVector = SfIcons.Check,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = 40.sp,
            lineHeight = 44.sp,
            letterSpacing = (-1.2).sp,
        ),
        color = Color.White,
    )
}

@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit, onDone: () -> Unit) {
    val style = MaterialTheme.typography.displayLarge.copy(
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.6).sp,
        color = Color.White,
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = stringResource(R.string.onboarding_name_hint),
                style = style,
                color = Color.White.copy(alpha = 0.38f),
                maxLines = 1,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PillButton(
    label: String,
    onClick: () -> Unit,
    primary: Boolean,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = 900f), label = "pillScale")
    val alpha by animateFloatAsState(if (enabled) 1f else 0.4f, tween(180), label = "pillAlpha")
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(CircleShape)
            .background(if (primary) Color.White else Color.White.copy(alpha = 0.16f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 17.sp,
            fontWeight = FontWeight.W700,
            color = if (primary) Color.Black else Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = BitChordIcons.ChevronRight,
            contentDescription = stringResource(R.string.onboarding_back),
            tint = Color.White,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { scaleX = -1f },
        )
    }
}

private const val PAGE_WELCOME = 0
private const val PAGE_RECOVERY = 1
private const val PAGE_NAME = 2
private const val PAGE_NOTIFICATIONS = 3

private const val NAME_LIMIT = 40

private val NotificationsPalettes = listOf(
    MeshPalette(listOf(Color(0xFF0A84FF), Color(0xFF5E5CE6), Color(0xFF32ADE6), Color(0xFF1C1C3A))),
    MeshPalette(listOf(Color(0xFF5E5CE6), Color(0xFF007AFF), Color(0xFF64D2FF), Color(0xFF2B1B66))),
)

@Composable
fun BitChordGlassMeshBackground(
    pageKey: Any,
    useNotificationsPalette: Boolean = false,
) {
    val palette = cyclingMeshPalette(
        if (useNotificationsPalette) NotificationsPalettes else WelcomeMeshPalettes,
    )
    MeshGradientBackground(
        palette = palette,
        trackKey = pageKey,
        continuous = true,
        driftMillis = 6_000,
        colorFadeMillis = MESH_CYCLE_MILLIS,
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.08f),
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.48f),
                ),
            ),
    )
}

@Composable
fun BitChordLogoMark(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(Res.drawable.ic_logo),
        contentDescription = null,
        modifier = modifier,
    )
}
