package org.thoughtcrime.securesms.onboarding.landing

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.onboarding.BitChordLogoMark
import network.loki.messenger.R
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingPillButton
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingScaffold
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingSubtitle
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingTitle
import org.thoughtcrime.securesms.ui.dialog.TCPolicyDialog
import org.thoughtcrime.securesms.ui.qaTag
import org.thoughtcrime.securesms.ui.theme.PreviewTheme
import org.thoughtcrime.securesms.ui.theme.SessionColorsParameterProvider
import org.thoughtcrime.securesms.ui.theme.ThemeColors

@Preview(heightDp = 800)
@Composable
private fun PreviewLandingScreen(
    @PreviewParameter(SessionColorsParameterProvider::class) colors: ThemeColors
) {
    PreviewTheme(colors) {
        LandingScreen({}, {})
    }
}

@Composable
internal fun LandingScreen(
    createAccount: () -> Unit,
    loadAccount: () -> Unit,
) {
    var isUrlDialogVisible by remember { mutableStateOf(false) }
    if (isUrlDialogVisible) {
        TCPolicyDialog(
            tcsUrl = "https://getsession.org/terms-of-service",
            privacyUrl = "https://getsession.org/privacy-policy",
            onDismissRequest = { isUrlDialogVisible = false },
        )
    }

    GlassOnboardingScaffold(pageKey = "landing") {
        Spacer(Modifier.height(64.dp))
        BitChordLogoMark(
            modifier = Modifier.size(width = 50.dp, height = 34.dp),
        )
        Spacer(Modifier.height(24.dp))
        GlassOnboardingTitle("Welcome to\nBitChord")
        Spacer(Modifier.height(14.dp))
        GlassOnboardingSubtitle("Lossless music and private chats, together.")

        Spacer(Modifier.weight(1f))

        GlassOnboardingPillButton(
            label = stringResource(R.string.onboardingAccountCreate),
            onClick = createAccount,
            primary = true,
            modifier = Modifier.qaTag(R.string.AccessibilityId_onboardingAccountCreate),
        )
        Spacer(Modifier.height(12.dp))
        GlassOnboardingPillButton(
            label = stringResource(R.string.onboardingAccountExists),
            onClick = loadAccount,
            primary = false,
            modifier = Modifier.qaTag(R.string.AccessibilityId_onboardingAccountExists),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Terms of Service & Privacy Policy",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.62f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(10.dp))
                .clickable { isUrlDialogVisible = true }
                .padding(vertical = 8.dp)
                .qaTag(R.string.AccessibilityId_urlOpenBrowser),
        )
        Spacer(Modifier.height(10.dp))
    }
}
