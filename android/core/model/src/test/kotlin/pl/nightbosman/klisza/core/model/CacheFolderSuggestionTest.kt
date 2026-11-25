package pl.nightbosman.klisza.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheFolderSuggestionTest {
    private val textures = listOf(CacheFolderSample("00000000000000a1.png", 512, 512, 8412, true),
        CacheFolderSample("00000000000000a2.png", 1024, 1024, 12_144, true))

    @Test fun gameCacheUsesMultipleSignalsWithoutAnInstalledGame() {
        assertTrue(CacheFolderSuggestion.matches("Android/media/pl.klisza.demo.game/cache/", false, textures.size, textures))
    }

    @Test fun mediaRootsRequireAGameOwnerEvenWhenAllFileSignalsMatch() {
        assertFalse(CacheFolderSuggestion.matches("Pictures/Icons/", false, 24, textures))
        assertTrue(CacheFolderSuggestion.matches("Pictures/Icons/", true, 24, textures))
    }

    @Test fun locationAloneCannotFlagAFolder() {
        val photo = CacheFolderSample("IMG_20261003_091011.jpg", 960, 640, 170_000, false)
        assertFalse(CacheFolderSuggestion.matches("DCIM/Camera/", false, 1, listOf(photo)))
        assertFalse(CacheFolderSuggestion.matches("ExternalCamera/", false, 1, listOf(photo)))
    }
}
