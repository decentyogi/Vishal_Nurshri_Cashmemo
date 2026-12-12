package com.vishalnursery.cashmemo.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ManifestAndXmlSecurityTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File {
        return listOf(File(relativeFromApp), File(relativeFromRoot)).first {
            it.exists()
        }
    }

    @Test
    fun backupRulesExcludeCentralSyncIdentityAndLocalArtifacts() {
        val backupXml = resolveRepoFile(
            "src/main/res/xml/backup_rules.xml",
            "app/src/main/res/xml/backup_rules.xml"
        ).readText(Charsets.UTF_8)
        val extractionXml = resolveRepoFile(
            "src/main/res/xml/data_extraction_rules.xml",
            "app/src/main/res/xml/data_extraction_rules.xml"
        ).readText(Charsets.UTF_8)

        val requiredExclusions = listOf(
            "custom_fonts",
            "fonts",
            "drafts",
            "datastore/vishal_appearance_prefs.preferences_pb",
            "datastore/vishal_updater_prefs.preferences_pb",
            "datastore/vishal_central_sync_prefs.preferences_pb"
        )
        requiredExclusions.forEach { path ->
            assertTrue("Missing exclusion '$path' in backup_rules.xml", backupXml.contains(path))
            val countInExtraction = extractionXml.split(path).size - 1
            assertTrue(
                "Expected '$path' in both cloud-backup and device-transfer of data_extraction_rules.xml",
                countInExtraction >= 2
            )
        }
    }

    @Test
    fun filePathsXmlDoesNotExposeWholeCacheRoot() {
        val filePathsXml = resolveRepoFile(
            "src/main/res/xml/file_paths.xml",
            "app/src/main/res/xml/file_paths.xml"
        ).readText(Charsets.UTF_8)

        assertFalse("Wildcard cache-path path=\".\" must not be exposed", filePathsXml.contains("path=\".\""))
        assertTrue(filePathsXml.contains("path=\"scans/\""))
        assertTrue(filePathsXml.contains("path=\"customer_photos/\""))
        assertTrue(filePathsXml.contains("path=\"updates/\""))
        assertTrue(filePathsXml.contains("path=\"exports/\""))
        assertTrue(filePathsXml.contains("path=\"backups/\""))
    }

    @Test
    fun releaseWorkflowAndProguardRulesContainRequiredHardening() {
        val releaseWorkflow = resolveRepoFile(
            "../.github/workflows/build-apk.yml",
            ".github/workflows/build-apk.yml"
        ).readText(Charsets.UTF_8)

        assertTrue(releaseWorkflow.contains("concurrency:"))
        assertTrue(releaseWorkflow.contains("cancel-in-progress: false"))
        val testIdx = releaseWorkflow.indexOf(":app:testDebugUnitTest")
        val releaseIdx = releaseWorkflow.indexOf("assembleRelease")
        assertTrue("Release workflow must run unit tests", testIdx >= 0)
        assertTrue("Unit tests must run before assembleRelease", testIdx < releaseIdx)

        val proguard = resolveRepoFile(
            "proguard-rules.pro",
            "app/proguard-rules.pro"
        ).readText(Charsets.UTF_8)
        assertTrue(proguard.contains("com.vishalnursery.cashmemo.domain.util.AiTextParser"))
    }
}
