package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class FolderPolicyTest {
    @Test fun systemListIsExactAndProtectedBeforeOwnership() {
        FolderPolicy.systemPaths.forEach { assertEquals(FolderClass.SYSTEM, FolderPolicy.classify("$it/", FolderClass.OWN)) }
        assertEquals(FolderClass.UNKNOWN, FolderPolicy.classify("Movies/Holidays"))
        assertEquals(FolderClass.UNKNOWN, FolderPolicy.classify("Pictures/Screenshots-copy"))
    }

    @Test fun appPathsUseWholeSegmentsAndRetainProtection() {
        listOf("Android/media/com.example.game", "Android/media/com.example.game/Textures",
            "Pictures/Instagram", "Pictures/Messenger/Sub", "Pictures/Twitter").forEach {
            assertEquals(FolderClass.APP, FolderPolicy.classify(it, FolderClass.OWN))
        }
        listOf("Android/media", "Android/mediator/app", "Pictures/Instagram-copy").forEach {
            assertEquals(FolderClass.UNKNOWN, FolderPolicy.classify(it))
        }
    }

    @Test fun letterCaseDoesNotChangeTheClass() {
        listOf("pictures/screenshots/", "dcim/Camera", "DOWNLOAD").forEach {
            assertEquals(FolderClass.SYSTEM, FolderPolicy.classify(it, FolderClass.OWN))
        }
        listOf("android/Media/com.example.game", "pictures/instagram/Sub").forEach {
            assertEquals(FolderClass.APP, FolderPolicy.classify(it, FolderClass.OWN))
        }
        assertEquals(FolderClass.UNKNOWN, FolderPolicy.classify("pictures/Gallery/Demo"))
    }

    @Test fun majorityCountsUnknownOwnersAndExcludesNeutralPackages() {
        fun classify(owners: Map<String?, Int>) = FolderPolicy.classify("Pictures/Game", owners = owners)
        assertEquals(FolderClass.APP, classify(mapOf("com.example.game" to 3, null to 2)))
        assertEquals(FolderClass.UNKNOWN, classify(mapOf("com.example.game" to 2, null to 2)))
        assertEquals(FolderClass.UNKNOWN, classify(mapOf("com.a" to 2, "com.b" to 2, null to 1)))
        FolderPolicy.neutralPackages.forEach { assertEquals(FolderClass.UNKNOWN, classify(mapOf(it to 10))) }
        assertEquals(FolderClass.UNKNOWN, classify(mapOf(null to 10)))
        assertEquals(FolderClass.OWN, FolderPolicy.classify("Pictures/Game", FolderClass.OWN, mapOf("com.game" to 9)))
    }

    @Test fun permissionsMatchAllFourClasses() {
        assertEquals(FolderOperations(false, false, true, false, true), FolderPolicy.operations(FolderClass.SYSTEM))
        assertEquals(FolderOperations(false, false, true, true, false), FolderPolicy.operations(FolderClass.APP))
        assertEquals(FolderOperations(true, true, false, false, true), FolderPolicy.operations(FolderClass.OWN))
        assertEquals(FolderOperations(false, false, false, true, true), FolderPolicy.operations(FolderClass.UNKNOWN))
    }

    @Test fun relativePathsRejectTraversal() {
        assertEquals("Pictures/Demo/", FolderPolicy.normalize("/Pictures//Demo/"))
        listOf("../Pictures", "Pictures/../Demo", "Pictures\\Demo").forEach {
            try { FolderPolicy.normalize(it); fail(it) } catch (_: IllegalArgumentException) { }
        }
    }
}
