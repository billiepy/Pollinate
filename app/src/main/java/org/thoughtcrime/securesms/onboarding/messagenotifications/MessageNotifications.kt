package org.thoughtcrime.securesms.onboarding.messagenotifications

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import network.loki.messenger.R
import org.session.libsession.utilities.NonTranslatableStringConstants.APP_NAME
import org.thoughtcrime.securesms.onboarding.OnboardingBackPressAlertDialog
import org.thoughtcrime.securesms.onboarding.messagenotifications.MessageNotificationsViewModel.UiState
import org.thoughtcrime.securesms.onboarding.ui.GlassNotificationOptionCard
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingBackButton
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingPillButton
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingScaffold
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingSubtitle
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingTitle
import org.thoughtcrime.securesms.ui.components.CircularProgressIndicator
import org.thoughtcrime.securesms.ui.qaTag
import org.thoughtcrime.securesms.ui.theme.PreviewTheme
import org.thoughtcrime.securesms.ui.theme.SessionColorsParameterProvider
import org.thoughtcrime.securesms.ui.theme.ThemeColors

@Composable
internal fun MessageNotificationsScreen(
    state: UiState = UiState(),
    selectFastMode: (Boolean) -> Unit = {},
    onContinue: () -> Unit = {},
    quit: () -> Unit = {},
    dismissDialog: () -> Unit = {}
) {
    if (state.clearData) {
        GlassOnboardingScaffold(pageKey = "notifications_clearing", useNotificationsPalette = true) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Color.White)
            }
        }
        return
    }

    if (state.showingBackWarningDialogText != null) {
        OnboardingBackPressAlertDialog(
            dismissDialog = dismissDialog,
            textId = state.showingBackWarningDialogText,
            quit = quit,
        )
    }

    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    GlassOnboardingScaffold(pageKey = "notifications", useNotificationsPalette = true) {
        Spacer(Modifier.height(16.dp))
        GlassOnboardingBackButton(
            onClick = { backDispatcher?.onBackPressed() },
        )
        Spacer(Modifier.height(20.dp))
        GlassOnboardingTitle("Notifications")
        Spacer(Modifier.height(12.dp))
        GlassOnboardingSubtitle("Choose how Pollinate checks for new messages.")

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            androidx.compose.foundation.layout.Column {
                if (state.fastModeAvailable) {
                    GlassNotificationOptionCard(
                        title = "Instant",
                        badge = stringResource(R.string.recommended),
                        description = "$APP_NAME Fast Mode via FCM. Stays responsive with minimal battery impact.",
                        selected = state.fastModeSelected,
                        onClick = { selectFastMode(true) },
                        modifier = Modifier.qaTag(R.string.AccessibilityId_notificationsFastMode),
                    )
                    Spacer(Modifier.height(12.dp))
                }

                GlassNotificationOptionCard(
                    title = "Standard",
                    description = "$APP_NAME Slow Mode. Checks for new messages periodically without Google Play Services.",
                    selected = state.slowModeSelected,
                    onClick = { selectFastMode(false) },
                    modifier = Modifier.qaTag(R.string.AccessibilityId_notificationsSlowMode),
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        GlassOnboardingPillButton(
            label = stringResource(R.string.theContinue),
            onClick = onContinue,
            primary = true,
            modifier = Modifier.qaTag(R.string.AccessibilityId_theContinue),
        )
        Spacer(Modifier.height(18.dp))
    }
}

@Preview
@Composable
private fun MessageNotificationsScreenPreview(
    @PreviewParameter(SessionColorsParameterProvider::class) colors: ThemeColors
) {
    PreviewTheme(colors) {
        MessageNotificationsScreen()
    }
}
