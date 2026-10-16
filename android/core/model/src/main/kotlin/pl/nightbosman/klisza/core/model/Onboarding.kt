package pl.nightbosman.klisza.core.model

enum class OnboardingStep { WELCOME, MEDIA, ALL_FILES, MANAGE_MEDIA, LOCATION, MIUI, CLAIM_FOLDERS, READY }

data class MediaAccess(
    val images: Boolean = false,
    val videos: Boolean = false,
    val allFiles: Boolean = false,
    val manageMedia: Boolean = false,
    val location: Boolean = false,
    val miui: Boolean = false,
) {
    val canReadMedia: Boolean get() = images && videos

    fun satisfied(step: OnboardingStep, settings: AppSettings): Boolean = when (step) {
        OnboardingStep.MEDIA -> canReadMedia
        OnboardingStep.ALL_FILES -> allFiles
        OnboardingStep.MANAGE_MEDIA -> manageMedia
        OnboardingStep.LOCATION -> location
        OnboardingStep.MIUI -> !miui || (settings.miuiAutostartConfirmed &&
            settings.miuiBatteryConfirmed && settings.miuiPopupsConfirmed)
        OnboardingStep.WELCOME, OnboardingStep.CLAIM_FOLDERS, OnboardingStep.READY -> false
    }
}

object Onboarding {
    fun steps(miui: Boolean): List<OnboardingStep> = OnboardingStep.entries.filter {
        miui || it != OnboardingStep.MIUI
    }

    fun canSkip(step: OnboardingStep): Boolean = step in listOf(
        OnboardingStep.ALL_FILES, OnboardingStep.MANAGE_MEDIA, OnboardingStep.LOCATION, OnboardingStep.MIUI,
        OnboardingStep.CLAIM_FOLDERS,
    )

    fun next(step: OnboardingStep, access: MediaAccess, skip: Boolean = false): OnboardingStep {
        if (skip && !canSkip(step)) return step
        if (step == OnboardingStep.MEDIA && !access.canReadMedia) return step
        if (step == OnboardingStep.READY) return step
        val steps = steps(access.miui)
        return steps.getOrElse(steps.indexOf(step) + 1) { OnboardingStep.READY }
    }
}

sealed interface InitialIndexState {
    data object Idle : InitialIndexState
    data class Scanning(val processed: Int, val total: Int? = null) : InitialIndexState {
        init { require(processed >= 0 && (total == null || total >= processed)) }
    }
    data class Ready(val count: Int) : InitialIndexState {
        init { require(count >= 0) }
    }
    data object Failed : InitialIndexState
}
