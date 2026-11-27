# Tmusic — build spec

This file is the single source of truth for building Tmusic. If you are a model picking this up: read sections 1–5 fully, then find the first unchecked phase in section 9 and do only that phase. Do not start a later phase before the earlier one passes its checks.

---

## 1. What Tmusic is

Tmusic is a personal Android music player whose library comes from TikTok. The user is in TikTok, hears a sound they like, taps Share → Tmusic, and a few seconds later that audio is a track in their local library. They never leave TikTok to do it. Inside Tmusic they rename tracks, sort them into playlists, speed them up, and shape the sound with an equalizer.

Everything is local. There is no account, no server, no analytics, no cloud sync. The only network traffic is (a) fetching audio from TikTok when the user imports something and (b) asking GitHub whether a newer version of the app exists.

It is distributed as an APK from GitHub Releases, not through Google Play. The app updates itself from those releases.

The audience is one person and their friends, sideloading. Optimise for it working reliably on a real phone, not for store compliance.

### Features, in priority order

1. **Import from TikTok share sheet.** Tmusic appears as a share target in TikTok. Sharing a video imports its audio in the background.
2. **Import by pasted link.** A field in the app that takes a TikTok URL. Same pipeline as 1. This is also how you test on an emulator that has no TikTok.
3. **Highest-quality audio.** Take the best audio stream TikTok offers and keep it in its original codec. See 6.1 for why this means `.m4a`, not `.mp3`.
4. **Library.** All tracks, searchable, sortable (date added, title, artist, duration). Rename title and artist. Delete.
5. **Playlists.** Create, rename, delete, add/remove tracks, drag to reorder.
6. **Player.** Background playback, lock-screen/notification controls, queue, shuffle, repeat, seek.
7. **Per-track speed.** 0.5× to 2.0×, with a toggle for whether pitch follows speed (the "sped up" TikTok sound) or stays natural.
8. **Per-track equalizer.**
9. **Per-playlist equalizer** that overrides the track's own equalizer while playing from that playlist.
10. **Self-update.** On every launch, check GitHub for a newer release and offer to install it.

### Not in scope

Do not build these unless the user asks: accounts, cloud backup, lyrics, downloading video, importing from other sites, importing local files, widgets, Android Auto, tablet-specific layouts, light theme, Play Store release.

---

## 2. Starting state of this machine

Checked on 2026-11-27:

- `C:\TikTokMusic` holds only this spec and `CLAUDE.md`, and is not a git repo yet. The project goes directly in this folder (no nested `Tmusic/` folder).
- Windows 11. Shell is PowerShell.
- Android Studio is installed at `C:\Program Files\Android\Android Studio`. There is **no `java` on PATH**; use the bundled one by setting `JAVA_HOME` to `C:\Program Files\Android\Android Studio\jbr` for every Gradle command.
- Android SDK is at `C:\Users\Tima\AppData\Local\Android\Sdk`. Installed: platform `android-37.0`, build-tools `36.0.0`. `adb` is not on PATH; call it as `<sdk>\platform-tools\adb.exe`. Write `local.properties` with `sdk.dir` pointing at the SDK.
- `git` and `gh` are installed. `gh` is logged in as `ttttima`. The repo will be `ttttima/Tmusic`.

Re-check these before relying on them; they may have changed.

---

## 3. Rules for whoever is building this

