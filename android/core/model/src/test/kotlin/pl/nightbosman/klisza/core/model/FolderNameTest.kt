package pl.nightbosman.klisza.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderNameTest {
    @Test fun acceptsPolishNamesAndReportsUnsafeOrReservedNames() {
        assertNull(folderNameError("Zdjęcia z Łodzi"))
        assertEquals(FolderNameError.EMPTY, folderNameError(" "))
        assertEquals(FolderNameError.INVALID_CHARACTERS, folderNameError("A/B"))
        assertEquals(FolderNameError.INVALID_ENDING, folderNameError("Album."))
        assertEquals(FolderNameError.INVALID_ENDING, folderNameError("Album "))
        for (name in listOf("con", "NUL.txt", "LPT²", "COM9.demo")) {
            assertEquals(FolderNameError.RESERVED, folderNameError(name))
        }
        assertEquals(FolderNameError.TOO_LONG, folderNameError("ą".repeat(128)))
    }

    @Test fun exposesTheVisibleNameOfADotFolderBeforeCreation() {
        assertEquals("Album", visibleFolderName("Album"))
        assertEquals("_.Album", visibleFolderName(".Album"))
        assertEquals(FolderNameError.INVALID_ENDING, folderNameError(visibleFolderName("..")))
    }
}
