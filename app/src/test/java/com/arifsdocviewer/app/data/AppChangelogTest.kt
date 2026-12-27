package com.arifsdocviewer.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppChangelogTest {

    @Test
    fun shouldShowOnLaunch_returnsTrueForFreshInstallAndUpgrades() {
        assertTrue(AppChangelog.shouldShowOnLaunch(lastSeenVersionCode = 0, currentVersionCode = 33))
        assertTrue(AppChangelog.shouldShowOnLaunch(lastSeenVersionCode = 32, currentVersionCode = 33))
    }

    @Test
    fun shouldShowOnLaunch_returnsFalseOnceCurrentVersionSeen() {
        assertFalse(AppChangelog.shouldShowOnLaunch(lastSeenVersionCode = 33, currentVersionCode = 33))
        assertFalse(AppChangelog.shouldShowOnLaunch(lastSeenVersionCode = 34, currentVersionCode = 33))
    }

    @Test
    fun currentRelease_hasValidMetadataAndEntries() {
        val release = AppChangelog.currentRelease
        assertTrue(release.versionCode == AppChangelog.CURRENT_VERSION_CODE)
        assertTrue(release.versionName == AppChangelog.CURRENT_VERSION_NAME)
        assertTrue(release.items.isNotEmpty())
        assertTrue(release.items.all { it.title.isNotBlank() && it.detail.isNotBlank() })
    }

    @Test
    fun allReleases_areOrderedNewestFirstAndNonEmpty() {
        val releases = AppChangelog.allReleases
        assertTrue(releases.size >= 4)
        assertTrue(releases.first() == AppChangelog.currentRelease)
        for (i in 0 until releases.lastIndex) {
            assertTrue(releases[i].versionCode > releases[i + 1].versionCode)
        }
        assertTrue(releases.all { r -> r.items.isNotEmpty() && r.items.all { it.title.isNotBlank() && it.detail.isNotBlank() } })
    }
}
