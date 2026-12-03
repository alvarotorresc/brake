package com.alvarotc.brake

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Code that uses a protected API without its permission throws at runtime: guard the ones the app relies on. */
class ManifestPermissionsTest {
    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }

    @Test fun vibrateIsDeclaredBecauseFeedbackUsesTheVibrator() {
        assertTrue(sources.contains("Vibrator"))
        assertTrue(manifest.contains("android.permission.VIBRATE"))
    }
}
