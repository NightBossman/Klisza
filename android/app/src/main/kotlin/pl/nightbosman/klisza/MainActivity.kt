package pl.nightbosman.klisza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import pl.nightbosman.klisza.core.designsystem.KliszaTheme
import pl.nightbosman.klisza.core.model.OnboardingStep
import pl.nightbosman.klisza.onboarding.*

class MainActivity : ComponentActivity() {
    private val access by lazy { AndroidPermissionAccess(this) }
    private val onboarding by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                @Suppress("UNCHECKED_CAST")
                return OnboardingViewModel((application as KliszaApplication).settings, access,
                    extras.createSavedStateHandle()) as T
            }
        })[OnboardingViewModel::class.java]
    }
    private val runtimePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onboarding.runtimeResult()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        window.attributes = window.attributes.apply { preferredRefreshRate = 120f }
        BenchmarkMediaSetup.prepare(this)
        setContent {
            KliszaTheme {
                KliszaApp(onboarding, ::grantAccess)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        onboarding.refreshAccess()
    }

    private fun grantAccess(step: OnboardingStep) {
        when (step) {
            OnboardingStep.MEDIA, OnboardingStep.LOCATION -> {
                val missing = access.missingRuntimePermissions(step)
                if (missing.isEmpty()) onboarding.refreshAccess() else runtimePermissions.launch(missing)
            }
            OnboardingStep.ALL_FILES -> onboarding.open(AccessTarget.ALL_FILES)
            OnboardingStep.MANAGE_MEDIA -> onboarding.open(AccessTarget.MANAGE_MEDIA)
            else -> Unit
        }
    }
}
