package org.thoughtcrime.securesms.onboarding.loading

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import network.loki.messenger.R
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingScaffold
import org.thoughtcrime.securesms.ui.ProgressArc
import org.thoughtcrime.securesms.ui.qaTag

@Composable
internal fun LoadingScreen(progress: Float) {
    GlassOnboardingScaffold(pageKey = "loading") {
        Spacer(modifier = Modifier.weight(1f))
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProgressArc(
                progress,
                modifier = Modifier.qaTag(R.string.AccessibilityId_loadAccountProgressMessage),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.waitOneMoment),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.loadAccountProgressMessage),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.weight(2f))
    }
}
