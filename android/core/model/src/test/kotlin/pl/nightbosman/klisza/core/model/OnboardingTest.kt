package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class OnboardingTest {
    @Test fun mediaRequiresBothPermissionsAndCannotBeSkipped() {
        listOf(MediaAccess(), MediaAccess(images = true), MediaAccess(videos = true)).forEach {
            assertEquals(OnboardingStep.MEDIA, Onboarding.next(OnboardingStep.MEDIA, it))
            assertEquals(OnboardingStep.MEDIA, Onboarding.next(OnboardingStep.MEDIA, it, skip = true))
        }
        assertEquals(OnboardingStep.ALL_FILES, Onboarding.next(OnboardingStep.MEDIA, MediaAccess(true, true)))
    }

    @Test fun optionalStepsCanBeSkippedAndMiuiIsConditional() {
        val access = MediaAccess(images = true, videos = true, miui = true)
        val visited = generateSequence(OnboardingStep.WELCOME) {
            Onboarding.next(it, access, skip = Onboarding.canSkip(it)).takeUnless { next -> next == it }
        }.toList()
        assertEquals(OnboardingStep.entries, visited)
        assertEquals(OnboardingStep.CLAIM_FOLDERS, Onboarding.next(OnboardingStep.LOCATION, access.copy(miui = false)))
        assertEquals(OnboardingStep.READY, Onboarding.next(OnboardingStep.CLAIM_FOLDERS, access, skip = true))
        assertFalse(Onboarding.steps(false).contains(OnboardingStep.MIUI))
    }

    @Test fun completionUsesCurrentAccessAndExplicitMiuiConfirmation() {
        val granted = MediaAccess(true, true, true, true, true, true)
        val settings = AppSettings(miuiAutostartConfirmed = true, miuiBatteryConfirmed = true, miuiPopupsConfirmed = true)
        Onboarding.steps(true).filter { it !in setOf(OnboardingStep.WELCOME, OnboardingStep.READY, OnboardingStep.CLAIM_FOLDERS) }.forEach {
            assertTrue(granted.satisfied(it, settings))
        }
        assertFalse(granted.copy(videos = false).satisfied(OnboardingStep.MEDIA, settings))
        assertFalse(granted.satisfied(OnboardingStep.MIUI, settings.copy(miuiBatteryConfirmed = false)))
    }
}