**Verify library versions; do not recall them.** Version numbers and artifact coordinates in your memory are probably out of date or slightly wrong, and a wrong one costs an hour of confusing Gradle errors. Before adding any dependency, look up its current stable version and exact coordinates (the library's GitHub README or Maven Central). Put every version in `gradle/libs.versions.toml`. This applies most of all to the Android Gradle Plugin / Kotlin / Compose compiler / KSP set, which must be mutually compatible, and to `youtubedl-android`.

**Build after every meaningful change.** Run `.\gradlew.bat :app:assembleDebug` and fix errors before writing more code. Fifty lines against a green build is easy to debug; five hundred lines against a build you never ran is not.

**A phase is done only when its checks pass.** Each phase in section 9 lists checks. Run them and report the real result. If something cannot be verified without a physical phone, say so plainly and list it under "needs the user to test" instead of claiming it works.

**Do not weaken the spec to get unstuck.** If extraction fails, do not replace it with a fake that returns a sample file. If the equalizer crashes, do not delete the equalizer. Stop, say what failed, and include the error.

**Ask before outward-facing or irreversible actions.** Creating the GitHub repo, pushing, setting secrets, and publishing a release are all visible to the outside world. Confirm with the user before each the first time.

**Never print secrets.** Keystore passwords go into files and `gh secret set`, never into chat output or git.

**Keep the architecture boring.** One Gradle module (`app`). No dependency-injection framework: a hand-written `AppContainer` object created in `Application.onCreate` that holds the database, repositories, and player controller. ViewModels get what they need from it through a small factory. This is deliberate; Hilt/KSP wiring is where lighter models lose the most time.

**Tick the phase box in section 9 when you finish a phase**, and add one line under it noting anything the next session needs to know.

---

## 4. Tech stack

| Concern | Choice | Note |
|---|---|---|
| Language | Kotlin | |
| UI | Jetpack Compose, Material 3 as a base with every colour/shape/type token overridden | Section 7 |
| Navigation | Navigation Compose | |
| Playback | AndroidX Media3: ExoPlayer + `MediaSessionService` + `MediaController` | |
| Database | Room (with KSP) | |
| Preferences | DataStore Preferences | Sort order, last-checked update time |
| Background work | WorkManager | Imports run as expedited/foreground work |
| Extraction | `youtubedl-android` (yt-dlp + bundled Python) with its `ffmpeg` module | Section 6.1 |
| Images | Coil | Cover thumbnails |
| HTTP | OkHttp | Only for the update check and APK download |
| JSON | kotlinx.serialization | |
| Reorder | A maintained Compose reorderable-list library | Verify it supports the Compose version in use |

- `applicationId`: `com.ttttima.tmusic`
- `minSdk` 26. `compileSdk` and `targetSdk`: the highest platform installed (37 at time of writing).
- ABIs: `arm64-v8a` for release. Add `x86_64` to debug builds only, so the emulator works. The extraction library ships a Python runtime and ffmpeg per ABI, so each extra ABI adds tens of MB to the APK.

---

## 5. Data model

Room entities. Times are epoch milliseconds.

**Track**

| Field | Type | Meaning |
|---|---|---|
| `id` | Long, auto PK | |
| `sourceId` | String, unique | TikTok video id. Used to detect duplicates. |
| `sourceUrl` | String | Canonical URL, for "open in TikTok" |
| `title` | String | User-editable |
| `artist` | String | User-editable |
| `filePath` | String | Absolute path inside app storage |
| `coverPath` | String? | Thumbnail jpg, may be null |
| `durationMs` | Long | |
| `addedAt` | Long | |
| `speed` | Float, default 1.0 | 0.5–2.0 |
| `pitchFollowsSpeed` | Boolean, default true | |
| `eqEnabled` | Boolean, default false | |
| `eqBands` | String (JSON int array) | Gain per band in millibels |

**Playlist**: `id`, `name`, `createdAt`, `eqEnabled` (default false), `eqBands` (JSON).

**PlaylistTrack**: `playlistId`, `trackId`, `position`. Composite primary key (`playlistId`, `trackId`), both foreign keys with cascade delete. A track appears at most once per playlist.

**ImportJob** (so the UI can show progress and failures): `id`, `url`, `state` (QUEUED / RUNNING / DONE / FAILED), `progress` (0–100), `error` (String?), `trackId` (Long?), `createdAt`.

Files live in app-private storage: `filesDir/audio/<sourceId>.<ext>` and `filesDir/covers/<sourceId>.jpg`. Deleting a track deletes both files. The user accepts that uninstalling the app deletes the library; updating does not.

Enable Room schema export and write real migrations once a release has shipped. Never use destructive migration after the first release — it would wipe someone's library on update.

---

## 6. The hard parts

Four pieces carry almost all the risk. Each has a reason for being done the way it is; keep the reason in mind when something doesn't work first time.

### 6.1 Extracting audio from a TikTok link

TikTok has no public download API, and its page format changes often. Hand-written scraping will work for a week and then break. The durable answer is yt-dlp, which a large community keeps working, embedded through the `youtubedl-android` library. Crucially, that library can update yt-dlp itself at runtime without a new app release.

Setup:
- Add the library's core artifact and its `ffmpeg` artifact. Follow the README for the required manifest/Gradle settings (native libs must be extracted to disk: `android:extractNativeLibs="true"` and legacy JNI packaging). If you skip this the library fails at init with an unhelpful error.
- Initialise both once in `Application.onCreate` inside a try/catch, on a background thread. Expose a `ready` state.

Extraction, given a URL:
1. Ask for metadata first (the library's `getInfo`). You get the video id, description, uploader, duration, thumbnail URL, and, when TikTok provides them, the track name and artist.
2. If a Track with that `sourceId` already exists, stop and report "Already in library".
3. Download with options equivalent to: format `bestaudio/best`, extract audio (`-x`), **no** forced audio format, no playlist, write thumbnail converted to jpg, output template `<audioDir>/<id>.%(ext)s`.
4. Find the resulting file (the extension is decided by yt-dlp; usually `.m4a`), move the thumbnail into `covers/`, insert the Track.

**Why `.m4a` and not `.mp3`.** TikTok serves audio as AAC. "Highest quality" means keeping that stream byte-for-byte, which gives an `.m4a` file. Converting to MP3 would re-encode it and can only make it worse, at any bitrate. The user said "mp3" meaning "the audio"; what they asked for is the best quality, so keep the original stream. Do not add an MP3 conversion step.

Default naming, since the user will rename anyway:
- `title`: the track name if TikTok gives one and it is not a generic "original sound"; otherwise the first ~60 characters of the description; otherwise `TikTok <id>`.
- `artist`: the track's artist if present, otherwise the uploader's handle.

Failure handling:
- If extraction fails, run the library's yt-dlp self-update once, then retry once. An outdated extractor is the most common cause.
- Also trigger that self-update in the background at most once a day on launch.
- If it still fails, mark the job FAILED with the last line of yt-dlp's error, and show it in the Imports list with a Retry button. Photo-slideshow posts and private/removed videos are expected failures; the message should say so in plain words.

### 6.2 Receiving a share from TikTok

TikTok shares a video as `ACTION_SEND` with `text/plain`. The text is not a clean URL: it is often a sentence with a short link (`vm.tiktok.com/…`, `vt.tiktok.com/…`) somewhere in it, or a full `www.tiktok.com/@user/video/<id>` link with tracking parameters.

- Declare a separate `ShareReceiverActivity` with a transparent, no-animation theme and an intent filter for `ACTION_SEND` + `text/plain`.
- It pulls the first `http(s)` URL whose host ends in `tiktok.com` out of `EXTRA_TEXT`, creates an ImportJob, enqueues the import worker, shows a toast ("Adding to Tmusic…"), and finishes immediately. The user should land back in TikTok within a blink. If no TikTok URL is found, toast "No TikTok link found" and finish.
- Short links need no special handling: yt-dlp follows redirects. The real video id is known only after the metadata step.
- The worker runs as foreground work with a progress notification, and posts a final "Added: <title>" or "Import failed" notification. Request `POST_NOTIFICATIONS` at a sensible moment on Android 13+, and keep working if it is denied.
- The URL-extraction function is pure. Unit-test it with: a bare short link, a sentence containing a link, a full link with query parameters, text with two links, text with a non-TikTok link, empty text.

### 6.3 Playback, speed, and equalizer

One `PlaybackService : MediaSessionService` owns a single ExoPlayer. The UI talks to it through a `MediaController`. Set audio attributes for media with audio-focus handling, and handle "becoming noisy" (headphones unplugged → pause).

**Speed.** `PlaybackParameters(speed, pitch)`. When `pitchFollowsSpeed` is true, `pitch = speed`; when false, `pitch = 1.0`. Applied whenever the current item changes and whenever the user moves the slider.

**Equalizer.** Use the platform `android.media.audiofx.Equalizer` attached to the player's audio session id.
- Create it when the session id is known, recreate it if the id changes, release it when the service is destroyed. Leaking it breaks audio effects for other apps.
- The number of bands and their frequencies and gain range come from the device (usually 5 bands, ±15 dB). Read them at runtime; never hard-code. The UI draws one vertical slider per band labelled with its centre frequency.
- Stored `eqBands` is an array of millibel gains. If its length doesn't match the device's band count, treat it as flat.
- Some devices refuse to create the effect. Catch that, keep playing with no EQ, and show "Equalizer isn't available on this device" in the EQ sheet instead of sliders.

**Which settings win.** This is the rule the user asked for, and it must live in one pure function with unit tests:

```
effectiveEq(track, playlistContext):
    if playlistContext != null and playlistContext.eqEnabled -> playlistContext.eqBands
    else if track.eqEnabled                                  -> track.eqBands
    else                                                     -> flat
```

- `playlistContext` is the playlist the current queue was started from. Starting playback from the Library (all tracks) or search means no context.
- Speed is always the track's own setting. Playlists override the equalizer only.
- Re-evaluate on every track transition and whenever any of these settings is edited while playing.
- When a playlist EQ is overriding, the track's EQ sheet says so ("Overridden by playlist <name>") rather than silently doing nothing.

Unit-test all four combinations (playlist on/off × track on/off) plus the no-context case.

### 6.4 Self-update from GitHub

How it works end to end:
- The repo `ttttima/Tmusic` is **public**, so the app can read releases without a token. Confirm with the user that a public repo is acceptable before creating it. Never embed a GitHub token in the app.
- A GitHub Actions workflow runs when a tag `v*` is pushed: it builds a signed release APK and publishes a GitHub Release with the APK attached as `Tmusic-<version>.apk`.
- `versionName` comes from the tag (`v1.4.2` → `1.4.2`). `versionCode` is `major*10000 + minor*100 + patch`.
- On every launch (release builds) the app calls `https://api.github.com/repos/ttttima/Tmusic/releases/latest`, compares `tag_name` to its own `versionName` as semantic versions, and if newer **updates itself with no taps** (user request, 2026-11-27): it downloads the `.apk` asset to `cacheDir/updates/` in the background, waits until music isn't playing, and installs it with a `PackageInstaller` session using `setRequireUserAction(USER_ACTION_NOT_REQUIRED)` (Android 12+, needs `UPDATE_PACKAGES_WITHOUT_USER_ACTION`) and `setRequestUpdateOwnership(true)` (Android 14+). After the update, `MY_PACKAGE_REPLACED` posts "Tmusic updated to x.y.z".
- Android still requires two one-time user steps that no app can skip: allowing "Install unknown apps" for Tmusic (the only dialog the app shows for updates), and confirming the **first** update of a copy installed by a browser/GitHub app (silent installs only work once Tmusic is its own installer of record). Results come back to `UpdateInstallReceiver`; Settings shows progress and errors.
- Any failure (offline, rate-limited, malformed response) is silent. The update check must never block or crash the app.
- Also offer "Check for updates" in Settings, showing the current version.

**Signing is the part that cannot be gotten wrong.** Android only installs an update over an existing app if both are signed with the same key. So:
- Generate one release keystore with `keytool` (from the bundled JBR). Store it and a `keystore.properties` file locally, both git-ignored.
- Upload it to the repo's Actions secrets (base64 of the keystore, store password, key alias, key password) with `gh secret set`. The workflow decodes it and signs with it.
- Tell the user, explicitly, to back up the keystore file and its passwords somewhere safe. If it is lost, no future version can update existing installs; everyone has to uninstall and lose their library.
- A debug build from Android Studio is signed with a different key and cannot be updated by a release. The copy on the user's phone must be installed from a GitHub Release.

The version-comparison function is pure. Unit-test: equal, newer patch/minor/major, older, a `v` prefix, `1.10.0` vs `1.9.0`.

---

## 7. Design

The user supplied a web design brief in the style of a well-known dark, minimal issue tracker. Tmusic is a phone app, not a website, so take the visual language and translate it; ignore the parts that only make sense on a marketing page (hero headline, customer-logo row, nav bar with Log in / Sign up). Do not use that product's name, logo, wording, or imagery anywhere.

**The feel in one line:** near-black, quiet, exact. It should look like a well-made tool. Nothing shouts. Hierarchy comes from brightness alone.

### Colour

| Token | Value | Use |
|---|---|---|
| `background` | `#08090A` | Every screen |
| `surface` | `#101112` | Cards, sheets, mini player |
| `surfaceRaised` | `#161718` | Pressed rows, menus, dialogs |
| `border` | white at 8% | 1dp hairlines around every raised surface |
| `borderSubtle` | white at 6% | Row dividers |
| `textPrimary` | `#F7F8F8` | Titles, the thing that matters |
| `textSecondary` | `#8A8F98` | Artist names, body, supporting text |
| `textTertiary` | `#62666D` | Timestamps, eyebrow labels, disabled. Never for text the user must read: it fails 4.5:1 contrast. |
| `buttonPrimary` | `#E5E5E6` with `#08090A` text | The single primary action on a screen |

There is no brand or accent colour. Sliders, progress bars, switches, and the play button are white/grey. Colour appears only as tiny status dots (about 6dp): green for a finished import, amber for in progress, red for failed.

No elevation shadows anywhere. Set tonal elevation to zero. Surfaces are separated by the 1dp border and by space. Dark theme only; ignore the system light/dark setting.

### Frosted glass (added at the user's request, 2026-11-27)

Floating and raised surfaces are frosted glass; everything lives in `ui/components/Glass.kt`.
- **Chrome over scrolling content** (bottom bar, mini player): real backdrop blur with Haze (`hazeSource` on the NavHost, `Modifier.frostedGlass(shape)` on the chrome). Lists scroll underneath and add `LocalBottomChromeHeight` to their bottom padding.
- **Sheets and dialogs** (separate windows Haze can't sample): translucent `GlassSheet` fill plus `BlurBehindWindow()` (Android window blur-behind). Where the device can't blur windows, use `GlassSheetOpaque`.
- **Cards** on the flat page: `glassCard` — faint white fill, hairline edge brighter at the top (`GlassEdgeTop` → `GlassEdgeBottom`). No blur needed.
- **Now Playing**: the cover art blurred full-screen behind everything under a dark gradient; labels there use secondary (not tertiary) grey.
- **App-wide backdrop** (user: "everywhere"): `AmbientBackdrop` sits behind every screen — muted glows plus the current track's cover art blurred and dimmed under a dark veil. Screens are transparent; every track/playlist row is its own `glassTile()` (brighter for the playing track) instead of hairline dividers.
- **App icon**: "Sound wave" by Upnow Graphic (Flaticon, attribution in Settings), black on white. The margin is baked into `ic_launcher_glyph.png` (glyph = 40/108 of the canvas). Never pad adaptive-icon layers with dp insets: launchers draw icons at their own sizes and dp insets can swallow the glyph.
- **Buttons and menus are never blank** (user request): every button shows its area as frosted glass — secondary buttons a `GlassButton` pill, text buttons a `GlassTile` pill, icon buttons a 36dp `GlassButton` disc (`GlassButtonActive` when on/selected). Every menu row (`SheetAction`, sort options, add-to-playlist) is its own `glassTile()` with the icon in a glass disc; the selected bottom tab sits on a glass pill; text fields use a `GlassTile` fill.
- Blur needs Android 12+; older versions get the tint alone, which must stay readable. Never put text directly on unblurred translucent glass.

### Type

- **Inter Variable** for everything. Bundle the variable font file in `res/font` (it is OFL-licensed) and build the `FontFamily` with variation settings so the exact weights work: **510** for headings and titles, **400** for body.
- **JetBrains Mono** (also OFL, bundle it) only for durations, speed values (`1.25×`), EQ frequencies and dB values, version numbers, and small uppercase eyebrow labels such as `PLAYLIST` or `12 TRACKS`.

| Style | Size / line height | Weight | Tracking | Colour |
|---|---|---|---|---|
| Screen title | 32sp / 34sp | 510 | -0.022em | primary |
| Section heading | 20sp / 24sp | 510 | -0.015em | primary |
| Row title | 15sp / 20sp | 510 | -0.01em | primary |
| Body / row subtitle | 15sp / 24sp (1.6) | 400 | 0 | secondary |
| Label | 13sp / 18sp | 400 | 0 | secondary |
| Eyebrow | 11sp, uppercase, mono | 400 | +0.06em | tertiary |

Screen titles are left-aligned and large, with generous space above them (around 48dp below the status bar). Where a heading needs a subtitle, write it as one sentence that starts in primary white and continues in secondary grey, e.g. "**Library** 128 tracks, 6h 12m".

### Shape, spacing, components

- Corner radius 12dp on cards, sheets, dialogs, and cover art. Fully rounded only on pill buttons.
- Screen gutter 20dp. Card padding 24dp (16dp on dense lists). Sections are separated by space (32dp or more), never by a change of background colour.
- **Buttons** are small and understated: 36dp tall visually (keep a 48dp touch target), 13sp label. Primary = off-white pill. Secondary = transparent with a 1dp border. Tertiary = plain grey text. No gradients, no glow.
- **List rows** (tracks): 40dp cover with 6dp radius, title in primary, artist in secondary, duration in mono tertiary at the right, a hairline divider inset to the text. No card around each row.
- **Bottom navigation**: a floating, fully rounded (capsule) frosted-glass bar, 64dp tall, 12dp from the screen sides and 12dp above the system nav bar, three destinations (Library, Playlists, Settings). The current section sits on a brighter glass pill (`GlassButtonActive` + glass edge, 6dp inset) that slides between tabs on a spring. Selected is primary white, unselected is tertiary. No colour.
- **Mini player**: a `surface` panel with a border, floating above the bottom bar with 12dp side margins. Cover, title, play/pause, and a 1dp progress line along its top edge.
- **Sheets and dialogs**: `surface` background, 1dp border, 12dp top radius, no scrim tint beyond plain black at ~60%.
- **Sliders** (seek, speed, EQ): 2dp track in white at 12%, active part in primary white, a small plain white thumb. EQ sliders are vertical.
- Icons are thin-line (1.5dp stroke), in secondary grey, primary when active.

### Motion

- When a screen opens, its title and then its content fade in and rise 8dp, about 600ms, ease-out, with content staggered ~80ms after the title. Once per screen entry, not on every recomposition.
- Press and selection feedback is a brightness change only (surface → surfaceRaised, or text secondary → primary) over 150ms. Replace the default Material ripple with this.
- Nothing bounces, springs, or overshoots. Sheets slide with a plain ease-out.

### Accessibility

Every icon button has a content description. Touch targets are at least 48dp. Text scales with the system font size without clipping in track rows (ellipsise titles). Body text stays at 4.5:1 contrast or better, which the primary and secondary greys meet on this background and the tertiary grey does not.

---

## 8. Screens

**Library** (start destination). Title "Library" with track count and total duration in grey. Search field. Sort control. Track list. A small "Add" button opens the paste-link sheet. If imports are running or failed, a compact row at the top ("2 importing · 1 failed") opens the Imports sheet. Tapping a track plays the current list from that track. Long-press or the row's overflow: Rename, Add to playlist, Speed, Equalizer, Open in TikTok, Delete (with confirmation).
Empty state: one short sentence explaining the share flow ("Share any TikTok to Tmusic, or paste a link.") and the paste button. No illustration.

**Paste link sheet.** One text field, pre-filled from the clipboard if it holds a TikTok URL, and an Import button.

**Imports sheet.** Jobs newest first: status dot, URL or resolved title, progress or error text, Retry on failures, Clear finished.

**Playlists.** List of playlists with track count. "New playlist" asks for a name.

**Playlist detail.** Eyebrow `PLAYLIST`, name as title (tap to rename), count and duration. Play and Shuffle buttons. Reorderable track list with drag handles; remove a track from the playlist via its overflow. Overflow for the playlist: Rename, Equalizer, Delete. If the playlist EQ is on, show a small "EQ" marker next to the count.

**Now Playing** (opens from the mini player). Large cover with 12dp radius and a border, title, artist, seek bar with mono timestamps, previous / play-pause / next, shuffle and repeat, and two quick controls: Speed and Equalizer for the current track. If playing from a playlist, show which one in an eyebrow above the title.

**Speed sheet.** Current value large in mono (`1.25×`), slider 0.5–2.0 in 0.05 steps, quick chips for 0.75 / 1.0 / 1.25 / 1.5, a "Pitch follows speed" switch, Reset. Changes apply live and save to the track.

**Equalizer sheet** (used for both a track and a playlist). An enable switch, one vertical slider per device band with frequency below and dB above in mono, Reset to flat. Changes apply live if that track/playlist is what's playing. For a track being overridden, show the "Overridden by playlist …" note at the top.

**Settings.** Current version and "Check for updates". "Update extractor" (runs the yt-dlp self-update, shows its version). Storage used by the library. A short "About" line.

---

## 9. Build phases

Do one phase per session. After each: build, run the checks, commit, tick the box, add a one-line note.

Standard commands (PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

- [x] **Phase 0 — Skeleton.**
  Create the Gradle project in `C:\TikTokMusic` (wrapper, version catalog, one `app` module, Compose enabled), `local.properties`, a `.gitignore` that excludes build output, `local.properties`, `*.jks`, `*.keystore`, and `keystore.properties`. `git init`. One activity showing the word "Tmusic" on the `#08090A` background.
  Checks: debug build succeeds; if an emulator or phone is attached, the app launches.
  > Note: AGP 9.5.3 + Gradle 9.6.0 + Kotlin 2.4.21 (AGP built-in Kotlin: do **not** apply `org.jetbrains.kotlin.android`, only the Compose compiler plugin). Compose BOM pinned to 2026.08.00 because 2026.11.01 needs compileSdk 37.1 and only platform 37.0 is installed. An emulator AVD `Samsung_Galaxy_S25` exists; start it with `<sdk>\emulator\emulator.exe -avd Samsung_Galaxy_S25`.

- [x] **Phase 1 — Design system.**
  Theme tokens from section 7, bundled fonts with working 510 weight, and the shared components: screen scaffold with the animated title, track row, the three button styles, bordered card, bottom sheet, sliders, bottom nav, brightness-only press feedback. Build a temporary gallery screen that shows all of them.
  Checks: build succeeds; no Material default purple or ripple visible anywhere; gallery screenshot attached or described.
  > Note: everything lives in `ui/theme` and `ui/components`. Ripples are off globally (`LocalRippleConfiguration provides null`, `LocalIndication provides BrightnessIndication.Light`). Icons are hand-drawn in `TmusicIcons`; add new ones there in the same 1.5-stroke style rather than pulling in an icon library. `TmusicSheet` draws its own border and handle — don't pass a border modifier to `ModalBottomSheet`. Vertical EQ sliders grab vertical drags, so don't put them inside a vertically scrolling container in the EQ sheet.

- [x] **Phase 2 — Data and library UI.**
  Room entities, DAOs, repositories, `AppContainer`. Library, Playlists, and Playlist detail screens working against the database, with a debug-only "add fake tracks" action so the UI can be exercised. Rename, delete, search, sort, add to playlist, reorder.
  Checks: build succeeds; DAO tests for playlist ordering and cascade delete pass; reordering survives an app restart.
  > Note: DAO tests run on the emulator with `.\gradlew.bat :app:connectedDebugAndroidTest` (this uninstalls the app afterwards). `kotlinx-coroutines-android` is pinned in the app so it matches `kotlinx-coroutines-test`; bump both together. Track overflow actions live in `ui/tracks/TrackActions.kt` and are shared by Library and Playlist detail — add Speed/Equalizer entries there in Phase 6. Tapping a track and the Play/Shuffle buttons are deliberate no-ops until Phase 5. ImportJob DAO already exists for Phase 3. A reusable adb UI driver pattern (tap by text/content-desc via `uiautomator dump`) works well for on-emulator checks.

- [x] **Phase 3 — Import pipeline.**
  `youtubedl-android` + ffmpeg, the extractor from 6.1, ImportJob tracking, the import worker with notifications, the paste-link sheet, the Imports sheet. Remove the fake-tracks action.
  Checks: build succeeds; pasting a real public TikTok link produces a playable audio file in `filesDir/audio` and a Track row with sensible title/artist/cover; importing the same link again reports a duplicate; a nonsense URL produces a FAILED job with a readable message. Report the resulting file's codec and bitrate.
  > Note: verified on the emulator with `https://www.tiktok.com/@hankgreen1/video/7047596209028074758` → `files/audio/<id>.mp3`, MP3 128 kbps 44.1 kHz stereo, cover jpg, ~12 s. TikTok offers a dedicated `audio` format (the post's sound file) plus AAC inside each video format, all without a listed bitrate; `bestaudio` picks the sound file and keeps it byte-for-byte, so the extension is whatever TikTok serves (mp3 here, m4a elsewhere) — never re-encode. Debug builds log every offered format under tag `TmusicImport` during the metadata step. From this machine's IP TikTok refuses some posts (e.g. `@tatemcrae/video/7107337212743830830`) with "Your IP address is blocked" — it uses the same message for non-existent ids, so the app shows a neutral message. yt-dlp also warns that browser impersonation isn't available on Android; harmless so far. Debug APK is ~118 MB (two ABIs + Python + ffmpeg). Playback-related clicks remain no-ops until Phase 5.

- [x] **Phase 4 — Share target.**
  `ShareReceiverActivity` and URL parsing from 6.2.
  Checks: URL-parsing unit tests pass; `adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "<text containing a TikTok link>" -n com.ttttima.tmusic/.ShareReceiverActivity` results in an import. Sharing from the real TikTok app goes under "needs the user to test".
  > Note: 11 link tests pass. The adb share of "look at this! https://www.tiktok.com/@pokemonlife22/video/7059698374567611694 #fyp" imported in ~12 s; the receiver finishes instantly and the previous app stays on top. **Needs the user to test:** sharing from the real TikTok app on a phone (Share → More/Tmusic).

- [x] **Phase 5 — Playback.**
  `PlaybackService`, media session, notification controls, queue with playlist context, mini player, Now Playing, shuffle/repeat, audio focus, headphone unplug.
  Checks: build succeeds; playback continues with the app in the background and the screen off; notification controls work; playing from a playlist records that playlist as context.
  > Note: on the emulator, position kept advancing with the app in the background and the screen off (2.9 s → 6.1 s); media pause/play keys drive the session; Media3's foreground media notification has 2 actions; logcat tag `TmusicPlayback` shows `context=-1 (Library)` vs `context=1 (Road trip)`. Playlist context travels in each MediaItem's `mediaMetadata.extras` (`PlaybackController.EXTRA_PLAYLIST_ID`) — Phase 6 reads it in the service. Fixed a component bug: buttons that went disabled → enabled stopped drawing their fill/border; `Buttons.kt` now keeps one clickable config and dims via graphicsLayer. **Needs the user to test:** headphone-unplug pause and audio-focus behaviour on a real phone. The emulator loads its boot snapshot on start, so its app data resets between emulator launches.

- [x] **Phase 6 — Speed and equalizer.**
  Section 6.3: per-track speed and pitch, platform equalizer, per-track and per-playlist EQ, the override rule, both sheets.
  Checks: `effectiveEq` unit tests pass; speed changes are audible live and persist; with playlist EQ on, the track sheet shows the override note; turning playlist EQ off falls back to the track's EQ without restarting playback. The audible checks need a real device; say so if you could not run them.
  > Done. 12 unit tests in `AudioSettingsTest` (all four playlist × track combinations, no-context, band-count mismatch, pitch, clamp, parsing). On the emulator: media session reports speed=1.25 while playing; DB rows persist speed/EQ; logcat `TmusicPlayback` shows `eq=Track` → `eq=Playlist` → `eq=Track` as the playlist EQ toggles while the state stays PLAYING; the track EQ sheet shows "Overridden by playlist Road trip"; the playlist header shows "· EQ". The emulator's equalizer has 5 bands (60, 230, 910, 3.6k, 14k Hz). Edits are debounced (120 ms) Room writes that `PlaybackService` observes. **Needs the user to test:** that speed/pitch and EQ changes are audible on a real phone.

- [x] **Phase 7 — Releases and self-update.**
  Section 6.4. Ask the user before each of: creating the public repo, pushing, setting secrets, pushing the first tag. Generate the keystore, wire release signing from `keystore.properties` locally and from secrets in CI, write the release workflow, implement the update check, download, and install flow, add the Settings entries. Publish `v1.0.0`, then `v1.0.1` with a trivial change to prove the loop.
  Checks: version-comparison unit tests pass; the workflow run is green and the release has an APK asset; a device with `v1.0.0` installed from the release is offered `v1.0.1` on launch and installs it with the library intact. End by reminding the user to back up the keystore.
  > Done. Repo https://github.com/ttttima/Tmusic (public). Secrets KEYSTORE_BASE64/KEYSTORE_PASSWORD/KEY_ALIAS/KEY_PASSWORD — set them with `gh secret set NAME --body <value>`; piping from Windows PowerShell 5.1 adds `\r` and breaks them. Publishing a release = push an annotated tag `vX.Y.Z` (its message becomes the release notes). v1.0.0 and v1.0.1 published; on the emulator v1.0.0 offered v1.0.1, installed it, the "Keep me" playlist survived, and v1.0.1 posted "Tmusic updated to 1.0.1". From v1.0.1 updates are automatic (see 6.4). Installer of record after a v1.0.0-style install is the system package installer, so the next update asks once; v1.0.1 requests update ownership so later ones are silent — **not yet verified end-to-end** (needs v1.0.2 and v1.0.3). Keystore `tmusic-release.jks` + `keystore.properties` live only on the dev PC: back them up.

- [x] **Phase 8 — Polish.**
  Walk every screen against sections 7 and 8. Empty, loading, and error states. Large font size. TalkBack labels. No internet. Rotate during playback. Kill the app mid-import and reopen. Fix what you find, then release.
  Checks: a short written list of what was tested, what was fixed, and what still needs the user's eyes.
  > Tested on the emulator: delete the playing track (fixed: removed from queue), rename while queued (fixed: metadata updated), unreadable file (fixed: skip to next), rotation during playback (keeps playing; landscape left no room for the list, so the main screen is now portrait-only), 1.3× font (fixed: Settings scrolls, buttons stack under text), no unlabeled clickable elements on Library, import while offline (waits, completes after reconnect). Frosted glass added at the user's request (section 7). Released as v1.0.1. **Still needs the user's eyes:** sharing from the real TikTok app, headphone-unplug pause, audible speed/EQ, TalkBack walk-through, silent update on a real phone.

---

## 10. Things that will go wrong, and what they mean

- **Gradle fails with "Unable to locate a Java Runtime" or similar** → `JAVA_HOME` isn't set in this shell. Set it as shown in section 9.
- **Compose compiler / Kotlin version mismatch** → versions were recalled, not looked up. Use a compatible set from the official compatibility table.
- **`youtubedl-android` fails at init or with a missing `.so`** → native libs aren't being extracted, or the running ABI isn't in the build's ABI filter.
- **Extraction worked yesterday and fails today** → TikTok changed something. Run the yt-dlp self-update. If the newest yt-dlp also fails, it is upstream's problem; surface the error and wait, don't write a scraper.
- **"App not installed" when updating** → signature mismatch. The installed copy is a debug build, or CI signed with a different key than last time.
- **Equalizer has no effect** → it was attached to audio session 0 or a stale session id, or was created before the player had one.
- **Share target doesn't appear in TikTok** → the intent filter is missing `text/plain` or the activity isn't exported.
- **Import dies when the app is swiped away** → the work isn't running as foreground work.

---

## 11. One note on use

Tmusic saves audio for the user's own listening. Keep it that way: no sharing, re-uploading, or export-to-public features. The audio belongs to whoever made it.
