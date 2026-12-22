# CLAUDE.md — OwnPlay (Offline-First, Ad-Free, MX-Player-Style Video Player)

> This file is the single source of truth for architecture, conventions, and build order.
> Read it fully before writing code. When a request conflicts with this file, stop and ask.
> Version pins below were chosen at authoring time. Run a dependency check before Milestone 1
> and bump patch/minor versions only; never change the pinned Media3 / NextLib FFmpeg pair
> (they must stay in lockstep: Media3 `1.9.0` ↔ NextLib `1.9.0-0.10.0`).

---

## 1. Project Overview & Architecture

**OwnPlay** is a native Android video player for local files. It reproduces the
workflow and gesture feel of classic MX Player with three hard product rules:

1. **Offline-first.** No `INTERNET` permission. No analytics, crash SDKs, ads, or telemetry.
2. **100% ad-free.** No ad SDKs, no promo banners, no upsell screens. Ever.
3. **True AMOLED black.** `#000000` backgrounds, no tinted Material 3 surfaces.

### 1.1 Architecture: Single-Activity MVVM + Unidirectional Data Flow (UDF)

```
┌──────────────────────────── MainActivity (only Activity) ────────────────────────────┐
│  Compose NavHost:  Folders ─▶ FolderVideos ─▶ Player      Search      Settings       │
└───────────────┬──────────────────────────────────────────────────────────────────────┘
                │ collectAsStateWithLifecycle()                 ▲ onAction(UiAction)
                ▼                                               │
        ┌───────────────┐   StateFlow<UiState>         ┌──────────────────┐
        │   Composable  │◀─────────────────────────────│    ViewModel     │
        │   (stateless) │──────────────────────────────▶│ reduce(action)  │
        └───────────────┘   UiAction / one-shot Effect  └────────┬─────────┘
                                                                 │ suspend / Flow
                                      ┌──────────────────────────┴───────────────┐
                                      │  Domain: UseCases (pure Kotlin)          │
                                      └──────────────┬───────────────────────────┘
                     ┌───────────────────────────────┼────────────────────────────┐
                     ▼                               ▼                            ▼
          MediaStoreDataSource             Room (progress, history)      DataStore (settings)
```

**UDF rules (mandatory):**
- Each screen has exactly one `UiState` (immutable `data class`), one `UiAction` (sealed interface),
  and optionally one `UiEffect` (sealed interface, delivered via `Channel` → `receiveAsFlow()`).
- Composables are **stateless** w.r.t. business state: they receive `state` + `onAction`.
  Ephemeral UI state (e.g. "is the sort sheet open") may use `rememberSaveable`.
- ViewModels never hold `Context`, `Activity`, `View`, or Compose types.
- State is exposed as `StateFlow` built with `stateIn(viewModelScope, WhileSubscribed(5_000), initial)`.
- Repositories return `Flow`/`suspend`; no callbacks leaking into UI.

### 1.2 Playback Ownership

- A single `ExoPlayer` instance lives inside `PlaybackService : MediaSessionService`.
- The UI talks to it through a `MediaController` (wrapped by `PlayerConnection`) plus
  **custom `SessionCommand`s** for things the standard `Player` API lacks:
  `SET_AUDIO_BOOST`, `SET_DECODER_MODE`, `SET_SUBTITLE_DELAY`, `SET_BACKGROUND_PLAY`.
- `LoudnessEnhancer` and the `DefaultRenderersFactory` live in the service (they need the
  player's `audioSessionId` and are rebuilt on decoder-mode change).
- The player screen's `PlayerViewModel` owns gesture/overlay UI state; the service owns playback truth.

### 1.3 Dependency Injection

Hilt with **KSP** (not kapt). `@HiltViewModel` for all ViewModels; `@AndroidEntryPoint` on
`MainActivity` and `PlaybackService`.

---

## 2. Platform & Version Support Matrix

| Item | Value | Notes |
|---|---|---|
| `minSdk` | **31** (Android 12) | Android 13+ uses `READ_MEDIA_VIDEO`; Android 12 and 12L use `READ_EXTERNAL_STORAGE` (see Deviations). Notification runtime permission from 13 only |
| `targetSdk` | **36** (Android 16) | Must handle edge-to-edge enforcement, 16 KB-page-size native libs, and orientation/resizability being ignored on large screens (see Deviations) |
| `compileSdk` | **36** | Required by current AndroidX; equals `targetSdk` |
| Java / JVM target | **17** | `jvmToolchain(17)` |
| Kotlin | 2.2.x (K2) | Compose compiler via `kotlin.compose` plugin |
| KSP | matches Kotlin | Room + Hilt |
| AGP | 8.13.x | |
| Media3 / ExoPlayer | **1.9.0** | `exoplayer`, `session`, `ui-compose` |
| FFmpeg decoder | `io.github.anilbeesetti:nextlib-media3ext:1.9.0-0.10.0` | Prebuilt, Maven Central, GPL-3.0 (replaces Jellyfin; see Deviations) |
| ABIs | `arm64-v8a`, `armeabi-v7a`, `x86_64` | `x86_64` for emulator only; keep release APK split per ABI |
| Material | Material 3 (Compose) | Dynamic color **disabled** |
| Orientation | `fullSensor` list screens, auto by aspect ratio in player | |
| PiP | API 31+ auto-enter (`setAutoEnterEnabled`) | min 33 so always available |

**Android 14/15 specifics to honor:**
- Android 14+ "Selected photos access": do **not** declare `READ_MEDIA_VISUAL_USER_SELECTED`.
  Treat any non-granted state as "no access" and show the permission rationale screen.
- Foreground service type `mediaPlayback` is required (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`).
- Edge-to-edge is enforced on 15: always call `enableEdgeToEdge()` and consume insets explicitly.
- Native `.so` files from the FFmpeg extension must be 16 KB-aligned on newer devices;
  keep `packaging { jniLibs { useLegacyPackaging = false } }` and verify with
  `check_elf_alignment` before release (see Milestone 4).

---

## 3. Build Configuration

### 3.1 `gradle/libs.versions.toml`

```toml
[versions]
agp                = "8.13.0"
kotlin             = "2.2.20"
ksp                = "2.2.20-2.0.3"
coreKtx            = "1.17.0"
composeBom         = "2025.10.00"
activityCompose    = "1.11.0"
lifecycle          = "2.9.4"
navigationCompose  = "2.9.5"
media3             = "1.9.0"
nextlib            = "1.9.0-0.10.0"     # NextLib FFmpeg audio+video decoders; first segment MUST equal media3
room               = "2.8.2"
datastore          = "1.1.7"
coil               = "3.3.0"
hilt               = "2.57.1"
hiltNavCompose     = "1.3.0"
coroutines         = "1.10.2"
serialization      = "1.9.0"            # navigation type-safe routes
junit              = "4.13.2"
mockk              = "1.14.5"
turbine            = "1.2.1"
androidxTestExt    = "1.3.0"
espresso           = "3.7.0"

[libraries]
# AndroidX core / Compose
androidx-core-ktx              = { module = "androidx.core:core-ktx", version.ref = "coreKtx" }
androidx-activity-compose      = { module = "androidx.activity:activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-runtime     = { module = "androidx.lifecycle:lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-runtime-compose = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-navigation-compose    = { module = "androidx.navigation:navigation-compose", version.ref = "navigationCompose" }
compose-bom                    = { module = "androidx.compose:compose-bom", version.ref = "composeBom" }
compose-ui                     = { module = "androidx.compose.ui:ui" }
compose-ui-graphics            = { module = "androidx.compose.ui:ui-graphics" }
compose-ui-tooling             = { module = "androidx.compose.ui:ui-tooling" }
compose-ui-tooling-preview     = { module = "androidx.compose.ui:ui-tooling-preview" }
compose-material3              = { module = "androidx.compose.material3:material3" }
compose-material-icons-extended = { module = "androidx.compose.material:material-icons-extended" }
compose-ui-test-junit4         = { module = "androidx.compose.ui:ui-test-junit4" }
compose-ui-test-manifest       = { module = "androidx.compose.ui:ui-test-manifest" }

# Media3
media3-exoplayer               = { module = "androidx.media3:media3-exoplayer", version.ref = "media3" }
media3-session                 = { module = "androidx.media3:media3-session", version.ref = "media3" }
media3-ui-compose              = { module = "androidx.media3:media3-ui-compose", version.ref = "media3" }
media3-common-ktx              = { module = "androidx.media3:media3-common-ktx", version.ref = "media3" }
nextlib-media3ext              = { module = "io.github.anilbeesetti:nextlib-media3ext", version.ref = "nextlib" }

# Persistence
room-runtime                   = { module = "androidx.room:room-runtime", version.ref = "room" }
room-ktx                       = { module = "androidx.room:room-ktx", version.ref = "room" }
room-compiler                  = { module = "androidx.room:room-compiler", version.ref = "room" }
room-testing                   = { module = "androidx.room:room-testing", version.ref = "room" }
androidx-datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }

# Images (video thumbnails only; NO coil-network-*)
coil-compose                   = { module = "io.coil-kt.coil3:coil-compose", version.ref = "coil" }
coil-video                     = { module = "io.coil-kt.coil3:coil-video", version.ref = "coil" }

# DI
hilt-android                   = { module = "com.google.dagger:hilt-android", version.ref = "hilt" }
hilt-compiler                  = { module = "com.google.dagger:hilt-android-compiler", version.ref = "hilt" }
hilt-navigation-compose        = { module = "androidx.hilt:hilt-navigation-compose", version.ref = "hiltNavCompose" }

# Kotlin
kotlinx-coroutines-android     = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test        = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
kotlinx-serialization-json     = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "serialization" }

# Test
junit                          = { module = "junit:junit", version.ref = "junit" }
mockk                          = { module = "io.mockk:mockk", version.ref = "mockk" }
turbine                        = { module = "app.cash.turbine:turbine", version.ref = "turbine" }
androidx-test-ext-junit        = { module = "androidx.test.ext:junit", version.ref = "androidxTestExt" }
androidx-test-espresso-core    = { module = "androidx.test.espresso:espresso-core", version.ref = "espresso" }

[plugins]
android-application  = { id = "com.android.application", version.ref = "agp" }
kotlin-android       = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose       = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp                  = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt                 = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
```

### 3.2 `app/build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.ei.ownplayer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ei.ownplayer"
        minSdk = 31   // Android 12 (2026-12-22, see Deviations); was 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug { applicationIdSuffix = ".debug" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    packaging {
        jniLibs { useLegacyPackaging = false }   // keeps .so uncompressed + page-aligned
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }
}

kotlin { jvmToolchain(17) }

ksp {
    arg("room.schemaDirectory", "$projectDir/schemas")
    arg("room.incremental", "true")
    arg("room.generateKotlin", "true")
}

dependencies {
    // Compose
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    // AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    // Media3 (ExoPlayer) + NextLib FFmpeg audio/video decoders (GPL-3.0)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui.compose)
    implementation(libs.media3.common.ktx)
    implementation(libs.nextlib.media3ext)

    // Persistence
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    // Thumbnails (local video frames only)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)

    // DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Tests
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.room.testing)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.compose.ui.test.junit4)
}
```

### 3.3 `app/proguard-rules.pro`

```pro
# NextLib FFmpeg renderers are called from native code (JNI) by class and method name.
-keep class io.github.anilbeesetti.nextlib.** { *; }
-keep class androidx.media3.decoder.VideoDecoderOutputBuffer { *; }
-dontwarn androidx.media3.**
```

### 3.4 Forbidden dependencies

Do **not** add (exception: `play:review-ktx`, see Deviations): any ads SDK, Firebase, Google Play Services, analytics/crash libraries,
`coil-network-*`, OkHttp/Retrofit, Glide, Picasso, kapt, ViewBinding/XML layouts for UI
(Compose only), `media3-ui` (the View-based `PlayerView`), or `media3-exoplayer-hls/dash/rtsp`
(streaming is out of scope; keeps APK small and the app provably offline).

---

## 4. Supported Formats

> Matrix reflects what ExoPlayer's `DefaultExtractorsFactory` + device `MediaCodec` + the NextLib
> FFmpeg audio/video extension can deliver. Anything marked *device-dependent* is decided by the SoC.

### 4.1 Containers

| Container | Extensions | Support |
|---|---|---|
| MP4 / fragmented MP4 / MOV | `.mp4 .m4v .mov` | Full |
| Matroska / WebM | `.mkv .webm .mka` | Full (primary target) |
| MPEG-TS / M2TS | `.ts .m2ts .mts` | Full |
| MPEG-PS | `.mpg .mpeg .vob` | Full |
| 3GP | `.3gp .3g2` | Full |
| FLV | `.flv` | Full |
| Ogg | `.ogv .ogg` | Full |
| AVI / WMV / ASF / RMVB | `.avi .wmv .rmvb` | **Not guaranteed.** Verify against the extractor list at Milestone 2; if unsupported show a clear "Format not supported" error screen, never a crash |

### 4.2 Video codecs (hardware `MediaCodec` only)

| Codec | Notes |
|---|---|
| H.264 / AVC | All devices |
| H.265 / HEVC (incl. Main10, HDR10) | Device-dependent |
| VP8 / VP9 | VP9 widely HW-supported |
| AV1 | Device-dependent; **no software AV1 decoder is bundled** |
| MPEG-2 / MPEG-4 Part 2 / H.263 | Device-dependent |
| Dolby Vision | Played via `MediaCodec` when the device exposes the profile; otherwise falls back to base layer (HEVC) where the stream allows |

The NextLib extension adds FFmpeg **software video decoders** (H.264, HEVC incl. 10-bit, VP8/VP9, MPEG-2) that
are used when no `MediaCodec` decoder can handle a stream (see Deviations). AV1 software decoding is not enabled.
The "software decoding" toggle prefers software `MediaCodec` implementations (e.g. `c2.android.*`) first. See §5.4.

### 4.3 Audio codecs

| Codec | Decoded by | Notes |
|---|---|---|
| AAC (LC, HE-AAC) | `MediaCodec` (FFmpeg fallback) | |
| MP3, Vorbis, Opus, FLAC, PCM, ALAC | `MediaCodec` or FFmpeg | |
| **AC-3 (Dolby Digital)** | `MediaCodec` if present, else **FFmpeg** | |
| **E-AC-3 (Dolby Digital Plus)** | `MediaCodec` if present, else **FFmpeg** | Atmos JOC streams play as the 5.1/7.1 E-AC-3 bed |
| **DTS** (core) | **FFmpeg** | No phone ships a DTS `MediaCodec` |
| **DTS-HD (HRA / MA)** | **FFmpeg** | Decoded as far as the FFmpeg `dca` decoder supports; may degrade to the core layer |
| **TrueHD / MLP** | **FFmpeg** | Atmos-in-TrueHD plays as the 7.1 bed |

Output is always PCM down-mixed/up-mixed by `AudioTrack` unless the connected sink advertises
passthrough; passthrough is attempted automatically for AC-3/E-AC-3/DTS when supported and the
user setting **Allow audio passthrough** (default **off**) is enabled.

### 4.4 Subtitles

| Format | Extension | Embedded in MKV/MP4 | External sidecar |
|---|---|---|---|
| SubRip | `.srt` | yes | yes |
| WebVTT | `.vtt` | yes | yes |
| SubStation Alpha / Advanced | `.ssa` `.ass` | yes | yes — Media3 renders text + basic styling (colour, bold/italic, alignment); complex ASS effects/karaoke are **not** supported and must degrade to plain text, never crash |
| Bitmap (PGS, VobSub, DVB) | — | yes (display only) | no |
| TTML / CEA-608/708 | — | yes | n/a |

External subtitle discovery: auto-detect same-basename sidecar files next to the video (when the
file path is resolvable through MediaStore) **plus** manual pick via `ActivityResultContracts.OpenDocument`
(`text/*`, `application/x-subrip`, `*/*` filtered by extension). Encoding: detect UTF-8/UTF-16 BOM,
fall back to Windows-1252.

---

## 5. Functional Specifications (MVP)

### 5.1 Feature 1 — Local Folder Browser & External Intent Handling

#### 5.1.1 Permission flow
- Request **only** `READ_MEDIA_VIDEO` (runtime; on Android 12 and 12L `READ_EXTERNAL_STORAGE` instead, see Deviations) and `POST_NOTIFICATIONS` (Android 13+ only; deferred until the first time
  background audio is enabled or playback service starts — not at launch).
- First launch: full-screen rationale (black, one icon, one sentence, one button). If permanently denied,
  show an "Open app settings" button. The app must never ask for storage/all-files access.

#### 5.1.2 MediaStore query
Query `MediaStore.Video.Media.EXTERNAL_CONTENT_URI` (via `MediaStore.VOLUME_EXTERNAL`) with projection:

`_ID, DISPLAY_NAME, BUCKET_ID, BUCKET_DISPLAY_NAME, RELATIVE_PATH, DURATION, WIDTH, HEIGHT, SIZE, DATE_ADDED, DATE_MODIFIED, MIME_TYPE`

- Run on `Dispatchers.IO`; map to `VideoItem`; group in memory by `BUCKET_ID` into `VideoFolder`.
- Register a `ContentObserver` on the collection (wrapped in a `callbackFlow`, debounced 500 ms) so the list
  refreshes after files are added/deleted.
- Exclude rows with `DURATION <= 0` or `IS_PENDING = 1`.

```kotlin
data class VideoItem(
    val id: Long, val uri: Uri, val name: String, val folderId: Long, val folderName: String,
    val durationMs: Long, val width: Int, val height: Int, val sizeBytes: Long,
    val dateAddedSec: Long, val mimeType: String,
    // joined from Room:
    val progressMs: Long = 0L, val watched: Boolean = false, val everPlayed: Boolean = false,
)
data class VideoFolder(val id: Long, val name: String, val path: String,
                       val videoCount: Int, val newCount: Int, val totalSizeBytes: Long)
