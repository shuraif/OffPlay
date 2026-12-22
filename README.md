# OwnPlay

An offline-first, ad-free, gesture-driven video player for Android. It plays the video files already on your phone and nothing else.

- **No internet permission.** No ads, no analytics, no crash reporting, no telemetry. The only Google code is an optional rating prompt, shown on Google Play installs (see below).
- **Local files only.** Everything comes from the phone's storage or from a file another app opens with OwnPlay.
- **Wide format support.** MKV, MP4, WebM, TS, MOV and more. DTS, DTS-HD, TrueHD and E-AC-3 audio play through a bundled FFmpeg decoder, with no downloads.
- **Software video decoding** of H.264, HEVC (including 10-bit) and VP8/VP9, for phones whose hardware decoder can't play a file. You choose hardware or software in the player; if a file fails with your choice, OwnPlay offers the other decoder for that video only and keeps your setting as it was.

## Features

**Library**
- Folders with video counts, sizes, a `NEW` badge for recent files you haven't opened, and a thumbnail for each video.
- Sort folders by name, date added, number of videos or total size; sort videos by name, date, size, duration, resolution or last played.
- List or grid view for folders and videos, with a short animation when you switch and when the folder name carries into its video list.
- Search across all videos, or search inside one folder.
- Long-press to select several videos, then share, copy, move, rename, mark watched or unwatched, see the file's details, or delete. Deleting always asks for your confirmation.
- Copy or move to any folder on the phone: the folders that already hold videos, a new folder under `Movies`, or any other folder you pick with the system file manager.

**Playback**
- Resume where you stopped, with a progress bar on each thumbnail. A video counts as watched once you have passed 95% of it.
- Picture-in-picture: leaving the app while a video plays shrinks it into a small window (switchable in Settings), with previous, play/pause and next buttons; the picture-in-picture button in the player does the same.
- Gestures: swipe the left half for brightness and the right half for volume (up to 200%, with a boost for quiet files), slide across the picture to seek, double-tap a side to skip, pinch to zoom, and tap to show the controls.
- Aspect modes (Fit, Crop, Stretch, 100%), plus a set of aspect ratios for files stored with the wrong shape.
- Playback speed from 0.5x to 3.0x, with a slider and presets.
- Audio track and subtitle choice, including subtitle files you pick from your storage, with size, colour, outline and a delay adjustment.
- Lock the screen against accidental touches, unlocked by a tap or a long press (your choice).
- A one-time gesture guide the first time you play a video. You can show it again from Settings.
- Play as audio: keep the sound going while the app is in the background, with the system media notification and lock-screen controls.
- Opening a video from a file manager plays it and returns you to that app when you press Back.

**Appearance**
- Themes: Midnight (deep navy, the default), Black (AMOLED), and three Material You themes (dark, light, or following the phone) that take their colours from your wallpaper.
- Accent colours: Green (the default with Midnight), Purple, Orange, Pink, Teal, or the theme's own blue.
- Animations follow your phone's animation setting, so they are skipped when animations are off.

**Settings**
- Decoder, background play, resume behaviour, seek step, remember speed and brightness, volume boost, the NEW window, the aspect button, time display on the seek bar, the unlock method, and the theme and accent.

## Permissions

The app's merged manifest asks for exactly these four:

| Permission | Why |
|---|---|
| `READ_MEDIA_VIDEO` | To list the videos on your phone |
| `POST_NOTIFICATIONS` | For the notification controls of "Play as audio" (asked only when you first use it) |
| `FOREGROUND_SERVICE` | To keep playing in the background |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | The media playback type of that service |

OwnPlay does not ask for storage access beyond videos, and never for all-files access. Copying into a folder you choose uses the system folder picker, which grants access to that folder only.

## Google Play rating prompt

On installs from Google Play, OwnPlay may ask you to rate it after your 2nd and 10th watched video, using Google's own rating dialog. Google decides whether the dialog appears, and it never appears over a video or in Settings. Installs from GitHub or other sources never show it.

## Status

Playback, the library, gestures, themes, copy and move, and background audio are built and in use.

Not yet built:
- **Custom notification buttons.** The media notification uses the system's standard controls only; OwnPlay's own skip buttons are not added to it.

See [CLAUDE.md](CLAUDE.md) for the architecture, the decisions and the roadmap.

## Build

Requirements: JDK 17, Android SDK 36.

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Release builds are signed in CI. To sign a local release build, set `MYAPP_UPLOAD_STORE_FILE`, `MYAPP_UPLOAD_KEY_ALIAS`, `MYAPP_UPLOAD_STORE_PASSWORD` and `MYAPP_UPLOAD_KEY_PASSWORD` in `~/.gradle/gradle.properties` (or as environment variables). Without them `assembleRelease` produces unsigned APKs.

## License

OwnPlay is free software, released under the **GNU General Public License v3.0** (`GPL-3.0`). See [LICENSE](LICENSE).

Source code: <https://github.com/shuraif/OffPlay>. The same link and the list of libraries below are in the app, under Settings → About → Open source licences.

Why GPL: the FFmpeg decoders come from [NextLib](https://github.com/anilbeesetti/nextlib) (`nextlib-media3ext`), which is GPL-3.0. Distributing OwnPlay
therefore requires distributing its complete source under the same license. Anyone who receives a build of OwnPlay is
entitled to this source.

### Third-party software

| Component | License |
|---|---|
| AndroidX (Compose, Navigation, Room, DataStore, Lifecycle, Media3) | Apache-2.0 |
| [NextLib](https://github.com/anilbeesetti/nextlib) `nextlib-media3ext` (bundles FFmpeg) | GPL-3.0 |
| Hilt / Dagger | Apache-2.0 |
| Coil | Apache-2.0 |
| kotlinx.coroutines, kotlinx.serialization | Apache-2.0 |
| [Google Play In-App Review](https://developer.android.com/guide/playcore/in-app-review) (`review-ktx`) | Proprietary (Android SDK terms); used only for the rating prompt in Play installs |

This table groups the libraries that ship in the release build (read from the resolved dependency tree on 2026-12-16: 193 artifacts, all Apache-2.0 except NextLib; the Play review library was added on 2026-12-20). It does not list build plugins or test libraries, which are not in the app. A few small libraries (JSR-305, Guava `failureaccess`, `javax.inject`, JetBrains annotations, JSpecify) publish no licence in their POM, and their individual licences have not been confirmed from source; confirm them before a public release.
