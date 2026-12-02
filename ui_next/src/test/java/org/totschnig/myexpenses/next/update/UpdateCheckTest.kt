package org.totschnig.myexpenses.next.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckTest {

    private fun release(version: String) = Release(version, "https://example.org/$version")

    @Test
    fun computesTheVersionCodeLikeTheBuild() {
        // the examples of versionCodeOf in the root build.gradle
        assertEquals(10032, versionCodeOf("0.1.0-beta.2"))
        assertEquals(10061, versionCodeOf("0.1.0-rc.1"))
        assertEquals(10099, versionCodeOf("0.1.0"))
        assertEquals(1020399, versionCodeOf("1.2.3"))
        assertNull(versionCodeOf("r889"))
    }

    @Test
    fun offersTheNewestReleaseIfItIsNewer() {
        val releases = listOf(release("0.2.0-beta.1"), release("0.3.0"), release("nightly"))
        assertEquals(release("0.3.0"), newerRelease(releases, versionCodeOf("0.2.0")!!))
    }

    @Test
    fun offersNothingIfTheInstalledVersionIsTheNewest() {
        val releases = listOf(release("0.2.0"), release("0.3.0-rc.1"))
        assertNull(newerRelease(releases, versionCodeOf("0.3.0")!!))
        assertNull(newerRelease(emptyList(), versionCodeOf("0.3.0")!!))
    }
}