```

#### 5.1.3 Folder list screen
- Row: folder icon, name, path (secondary), **video count**, total size, and a **`NEW` badge**
  (small outlined pill, accent colour) if the folder contains ≥1 NEW video.
- **NEW definition:** `dateAddedSec` within the last **7 days** AND no Room progress row (never opened).
  The badge clears per-video the first time it is opened. The window (1/3/7/30 days) is a setting.
- Sort: Name, Date added (folder's newest video), Video count, Total size; ascending/descending.
- Search: top-bar search icon expands a field; searches **all videos across folders** by `DISPLAY_NAME`
  (case-insensitive, `Collator`-based), results shown as the video row component.
- Pull-to-refresh re-queries MediaStore.

#### 5.1.4 Folder videos screen
Video row/grid cell (toggle list ↔ grid, persisted in DataStore):
- Thumbnail via Coil 3 `coil-video` (frame at ~10% of duration; `videoFrameMillis`; memory + disk cache on).
- Overlays: **duration** pill (bottom-right), **resolution tag** (`480p/720p/1080p/1440p/4K/8K`, derived from the
  larger of the short side; show `HDR`-less — do not guess HDR), **`NEW`** badge (top-left),
  **watched check** icon when `watched`.
- **Resume progress bar:** 3 dp bar flush to the thumbnail bottom, accent colour on `#1F1F1F` track, shown when
  `0 < progress < 95%`.
- Title (max 2 lines), size + date secondary text.
- Sort: Name, Date, Size, Duration, Resolution, Last played; asc/desc. Long-press → multi-select
  (mark watched/unwatched, share, delete via `MediaStore.createDeleteRequest`). Delete is the only destructive
  action; always confirmed by the system dialog.

#### 5.1.5 External `ACTION_VIEW` handling
Manifest intent-filter on `MainActivity` (or a thin `PlayerEntry` route inside it):

```xml
<intent-filter>
    <action android:name="android.intent.action.VIEW"/>
    <category android:name="android.intent.category.DEFAULT"/>
    <category android:name="android.intent.category.BROWSABLE"/>
    <data android:scheme="content"/>
    <data android:scheme="file"/>
    <data android:mimeType="video/*"/>
    <data android:mimeType="application/x-matroska"/>
    <data android:mimeType="application/mp4"/>
    <data android:mimeType="application/vnd.rn-realmedia"/>
</intent-filter>
```
- Handle in both `onCreate` and `onNewIntent` (`launchMode="singleTask"`).
- `content://` → pass the `Uri` straight to `MediaItem` (use `ContentResolver` `OpenableColumns` for the title).
  Do **not** require `READ_MEDIA_VIDEO` to play a URI the caller granted (`FLAG_GRANT_READ_URI_PERMISSION`).
- `file://` → allowed (ExoPlayer `FileDataSource`); with `READ_MEDIA_VIDEO` granted, shared-storage paths work.
  If unreadable, show a friendly error with "Grant access" CTA. Never crash.
- Resume key for external URIs: if the URI resolves to a MediaStore row use `mediaStoreId`;
  otherwise `sha256(uri.toString()) + size + displayName`.
- When launched externally, queue = that single item, plus (if resolvable to a MediaStore bucket and permission
  is granted) a **"Play next in folder"** queue of siblings. Back from the player returns to the caller, not the library.
- Honour `EXTRA_TITLE`, and the `position` extra (ms) used by some file managers.

### 5.2 Feature 2 — MX-Style Gesture Overlay

All gestures live in one composable, `GestureOverlay`, wrapping the video surface. It uses a **single
`pointerInput` block with `awaitEachGesture` + `awaitPointerEvent`** (no stacked `detectDragGestures`
blocks — they fight over events). The block is an explicit **axis-locked state machine**.

#### 5.2.1 State machine

```
                ┌──────────────────────── all pointers up ───────────────────────┐
                ▼                                                                 │
   ┌──────┐ down ┌─────────┐ moved > touchSlop (8dp) ┌───────────────────────────┐ │
   │ Idle │─────▶│ Pending │────────────────────────▶│ Decide axis (first move)  │ │
   └──────┘      └────┬────┘                         └──┬────────┬────────┬──────┘ │
                      │ up before slop                  │        │        │        │
                      ▼                                 ▼        ▼        ▼        │
              Tap / DoubleTap                 HorizontalSeek  LeftVertical  RightVertical
              resolution (§5.2.4)                 (lock)    (Brightness)   (Volume)  │
                                                      └────────┴────────┴────────────┘
   2nd pointer down in Pending/any one-finger state ──▶ cancel current gesture ──▶ PinchZoom (lock until all up)
```

Rules:
- **Axis lock:** on first crossing of slop, if `|dx| > |dy| * 1.2` → horizontal; else vertical. Vertical picks
  brightness vs volume by the **starting x**: `< 50%` width = brightness, `≥ 50%` = volume. Once locked, the axis
  does not change until all pointers lift.
- **Edge dead-zones:** ignore touches starting within the system-gesture insets
  (`WindowInsets.systemGestures`) and 24 dp from top/bottom, so back/home/notification gestures still work.
- **Consume** pointer changes only after the axis is locked so taps still reach the controls overlay.
- Overlay is disabled (no gestures) while **Locked** (§5.2.6) and while a bottom sheet is open.
- State is a sealed class `GestureState { Idle, Pending, Seek, Brightness, Volume, Zoom }`; the reducer is a pure
  function `reduce(state, event): GestureState` and **must be unit-tested** (no Compose needed).

#### 5.2.2 Brightness (left vertical drag)
- Independent of system brightness: write `window.attributes.screenBrightness` (`0.0f–1.0f`) via the Activity window.
  Never write `Settings.System` (no `WRITE_SETTINGS`).
- Display range **0–100%**; floor the actual value at `0.01f` to avoid some panels turning off, but show `0%`.
- Starting value = current window brightness, or `Settings.System.SCREEN_BRIGHTNESS/255` if the window is `-1`.
- Sensitivity: dragging the full height of the screen = 100%. Provide haptic tick at 0/50/100%.
- Persist last value in DataStore; restore on next playback (setting "Remember brightness", default on).
  Restore `-1` (system) on leaving the player.
- Indicator: vertical pill with sun icon and `NN%`, fades 800 ms after release. It is shown on the side **opposite** the swipe (right edge for brightness, left edge for volume), so the finger never covers it (changed 2026-12-20, see the last Deviations entry).

#### 5.2.3 Volume & software boost (right vertical drag)
- Model a single continuous value `v ∈ [0, 200]` percent.
  - `0–100%` → `AudioManager.setStreamVolume(STREAM_MUSIC, round(v/100 * max), 0)`; `LoudnessEnhancer` gain = 0.
  - `101–200%` → stream volume pinned at `max`; `LoudnessEnhancer.setTargetGain(((v-100)/100f * BOOST_MAX_MB).toInt())`
    with `BOOST_MAX_MB = 1500` (≈ +15 dB; tune on device, hard-cap at 2000).
- `LoudnessEnhancer` is created on `player.audioSessionId` inside the service and **re-created on
  `Player.Listener.onAudioSessionIdChanged`**. Wrap in try/catch (`RuntimeException` on some OEMs); if unavailable,
  clamp the UI at 100% and show a one-time toast.
- Indicator turns accent→amber above 100% and shows `NN%`. Sync with hardware volume keys
  (`KEYCODE_VOLUME_UP/DOWN` at ≥100% continue into the boost range).
- Reset boost to 0 when playback ends or the app leaves the player (unless setting "Keep boost" is on).

#### 5.2.4 Horizontal drag — frame-accurate scrubbing
- While dragging: `player.setSeekParameters(SeekParameters.CLOSEST_SYNC)` for responsiveness; do **not** seek on
  every move — throttle to one `seekTo` per 100 ms **or** show only the preview pill and seek on release
  (user setting "Seek while dragging", default off).
- On release: `setSeekParameters(SeekParameters.EXACT)` then `seekTo(target)` for frame accuracy; restore
  `DEFAULT` afterwards.
- Mapping: `deltaMs = (dx / screenWidthPx) * scrubSpanMs`, where `scrubSpanMs = clamp(duration * 0.5, 30_000, 180_000)`.
  Clamp target to `[0, duration]`.
- **Preview pill** (center-top, `#0D0D0D` at 90% alpha, 12 dp radius): large target time `01:23:45`, below it the delta
  `+00:32` / `−01:10` coloured green/red; hides 600 ms after release.
- Pause progress persistence ticks while scrubbing; write once on release.

#### 5.2.5 Tap zones
Tap resolution happens in the same state machine (no slop crossed). Double-tap window = **300 ms**,
`doubleTapSlop` = 100 dp.
- Zones are by x-position: **left 35%** → seek **−10 s**; **center 30%** → **Play/Pause**; **right 35%** → seek **+10 s**.
- Repeated double-taps within 600 ms accumulate (`−20s`, `−30s` …) with a ripple + `±Ns` label in that zone.
- **Single tap** anywhere toggles the controls overlay (decided after the double-tap window expires).
- Seek step (10 s) is a setting: 5/10/15/30 s.

#### 5.2.6 Pinch-to-zoom, pan & aspect ratio
- Two-finger pinch: scale `1.0x–4.0x`, anchored on the pinch centroid; two-finger drag pans.
  Implementation: `graphicsLayer { scaleX; scaleY; translationX; translationY }` on the video surface container,
  with translation clamped to `((scale-1) * size / 2)` so the video can't leave the viewport.
- When `scale > 1.0`: one-finger drag pans (seek/brightness/volume are suspended); a "Reset zoom `1.0x`" chip
  appears. Double-tap zones keep working.
- Zoom indicator pill `2.3x` while pinching; scale snaps to `1.0` within ±0.05.
- **Aspect ratio cycle** (button in controls; also persisted per-session): `Fit` → `Crop` → `Stretch` → `100%`.
  - **Fit:** `ContentScale.Fit` (letterbox).
  - **Crop:** `ContentScale.Crop` (fill, cut overflow).
  - **Stretch:** `ContentScale.FillBounds`.
  - **100% Original:** render at native pixel size (1 video px = 1 device px, centred; if larger than the viewport it
    is pannable). Use a custom size modifier — `ContentFrame` content scale alone cannot express this.
  - Changing aspect mode resets zoom to `1.0`. Show a 1 s label `Fit / Crop / Stretch / 100%`.
- Use `media3-ui-compose` `PlayerSurface` (`SURFACE_TYPE_SURFACE_VIEW`; `TEXTURE_VIEW` only if a
  zoom bug on a device requires it — SurfaceView is preferred for battery and DRM-free HDR).

#### 5.2.7 Screen touch lock
- Lock button in the controls row. On lock: hide all controls, consume **every** pointer event, ignore volume keys
  only if setting "Lock volume keys" is on.
- Any touch shows a floating **`Unlock`** button (centered-bottom, `#0D0D0D`, 1 dp `#1F1F1F` border, lock-open icon).
  It auto-hides after 3 s. Long-press or tap to unlock (setting; default **tap**).
- System back while locked shows a "Screen locked" toast and does nothing. PiP/home still work.

#### 5.2.8 Controls overlay (non-gesture)
Top bar: back, title, audio/subtitle quick buttons, overflow. Bottom: seek bar (current/total time), prev,
play/pause, next, then row: lock, aspect, rotate, speed chip, tracks, PiP. Auto-hide after 3.5 s; never auto-hide
while a sheet is open or the user is dragging the seek bar. All controls ≥ 48 dp touch targets.

### 5.3 Feature 3 — Tracks, Subtitles, Speed, PiP & Background Audio

#### 5.3.1 Audio tracks
- Bottom sheet lists `Tracks.Group`s of `C.TRACK_TYPE_AUDIO`: `Language (display name) · codec · channels · bitrate`
  (e.g. `English · E-AC-3 · 5.1`). Unsupported tracks greyed with reason (`Unsupported by device`).
