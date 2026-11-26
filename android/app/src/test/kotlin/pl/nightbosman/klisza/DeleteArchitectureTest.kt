package pl.nightbosman.klisza

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteArchitectureTest {
    @Test fun mediaDeletionApisBelongToDeleteCoordinator() {
        val android = generateSequence(File(".").canonicalFile) { it.parentFile }
            .first { it.resolve("settings.gradle.kts").isFile && it.resolve("core/files/src/main").isDirectory }
        val modules = listOf(android.resolve("app")) + android.resolve("core").listFiles().orEmpty()
        val sources = modules.flatMap { module ->
            module.resolve("src").listFiles().orEmpty().filterNot { it.name.contains("test", ignoreCase = true) }
                .flatMap { sourceSet -> sourceSet.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java") }.toList() }
        }
        check(sources.any { it.relativeTo(android).invariantSeparatorsPath == coordinator })
        val violations = sources.flatMap { source ->
            val path = source.relativeTo(android).invariantSeparatorsPath
            if (path == coordinator) return@flatMap emptyList()
            val code = source.readText()
            deletion.findAll(code).mapNotNull { match ->
                val index = match.range.first
                val lineStart = code.lastIndexOf('\n', index - 1) + 1
                val lineEnd = code.indexOf('\n', index).takeIf { it >= 0 } ?: code.length
                val line = code.substring(lineStart, lineEnd).trim()
                val type = match.groups[1]?.value ?: match.value.trim()
                val exempt = scratchOperations[path].orEmpty().any { (api, statements) -> api == type && line in statements }
                if (exempt) null else "$path:${code.take(index).count { it == '\n' } + 1} ($type)"
            }.toList()
        }
        assertTrue("Route media deletion through DeleteCoordinator:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    private companion object {
        const val files = "core/files/src/main/kotlin/pl/nightbosman/klisza/core/files/"
        const val coordinator = "${files}DeleteCoordinator.kt"
        const val names = "delete|deleteIfExists|deleteRecursively|deleteFile|deleteDirectory|unlink|rmdir|" +
            "createTrashRequest|createDeleteRequest|deleteDocument|newDelete|newDeleteBuilder"
        val deletion = Regex("\\b($names)\\s*\\(|::\\s*(?:$names)\\b|\\bOs\\s*(?:\\.|::)\\s*remove\\b|" +
            "(?m)^[ \\t]*import[ \\t]+[^\\n]*\\.(?:$names|Os\\.remove)\\b")

        // These exact calls clear application journals, derived images, or synthetic fixtures.
        val scratchOperations = mapOf(
            "${files}AlbumMoveJournal.kt" to mapOf("delete" to setOf("fun clear() = file.delete()")),
            "${files}PrivateAlbum.kt" to mapOf("delete" to setOf("imports.delete()", "exports.delete()")),
            "${files}WatermarkExporter.kt" to mapOf("delete" to setOf("file.delete()")),
            "core/media/src/main/kotlin/pl/nightbosman/klisza/core/media/ThumbnailDiskCache.kt" to mapOf(
                "delete" to setOf("} finally { temporary.delete() }", "} else file.delete()",
                    "if (entry(key).delete() || !entry(key).exists()) bytes -= entries.remove(key) ?: 0",
                    "if (entry(key).delete() || !entry(key).exists()) { bytes -= length; oldest.remove() }")),
            "app/src/synthetic/kotlin/pl/nightbosman/klisza/ThumbnailCalibration.kt" to mapOf(
                "deleteRecursively" to setOf("cache.deleteRecursively()", "} finally { root.deleteRecursively() }")),
        )
    }
}
