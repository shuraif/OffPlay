# OwnPlay

An offline-first, ad-free, true-black, gesture-driven video player for Android.

- No `INTERNET` permission, no ads, no analytics, no telemetry.
- Plays local files only: MKV, MP4, WebM, TS and more, with DTS, TrueHD and E-AC-3 audio, and software decoding of H.264/HEVC (including 10-bit) via FFmpeg when the device can't.
- Dark navy interface with a green accent by default, with a pure AMOLED black theme, Material You colours and other accents to choose from.

## Status

Milestone 1 (library browser) and most of Milestone 2 (playback, resume, external `ACTION_VIEW`, decoder toggle) are implemented. Gestures, subtitles, PiP and background play are not started.
See [CLAUDE.md](CLAUDE.md) for the architecture, conventions and roadmap.

## Build

Requirements: JDK 17, Android SDK 36.

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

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

This table groups the libraries that ship in the release build (read from the resolved dependency tree on 2026-12-16: 193 artifacts, all Apache-2.0 except NextLib). It does not list build plugins or test libraries, which are not in the app. A few small libraries (JSR-305, Guava `failureaccess`, `javax.inject`, JetBrains annotations, JSpecify) publish no licence in their POM, and their individual licences have not been confirmed from source; confirm them before a public release.
