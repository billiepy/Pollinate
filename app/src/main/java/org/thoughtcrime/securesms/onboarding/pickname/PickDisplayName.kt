package org.thoughtcrime.securesms.onboarding.pickname

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.onboarding.PollinateLogoMark
import network.loki.messenger.R
import org.thoughtcrime.securesms.onboarding.OnboardingBackPressAlertDialog
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingBackButton
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingPillButton
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingScaffold
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingSubtitle
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingTitle
import org.thoughtcrime.securesms.ui.qaTag
import org.thoughtcrime.securesms.ui.theme.PreviewTheme

@Preview
@Composable
private fun PreviewPickDisplayName() {
    PreviewTheme {
        PickDisplayName(State())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PickDisplayName(
    state: State,
    onChange: (String) -> Unit = {},
    onContinue: () -> Unit = {},
    dismissDialog: () -> Unit = {},
    quit: () -> Unit = {}
) {
    if (state.showDialog) {
        OnboardingBackPressAlertDialog(
            dismissDialog = dismissDialog,
            textId = R.string.onboardingBackAccountCreation,
            quit = quit,
        )
    }

    val keyboardUp = WindowInsets.isImeVisible
    val focusManager = LocalFocusManager.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    GlassOnboardingScaffold(pageKey = "pickDisplayName") {
        Spacer(Modifier.height(16.dp))
        GlassOnboardingBackButton(
            onClick = { backDispatcher?.onBackPressed() },
        )
        AnimatedVisibility(
            visible = !keyboardUp,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column {
                Spacer(Modifier.height(20.dp))
                PollinateLogoMark(
                    modifier = Modifier.size(width = 44.dp, height = 28.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        GlassOnboardingTitle("Display name")
        Spacer(Modifier.height(10.dp))
        GlassOnboardingSubtitle(stringResource(state.description))

        Spacer(Modifier.weight(1f))

        val fieldStyle = MaterialTheme.typography.displayLarge.copy(
            fontSize = 24.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.5).sp,
            color = Color.White,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(
                    width = if (state.isTextErrorColor) 1.5.dp else 0.8.dp,
                    color = if (state.isTextErrorColor) Color(0xFFFF6B6B) else Color.White.copy(alpha = 0.22f),
                    shape = CircleShape,
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (state.displayName.isEmpty()) {
                Text(
                    text = stringResource(R.string.displayNameEnter),
                    style = fieldStyle,
                    color = Color.White.copy(alpha = 0.38f),
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = state.displayName,
                onValueChange = onChange,
                singleLine = true,
                textStyle = fieldStyle,
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    onContinue()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .qaTag(R.string.AccessibilityId_displayNameEnter),
            )
        }

        if (state.error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(state.error),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFF8A8A),
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        } else {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Shown in Chats and Listen Together sessions.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.58f),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Spacer(Modifier.height(28.dp))
        GlassOnboardingPillButton(
            label = stringResource(R.string.theContinue),
            onClick = {
                focusManager.clearFocus()
                onContinue()
            },
            primary = true,
            enabled = state.displayName.isNotBlank(),
            modifier = Modifier.qaTag(R.string.AccessibilityId_theContinue),
        )
        Spacer(Modifier.height(18.dp))
    }
}