- Select via `TrackSelectionParameters.Builder().setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))`.
- Remember the user's preferred audio language per app (DataStore `preferredAudioLang`) and apply with
  `setPreferredAudioLanguages(...)` at player build.

#### 5.3.2 Subtitles
- Sheet sections: **Off**, **Embedded** (text + bitmap tracks), **External** (`Add subtitle file…`), and **Style**.
- External files are attached with `MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(...).setLanguage(...)
  .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()`; MIME by extension:
  `.srt → APPLICATION_SUBRIP`, `.vtt → TEXT_VTT`, `.ssa/.ass → TEXT_SSA`. Re-prepare **preserving position and play state**.
- **Size control:** slider/steppers `50%–300%` (default 100%) mapped to `fractionalTextSize` of the
  `SubtitleView` / Compose-rendered cues. Also: colour (white/yellow), edge style (outline default), background
  opacity (default 0 — pure outline on black).
- **Delay offset:** `−`/`+` buttons in **0.1 s** steps (range ±30 s) with live readout `+0.3 s` and a Reset. Persist per video.
  Implementation notes (spike in Milestone 3):
  - *External text subs:* shift cue timestamps in a `SubtitleShifter` (SRT/VTT/ASS parsers) writing a cached copy in
    `cacheDir/subs/`, then re-attach the shifted file (debounced 300 ms) preserving position.
  - *Embedded text subs:* investigate a custom wrapper around the text output path (shift `positionUs` used for cue lookup).
    If it proves infeasible with public Media3 APIs, document the limitation and offer "Extract & shift" instead.
    Do not ship a delay control that silently does nothing.
- Render cues with Media3's Compose-friendly `PresentationState`/`SubtitleView` hosted via `AndroidView`
  **only for the subtitle layer** (acceptable exception to "no Views"); keep it above the zoom `graphicsLayer`
  so subtitles don't scale with pinch-zoom, and lift it above the controls when they're visible.

#### 5.3.3 Playback speed
- Chip + sheet: `0.5x, 0.75x, 1.0x, 1.25x, 1.5x, 2.0x, 2.5x, 3.0x`, plus a fine-grained slider (0.05 steps, 0.5–3.0).
- `player.setPlaybackParameters(PlaybackParameters(speed, 1f))` — pitch kept (time-stretch via Sonic).
- Long-press the right half to temporarily go 2x (optional; setting; default off). Speed resets to default
  on each new video unless "Remember speed" is on.

#### 5.3.4 Picture-in-Picture (auto-enter; `setTitle` only from API 33)
```kotlin
val params = PictureInPictureParams.Builder()
    .setAspectRatio(Rational(videoW, videoH).coerceInPipRange())   // clamp 1:2.39 … 2.39:1
    .setSourceRectHint(videoBoundsInWindow)                        // smooth transition
    .setAutoEnterEnabled(player.isPlaying)                         // updated on play/pause
    .setSeamlessResizeEnabled(true)
    .setActions(listOf(prev, playPause, next))                     // RemoteActions
    .build()
setPictureInPictureParams(params)
```
- Declare `android:supportsPictureInPicture="true"` and `android:resizeableActivity="true"` and include
  `screenSize|smallestScreenSize|screenLayout|orientation` in `configChanges` on `MainActivity`.
- Update params on: play/pause change, video size change, layout change.
- Also enter PiP from `onUserLeaveHint()` as a fallback and via an explicit PiP button.
- In PiP (`onPictureInPictureModeChanged`): hide **all** Compose chrome; gestures disabled; keep the surface only.
- Dismissing PiP with the **X** stops playback unless background play is enabled; tapping to expand restores UI
  without re-preparing the player.

#### 5.3.5 Background audio (`MediaSessionService`)
- `PlaybackService` extends `MediaSessionService`, `foregroundServiceType="mediaPlayback"`, publishes a
  `MediaSession` with artwork (thumbnail), title, and standard transport + custom buttons (±10 s).
- Settings: **Background play** — *Off* (pause on stop), *Audio only*, *Audio when screen off*.
  Default **Off**; PiP is separate.
- When the Activity stops and background play is enabled, disable the video renderer with
  `setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)` (saves battery/GPU) and re-enable in `onStart`.
- Set `AudioAttributes(USAGE_MEDIA, CONTENT_TYPE_MOVIE)` with `handleAudioFocus = true` and
  `setHandleAudioBecomingNoisy(true)`. Headset/Bluetooth buttons and notification controls must work.
- The service stops itself (`stopSelf`) when the player is idle/ended and no controller is bound.
  Persist progress in `onPause`, `onTaskRemoved`, and `onDestroy`.

### 5.4 Playback Engine Configuration (Media3 + NextLib FFmpeg)

```kotlin
enum class DecoderMode { HARDWARE_FIRST, SOFTWARE_PREFERRED }

fun buildPlayer(context: Context, mode: DecoderMode): ExoPlayer {
    val extensionMode = when (mode) {
        // MediaCodec first; FFmpeg ONLY when no MediaCodec decoder exists (DTS, TrueHD, often AC-3/E-AC-3)
        DecoderMode.HARDWARE_FIRST    -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        // FFmpeg audio decoders tried BEFORE MediaCodec audio decoders
        DecoderMode.SOFTWARE_PREFERRED -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
    }

    val renderersFactory = DefaultRenderersFactory(context)
        .setExtensionRendererMode(extensionMode)      // discovers FfmpegAudioRenderer reflectively
        .setEnableDecoderFallback(true)               // try next decoder if init fails
        .setMediaCodecSelector(
            if (mode == DecoderMode.SOFTWARE_PREFERRED) softwareFirstSelector else MediaCodecSelector.DEFAULT
        )

    return ExoPlayer.Builder(context, renderersFactory)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000)
        .build()
        .apply { trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setAudioOffloadPreferences(/* disabled; FFmpeg PCM can't be offloaded */ AudioOffloadPreferences.DEFAULT).build() }
}

// Video-only: prefer software-implemented MediaCodec decoders; audio MIME types untouched.
private val softwareFirstSelector = MediaCodecSelector { mime, secure, tunneling ->
    val infos = MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling)
    if (MimeTypes.isVideo(mime)) infos.sortedBy { !it.softwareOnly } else infos
}
```

Rules:
- **Default mode = `HARDWARE_FIRST` (`EXTENSION_RENDERER_MODE_ON`).** Hardware `MediaCodec` decodes all video;
  FFmpeg transparently handles AC-3, E-AC-3, DTS, DTS-HD, TrueHD, FLAC, Opus, etc. when the platform lacks a decoder.
  Zero external codec downloads, zero user prompts.
- **Manual toggle** (Settings → Playback → *Decoder*, and in-player overflow → *Decoder: HW / SW*):
  switching rebuilds the player (via the `SET_DECODER_MODE` session command), preserving position, selected tracks,
  speed, and play state. Show a snackbar `Decoder: Software preferred`.
