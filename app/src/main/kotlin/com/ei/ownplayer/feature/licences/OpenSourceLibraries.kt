package com.ei.ownplayer.feature.licences

import androidx.compose.runtime.Immutable

/** Where OwnPlay's own source lives. GPL-3.0 requires it to be available to anyone who gets a build. */
const val SOURCE_URL = "https://github.com/shuraif/OffPlay"

/** The licences the libraries below use, with the full text link for each. */
enum class LicenceKind(val displayName: String, val url: String) {
    APACHE_2("Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
    GPL_3("GNU General Public License v3.0", "https://www.gnu.org/licenses/gpl-3.0.html"),
    /** Google's Play libraries are closed source, under the Android SDK terms. */
    PROPRIETARY("Proprietary (Android SDK Terms of Service)", "https://developer.android.com/studio/terms"),
}

/**
 * One library that ships inside the app. [name] covers a family where that is clearer (AndroidX is about 135 separate
 * artifacts); [url] is the project's home page. [forcesGpl] marks a library whose licence requires the whole app to be
 * open source under GPL-3.0.
 */
@Immutable
data class OpenSourceLibrary(
    val name: String,
    val purpose: String,
    val licence: LicenceKind,
    val url: String,
    val forcesGpl: Boolean = false,
)

/**
 * The libraries in the release build, from the resolved `releaseRuntimeClasspath` of 2026-12-16 (193 artifacts, grouped
 * by publisher) with their licences read from each library's published POM. Build plugins and test libraries are not
 * listed because they are not in the app. A few small libraries (JSR-305, Guava's `failureaccess`, `javax.inject`,
 * JetBrains annotations, JSpecify) publish no licence in their POM; they are covered by their publishers' entries below,
 * and their individual licences have not been confirmed from source. Refresh this list when a dependency is added.
 */
val OpenSourceLibraries: List<OpenSourceLibrary> = listOf(
    OpenSourceLibrary(
        name = "NextLib (nextlib-media3ext)",
        purpose = "FFmpeg software video and audio decoders, with the FFmpeg native libraries it bundles",
        licence = LicenceKind.GPL_3,
        url = "https://github.com/anilbeesetti/nextlib",
        forcesGpl = true,
    ),
    OpenSourceLibrary("Google Play In-App Review", "Asks Google Play to show its rating dialog (Play installs only); closed source", LicenceKind.PROPRIETARY, "https://developer.android.com/guide/playcore/in-app-review"),
    OpenSourceLibrary("AndroidX Media3", "ExoPlayer playback engine and media session", LicenceKind.APACHE_2, "https://github.com/androidx/media"),
    OpenSourceLibrary("Jetpack Compose and Material 3", "User interface, icons and navigation", LicenceKind.APACHE_2, "https://developer.android.com/jetpack/compose"),
    OpenSourceLibrary("AndroidX libraries", "Core, Lifecycle, Navigation, Activity, Room and DataStore", LicenceKind.APACHE_2, "https://developer.android.com/jetpack/androidx"),
    OpenSourceLibrary("Hilt and Dagger", "Dependency injection", LicenceKind.APACHE_2, "https://github.com/google/dagger"),
    OpenSourceLibrary("Coil", "Video thumbnails", LicenceKind.APACHE_2, "https://github.com/coil-kt/coil"),
    OpenSourceLibrary("Kotlin and kotlinx", "Kotlin standard library, coroutines and serialization", LicenceKind.APACHE_2, "https://github.com/JetBrains/kotlin"),
    OpenSourceLibrary("Guava", "Collections and futures used by Media3", LicenceKind.APACHE_2, "https://github.com/google/guava"),
    OpenSourceLibrary("Okio", "File and stream access used by Coil", LicenceKind.APACHE_2, "https://github.com/square/okio"),
    OpenSourceLibrary("Accompanist drawable painter", "Drawing helper used by Coil", LicenceKind.APACHE_2, "https://github.com/google/accompanist"),
)
