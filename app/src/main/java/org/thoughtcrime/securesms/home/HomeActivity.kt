package org.thoughtcrime.securesms.home

import android.content.Context
import android.content.Intent
import android.os.Bundle
import dagger.hilt.android.AndroidEntryPoint
import org.session.libsession.network.snode.SnodeDirectory
import org.session.libsession.utilities.TextSecurePreferences
import org.thoughtcrime.securesms.ScreenLockActionBarActivity
import org.thoughtcrime.securesms.qa.QaLaunchConfig
import javax.inject.Inject

private const val NEW_ACCOUNT = "HomeActivity_NEW_ACCOUNT"
private const val FROM_ONBOARDING = "HomeActivity_FROM_ONBOARDING"

/**
 * Thin launcher redirect into Pollinate's MainActivity once ScreenLockActionBarActivity
 * confirms the user is registered, migrated, and unlocked.
 */
@AndroidEntryPoint
class HomeActivity : ScreenLockActionBarActivity() {

    @Inject lateinit var textSecurePreferences: TextSecurePreferences
    @Inject lateinit var snodeDirectory: SnodeDirectory

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        QaLaunchConfig.apply(intent, textSecurePreferences, snodeDirectory)
    }

    override fun onCreate(savedInstanceState: Bundle?, ready: Boolean) {
        super.onCreate(savedInstanceState, ready)
        if (isFinishing || loginStateRepository.peekLoginState() == null) return

        val target = Intent(this, com.music.bitchord.MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            intent?.let { src ->
                action = src.action
                data = src.data
                src.extras?.let { putExtras(it) }
            }
        }
        startActivity(target)
        finish()
    }

    companion object {
        fun createIntent(context: Context, isFromOnboarding: Boolean, isNewAccount: Boolean): Intent {
            return Intent(context, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra(NEW_ACCOUNT, isNewAccount)
                putExtra(FROM_ONBOARDING, isFromOnboarding)
            }
        }
    }
}

fun Context.startHomeActivity(isFromOnboarding: Boolean, isNewAccount: Boolean) {
    startActivity(HomeActivity.createIntent(this, isFromOnboarding, isNewAccount))
}
