package io.github.davidbouyssel.gratitude.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.fragment.app.FragmentActivity
import io.github.davidbouyssel.gratitude.R

/** Locked at each start of the app, then again after some time in the background. */
class AppLock(private val elapsed: () -> Long = SystemClock::elapsedRealtime) {
    var locked by mutableStateOf(true)
        private set
    private var backgroundSince: Long? = null

    fun unlock() {
        locked = false
    }

    fun onBackground() {
        backgroundSince = elapsed()
    }

    fun onForeground() {
        val since = backgroundSince ?: return
        backgroundSince = null
        if (elapsed() - since >= GRACE_MILLIS) locked = true
    }

    companion object {
        /** Long enough to choose an export file or answer a message. */
        const val GRACE_MILLIS = 60_000L
    }
}

interface Authenticator {
    /** False when the phone itself has no fingerprint, face or code. */
    fun isAvailable(): Boolean

    /** Asks the user to prove who they are. Nothing is called when they give up. */
    fun authenticate(activity: Activity, onSuccess: () -> Unit)
}

/** Fingerprint, face or phone code, checked by Android: the app never sees any of them. */
class PhoneAuthenticator(private val context: Context) : Authenticator {
    override fun isAvailable(): Boolean = checkNotNull(context.getSystemService<KeyguardManager>()).isDeviceSecure

    override fun authenticate(activity: Activity, onSuccess: () -> Unit) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        }
        val prompt = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_prompt))
            // The only combination with the phone code that also works on Android 10.
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        BiometricPrompt(activity as FragmentActivity, ContextCompat.getMainExecutor(activity), callback).authenticate(prompt)
    }
}
