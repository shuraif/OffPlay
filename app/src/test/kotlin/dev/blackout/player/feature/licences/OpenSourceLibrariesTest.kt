package dev.blackout.player.feature.licences

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenSourceLibrariesTest {
    @Test fun `the source link points at the project repository`() {
        assertEquals("https://github.com/shuraif/OffPlay", SOURCE_URL)
    }

    @Test fun `only NextLib is marked as requiring the app to be GPL`() {
        val forcing = OpenSourceLibraries.filter { it.forcesGpl }
        assertEquals(listOf("NextLib (nextlib-media3ext)"), forcing.map { it.name })
        assertEquals(LicenceKind.GPL_3, forcing.single().licence)
    }

    @Test fun `every library marked GPL is marked as requiring GPL, and the reverse`() {
        OpenSourceLibraries.forEach { assertEquals(it.name, it.licence == LicenceKind.GPL_3, it.forcesGpl) }
    }

    @Test fun `every link is an https address`() {
        (OpenSourceLibraries.map { it.url } + LicenceKind.entries.map { it.url } + SOURCE_URL).forEach {
            assertTrue(it, it.startsWith("https://") && !it.contains(' '))
        }
    }

    @Test fun `names are unique and every entry says what it is for`() {
        assertEquals(OpenSourceLibraries.size, OpenSourceLibraries.map { it.name }.toSet().size)
        OpenSourceLibraries.forEach { assertTrue(it.name, it.purpose.isNotBlank()) }
    }

    /** The GPL library the build actually depends on must be the one the screen flags. */
    @Test fun `the GPL library in the version catalog is the one the screen flags`() {
        val catalog = File("../gradle/libs.versions.toml").readText()
        assertTrue(catalog.contains("io.github.anilbeesetti:nextlib-media3ext"))
        assertTrue(OpenSourceLibraries.single { it.forcesGpl }.url.contains("anilbeesetti/nextlib"))
    }
}
