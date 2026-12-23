package com.nongyu.appplus.update.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class UpdateCacheCleanupTest {

    @Test
    fun `staleFileNames keeps only target version apk and patch files`() {
        val existing = listOf(
            "98.apk",
            "99.apk",
            "99.apk.part",
            "100.from99.patch",
            "100.from99.patch.part",
            "101.apk",
            "101.apk.part",
            "101.from100.patch",
            "101.from100.patch.part",
            "101.patched.tmp",
            "101.from99.patch",
        )
        val stale = UpdateCacheCleanup.staleFileNames(
            fileNames = existing,
            targetVersionCode = 101L,
            patchFromVersionCode = 100L,
        )
        assertEquals(
            listOf(
                "98.apk",
                "99.apk",
                "99.apk.part",
                "100.from99.patch",
                "100.from99.patch.part",
                "101.patched.tmp",
                "101.from99.patch",
            ),
            stale,
        )
    }

    @Test
    fun `deleteStaleFiles removes old files and preserves target resume part`() {
        val tmp = Files.createTempDirectory("update-cleanup-test").toFile()
        try {
            val oldApk = File(tmp, "100.apk").apply { writeBytes(ByteArray(128)) }
            val oldPart = File(tmp, "99.apk.part").apply { writeBytes(ByteArray(64)) }
            val keepPart = File(tmp, "101.apk.part").apply { writeBytes(ByteArray(32)) }
            val keepPatch = File(tmp, "101.from100.patch").apply { writeBytes(ByteArray(16)) }

            val (count, freed) = UpdateCacheCleanup.deleteStaleFiles(
                dir = tmp,
                targetVersionCode = 101L,
                patchFromVersionCode = 100L,
            )

            assertEquals(2, count)
            assertEquals(192L, freed)
            assertFalse(oldApk.exists())
            assertFalse(oldPart.exists())
            assertTrue(keepPart.exists())
            assertTrue(keepPatch.exists())
        } finally {
            tmp.deleteRecursively()
        }
    }
}
