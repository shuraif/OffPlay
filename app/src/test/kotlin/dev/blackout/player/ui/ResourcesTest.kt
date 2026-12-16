package dev.blackout.player.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards resource files the Material You work depends on. They are plain XML, so no Android runtime is needed. */
class ResourcesTest {
    private fun res(path: String) = File("src/main/$path").also { assertTrue("missing $path", it.exists()) }.readText()

    @Test fun `predictive back is switched on in the manifest`() {
        assertTrue(res("AndroidManifest.xml").contains("android:enableOnBackInvokedCallback=\"true\""))
    }

    @Test fun `the launcher icon has a dedicated one colour monochrome layer`() {
        val icon = res("res/mipmap-anydpi/ic_launcher.xml")
        assertTrue(icon.contains("<monochrome android:drawable=\"@drawable/ic_launcher_monochrome\""))
        val colours = Regex("#[0-9A-Fa-f]{8}|#[0-9A-Fa-f]{6}").findAll(res("res/drawable/ic_launcher_monochrome.xml"))
            .map { it.value.uppercase() }.toSet()
        // Opaque black (the shape) and fully transparent (the empty fill) are the only colours; the system tints the shape.
        assertEquals(setOf("#FF000000", "#00000000"), colours)
    }

    @Test fun `the coloured launcher foreground is untouched`() {
        assertTrue(res("res/drawable/ic_launcher_foreground.xml").contains("#3D9BFF"))
    }
}
