package pl.nightbosman.klisza.albums

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.media.ThumbnailLoader

internal class PrivateAlbumAccess(private val activity: Activity, private val scope: CoroutineScope) :
    DefaultLifecycleObserver {
    private val mutableSession = MutableStateFlow<ThumbnailLoader?>(null)
    val session = mutableSession.asStateFlow()
    val unlocked get() = session.value != null
    private val mutableError = MutableStateFlow<Int?>(null)
    val error = mutableError.asStateFlow()
    private var authentication: CancellationSignal? = null
    private var timeout: Job? = null
    private var backgroundSince: Long? = null
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { lock() }
    }

    override fun onCreate(owner: LifecycleOwner) {
        ContextCompat.registerReceiver(activity, screen, IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStart(owner: LifecycleOwner) {
        backgroundSince?.let { if (SystemClock.elapsedRealtime() - it >= PRIVATE_TIMEOUT_MS) lock() }
        backgroundSince = null
        timeout?.cancel()
    }

    override fun onStop(owner: LifecycleOwner) {
        if (!unlocked) return
        backgroundSince = SystemClock.elapsedRealtime()
        timeout = scope.launch {
            delay(PRIVATE_TIMEOUT_MS)
            lock()
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        lock()
        activity.unregisterReceiver(screen)
    }

    fun unlock() {
        if (unlocked || authentication != null) return
        val biometric = activity.getSystemService(BiometricManager::class.java)
        if (biometric.canAuthenticate(AUTHENTICATORS) != BiometricManager.BIOMETRIC_SUCCESS) {
            mutableError.value = R.string.private_auth_unavailable
            return
        }
        val signal = CancellationSignal()
        authentication = signal
        mutableError.value = null
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(R.string.private_unlock))
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        prompt.authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (authentication !== signal) return
                authentication = null
                if (activity.getSystemService(KeyguardManager::class.java).isDeviceLocked) return
                activity.setRecentsScreenshotEnabled(false)
                mutableSession.value = ThumbnailLoader(activity.applicationContext, disk = null)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (authentication !== signal) return
                authentication = null
                if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED) {
                    mutableError.value = R.string.private_auth_failed
                }
            }
        })
    }

    fun lock() {
        val pending = authentication
        authentication = null
        pending?.cancel()
        mutableSession.value?.clearMemory()
        mutableSession.value = null
        mutableError.value = null
        (activity.applicationContext as? KliszaApplication)?.clearPrivateCaches()
    }

    private companion object {
        const val AUTHENTICATORS = BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        const val PRIVATE_TIMEOUT_MS = 15_000L
    }
}
