package app.tigerduck.liveupdates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun `the version is the one gradle properties sets`() {
        assertEquals(System.getProperty("liveupdates.version"), LiveUpdates.VERSION)
    }

    @Test
    fun `the version is semver`() {
        assertTrue(LiveUpdates.VERSION, Regex("""\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?""").matches(LiveUpdates.VERSION))
    }
}
