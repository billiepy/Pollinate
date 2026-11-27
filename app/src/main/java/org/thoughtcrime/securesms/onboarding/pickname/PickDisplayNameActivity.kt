package org.thoughtcrime.securesms.onboarding.pickname

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.music.bitchord.data.settings.AppSettings
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.withCreationCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.session.libsession.utilities.TextSecurePreferences
import org.thoughtcrime.securesms.BaseActionBarActivity
import org.thoughtcrime.securesms.home.startHomeActivity
import org.thoughtcrime.securesms.onboarding.messagenotifications.startMessageNotificationsActivity
import org.thoughtcrime.securesms.ui.setComposeContent
import javax.inject.Inject

private const val EXTRA_LOAD_FAILED = "extra_load_failed"

@AndroidEntryPoint
class PickDisplayNameActivity : BaseActionBarActivity() {

    @Inject
    internal lateinit var prefs: TextSecurePreferences

    override val applyDefaultWindowInsets: Boolean
        get() = false

    private val viewModel: PickDisplayNameViewModel by viewModels(extrasProducer = {
        defaultViewModelCreationExtras.withCreationCallback<PickDisplayNameViewModel.Factory> {
            it.create(intent.getBooleanExtra(EXTRA_LOAD_FAILED, false))
        }
    })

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

        setComposeContent { DisplayNameScreen(viewModel) }

        // Predictive back-firendly
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!viewModel.onBackPressed()) {
                    finish()
                }
            }
        })

        lifecycleScope.launch(Dispatchers.Main) {
            viewModel.events.collect {
                when (it) {
                    is Event.CreateAccount -> {
                        AppSettings.setDisplayName(it.profileName)
                        AppSettings.setOnboardingComplete()
                        startMessageNotificationsActivity(it.profileName)
                    }
                    Event.LoadAccountComplete -> {
                        val chosen = viewModel.states.value.displayName.trim()
                        if (chosen.isNotEmpty()) {
                            AppSettings.setDisplayName(chosen)
                        }
                        AppSettings.setOnboardingComplete()
                        startHomeActivity(isNewAccount = false, isFromOnboarding = true)
                    }
                }
            }
        }
    }

    @Composable
    private fun DisplayNameScreen(viewModel: PickDisplayNameViewModel) {
        PickDisplayName(
            viewModel.states.collectAsState().value,
            viewModel::onChange,
            viewModel::onContinue,
            viewModel::dismissDialog,
            quit = { viewModel.dismissDialog(); finish() }
        )
    }
}

fun Context.startPickDisplayNameActivity(loadFailed: Boolean = false, flags: Int = 0) {
    Intent(this, PickDisplayNameActivity::class.java)
        .apply { putExtra(EXTRA_LOAD_FAILED, loadFailed) }
        .also { it.flags = flags }
        .also(::startActivity)
}
