package org.thoughtcrime.securesms.onboarding.loadaccount

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import network.loki.messenger.R
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingBackButton
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingPillButton
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingScaffold
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingSubtitle
import org.thoughtcrime.securesms.onboarding.ui.GlassOnboardingTitle
import org.thoughtcrime.securesms.ui.components.QRScannerScreen
import org.thoughtcrime.securesms.ui.qaTag
import org.thoughtcrime.securesms.ui.theme.PreviewTheme

private val TITLES = listOf(R.string.sessionRecoveryPassword, R.string.qrScan)

@Composable
internal fun LoadAccountScreen(
    state: State,
    qrErrors: Flow<String>,
    onChange: (String) -> Unit = {},
    onContinue: () -> Unit = {},
    onScan: (String) -> Unit = {}
) {
    val pagerState = rememberPagerState { TITLES.size }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val scope = rememberCoroutineScope()

    GlassOnboardingScaffold(pageKey = "loadAccount_${pagerState.currentPage}") {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassOnboardingBackButton(
                onClick = { backDispatcher?.onBackPressed() },
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .padding(4.dp),
            ) {
                TITLES.forEachIndexed { index, titleRes ->
                    val selected = pagerState.currentPage == index
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.Transparent)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                    ) {
                        Text(
                            text = if (index == 0) "Recovery Phrase" else "Scan QR",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            when (TITLES[page]) {
                R.string.sessionRecoveryPassword -> RecoveryPassword(
                    state = state,
                    onChange = onChange,
                    onContinue = onContinue,
                )
                R.string.qrScan -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 18.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp)),
                ) {
                    QRScannerScreen(qrErrors, onScan = onScan)
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewRecoveryPassword() {
    PreviewTheme {
        GlassOnboardingScaffold(pageKey = "preview") {
            RecoveryPassword(state = State())
        }
    }
}

@Composable
private fun RecoveryPassword(
    state: State,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit = {},
    onContinue: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))
        GlassOnboardingTitle("Recovery\npassword")
        Spacer(Modifier.height(12.dp))
        GlassOnboardingSubtitle(stringResource(R.string.recoveryPasswordRestoreDescription))

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 112.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .border(
                    width = if (state.isTextErrorColor) 1.5.dp else 0.8.dp,
                    color = if (state.isTextErrorColor) Color(0xFFFF6B6B) else Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            if (state.recoveryPhrase.isEmpty()) {
                Text(
                    text = stringResource(R.string.recoveryPasswordEnter),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.42f),
                )
            }
            BasicTextField(
                value = state.recoveryPhrase,
                onValueChange = onChange,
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
                    focusManager.clearFocus()
                    if (state.recoveryPhrase.isNotBlank()) onContinue()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .qaTag(R.string.AccessibilityId_recoveryPasswordEnter),
            )
        }

        if (!state.error.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = state.error,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFF8A8A),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Spacer(Modifier.height(24.dp))
        GlassOnboardingPillButton(
            label = stringResource(R.string.theContinue),
            onClick = {
                focusManager.clearFocus()
                onContinue()
            },
            primary = true,
            enabled = state.recoveryPhrase.isNotBlank(),
            modifier = Modifier.qaTag(R.string.AccessibilityId_theContinue),
        )
        Spacer(Modifier.height(18.dp))
    }
}