- **Auto-fallback:** on `PlaybackException` with `ERROR_CODE_DECODER_INIT_FAILED`, `ERROR_CODE_DECODING_FAILED`, or
  `ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES` in HW mode, offer a one-tap "Try software decoder" snackbar
  (never silently flip the user's setting).
- Unsupported video codec (e.g. AV1 on an old SoC) → clear error: `This device can't decode AV1 video.`
  with audio-only playback offered where an audio track exists.
- Audio-passthrough default off; if enabled and the sink rejects a format, Media3 falls back to PCM decode.
- Release `ExoPlayer`, `MediaSession`, `LoudnessEnhancer` deterministically; leaks are a P0 bug.

### 5.5 Persistence

#### Room (`player.db`, version 1, `exportSchema = true`)
```kotlin
@Entity(tableName = "playback_progress", indices = [Index("lastPlayedAt")])
data class PlaybackProgressEntity(
    @PrimaryKey val mediaKey: String,       // "ms:<mediaStoreId>" or "uri:<sha256>:<size>:<name>"
    val positionMs: Long,
    val durationMs: Long,
    val watched: Boolean,
    val audioTrackId: String?,              // persisted selection (language+index)
    val subtitleTrackId: String?,
    val subtitleDelayMs: Long,
    val lastPlayedAt: Long,
    val firstOpenedAt: Long,
)
```
- **Save cadence:** a coroutine ticker in `PlaybackService` writes progress **every 5 s while playing** and also on:
  `pause`, `onMediaItemTransition`, `STATE_ENDED`, `onStop`, `onTaskRemoved`, and before decoder-mode rebuild.
  Writes are single-row `@Upsert`, off the main thread, and skipped if position changed < 1 s.
- **Watched:** `watched = positionMs >= 0.95 * durationMs` (and always on `STATE_ENDED`). When watched becomes true
  reset `positionMs = 0` so the next play restarts, but keep `watched = true`. Manual mark watched/unwatched supported.
- **Resume:** on open, if `5_000 < positionMs < 0.95 * duration` auto-resume (setting: *Ask / Auto / Never*; default Auto)
  with a 2 s "Resumed from 12:34 · Start over" snackbar.
- Don't persist for clips shorter than 10 s.
- Add `@Dao` Flow queries joined into the library in memory (do **not** put `VideoItem` in Room — MediaStore is the
  source of truth for files).
- Migrations are mandatory; no `fallbackToDestructiveMigration`.

#### DataStore Preferences (`settings`)
`decoderMode`, `backgroundPlay`, `allowPassthrough`, `resumeBehavior`, `seekStepSec`, `defaultSpeed`,
`rememberSpeed`, `rememberBrightness`, `lastBrightness`, `keepBoost`, `libraryViewMode`, `folderSort`,
`videoSort`, `newBadgeDays`, `subtitleSize`, `subtitleColor`, `subtitleEdge`, `preferredAudioLang`,
`preferredSubtitleLang`, `autoPip`, `unlockMode`, `seekWhileDragging`, `longPressSpeed`.
Wrap in a typed `SettingsRepository` exposing `Flow<Settings>`; never read DataStore in Composables directly.

---

## 6. Package & Folder Structure

```
/ (project root)
├── CLAUDE.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
│   └── libs.versions.toml
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    ├── schemas/                              # Room exported schemas (commit these)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/  (values/themes.xml [black window bg], mipmap, drawable, xml/)
        │   └── kotlin/com/ei/ownplayer/
        │       ├── OwnPlayApp.kt            # @HiltAndroidApp
        │       ├── MainActivity.kt           # single Activity: nav host, intent routing, PiP, brightness
        │       ├── navigation/
        │       │   ├── Routes.kt             # @Serializable type-safe routes
        │       │   └── AppNavHost.kt
        │       ├── core/
        │       │   ├── common/               # Result, DispatcherProvider, TimeFormat, Extensions
        │       │   ├── di/                   # Hilt modules (Database, DataStore, Dispatchers, Media)
        │       │   └── permissions/          # MediaPermissionState, rationale helpers
        │       ├── data/
        │       │   ├── media/                # MediaStoreDataSource, MediaObserver, SubtitleSidecarFinder
        │       │   ├── db/                   # PlayerDatabase, PlaybackProgressEntity, ProgressDao
        │       │   ├── settings/             # SettingsRepository, SettingsKeys, Settings
        │       │   └── repository/           # LibraryRepositoryImpl, ProgressRepositoryImpl
        │       ├── domain/
        │       │   ├── model/                # VideoItem, VideoFolder, SortOption, ResolutionTag, TrackInfo
        │       │   ├── repository/           # interfaces
        │       │   └── usecase/              # GetFoldersUseCase, GetVideosInFolderUseCase, SearchVideosUseCase,
        │       │                             # SaveProgressUseCase, ComputeNewFlagUseCase …
        │       ├── playback/
        │       │   ├── PlaybackService.kt    # MediaSessionService + player + LoudnessEnhancer
        │       │   ├── PlayerFactory.kt      # §5.4 renderers/decoder modes
        │       │   ├── PlayerConnection.kt   # MediaController wrapper → Flows
        │       │   ├── SessionCommands.kt    # custom commands
        │       │   ├── ProgressTicker.kt     # 5 s persistence
        │       │   ├── AudioBoostController.kt
        │       │   ├── TrackMapper.kt        # Tracks → UI models
        │       │   └── subtitle/             # SubtitleShifter, SubtitleCharset, SubtitleMime
        │       ├── feature/
        │       │   ├── library/
        │       │   │   ├── folders/          # FoldersScreen, FoldersViewModel, FoldersContract (State/Action/Effect)
        │       │   │   ├── videos/           # FolderVideosScreen, ViewModel, Contract
        │       │   │   ├── search/           # SearchScreen, ViewModel, Contract
        │       │   │   └── components/       # VideoRow, VideoGridCell, FolderRow, NewBadge, ResolutionTag, ProgressBar
        │       │   ├── player/
        │       │   │   ├── PlayerScreen.kt
        │       │   │   ├── PlayerViewModel.kt
        │       │   │   ├── PlayerContract.kt
        │       │   │   ├── gesture/          # GestureOverlay, GestureState, GestureReducer, ZoomState, TapZones
        │       │   │   ├── controls/         # TopBar, BottomControls, SeekBar, LockOverlay, indicators/ (brightness, volume, seek pill)
        │       │   │   ├── sheets/           # AudioTrackSheet, SubtitleSheet, SpeedSheet, DecoderSheet
        │       │   │   ├── surface/          # VideoSurface (PlayerSurface + aspect modes), SubtitleLayer
        │       │   │   └── pip/              # PipController
        │       │   ├── settings/             # SettingsScreen, ViewModel, Contract
        │       │   └── permission/           # PermissionGateScreen
        │       └── ui/
        │           ├── theme/                # Color.kt, Theme.kt, Type.kt, Shape.kt  (§7)
        │           └── components/           # BlackScaffold, BlackBottomSheet, BlackDialog, SectionHeader
        ├── test/                             # JUnit: reducers, shifters, use cases, ViewModels (Turbine)
        └── androidTest/                      # Room DAO, intent handling, Compose UI (gestures, lock)
```

Layering rule: `feature → domain ← data`; `playback` may depend on `domain` + `data.db`; **`domain` has no Android imports**
(except `android.net.Uri` wrapped in a value class if needed). No cyclic package dependencies.

---

## 7. UI / AMOLED Rules & Minimal-Permission Policy

### 7.1 Color tokens (the only allowed palette)

| Token | Hex | Use |
|---|---|---|
| `Black` | `#000000` | Window, scaffold, screens, top/bottom bars |
| `Surface1` | `#0D0D0D` | Cards, bottom sheets, dialogs, menus, pills, text fields |
| `Divider` | `#1F1F1F` | Dividers, outlines, progress tracks, borders |
| `OnBlack` | `#F2F2F2` | Primary text/icons |
| `OnBlackMuted` | `#9A9A9A` | Secondary text |
| `Accent` | `#3D9BFF` | Single accent (progress, selected, NEW badge, sliders) |
| `Warn` | `#FFB020` | Volume boost >100% |
| `Error` | `#FF5C5C` | Errors, destructive confirmation |

Greys other than these are not allowed. No gradients except the 0→70% black scrim on the video overlay.

### 7.2 Theme implementation (mandatory)

```kotlin
private val BlackColorScheme = darkColorScheme(
    primary = Accent, onPrimary = Color.Black,
    secondary = Accent, onSecondary = Color.Black,
    background = Color.Black, onBackground = OnBlack,
    surface = Color.Black, onSurface = OnBlack,
    surfaceVariant = Surface1, onSurfaceVariant = OnBlackMuted,
    surfaceTint = Color.Transparent,                 // kills elevation tint
    surfaceBright = Surface1, surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface1,
    surfaceContainerHighest = Surface1,
    outline = Divider, outlineVariant = Divider,
    scrim = Color.Black, error = ErrorRed, onError = Color.Black,
    inverseSurface = OnBlack, inverseOnSurface = Color.Black,
)

@Composable
fun OwnPlayTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = BlackColorScheme, typography = BlackTypography, shapes = BlackShapes, content = content)
```
- **Never** call `dynamicDarkColorScheme` / `dynamicLightColorScheme`. **No light theme.** No `isSystemInDarkTheme()` branching.
- `themes.xml`: `android:windowBackground=@color/black`, `android:statusBarColor`/`navigationBarColor` transparent,
  `windowLayoutInDisplayCutoutMode=shortEdges`, splash background black.
- `enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT))`; system-bar icons light.
- Every `Card`, `ModalBottomSheet`, `AlertDialog`, `DropdownMenu`, `NavigationBar`, `TopAppBar` must set
  `containerColor` explicitly via the `ui/components` wrappers (`BlackBottomSheet`, `BlackDialog`, …) — **do not** use raw
  Material containers in feature code. Tonal elevation = `0.dp` everywhere.
- Use `HorizontalDivider(color = Divider, thickness = 1.dp)`.
- Ripple: white at 12% alpha. No coloured pastel containers (`primaryContainer`, `secondaryContainer`, etc. are mapped
  to `Surface1`/`Accent` explicitly and must not render as lavender/tan tints).
- Video playback screen background is pure `#000000`; any scrim is black-based.
- Typography: system sans (Roboto/Google Sans); tabular numerals (`fontFeatureSettings = "tnum"`) for all time displays.

### 7.3 UX rules
- No ads, upsells, rating nags (one exception, see the Deviations entry "Play rating prompt"), "what's new" popups, social/share-to-win prompts, or onboarding carousels.
- Respect `reduceMotion` (shorten/skip animations); haptics only for gesture detents.
- Accessibility: content descriptions on all icons, 48 dp targets, TalkBack-operable controls (gestures have button equivalents),
  contrast ≥ 7:1 for text on black.
- Strings in `strings.xml`; no hard-coded user-visible text. Support RTL.
- Keep screen on while playing (`FLAG_KEEP_SCREEN_ON`), cleared when paused/in library.

### 7.4 Minimal permission manifest

```xml
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO"/>
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"/>
```
**Android 12 exception (2026-12-22, on request):** `READ_EXTERNAL_STORAGE` is merged with `android:maxSdkVersion="32"`, so it reaches only Android 12 and 12L devices; Android 13+ never sees it. It is the only storage permission the app has, and it also covers photos and audio on those devices, which is wider than `READ_MEDIA_VIDEO`. See the Deviations entry.
**Explicitly forbidden** (CI greps the merged manifest): `INTERNET`, `ACCESS_NETWORK_STATE`, `WRITE_EXTERNAL_STORAGE`,
`MANAGE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_AUDIO`, `READ_MEDIA_VISUAL_USER_SELECTED`, `WRITE_SETTINGS`,
`WAKE_LOCK` (use `setWakeMode`/keep-screen-on), `SYSTEM_ALERT_WINDOW`, `RECORD_AUDIO`, location, contacts, and any
`com.google.android.gms.*`/advertising-id permission. Disable backup of the progress DB's sensitive paths only if required;
otherwise `android:allowBackup="false"` and `dataExtractionRules` excluding everything.
After adding any dependency, run `./gradlew :app:processReleaseManifest` and confirm no permission was merged in.

---

## 8. Engineering Conventions

- Kotlin official style, `ktlint`/`spotless` formatting; max function length ~60 lines; Composables ≤ ~120 lines (split).
- Coroutines: inject `DispatcherProvider`; no `GlobalScope`; `viewModelScope`/service scope only.
- Compose: hoist state; pass lambdas not ViewModels; mark UI models `@Immutable`/`@Stable`; use `key=` in lazy lists;
  `collectAsStateWithLifecycle()` only.
- Performance: grid/list uses `contentType`; thumbnails sized to cell; gesture overlay must not recompose the video
  surface (read transforms inside `graphicsLayer { }` lambdas, `Modifier.drawBehind`, or `derivedStateOf`).
- Error handling: sealed `PlayerError` → user-friendly text; never show raw exception strings; never swallow
  `CancellationException`.
- Logging: `Log` only in debug (`BuildConfig.DEBUG` guard). No third-party loggers.
- Security: never trust external URIs; copy nothing out of the app sandbox; no WebViews.
- Tests required: gesture reducer, scrub math, boost mapping, `NEW`/watched logic, subtitle shifter, resume rules,
  Room DAO upserts, intent → `PlaybackRequest` mapping.

### Build / verify commands
```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest      # needs device/emulator API 33+
./gradlew :app:lintDebug spotlessCheck
./gradlew :app:assembleRelease                # R8 + shrink; run on-device smoke test with FFmpeg audio
```

### Rules for Claude when working in this repo
1. Work **one milestone at a time** (§9). Don't pull features forward.
2. Before each milestone, restate the acceptance criteria; after, run the verify commands and report results honestly.
3. Never add a dependency, permission, or `INTERNET` access not listed here without asking.
4. Never paste placeholder/`TODO` logic into shipped paths; if blocked, stop and say why.
5. Keep commits small and focused (`feat(player): …`, `fix(library): …`). Update this file when a decision changes.
6. If a Media3 API differs from this document at 1.9.0, trust the compiler/KDoc, adapt, and note it in a short
   "Deviations" section appended at the bottom of this file.

---

## 9. Phased Execution Plan (4 Milestones)

### Milestone 1 — Foundation & Library Browser
**Goal:** a buildable, themed app that lists real videos from the device.
- Project scaffold: Gradle (§3), version catalog, Hilt, KSP, manifest with minimal permissions, `OwnPlayApp`, `MainActivity`.
- `ui/theme` (strict AMOLED palette) + `ui/components` black wrappers + a Compose preview gallery.
- Permission gate (`READ_MEDIA_VIDEO`), rationale and settings-deep-link states.
- `MediaStoreDataSource` + `ContentObserver` flow; `VideoItem`/`VideoFolder` mapping and grouping by `BUCKET_ID`.
- Folders screen (counts, NEW badge, sort, pull-to-refresh) and Folder-videos screen (thumbnails via Coil `coil-video`,
  duration, resolution tag, list/grid), global search.
- Room database skeleton + `SettingsRepository` (DataStore) with the keys in §5.5.
- Type-safe navigation, edge-to-edge, black system bars.

**Acceptance:** cold start on an API 33 and an API 35 device lists folders with accurate counts; no tinted surfaces anywhere
(screenshot test on black: every pixel of backgrounds is `#000000` / `#0D0D0D`); merged manifest contains only the allowed
permissions; unit tests for grouping, sort, search, resolution tag, NEW logic pass.

### Milestone 2 — Playback Core, Persistence & External Intents
**Goal:** reliable playback with resume, codecs, and file-manager launching.
- `PlaybackService` + `MediaSession` + `PlayerConnection`; `PlayerFactory` with NextLib FFmpeg and both decoder modes (§5.4).
- `PlayerScreen` with `PlayerSurface`, basic controls overlay (play/pause, seekbar, ±10 s, prev/next within folder queue),
  auto-orientation by aspect ratio, keep-screen-on, cutout handling.
- `ProgressTicker` (5 s + on pause/transition/stop/end), watched ≥ 95%, resume prompt/behaviour, `NEW` clearing.
- Library shows resume progress bars and watched checks.
- `ACTION_VIEW` for `content://` and `file://`, `onNewIntent`, URI → resume key, error states for unsupported formats.
- Decoder toggle in Settings and player overflow; HW-failure → "Try software decoder" snackbar.
- Verify the extractor support list for AVI/WMV (update §4.1 with findings).

**Acceptance:** sample set plays — H.264/HEVC/VP9 MP4+MKV with AAC; MKV with **E-AC-3, DTS, DTS-HD MA, TrueHD, FLAC, Opus**
audio is audible with no extra downloads; killing the app mid-video and reopening resumes within ±5 s; a video crossing 95% shows
watched; opening a video from a file manager (Files by Google, Solid Explorer) plays and returns to the caller on Back;
no leaked player after `adb shell dumpsys media.player`; release build (R8) still loads the FFmpeg renderer.

### Milestone 3 — Gestures, Tracks, Subtitles & Speed
**Goal:** the signature MX feel.
- `GestureOverlay` single-`pointerInput` axis-locked state machine with pure, unit-tested reducer (§5.2.1).
- Brightness, volume (+`LoudnessEnhancer` boost to 200%), horizontal scrubbing with delta pill and exact seek on release,
  3-zone double-tap with accumulation, single-tap controls toggle, edge dead-zones.
- Pinch-zoom/pan 1.0–4.0x, aspect-ratio cycle (Fit/Crop/Stretch/100%), touch lock with floating Unlock.
- Audio-track sheet; subtitle sheet (embedded + external SRT/ASS/SSA/VTT, size, delay ±0.1 s, style); speed sheet 0.5–3.0x.
- Per-video persistence of audio/subtitle choice and subtitle delay.
- Resolve the embedded-subtitle-delay spike (§5.3.2) and document the outcome.

**Acceptance:** each gesture works at 60 fps on a mid-range device with no gesture conflicts (diagonal drags lock to one axis;
pinch cancels a one-finger gesture); boost audibly increases loudness and resets correctly; subtitle delay visibly shifts cues by
exactly the displayed amount; TalkBack users can reach every function via buttons; locked mode swallows all touches.

### Milestone 4 — PiP, Background Playback, Polish & Release Hardening
**Goal:** multitasking, resilience, and shippable quality.
- Auto-enter PiP (`setAutoEnterEnabled`), `onUserLeaveHint` fallback, RemoteAction buttons, source-rect hint, aspect clamp,
  chrome hidden in PiP, correct dismiss/expand behaviour.
- Background audio: foreground service lifecycle, notification controls, video-track disabling while backgrounded,
  audio-focus + noisy handling, `onTaskRemoved` persistence, Bluetooth/headset buttons.
- Settings screen complete (§5.5 keys), per-feature polish, haptics, reduced-motion, RTL, localisation scaffold.
- Performance & battery: baseline profile, thumbnail cache tuning, Compose stability report review, StrictMode clean.
- Release: R8 verified, 16 KB page-size alignment check for FFmpeg `.so`, per-ABI APK splits, manifest permission CI check,
  signing config via local `keystore.properties` (never committed), instrumentation test pass, manual QA matrix
  (API 33/34/35; phone + foldable; AV1/HEVC/10-bit samples; Bluetooth audio; 21:9 and portrait videos; large 4K MKV).

**Acceptance:** swipe-home from a playing video enters PiP seamlessly on API 33–35; screen-off background audio continues with
working notification and headset controls; zero crashes in a 30-minute monkey run; merged manifest lists exactly the four allowed
permissions; APK (arm64) size is reported in the release notes; no network traffic observed in a packet capture.

---

## 10. Out of Scope (v1)

Network streaming (HTTP/HLS/DASH/SMB/FTP), cloud sync, Chromecast, online subtitle search, downloads, accounts, ads/analytics/crash
reporting, audio-only library (music player), video editing/transcoding, light theme, dynamic colour, tablets-specific multi-pane
layouts (must still work, just not optimized), and software **video** decoding beyond what Android `MediaCodec` software
decoders provide.

---

## Deviations (recorded during implementation)

- **App name:** the product is named **OwnPlay** (`app_name`, Gradle `rootProject.name`); it was **OffPlay** until 2026-12-15 (see the rename note below). The package/applicationId was later changed to `com.ei.ownplayer` (see the package-rename note at the bottom).
- **Gradle:** wrapper pinned to Gradle 8.13 (minimum for AGP 8.13).
- **Room KSP arg:** `room.schemaLocation` (not `room.schemaDirectory`, which Room 2.8.2 ignores) exports schemas to `app/schemas/`.
- **`VideoItem.uri` is a `String`**, not `android.net.Uri`, so `domain` has zero Android imports. It also carries `folderPath` and `lastPlayedAt` (needed for folder rows and the "Last played" sort). `VideoFolder` carries `newestDateAddedSec` for the "Date added" sort.
- **Manifest:** AndroidX Core injects a private `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; it is removed with `tools:node="remove"` because it is unused at minSdk 33 and the merged manifest must list exactly the four allowed permissions.
- **Hilt Compose:** `hiltViewModel` is imported from `androidx.hilt.lifecycle.viewmodel.compose` (the `navigation.compose` location is deprecated in hilt-navigation-compose 1.3.0).
- **Milestone 1 scope (superseded):** Media3 and the FFmpeg decoder were added in Milestone 2; tapping a video now plays it. `spotlessCheck` is not configured yet (no spotless plugin is in the pinned catalog); add it with approval.
- **License (decision, 2026-12-11): OwnPlay (then named OffPlay) is open source under the GNU GPL v3.0 (`GPL-3.0`, not "or later").** Both FFmpeg packages evaluated (`org.jellyfin.media3:media3-ffmpeg-decoder` and `io.github.anilbeesetti:nextlib-media3ext`) are GPL-3.0, so any distributed build must ship its full source under that license. Consequences: (1) keep `LICENSE` and the README attribution table current; (2) never add a dependency whose license conflicts with GPL-3.0 (proprietary, or GPL-2.0-only); (3) before a public release, audit transitive dependencies and the Google Play policy for GPL apps (F-Droid / GitHub releases are the usual route). Patent licensing (HEVC, DTS, Dolby) is a separate question not settled by this decision.
- **FFmpeg decoder swap (2026-12-11): Jellyfin → NextLib.** `org.jellyfin.media3:media3-ffmpeg-decoder:1.9.0+1` is audio-only and Media3's `ExperimentalFfmpegVideoRenderer` is a stub, so a device lacking a decoder for the stream could not play it (e.g. a Moto G52, whose HEVC decoders are all Main-profile only, cannot play 10-bit HEVC `test1.mkv`; MX Player bundles its own FFmpeg video decoders). `nextlib-media3ext:1.9.0-0.10.0` (built against Media3 1.9.0) adds software H.264, HEVC (incl. 10-bit), VP8/VP9 and MPEG-2 video decoders plus the audio decoders we need (AC-3, E-AC-3, DTS, MLP/TrueHD, FLAC, Opus, ...), via `NextRenderersFactory`. Hardware `MediaCodec` is still tried first. **This supersedes §4.2 and §10 ("no software video decoding").** Trial result on the Moto G52: 10-bit 1080p HEVC plays at real time, 8 dropped frames in ~35 s, ~19% of total CPU, in both debug and R8 release builds. Not yet verified with NextLib: DTS/TrueHD/E-AC-3 audio, armeabi-v7a and x86_64 builds. AV1 software decoding is not enabled in this build. Its `libavcodec` is 16 KB-aligned. The FFmpeg build also compiles in http/https/rtmp and mbedTLS; they are unused while the app has no `INTERNET` permission.
- **Network policy relaxed (2026-12-11):** the app no longer has to be provably offline. Network features such as downloading subtitles from OpenSubtitles may be added later, as an explicit, opt-in feature, and `INTERNET` may then be added to the manifest (update §1, §3.4, §7.4 and the manifest CI check at that time). Until such a feature exists, `INTERNET` stays out. No ads, analytics or telemetry, ever.
- **Merged permissions:** `ACCESS_NETWORK_STATE` and `WAKE_LOCK` are contributed by `media3-exoplayer` and are removed with `tools:node="remove"`; the merged manifest lists exactly the four permissions in §7.4.
- **Milestone 3 gestures pulled forward (2026-12-11, on request):** only the single-tap controls toggle and the vertical brightness (left half) and volume (right half) swipes exist, via `feature/player/gesture/` (`GestureReducer` pure state machine with unit tests, `GestureOverlay` single `pointerInput`, `BrightnessController`, `SystemVolume`). Horizontal scrubbing (§5.2.4) added on request: a drag moves a centre-top preview pill (`SeekPreview`) and seeks on release, with `CLOSEST_SYNC` during the drag and `EXACT` on release, switched through the `SET_SEEK_MODE` session command. The preview's forward colour is `#4CD964`, which is not in the §7.1 palette: it is a named deviation, needed because §5.2.4 asks for green. Live preview while scrubbing ("Seek while dragging", §5.2.4) is implemented: during a drag the video seeks to the finger position at most once per 100 ms (`SeekThrottle`), playback is paused for the drag and resumed on release, and a cancelled drag returns to the start. **Deviation:** the spec default is *off*; it is *on* (`seekWhileDragging = true`, with a Settings switch), at the user's request. Double-tap zones, pinch-zoom/pan, aspect cycle, touch lock, volume boost to 200% and hardware-volume-key sync were added with the rest of Milestone 3 (next entry).
- **Milestone 3 implemented (2026-12-13):** gestures (§5.2: 3-zone double-tap with accumulation via `TapResolver`, pinch-zoom 1–4x + pan via `ZoomMath`, aspect cycle Fit/Crop/Stretch/100%, touch lock with floating Unlock, `LoudnessEnhancer` boost to 200% via `SET_AUDIO_BOOST`), audio/subtitle/speed sheets, per-video audio/subtitle/delay persistence, and the subtitle style controls. **Deviations:** (1) cues are rendered in Compose (`SubtitleLayer`) instead of `SubtitleView`, because that lives in the forbidden `media3-ui`; (2) subtitle yellow `#FFE14D` is outside the §7.1 palette (§5.3.2 asks for yellow); (3) `subtitleBackground` is a new DataStore key not in §5.5; (4) the embedded-subtitle delay spike is resolved as *not possible with public Media3 APIs*: the delay control is enabled only for external files and explains why when an embedded track is selected. **Known bug:** a subtitle file added with "Add subtitle file…" is copied to `cacheDir/subs/` but its track does not appear in the sheet yet, so external subtitles and the delay control are not usable; PiP button in the controls row arrives with Milestone 4.
- **Library actions (2026-12-13, on request):** long-press multi-select (§5.1.4, pulled forward from Milestone 1 scope) with Share, Delete (system `createDeleteRequest` confirmation), Mark watched/unwatched, plus two additions not in the spec: **View info** (container and every stream, read with Media3's `MetadataRetriever`, because the platform `MediaExtractor` drops streams the device cannot decode) and **Rename** (MediaStore `DISPLAY_NAME`, extension kept, system write-consent for files OffPlay does not own).
- **Truncated MKV files play (2026-12-13):** `TruncationAwareExtractorsFactory` reads the first 64 bytes; when the Matroska Segment declares more bytes than the file holds (`MatroskaProbe`), it sets `FLAG_DISABLE_SEEK_FOR_CUES` so the file plays from the start instead of failing with `IO_READ_POSITION_OUT_OF_RANGE`. Such a file cannot seek (its index is missing). Seen with Telegram X 0.29.1 "save", which stops files at 2,147,479,552 bytes (`0x7ffff000`, the Linux per-call I/O limit). Before a truncated file opens, the player now shows "File is incomplete" with the saved share and sizes; **Play anyway** opens it, **Cancel** leaves without opening it (`PartialFileProbe` is shared by playback and the warning). **Not yet done:** the error text for an unreadable file still says "may not have access".
- **Background audio pulled forward from Milestone 4 (2026-12-13, on request, §5.3.5):** the player's ⋮ menu has **Play as audio** (keeps the sound and sends the app to the background), and Settings → Background play (*Off* / *Audio only* / *Audio when screen is off*, default Off) decides what happens when the player leaves the screen. While sound continues the video track is disabled with `setTrackTypeDisabled(VIDEO)` and re-enabled on return; the decision is the pure `BackgroundPolicy`. The media notification and lock-screen controls come from Media3's `MediaSessionService`; tapping the notification reopens the player (`setSessionActivity`). Swiping OffPlay away from Recents still stops playback. **Not yet:** custom ±10 s notification buttons, headset/Bluetooth button checks, PiP.
- **Settings redesigned (2026-12-13, on request):** Material 3 layout in the AMOLED palette (no rule change): rows grouped into Playback, Audio, Gestures and controls, and Library cards, each row with an icon; choices open a single-choice dialog, on/off settings use switches (`ui/components/SettingsComponents.kt`). Only settings the app honours are shown; `allowPassthrough`, `autoPip` and `longPressSpeed` are stored but not shown because nothing uses them yet. Seek step now also drives the transport ±N buttons, not just double-tap.
- **Screen orientation (2026-12-13, on request):** `MainActivity` no longer forces `fullSensor`; the library screens follow the system auto-rotate setting (`screenOrientation="unspecified"`). The player still picks portrait or landscape from the video's shape, or from the rotate button, and restores the previous setting on exit.
- **Portrait camera clips (2026-12-13):** phone cameras record portrait video as landscape pixels plus a 90/270 rotation flag. `MediaCodec` applies the flag itself; the NextLib FFmpeg software decoder draws the raw pixels and reports the raw size, so such a clip opened in landscape with a sideways picture (seen with a 4K HEVC Dolby Vision clip on a vivo V2621 whose hardware decoder rejects it). `VideoRotation` (pure, unit-tested) spots this by comparing the decoder's reported size with the track format's size and rotation. When rotation is left unapplied the window orientation uses the rotated size and the picture is drawn in a `TextureView` turned by the leftover rotation (a `SurfaceView` cannot be rotated; §5.2.6 allows `TextureView` where a device needs it). All other clips keep the `SurfaceView`. **Not handled:** a 180° flag cannot be detected from the size, so such clips can still play upside down.
- **Watched check removed (2026-12-14, on request):** the blue check on the thumbnail of a watched video (§5.1.4) is no longer shown. The `watched` state is still stored and used (mark watched/unwatched, NEW logic, resume); only the overlay is gone.
- **Aspect button: modes or ratios (2026-12-14, on request):** the player's aspect button (§5.2.6) now cycles one of two sets, chosen by a new setting **Aspect button** (Settings → Gestures and controls; default *Modes*). *Modes* is the original cycle `Fit → Crop → Stretch → 100%`. *Ratios* is `Auto → 4:3 → 5:4 → 16:9 → 16:10 → 1:1 → 2.21:1 → 2.35:1 → 2.39:1`, for files stored with the wrong shape: the picture is stretched into the largest box of that shape that fits the screen, so it is letterboxed; `Auto` is the video's own shape (same as `Fit`). The list follows VLC's aspect menu as recalled from memory, **not checked against VLC's current menu** (no network lookup worked in this environment). **Long-press** on the button flips the *saved* setting between the two sets (and resets to `Fit` / `Auto`, so the picture does not jump); TalkBack gets the same flip as a custom action. The choice of ratio is per video and is not saved. **Deviations:** (1) `aspectButton` is a new DataStore key not in §5.5; (2) `AspectMode.next()` now takes the active set. **Not done yet:** the one-time "long-press to switch" hint (deferred on request; it needs care against the no-nags rule in §7.3). **Not tested on a device yet:** the ratio sizing, in particular for the rotated `TextureView` path used by portrait camera clips.
- **Controls layout (2026-12-14, on request; changes §5.2.8):** the bottom controls no longer take two rows, and each button keeps its place in both orientations: **lock** with audio / subtitles / overflow at the top right, **aspect** at the bottom left, **rotate** at the bottom right, the transport centred between. **Wide (landscape, at least 600 dp):** title row = back, title, lock, audio, subtitles, overflow; bottom row under the seek bar = aspect, transport (previous, ±N s, play/pause, next), speed, rotate. **Narrow (a phone held upright):** title row = back and the title only (the whole width for the name); a second row = speed on the left, lock / audio / subtitles / overflow on the right; bottom row = aspect, previous, play/pause, next, rotate. The portrait transport drops the ±N-second buttons on request: the seek bar and double-tap still seek, and TalkBack gets both seeks as custom actions on the play button. The lock was kept out of the right-middle edge because that is the volume-swipe zone and the system back-gesture inset (§5.2.1). The speed chip is now a plain 48 dp target instead of a `TextButton`. `CONTROLS_HEIGHT` (used to lift subtitles and the notice pill above the controls) went from 150 dp to 110 dp as an estimate, **not measured**.
- **Decoder choice is mandatory for video (2026-12-15, on request; changes §5.4):** *Hardware* and *Software* are no longer an order of preference. **Hardware** plays video only with the phone's own `MediaCodec` video decoder (the FFmpeg video renderer is removed from that player); **Software** plays video only with the FFmpeg video decoder (the `MediaCodec` video renderer is removed). Media3 picks a renderer by how well each rates the format, so filtering the decoder list was not enough: a clip the hardware decoder rates "exceeds capabilities" (seen on a vivo V2621 with 4K@240 and 8K@30 files) used to be sent to FFmpeg and stutter, although the hardware decoder played it. **Audio is the same in both modes** (the phone's decoder first, FFmpeg for formats it lacks, such as E-AC-3, AC-3, DTS, TrueHD); an earlier test build that turned FFmpeg off entirely made a E-AC-3 track silent, so audio is deliberately left out of the choice. When the chosen decoder cannot play a file, the full-screen error names which decoder failed and offers the *other* one for that video only (the saved choice is not changed); a video track the chosen decoder skips silently is reported the same way instead of leaving sound with a black picture. **Consequence:** 10-bit HEVC on a chip that supports only Main profile (the Moto G52 case) no longer falls back to FFmpeg by itself; the user must press "Try software decoder". **Decoder switch and the video surface:** the service replaces its player for a decoder change and the session does not hand the video surface to the new one, which left a black picture with working audio. The switch is now ordered: detach the video view, rebuild the player, attach a fresh view (`decoderSwitching` state; the 150 ms and 250 ms waits are chosen, not measured). Checked: 11 switches mid-playback on the emulator and 4 valid ones on a vivo V2621, all with a moving picture and no player failure. **Not checked:** the Moto G52 (the one run was invalid), 4K/8K files after a switch, the Bouma E-AC-3 sound on the vivo, and a switch at the very end of a clip.
- **Compact side panels everywhere (2026-12-15, on request; changes §7.3 and the bottom-sheet rule in §2):** every choice that used to open a full-width bottom sheet now opens the same compact right-side panel as Subtitles (`BlackSidePanel`, 300 dp, scrim tap or Back to close, title row with a close button, dense radio rows): the player's Audio, Decoder and Playback speed panels, and the library's Sort panel (Folders and Videos). Shared header parts live in `ui/components/PanelParts.kt`. Nothing uses `BlackBottomSheet` any more; it is kept only as the base for future use. **Not changed:** the Settings choice dialogs, Rename, File info, the resume prompt and the partial-file warning are still centred dialogs. **Checked:** on the emulator only (landscape and portrait, Sort, Decoder, Audio, Speed and Subtitles); not yet on the Moto G52 or vivo.
- **No overflow menu in the player (2026-12-15, on request; changes §5.2.8):** the ⋮ menu is gone. **Play as audio** (headphones icon) and **Decoder** (chip icon) are plain buttons next to lock, audio and subtitles: in the title row in landscape, and in the second top row in portrait (speed on the left, lock / audio / subtitles / play as audio / decoder on the right). The `MenuOpen` action and the code that held the controls open while the menu was showing were removed with it. The library's multi-select bar still has its own ⋮ menu. **Checked:** on the emulator in landscape and portrait (layout, the decoder button opens the Decoder panel, the headphones button sends the app to the background and switches the video track off). **Not checked:** the Moto G52 or the vivo, a phone narrower than the emulator (the portrait row is about 296 dp), and that sound keeps playing after Play as audio (no audio output could be heard from here).
- **Current values on the player buttons (2026-12-15, on request; changes §5.2.8):** two buttons that hold a setting now show it as text, like the speed chip already did, so it can be read without opening anything. **Decoder** is text only, `HW` or `SW` (it replaced the chip icon; the TalkBack description reads "Decoder: Hardware" or "Decoder: Software"). **Aspect** keeps its icon and shows the current value beside it (`Fit`, `Crop`, `Stretch`, `100%`, `Auto`, `4:3`, `16:9`, `2.39:1`, ...), on one line with an ellipsis so a long value cannot move the centred transport. Icons stay for actions (lock, audio, subtitles, play as audio, rotate); text is for settings that have a value (speed, decoder, aspect). **Checked:** on the emulator in landscape and portrait, including the widest ratio (`2.39:1`) in the portrait bottom-left corner, and the decoder label flipping to `SW` after choosing Software. **Not checked:** the Moto G52 or the vivo, a phone narrower than the emulator, and large system font sizes (where the aspect text may be cut). **Wording:** the README no longer compares the app to another player by name, and two code comments say "gesture-driven" instead; there is no mention of another player in any user-visible string or the manifest.
- **Search inside a folder (2026-12-15, on request; extends §5.1.3):** the folder's video list has a search icon in its top bar. Tapping it replaces the title with a search field that filters the folder's own videos by name as you type (case-insensitive, same matching as the all-folders search). Unlike the all-folders search, a blank query shows the whole folder, and the folder's sort order is kept. Closing the field with its back arrow clears the filter; the cross clears the text only. A filter with no match shows "No videos match your search". The filter is saved, so it survives rotation. **Checked:** on the emulator (filter, clear, no-match message, close, rotation) and by unit tests for the filter. **Not checked:** the Moto G52 or the vivo, grid view with a filter, selection while filtered, and the Android system back button, which does not yet close the field before leaving the folder.
- **Time on the seek bar: total or remaining (2026-12-15, on request; extends §5.2.8):** the right-hand time on the player's seek bar can show the video's **total length** (default) or the **remaining time** counting down with a minus sign (`−0:59`). The choice is a new **Time on the seek bar** setting under Settings → Gestures and controls, shown inline as two radio buttons (no dialog), via the new `SettingsRadioGroup` row in `ui/components/SettingsComponents.kt`. `TimeDisplay` is a new DataStore key (`timeDisplay`) not in §5.5. The remaining time rounds *up* to the next second while the elapsed time rounds down, so the two always add up to the length; at the very end it reads `0:00`, never `−0:00`. **Checked:** on the emulator in landscape (the setting saves, the seek bar counts down, and elapsed + remaining was exactly the clip length in five readings) and by unit tests (248 pass). **Not checked:** the Moto G52 or the vivo, dragging the thumb with Remaining time on, and a video longer than an hour.
- **Renamed OffPlay → OwnPlay (2026-12-15, on request):** the user-visible name is now **OwnPlay** everywhere: `app_name`, the two strings that named the app (permission rationale, unreadable-file error), the theme style (`Theme.OwnPlay`, renamed together with its `AndroidManifest.xml` reference), Gradle `rootProject.name`, the README, and three code comments. **Not changed then:** the package / `applicationId` (changing it would install as a separate app and drop saved settings and watch progress), the GitHub repository name, and older Deviations entries above, which are kept as written history.
- **Time on the seek bar is a switch (2026-12-15, on request; replaces the radio choice above):** Settings → Gestures and controls has one switch, **Show remaining time**. Off (the default) shows the video's total length on the right of the seek bar; on shows the time left, counting down with a minus sign. The switch's subtext says which the player is showing now ("The player shows the video's total length." / "The player shows the time left, counting down."). The stored setting and the rounding are unchanged. The radio group component (`SettingsRadioGroup`) was removed as unused. **Checked:** on the emulator (default is Total and the subtext says so, toggling on saves `REMAINING` and the subtext updates) and by unit tests. **Not checked:** the Moto G52 or the vivo, and how the player looks with the switch on.
- **Gesture tutorial (2026-12-15, on request; a decision on §7.3):** the first time a video plays, the player runs a one-time, step-by-step tutorial for the gestures and the two hidden long-presses only (no button labels): brightness swipe (left half), volume swipe (right half), horizontal scrub, double-tap a side, double-tap the middle, single tap, pinch, long-press the aspect button, and long-press Unlock (shown only when *Unlock* is set to *Long press*, since tap is the default). Each step outlines the area it uses and shows a small card ("2 of 8", what to do, **Skip tutorial**, **Next** / **Done**). Gestures stay live: doing the gesture for real completes the step (`TutorialSteps`, a pure, unit-tested state machine); Next passes it; Skip ends it. The video is paused while the tutorial runs, and when it ends the zoom is reset and the video returns to its position and play state. It is saved as seen (`gestureTutorialSeen`, a new DataStore key not in §5.5); Settings → Gestures and controls → **Show gesture tutorial again** clears it. **§7.3** forbids onboarding carousels and popups; this is judged not to be one because it runs once, is skippable at every step, and each step is practice on the real player rather than a slide. **Side effects:** practice steps change real state (brightness, volume, and the aspect long-press flips the saved aspect-button set); they are not undone. **Checked:** on the emulator in landscape only (every step's layout; brightness, volume, scrub, side double-tap, single tap and aspect long-press each advanced their step; Next passed the pinch step; the video stayed paused and resumed after the last step), and by unit tests. **Not checked:** a real two-finger pinch, the unlock step, Skip tutorial, that it stays off after a restart, the Settings reset row with this version, portrait, TalkBack, the Moto G52 and the vivo. One middle double-tap on the emulator did not register on the first try (a second one did); cause not found.
- **Colour themes and Material You (2026-12-16, on request; supersedes "no light theme" and "no dynamic colour" in §7.2 and §10, and the single-palette rule in §7.1):** the app's colours come from a `Palette` (`ui/theme/Palette.kt`) instead of fixed constants. The tokens in `Color.kt` (`Black`, `Surface1`, `Divider`, `OnBlack`, `OnBlackMuted`, `Accent`, `Warn`, `ErrorRed`, plus `OnAccent`) keep their names but return the active palette's value, so they can only be read in composition; `Black` means "the page colour" and `OnBlack` "primary text" in every theme. Settings → Appearance → **Theme** lists five choices (`ThemeChoice`, a new DataStore key `themeChoice` not in §5.5): **Black (AMOLED)** is the original look and the default; **Midnight** (deep navy `#0B1220` page, `#131C2E` cards); and three **Material You** choices that take their colours from the wallpaper through `dynamicDarkColorScheme` / `dynamicLightColorScheme` (available because minSdk is 33): **Material You (dark)** always dark, **Material You (light)** always light, and **Material You (follow system)**, dark exactly when the phone is. The fixed grey **Dark**, **Light** and **Follow system** palettes stay in the code as the fallback when no wallpaper colours exist, but are not offered in the picker. Saved names from the earlier test builds (`DARK`, `LIGHT`, `SYSTEM`, `MATERIAL_YOU`) fall back to AMOLED. `wallpaperIsDark()` and `paletteFor()` are pure and unit-tested. **Accent colour:** Settings → Appearance → **Accent colour** (`AccentChoice`, DataStore key `accentChoice`, also not in §5.5) replaces the palette's accent with Green, Purple, Orange, Pink or Teal on every theme, Material You included, since it is applied last; *Theme default* keeps the palette's own. Each accent has a lighter variant for dark palettes and a darker one for light palettes, so it keeps 7:1 on the page and on cards, and so does the text on it (tested for Dark, Midnight and Light; on AMOLED it is held to 4.5:1, like the rest of that palette). **The player screen is always the AMOLED palette**, with the chosen accent, because video sits on black and a white controls bar over a film hurts the picture. `WindowAppearance` sets the status and navigation bar icon colour and the window background to match the palette and restores them on leaving the theme. `MainActivity` draws nothing until the saved choice has loaded, so a saved light theme does not flash the default first. **Contrast:** Dark, Midnight and Light are tested at 7:1 for text, muted text, accent and error on both the page and cards, as §7.3 asks. The original AMOLED palette is kept exactly and is measured just under 7:1 in three places (error red on black 6.94, muted text on a card 6.91, accent on a card 6.79), so it is held to 4.5:1 in the tests; closing that gap would change its look and is a separate decision. Material You has **no** 7:1 check: its contrast is whatever Android gives dynamic colour. **Not checked on a device:** any theme or accent colour on any screen (nothing from this change was run on a phone or the emulator), the light themes on the library, Settings and side panels, the thumbnail pills and the selection veil on white, the first-frame colour before the saved choice loads (the window still starts black from `themes.xml`, so a saved light theme may flash dark for an instant), Material You with a real wallpaper, the system bar icons, and the Moto G52 and the vivo. Hard-coded colours still outside the palette: subtitle yellow `#FFE14D`, the scrub-preview green `#4CD964`, and the black scrims, the subtitle outline and the video-cover boxes, which are meant to stay black.
- **Material motion and system fit (2026-12-16, on request; extends §7.3 and the theming entry above):** three changes. **Predictive back** is switched on (`enableOnBackInvokedCallback="true"`); the two `BackHandler`s (the player's locked-toast and exit, and the selection clear) are unchanged and still take precedence. **Shared-axis transitions** (slide and fade, 300 ms) apply to the folders, folder videos, search and Settings routes. The player keeps its own window motion and is not given the slide. **First-frame colour:** the window colour of the last palette shown is cached in `SharedPreferences` (`FirstFrame`) and read before the first frame, so a saved light theme no longer starts on black. The Android 12+ splash is still set in `themes.xml` and stays black, because a theme XML cannot follow a runtime choice. The cache is only a convenience; DataStore stays the source of truth. **Launcher:** a dedicated one-colour monochrome layer (`ic_launcher_monochrome`) so the system can tint the icon with the wallpaper colour when themed icons are on. **Not changed:** corner radii (the app hard-codes `RoundedCornerShape` in about 30 places and the theme's `Shapes` are unused, so a change would be broad and needs a visual check); large collapsing top bars (a visible style change, to be chosen on a screen); bottom navigation and a floating action button (the app has no tabs or create action). **Reduce motion:** already honoured by Compose (its window recomposer reads the system animation scale), so no code was added. **Checked:** unit tests (289) and the debug build. **Not checked on a device:** predictive back animations and that both `BackHandler`s still behave under it, the transitions on screen, the first-frame colour on a saved light theme, the monochrome icon when themed icons are on, and the Moto G52 and the vivo.
- **Open source licences screen (2026-12-16, on request; supports the GPL-3.0 decision above):** Settings → About → **Open source licences** (`feature/licences/`) shows why OwnPlay is GPL-3.0, a link to the source (`https://github.com/shuraif/OffPlay`), a link to the GPL-3.0 text, and the libraries that ship in the release build with their licence. The list is data in `OpenSourceLibraries.kt`, built from the resolved `releaseRuntimeClasspath` on 2026-12-16 (193 artifacts, grouped by publisher) with licences read from each library's POM: all Apache-2.0 except NextLib (`nextlib-media3ext`, GPL-3.0, bundling FFmpeg), which is flagged as the library that requires OwnPlay to be open source. Tapping a row opens the library's page with `ACTION_VIEW`, which needs no `INTERNET` permission; if no app can open it, a toast says so. **Refresh the list when a dependency is added** (a test checks the flagged GPL library still matches `libs.versions.toml`, but it cannot detect a new one). **Not confirmed:** JSR-305, Guava `failureaccess`, `javax.inject`, JetBrains annotations and JSpecify publish no licence in their POM, and their individual licences were not checked from source; confirm before a public release. Patent licensing (HEVC, DTS, Dolby) is a separate question and is not covered. **Checked:** unit tests (295) and the debug build. **Not checked on a device:** the screen itself, that the links open in a browser, and the Moto G52 and the vivo.
- **targetSdk 35 → 36 (2026-12-17, on request; Google Play requires API 36 targets):** `app/build.gradle.kts` and §2/§3.2 now say 36. The manifest already had `enableOnBackInvokedCallback="true"` (predictive back is default-on at 36), `enableEdgeToEdge()` (the edge-to-edge opt-out is gone at 36) and the `configChanges` list, so no code change was needed. **Behaviour change to know about:** on displays with a smallest width of 600 dp or more (tablets, unfolded foldables, desktop windows), Android 16 ignores `screenOrientation` and `requestedOrientation` and `resizeableActivity=false`; the player's portrait/landscape-by-video-shape lock and the rotate button therefore do nothing there, and the app follows the window shape instead. Phones are unaffected. **Checked:** `assembleDebug`, `testDebugUnitTest` and `processReleaseManifest` pass. **Not checked on a device or emulator** (none was connected): the player on an API 36 phone, a large-screen or foldable emulator (rotate button, layout in a freely resized window, PiP). The merged release manifest was re-read and still lists exactly the four allowed permissions.
- **Package renamed `dev.blackout.player` → `com.ei.ownplayer` (2026-12-17, on request):** `namespace`, `applicationId`, every `package`/`import`, the source folders (`kotlin/com/ei/ownplayer`), and the Room schema folder (`app/schemas/com.ei.ownplayer.data.db.PlayerDatabase`) were renamed, and the leftover "Blackout" names went with it: `BlackoutApp` → `OwnPlayApp`, `BlackoutTheme` → `OwnPlayTheme`, and the title and text of this file. Earlier entries above that say `dev.blackout.player` were rewritten to the new name. **Consequence:** the new `applicationId` installs as a **separate app** from any build with the old id; saved settings, watch progress and the default-player choice do not carry over, and the old app must be uninstalled by hand. Release signing and any published listing are tied to the old id and need attention before a public release. The `Black*` UI components (`BlackScaffold`, `BlackDialog`, ...) describe the AMOLED look, not the old name, and keep their names.
- **Release signing and app bundle (2026-12-17, on request; replaces the `keystore.properties` idea in Milestone 4):** `app/build.gradle.kts` creates a `release` signing config from the Gradle properties `MYAPP_UPLOAD_STORE_FILE`, `MYAPP_UPLOAD_STORE_PASSWORD`, `MYAPP_UPLOAD_KEY_ALIAS` and `MYAPP_UPLOAD_KEY_PASSWORD` (read from `~/.gradle/gradle.properties`, or the same names as environment variables). With none set, the release build stays unsigned, which is what the CI workflow expects (it signs with `apksigner` afterwards). `splits.abi` is switched off when a bundle task is requested (`bundleRelease`), because Play builds the per-ABI APKs from the `.aab` itself; `assembleRelease` still produces the four APKs. `app/release.keystore` is git-ignored (`*.keystore`) and was never committed. **Checked:** `bundleRelease` builds `app-release.aab` (14.6 MB), `jarsigner` verifies it, and it holds the FFmpeg libraries; `assembleRelease` still makes the four APKs. **Not checked:** an upload to Play Console, and the CI workflow with this change (it should behave as before because no signing properties exist there).
- **Notification permission asked at background audio, not at first video (2026-12-17, on request; refines §5.1.1):** `POST_NOTIFICATIONS` is no longer requested when the player opens. It is requested the first time the user either taps **Play as audio** in the player (the app goes to the background after the system dialog closes, whatever the answer) or switches Settings → **Background play** from *Off* to another mode (the setting is saved whatever the answer). Still at most once per process and only while not granted (`NotificationPermission.shouldAsk`). Without the permission the sound still continues; only the notification controls are missing. **Checked:** `assembleDebug`. **Not checked on a device:** the dialog timing in both places, and a "Don't allow" answer.
- **Play rating prompt (2026-12-20, on request; an exception to §3.4 and §7.3, and a licence caveat on the GPL-3.0 decision):** the app asks Google Play to show its in-app rating dialog after the **2nd** and then the **10th** watched video, using `com.google.android.play:review-ktx:2.0.2` (the one added dependency; it pulls in `play-services-tasks`, `play-services-basement` and `play:core-common`, which §3.4 forbids by name, and is closed source). **A watched video** (`PlayCountPolicy`) is one with at least 60 s of real playing time, or a short clip played to its end after at least 10 s (or half its length); it is counted once per service run by `ProgressTicker`, and stored as `completedPlaybacks` in DataStore. **When:** `ReviewPrompter` runs only while the Folders or Folder-videos screen shows, 1.5 s after arriving, never over a video or Settings; the milestone is marked handled (`reviewPromptsHandled`) once Play accepts the request, and a user who passes both milestones in one go is asked once. **Google's rules kept:** only the official flow, no "do you like the app?" step before it, nothing offered for a rating, and no logic that assumes the dialog appeared (Google has a quota and never says whether it was shown). **Limits:** the dialog appears only for builds installed from Google Play; the GitHub / Apps-repo APKs and sideloads never show it (the request fails and is skipped silently). **Licence:** Google's Play libraries are proprietary; they are listed on the licences screen as such. Linking a closed library into a GPL-3.0 app is a legal grey area, and F-Droid will not accept it. Before a public release decide whether to move it into a Play-only product flavour. No merged permissions changed: the release manifest still lists exactly the four; R8 needed `-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite`. `completedPlaybacks` and `reviewPromptsHandled` are new DataStore keys not in §5.5. **Checked:** unit tests, `assembleDebug`, and an R8 `assembleRelease` (4 APKs). **Not checked:** the dialog itself (it needs an install from Google Play, e.g. an internal-testing track), the Play quota behaviour, and the failure path on a device.
- **Selection actions in a bottom bar, with Copy and Move (2026-12-20, on request; changes §5.1.4):** while videos are selected the actions sit in a bar at the bottom of the screen instead of the top bar's ⋮ menu: Share, Copy, Move, Watched/Unwatched, Info, Rename, Delete (a narrow phone scrolls the row). Info and Rename stay for one video only. **Copy / Move** open a side panel of folders (`DestinationPolicy`): folders that already hold a video, minus the one all selected videos are already in, plus **New folder** (made under `Movies/`) and **Other location…**. **Through MediaStore** (the list, and a picked folder on phone storage under `Movies`, `DCIM` or `Pictures`; `Download` for Copy only): Move changes the folder of the same MediaStore row, so the video keeps its id, progress and thumbnail and no bytes are copied; Copy streams the file in 256 KB chunks into a pending row after a free-space check, and a failed or cancelled copy deletes its half-written row. A name already used gets ` (1)`, ` (2)`. **Other location…** opens the system folder picker (`OpenDocumentTree`), which grants write access to that one folder and needs no manifest permission: Copy writes into it; Move there is copy-then-delete, with one system confirmation for the originals, and an original is never deleted unless its copy finished. **Limits:** a move through the picker makes a new file, so its watch progress is not carried over (the originals' progress rows are dropped when they are deleted); the picker cannot choose the storage root, an SD card root, `Download` itself or `Android/data`; the free space of a picked folder is unknown up front, so a full disk is caught as it happens. A folder picked on phone storage that MediaStore accepts takes the fast path above, so a move there keeps progress. **Checked on the emulator (API 37):** Copy (new row, same size; a second copy got ` (1)`), Move (same row id changed folder), the Copy and Move panels hid the right folders, Copy through the picker into `Documents/Dest` (system access prompt, file written, library picked it up), Move through the picker (copy made, delete prompt, original removed on Allow; both kept on Deny, with the message "The original was kept"). **Not checked:** Cancel and the progress dialog (copies finished in under a second), the "no free space" message, a partial failure in a batch, New folder, the search screen, landscape, TalkBack, a real device, an SD card, and moving files OwnPlay does not own (the system write-consent prompt).
- **Folder icons by kind (2026-12-20, on request; extends §5.1.3):** the folders list no longer shows the same icon for every folder. `FolderKindPolicy` (pure, unit-tested) guesses a kind from the folder's path and name: Camera (`DCIM`), Screen recordings, Downloads, WhatsApp, Telegram, other messaging apps (Signal, Instagram, Snapchat, ...), Movies, or Other. `FolderRow` draws the accent-coloured folder shape at 48 dp with the kind's glyph cut into its body in the page colour; **Other** stays a bare folder. Glyphs are Material icons already in the app (`material-icons-extended`); nothing new is bundled and there is no new dependency or manifest entry. TalkBack reads one label per kind ("Camera folder", ...). The guess can be wrong: a folder the user names "WhatsApp" gets the WhatsApp glyph, and an app that changes its folder in an update loses its icon until the rules are updated. **Known risk, decided to keep:** the WhatsApp glyph is a trademark. Meta's brand page says to use only the official files, not to recolour or modify the logo and not to combine it with other graphics; ours is recoloured (page colour on accent) and sits inside a folder shape. Google Play's Impersonation policy covers in-app elements and its Intellectual Property policy bars another party's logo "without permission". We judged the risk low (a small label on a folder row; it does not claim to be WhatsApp's app or use the name as ours) and the Material licence (Apache-2.0) covers copyright, not trademark. This is **not legal advice and was not checked with Play or Meta**. If a store review or Meta objects, switch `FolderKind.WHATSAPP` to the generic chat glyph (one line in `FolderRow.kt`). The Telegram glyph is Material's generic "send" plane, not Telegram's logo. **Checked:** unit tests, `assembleDebug`, and on the emulator (API 37) every kind with a test folder (Camera, Screen recordings, Download and Clips, Movies, Telegram, WhatsApp, and the plain Pictures folder). **Not checked:** a narrow phone, large system fonts (rows are 8 dp taller), TalkBack, a real device, and the real WhatsApp and Telegram folder layouts on a phone (the emulator used `Movies/WhatsApp Video` and `Movies/Telegram Video`; the unit tests cover `Android/media/com.whatsapp/...` and `Telegram/Telegram Video/`).
- **Grid view for folders (2026-12-20, on request; extends §5.1.3):** the folders screen has the same list / grid toggle as the folder-videos screen, in its top bar between Search and Sort. The grid (`FolderGridCell`) shows the kind icon from the folder-icons entry above at 72 dp, centred, with the name (two lines at most), the video count and the total size under it, and the NEW badge in the cell's top-right corner; columns are adaptive (at least 140 dp wide). The folder path is not shown in the grid (the list still shows it). The choice is a **new DataStore key `folderViewMode`, not in §5.5**, kept apart from `libraryViewMode` so folders can be a grid while videos stay a list; it defaults to list and an unknown saved value falls back to list. `FolderIcon` now takes a size and scales its glyph with the folder. **Checked:** unit tests (a new one for the two keys being separate), `assembleDebug`, and on the emulator (API 37): the toggle switches list and grid, the choice survives restarting the app, folders sort as before in the grid, and landscape fills the width with six columns. **Not checked:** a narrow phone, large system fonts (a long folder name wraps to two lines and then cuts off), TalkBack on the grid, pull-to-refresh in the grid, and a real device.
- **List / grid switch is animated (2026-12-20, on request; extends §7.3):** switching between the list and the grid, on the folders screen and the folder-videos screen, now rearranges the items instead of only fading. A folder's icon and name, and a video's thumbnail and title, glide and resize from their place in the list to their place in the grid (or back), using Compose shared-element bounds (`sharedInViewSwitch`, with the same key on the row and the cell). Everything else in the row or cell (path, count, size, NEW badge, date) cross-fades over 200 ms in and 120 ms out. The motion is a damped spring. The whole switch is in `ViewModeTransition`, which follows the system animation scale, so it is skipped when animations are off (reduced motion, §7.3). Scroll position is not carried between the two layouts, as before. **Checked:** `assembleDebug` and unit tests, and on the emulator (API 37) at 30x slow motion on the folders screen: mid-switch frames show the icons and names in flight between the list and grid positions. **Not checked:** the folder-videos screen (same code path, not yet captured), how it looks at normal speed (the emulator has animations switched off), a long list, a slow phone, selection mode while switching, the search screen (it has no toggle), and a real device. The spring values are a first guess.
- **Library screen animations (2026-12-20, on request; extends §7.3 and the list/grid entry above):** six small motions on the folders, folder-videos and search screens, all following the system animation scale (skipped when animations are off, so reduced motion is honoured). (1) **Selection action bar** slides up from the bottom edge when selecting starts and back down when it ends (`SelectionBarSlot`, which keeps the last count and labels while it slides out). (2) **Top bars** fade into one another: title / search / selecting on the folder-videos screen, search field / selecting on the search screen. (3) **Selected item:** the dark veil fades in over 160 ms and the check mark pops with a small spring. (4) **Rows move to their new place** when the list changes (delete, rename, move, re-sort, filter) through `Modifier.animateItem()` on every row and cell. (5) **Folder search field** grows in from the right edge when the bar opens. (6) **Screen states** fade (180 ms) between the empty message and the list (`StateCrossfade`); the search screen fades between its idle, no-results and results states. The **resume bar** under a thumbnail eases to its value over 450 ms. The key given to `StateCrossfade` is a small state name (a boolean or enum), never the data, so editing a video does not trigger a fade. **Not done:** the "N selected" count does not tick between numbers (it just changes), and no loading spinner was added (the app has no loading indicator; the loading state is the empty list). **Checked:** unit tests and `assembleDebug`; on the emulator (API 37) at 15x to 40x slow motion: the action bar mid-slide in and mid-slide out, the top bars overlapping mid-fade, folders rows in flight after a re-sort, and the search field in place after opening. **Not checked:** any of it at normal speed, the search field's growth itself (my mid-frame was taken before it started), the resume-bar fill, the check-mark pop, the empty-state fade, the global search screen, a long list or slow phone, TalkBack, and a real device. All timings are first guesses.
- **Progress and dialog animations (2026-12-20, on request; extends §7.3):** three motions on the copy / move flow and the snackbar, all following the system animation scale (skipped when animations are off). (1) **Copy / move progress** eases between updates over 220 ms, so the bar moves smoothly rather than in the roughly ten steps a second the transfer reports; the file name fades to the next file's name over 160 ms instead of changing in one frame. (2) **Destination panel** rows arrive one after another: each fades in over 180 ms and rises 8 dp over 220 ms, starting 30 ms after the one before (`StaggeredIn`), with the delay capped at eight rows so a long list never keeps the last row waiting. (3) **Snackbar** slides up half its height while fading in over 220 ms and drops away over 160 ms (`BlackSnackbarHost`). The resume bar under a thumbnail was animated in the previous library entry, not here. **Checked:** unit tests and `assembleDebug`; on the emulator (API 37) at 25x slow motion, the destination panel mid-stagger (first row in, the rest not yet) and fully arrived. **Not checked:** the copy progress bar easing and the file name fade (a copy of the 10 KB test clip finishes too fast to catch, and the large test file was removed), the snackbar's entrance (not captured), normal speed, a long list, a slow phone, TalkBack, and a real device. All timings are first guesses.
- **Settings animations (2026-12-20, on request; extends §7.3 and the colour-theme entry above):** two motions, both following the system animation scale (skipped when animations are off). (1) **Theme and accent change cross-fades the whole app:** each colour of the active `Palette` eases from the old value to the new one over 320 ms inside `OwnPlayTheme` (`eased()`, `animateColorAsState`), so the screen, cards and text blend instead of snapping. Dark or light is a switch and changes at once, since it cannot be blended. The window background and the saved first-frame colour follow the target at once, so they are written once per change, not on every animation frame. (2) **Setting summaries fade:** a row's current value ("Off", "Audio only", "The player shows ...") cross-fades to its new text over 180 ms (`SettingsRowText` in `SettingsComponents.kt`). **Checked:** unit tests and `assembleDebug`; on the emulator (API 37) at 12x slow motion: the Theme dialog and the Settings screen mid-change while the colours blend (the dialog and the Midnight background blending into AMOLED black), and the Background play choice list. The stored theme and background setting were written as chosen. **Not checked:** the summary fade itself at a frame that shows old and new text together (I did not capture that frame), normal speed, the player and the library mid-theme-change (their colours follow the same palette, not yet looked at), a light theme or Material You change (the wallpaper palette is not on this emulator), the first-frame colour on a real phone, TalkBack, and a real device. Timings are first guesses.
- **Default theme is Midnight with the Green accent (2026-12-20, on request; changes the colour-theme defaults above):** a new install opens in **Midnight** (`ThemeChoice.MIDNIGHT`) with the **Green** accent (`AccentChoice.GREEN`), instead of Black (AMOLED) with the theme's own blue. The defaults are set in `Settings`, the Settings screen's own state, and the saved-value fallbacks, which the tests pin. Black (AMOLED) stays available and is no longer labelled "the default". The "Theme default" accent is now labelled "Theme default (blue)". The window and splash colour follow the default: a new colour `midnight_background` (`#0B1220`, the Midnight page colour) replaces black in `themes.xml`, so a fresh install does not flash black before the navy theme loads. The player keeps its own black palette. **Contrast:** Midnight with Green is held to 7:1 for the accent, text and muted text on the page and on cards, and the text on the accent (a new unit test), since it is what every new install sees. **Checked:** unit tests pass, `assembleDebug` builds, and on the emulator (API 37) after clearing the debug app's data, a fresh launch shows Midnight with green accents (the folder icons, NEW badges and the navy page). **Not checked:** the window colour on the first frame of a real launch (the emulator showed the settled screen), a light or Material You change, and a real device.
- **Player animations (2026-12-20, on request; extends §5.2.8 and §7.3):** four small motions in the player, all following the system animation scale (skipped when animations are off). (1) **Play / pause icon** cross-fades with a slight scale (0.8 → 1) between play, pause and replay (160 ms in, 100 ms out). (2) **Speed, decoder and aspect values** cross-fade when the value changes (140 ms in, 100 ms out), so 1.0x → 1.25x and HW → SW read as a change. (3) **Unlock button** pops in with a damped spring (from 70% size) and shrinks out, so the one way out of the lock reads as a button. (4) **Gesture tutorial card** fades to each new step (220 ms in, 160 ms out), keyed on the step, so every step change animates. The tutorial's highlight is not animated: it appears per step as before. **Not done:** an animated move of the card between sides (Compose has no animated alignment, so the step change is a cross-fade instead). **Checked:** unit tests and `assembleDebug`; on the emulator the player opens and shows the first tutorial step with its controls. **Not checked:** the four motions themselves (the emulator tutorial was on screen but not captured mid-change), the Unlock pop (the lock step was not reached), normal speed, portrait, TalkBack, and a real device. Timings are first guesses.
- **Brightness and volume indicators on the opposite side (2026-12-20, on request; changes §5.2.2):** the vertical pill that shows the level while swiping now appears on the side **opposite** the swipe, so the finger never covers it. Brightness (the left half of the screen) shows its pill at the right edge; volume (the right half) shows it at the left edge. Only the placement changed (`PlayerScreen.Indicators`); the gesture halves, the level maths and the pill itself are unchanged. **Checked:** unit tests and `assembleDebug`; on the emulator (API 37, landscape) a slow swipe on the left half showed the brightness pill at the right edge (80%), and a swipe on the right half showed the volume pill at the left edge (67%). **Not checked:** portrait, a phone narrow enough for the pill to meet the system gesture area, a left-handed layout (there is none), TalkBack, and a real device.
- **Folder name travels into its video list (2026-12-20, on request; extends §7.3 and the shared-axis entry above):** opening a folder from the folders screen now glides the folder's name from its row (list or grid) into the title of that folder's video list, and back when you leave, instead of both screens only sliding. The whole navigation host sits in one `SharedTransitionLayout`; the folders and folder-videos routes hand their screen the scope (`ProvideNavScope`), and the folder's name carries the same key on both screens (`sharedAcrossScreens(folderNameKey(id))`, a damped spring, `ScaleToBounds`). Everything else keeps the normal slide and fade. It follows the system animation scale, so it is skipped when animations are off, and outside the host (previews, tests) the marker does nothing. Only the title in the normal top bar is shared: while searching or selecting the title is not on screen, so nothing travels. The search, settings, licences and player routes are not shared. **Predictive back: nothing added.** Navigation 2.9.5's `NavHost` already follows the back gesture with the existing enter and exit transitions, and the two `BackHandler`s (player and selection) still take precedence; a custom shrink-away was left out because it would replace the library's own handling and touch both handlers. **Checked:** unit tests and `assembleDebug`; on the emulator (API 37, portrait) at 20x slow motion, a mid-transition frame shows the M3 folder's name leaving its row and moving toward the title while the video list fades in. **Not checked:** the return trip (my one frame was taken too late to show it), the grid layout's name travelling, a real back gesture (an adb back key is not the gesture, so the predictive preview was not exercised), normal speed, TalkBack, and a real device. The spring values are a first guess.
- **Folder grid is three columns on phones (2026-12-20, on request; changes the folder grid in the list / grid entry above):** the folders grid used an adaptive 140 dp minimum, which gives two columns on a phone narrower than 420 dp, so a 360 dp phone showed two columns while a wider emulator showed three. The grid now uses a fixed column rule (`FolderGridColumns`): at least three columns, and more on wider windows (landscape, tablets, unfolded foldables), each cell at least 140 dp wide. The folder-videos grid is unchanged. **Checked:** unit tests and `assembleDebug`; on the emulator set to 1080×2400 at 480 dpi (360 dp wide, like the device that showed two columns), the folders grid shows three columns. **Not checked:** the exact column count on your device, landscape and tablet widths, and a real device.
- **Hardware is marked as recommended (2026-12-20, on request):** the two lists where the decoder is chosen (Settings → Playback → Decoder, and the player's Decoder panel) show **"Hardware (recommended)"**. The plain name **"Hardware"** stays everywhere else: the Settings summary, the player's `HW` / `SW` chip, the "Decoder: Hardware" snackbar and the TalkBack text. The label comes from a separate `pickerLabelRes()` (new string `decoder_hardware_recommended`), so the shared `labelRes()` is unchanged. No default or behaviour changed: Hardware was already the default. **Checked:** unit tests and `assembleDebug`; on the emulator the Settings dialog and the player's Decoder panel both show "Hardware (recommended)" with Software beneath it, and the Settings summary still reads "Hardware". **Not checked:** the TalkBack reading of the marked option, a real device, and other languages (the app has English strings only).
- **Rewind and forward buttons removed from the player (2026-12-20, on request; changes the controls-layout entry above and §5.2.8):** the ±N-second buttons (rewind and forward, N from the seek-step setting) are gone from the landscape controls. The transport row is now previous, play/pause and next in both orientations. Seeking is by double-tapping a side of the picture (§5.2.5, with the same seek step), by the seek bar, and by sliding across the picture; TalkBack still gets both seeks as custom actions on the play button, which before applied to portrait only and now applies in both, so no function is gesture-only (§7.3). `TransportButtons` no longer takes a `seekButtons` flag. **Checked:** unit tests and `assembleDebug`; on the emulator (API 37, landscape) the controls list shows Previous video, Replay and Next video with no Rewind or Forward button, and a double-tap on the right side moved the seek bar. **Not checked:** the size of the seek jump from a double-tap in isolation (my test was a replay plus a tap), the TalkBack actions on the play button, how the centred row looks with three buttons on a phone narrower than the emulator, and a real device.
- **"When a video ends" setting (2026-12-20, on request; adds a choice next to Resume playback):** Settings → Playback has a new row, **When a video ends**, with three choices (`AfterVideoEnds`, a new DataStore key `afterVideoEnds` not in §5.5, default **Play the next video**): **Play the next video** goes on to the next video in the folder's queue and stops after the last one, **Stop** pauses on the last frame of every video and shows Replay and the controls, and **Back to the list** closes the player (the same exit as the Back button) once a video ends. **No countdown** was added, on request, so Play next stays instant. The default is today's behaviour: the queue already advanced by itself, which I had wrongly said it did not until a test showed it moving to the next video. How it works: `PlaybackService` sets `pauseAtEndOfMediaItems` on the player for Stop and Back to list (and re-applies it when the player is rebuilt for a decoder change), so the video stays on its last frame and the screen can act on it; `PlayerViewModel` treats that pause as "ended" (Replay shows, a tap replays that video) and, for Back to list, sends a one-off `LeaveAfterEnd` effect, at most once. "Play as audio" is never closed this way, so sound keeps going. **Checked:** unit tests (a new settings test) and `assembleDebug`; on the emulator (API 37) with a folder of three 20-second videos: **Play the next video** moved from the first video to the second by itself; **Back to the list** closed the player and returned to the list (the media log showed a pause at the end of the item); **Stop** stayed on the first video, paused at 20 s, with Replay shown on the controls. **Not checked:** Back to list and Stop on the last video of a folder, a video opened from another app (a queue of one or the folder's siblings), the notification and lock-screen controls, a decoder switch while the setting is Stop, TalkBack, and a real device.
- **A tap just after going back could open the wrong video (2026-12-21, bug fix; reworked 2026-12-22, the tap is held, not lost):** from the folders list, open a folder, go back, and tap another folder within about a third of a second, and the player opened a video instead of the folder: the screen sliding out (the folder's video list) stays on screen and touchable for the whole 300 ms transition, on top of the folders list, so the tap landed on it and opened the video at that position. It is older than the animation work (same window on the build before the folder-name transition). **First fix (2026-12-21):** `IgnoreTouchesWhileLeaving` swallowed every touch on the leaving screen. That stopped the wrong video but lost the tap, so the user had to press a folder twice. **Reworked fix (2026-12-22):** the leaving screen still swallows its touches at the first pass, but a single tap made in that moment (finger down and up, no drag, one finger) is **held** (`HeldTap`) and, when the screen is gone, replayed on the activity's view as a fresh press and release at the same place, so it lands on the folders list the user was looking at. The tap is late by the rest of the transition (up to about 300 ms), never lost and never opens the wrong thing; drags, long presses and multi-finger touches are dropped. Two approaches were tried and did not work: handing the touch to the screen below (a consumed touch is hidden from it too) and shrinking the leaving screen to 0x0 (it was still hit). All six routes go through it. **Checked on the emulator (API 37, portrait):** Back-key then a tap at 0.03, 0.06, 0.1, 0.3, 0.5 and 0.9 s opens the folder under the finger (Clips) each time; the original bug (the video list's thumbnail opening a video) does not return. **Not checked:** a tap in the same instant as Back (0 ms: the player opened, because the screen had not started leaving yet; a person cannot tap that fast), a back-swipe, the player, settings and search routes under the same test, TalkBack, the replayed tap on a screen that is itself changing, and a real device. Unit tests pass (the code has no unit test of its own: it needs a running window).
- **Edge-to-edge deprecated APIs removed from the theme on Android 15+ (2026-12-20, on request; Play flagged `Window.setStatusBarColor`, `Window.setNavigationBarColor` and `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`):** the three items that set them lived only in `res/values/themes.xml` (`android:statusBarColor`, `android:navigationBarColor` and `android:windowLayoutInDisplayCutoutMode` = `shortEdges`); the Kotlin code never calls them. The theme is now split by version: `values/themes.xml` (Android 13 and 14, API 33 and 34, where the system still draws the bars) keeps the three items as before, and **`values-v35/themes.xml`** (Android 15 and later) repeats the theme **without** them, since at target SDK 35+ the bars are transparent by default and these items are deprecated and have no effect. The window background, the splash colour and the two contrast switches (`enforceNavigationBarContrast`, `enforceStatusBarContrast`, not deprecated) are kept in both. `MainActivity` still calls `enableEdgeToEdge()` and the screens still handle insets themselves. **The Play report names two obfuscated classes (`d.q.a`, `d.p.b`), which I could not map to a library from here:** if the warning stays after this change, they are inside a dependency (AndroidX or another library), not in the app's own code or theme. **Checked:** unit tests, `assembleDebug` and `processReleaseResources` pass, and the built resources include `values-v35`. **Not checked:** how the app looks on Android 15+ on the emulator after the change (the shell tool was unavailable at that point), Android 13 and 14 at all (the only emulator image here is API 37), the cutout area on a phone with a notch, and whether the Play warning goes away (that shows on the next upload).
- **Scroll hint on the selection action bar (2026-12-21, on request; extends the bottom-bar entry above):** on a phone too narrow for all seven buttons (about 360 dp wide, where Rename is cut off and Delete is out of sight), the bar now shows a hint the first time: a soft fade over the right edge with a small chevron (`MoreOnTheRightHint`, described to TalkBack as "More actions, scroll right"), and, once, the row slides a little to the right and back after half a second, so the button at the edge visibly moves. The hint shows only while a real part of the row (at least 24 dp) is still past the right edge, so it does not appear on a screen where everything fits, and it goes once the row is scrolled to the end. **It stops for good after the first time the user scrolls the bar by hand:** the choice is a new DataStore key `selectionBarHintSeen`, not in §5.5, shared by the folder-videos and search screens. The hint's own nudge is not counted as the user's scroll. The nudge and the fade are skipped when system animations are off (the chevron still shows). **Checked on the emulator (API 37):** at 360 dp wide the chevron appears with Delete cut off; scrolling by hand removes it, makes Delete reachable and saves the flag; selecting again after a restart shows no chevron; at 448 dp wide no button is cut off and no chevron shows. **Order of the buttons (same change):** the bar is now **Share, Delete, Move, Copy, Watched/Unwatched, Rename, Info** (it was Share, Copy, Move, Watched, Info, Rename, Delete), so a narrow phone shows the common actions and hides the rare ones: at 360 dp Share, Delete, Move, Copy and Watched are fully visible, Rename is at the edge and Info is out of sight (before, Delete was the one out of sight). Delete stays red, still asks the system to confirm, and moves only its position. Rename and Info act on one video, so they are last and often dimmed. The order is a judgement, not measured usage, and the bar is not user-customisable, on purpose: a setting would need its own screen, a saved order and drag support for seven buttons, and would make hints about where a button is impossible. **Checked on the emulator at 360 dp wide:** the order on screen is Share, Delete, Move, Copy, Watched, Rename, with Info not in view and the chevron shown. **Not checked:** the nudge itself in motion (my frames were taken before and after it), the search screen's bar, a 600 dp or larger screen, TalkBack reading the chevron, large system fonts (button labels may need more width and so hide more buttons), and a real device.
- **Picture-in-picture (2026-12-22, Milestone 4 §5.3.4, on request):** `PipPolicy` (pure, unit-tested: window shape clamped to 1:2.39…2.39:1, auto-enter rule, source rectangle) and `PipController` (builds `PictureInPictureParams`: auto-enter, seamless resize, title, aspect, source hint, three remote actions Previous / Play-pause / Next sent back as a non-exported broadcast to the player's view model). `MainActivity` declares `supportsPictureInPicture` and `resizeableActivity` in the manifest (no new permission). The player's picture-in-picture button sits beside rotate when the device has the feature. **Setting:** a new *Picture-in-picture* switch in Settings → Playback (`autoPip`, already in the DataStore keys; default on) decides whether leaving the app shrinks a playing video. Auto-enter is off while "Play as audio" is on, while an error, the resume prompt or the partial-file warning shows. While in the window all chrome, gestures, sheets and dialogs are hidden; the "Back to list" effect does not close the player from the window. **Deviations:** (1) a new `PlayerUiState` field set by the screen, not the view model, for the window state; (2) the window's remote-action icons are plain vector shapes, not Material icons; (3) `setSeamlessResizeEnabled(true)` as the spec says (Android's documented value for video). **Checked on the emulator (API 37, landscape/portrait):** picture-in-picture button enters the window; the window's buttons (previous, pause, play, next) work; expanding back to full screen works and re-entering works; swiping home while playing shrinks the video by itself; swiping home while paused does not; after 'Play as audio' the window does not appear. **Not checked:** the window's own X (the close action; my tap did not clearly hit it, and the spec says it should stop playback unless background play is on), the Settings switch's on/off effect on auto-enter, the 'Play as audio' path after the notification permission has already been answered, the window's appearance on a phone, a portrait video in the window, and a real device. Unit tests for `PipPolicy` added.
- **Android 12 support (2026-12-22, on request; changes §2, §3.2, §5.1.1, §7.4 and the minSdk line above):** `minSdk` is now **31** (Android 12) instead of 33. Android 12 and 12L read videos through `READ_EXTERNAL_STORAGE`, merged with `android:maxSdkVersion="32"` so Android 13+ never sees it, and Android 13+ keeps `READ_MEDIA_VIDEO`; the choice is the pure `MediaPermissionPolicy` (unit-tested). **This is the one permission exception the spec did not allow**, and it was approved by the user for this change: on Android 12 the storage permission also covers photos and audio, which is wider than the minimal set in §7.4. The notification permission is requested only from Android 13 (`NotificationPolicy`); on 12 notifications are allowed by default. `setTitle` on the picture-in-picture window is guarded to API 33+. The release workflow has no manifest permission check of its own, so the four-permission rule is checked by reading the merged manifest (`processReleaseManifest`): on Android 13+ the merged list is still exactly the four, because `maxSdkVersion="32"` keeps `READ_EXTERNAL_STORAGE` to Android 12 and 12L. **Google Play:** a `READ_EXTERNAL_STORAGE` declaration can affect the photo-and-video permission form; check it in Play Console before release. **A crash found and fixed by this change:** the picture-in-picture button receiver registered with `RECEIVER_NOT_EXPORTED`, which on Android 12 needs a permission the manifest removes, so opening any video crashed on Android 12; it now uses that flag from Android 13 and the plain registration below. **Checked:** unit tests (including four new permission-rule tests) and `assembleDebug` at minSdk 31. **On an Android 12 emulator (API 31):** the permission prompt reads "photos and media" (the wider access above), the gate shows its rationale without access, the library lists a test folder after allowing, a clip plays to its end, and Play as audio goes to the background with no notification prompt. **On an Android 17 emulator (API 37) with these changes:** the gate and the permission dialog, the library, playback, the picture-in-picture button (window pinned, still playing), swiping home while playing, expanding back, and Play as audio asking for the notification permission and then continuing in the background. **Not checked:** picture-in-picture on Android 12, copy and move and screen-off background audio on Android 12, Android 13 to 16 (only 12 and 17 were run), a real device, and the Play form. Android 12 is a small share of installs; Play Console shows the real figure.
