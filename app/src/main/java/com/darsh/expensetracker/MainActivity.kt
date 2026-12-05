package com.darsh.expensetracker

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.ExpenseTrackerTheme
import com.darsh.expensetracker.feature.transactions.work.RecurringNotifier
import com.darsh.expensetracker.reminders.ReminderNotifier
import com.darsh.expensetracker.ui.AppShell
import com.darsh.expensetracker.ui.LockedScreen
import dagger.hilt.android.AndroidEntryPoint

/**
 * The app's only activity. It shows the lock screen until the fingerprint (or phone PIN)
 * is accepted, then the app shell (spec 1.8).
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Hide the app's preview in the recent apps list, so balances never show there.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)

        handleNotification(intent)

        setContent {
            ExpenseTrackerTheme {
                val locked by viewModel.locked.collectAsStateWithLifecycle()
                if (locked) {
                    LockedScreen(onUnlockClick = { authenticate(onSuccess = viewModel::onUnlocked) })
                } else {
                    AppShell(
                        viewModel = viewModel,
                        deviceSecure = isDeviceSecure(),
                        confirmIdentity = { onSuccess -> authenticate(onSuccess) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotification(intent)
    }

    /** A tapped "Remind me" notification opens its entry, filled in, once the app is unlocked (spec 2.7). */
    private fun handleNotification(intent: Intent?) {
        // A reminder (spec 4.1) opens the screen it is about.
        intent?.getStringExtra(ReminderNotifier.EXTRA_ROUTE)?.let {
            viewModel.openRoute(it)
            intent.removeExtra(ReminderNotifier.EXTRA_ROUTE)
            return
        }
        val ruleId = intent?.getStringExtra(RecurringNotifier.EXTRA_RULE) ?: return
        val date = intent.getStringExtra(RecurringNotifier.EXTRA_DATE) ?: return
        viewModel.openRecurring(ruleId, date)
        intent.removeExtra(RecurringNotifier.EXTRA_RULE)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppStart(deviceSecure = isDeviceSecure())
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppStop()
    }

    private fun isDeviceSecure(): Boolean =
        BiometricManager.from(this).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    /** Shows the system fingerprint prompt, which also offers the phone's PIN, pattern or password. */
    private fun authenticate(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.lock_prompt_title))
            .setSubtitle(getString(R.string.lock_prompt_subtitle))
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }

    private companion object {
        const val AUTHENTICATORS = BIOMETRIC_STRONG or DEVICE_CREDENTIAL
    }
}
