package pl.nightbosman.klisza.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderNameTest {
    @Test fun fileRenamePreservesTheExactExtensionAndChecksTheFullName() {
        val file = FileNameParts.from("album.old.JPEG")
        assertEquals(FileNameParts("album.old", ".JPEG"), file)
        assertEquals("Nowa.nazwa.JPEG", file.renamed("Nowa.nazwa"))
        assertEquals("_.Nowa.JPEG", file.renamed(".Nowa"))
        assertNull(file.error("Nowa.nazwa"))
        assertEquals(FolderNameError.RESERVED, file.error("NUL.backup"))
        assertEquals(FolderNameError.TOO_LONG, file.error("a".repeat(252)))
        assertEquals(FileNameParts("film", ""), FileNameParts.from("film"))
        assertEquals(FileNameParts(".zdjęcie", ""), FileNameParts.from(".zdjęcie"))
    }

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
