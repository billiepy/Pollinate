package org.thoughtcrime.securesms.onboarding.loading

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.session.libsession.utilities.TextSecurePreferences
import org.thoughtcrime.securesms.BaseActionBarActivity
import org.thoughtcrime.securesms.dependencies.ConfigFactory
import org.thoughtcrime.securesms.home.startHomeActivity
import org.thoughtcrime.securesms.onboarding.pickname.startPickDisplayNameActivity
import org.thoughtcrime.securesms.ui.setComposeContent
import javax.inject.Inject

@AndroidEntryPoint
class LoadingActivity: BaseActionBarActivity() {

    @Inject
    internal lateinit var configFactory: ConfigFactory

    @Inject
    internal lateinit var prefs: TextSecurePreferences

    override val applyDefaultWindowInsets: Boolean
        get() = false

    private val viewModel: LoadingViewModel by viewModels()

    private fun register(loadFailed: Boolean) {
        when {
            loadFailed -> startPickDisplayNameActivity(loadFailed = true)
            else -> startHomeActivity(isNewAccount = false, isFromOnboarding = true)
        }

        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        supportActionBar?.hide()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setComposeContent {
            val progress by viewModel.progress.collectAsState()
            LoadingScreen(progress)
        }

        lifecycleScope.launch {
            viewModel.events.collect {
                when (it) {
                    Event.TIMEOUT -> register(loadFailed = true)
                    Event.SUCCESS -> register(loadFailed = false)
                }
            }
        }
    }
}
