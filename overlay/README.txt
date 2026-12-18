LEVO FERMATA + AYAZ EDA TV — V1 source overlay
Base: Andrey Pavlenko / Fermata, GPL-3.0, pinned v2.0.3
Commit: e7e95d178dbf74995e215e01cb607668a9a0ca0f
https://github.com/AndreyPavlenko/Fermata
AYAZ EDA source: user's saved V5.1 (native Media3 / 8-channel single audio)
New integration/modified AYAZ overlay: GPL-3.0. Preserve upstream LICENSE,
copyright notices and corresponding source when distributing compiled version.
Third-party notices in ayaz folder; IPTV links are candidate public streams,
not proof of permissions or uptime. Only use streams you have rights to view.

The workflow downloads the pinned upstream, submodules, current public catalogue
and pinned hls.js, builds HTML, applies prepare.py, runs static/fixture checks,
then builds/signs a universal APK. The TV module still has its original IPTV/EPG.
In the normal phone/tablet UI: open TV, then tap TV again at its root, or open
its navigation menu and choose AYAZ EDA TV. This opens a private activity in
the same package. No screen mirroring or driver-screen restrictions are bypassed.
The AYAZ entry is disabled in the car-projection activity and on car-mode/AAOS
screens; FLAG_SECURE blocks standard capture. Use only parked or by a passenger.
Android Auto actual visibility depends on platform, version and app eligibility;
not verified on Renault Captur.

The ZIP embedded in main.yml is the overlay only. The CI source artifact includes
the patched Fermata tree and dependency submodules after clone. No signed APK
has been produced locally; a successful CI run and real device testing required.

V1.1 runtime gate:
The same signed release APK contains ARM64 and x86_64. A separately signed
instrumentation APK is built with the same signing identity, installed only on
the CI emulator, and never distributed to users. An Android 15 emulator must
launch the release and open AYAZ through the visible TV navigation. The test
checks both catalog scopes, real Media3 HLS playback including the first decoded
video frame, pause/resume, and return to Fermata. Source and signature checks
remain mandatory. The signed distribution artifact is uploaded only if all
runtime checks pass; diagnostics are uploaded even on failure. This runtime
test requires internet for the public HLS test clip; it does not certify every
live channel, eight simultaneous hardware decoders or actual Renault/Android
Auto compatibility. No emulator was available in the authoring environment.

V1.2 Yandex Maps navigation
- Native navigation hub from main nav bar and overflow menu.
- Official Yandex Maps app (com.yandex.yandexmaps) via yandexmaps://
  deep links, or HTTPS web fallback if the app is not installed.
- Address and POI search, live traffic, explicit coordinate driving route,
  opt-in locally stored home/work addresses. No user location collection.
- Map tiles, actual route rendering and guidance belong to Yandex, not LEVO.
  Embedding MapKit/Navigation SDK needs a separately licensed API key.
- Native Yandex intent handoff and fallback are required release checks
  (intercepted in instrumentation; no claim of external Yandex renderer test).
- AYAZ TV remains phone/passenger-only and also blocks Fermata mirror mode.
- Keep the package ID and signing key for future upgrades.

V1.3 official YouTube integration
- A distinct YouTube tab and main menu item replace the duplicate legacy
  navigation icon; existing GPL upstream sources are retained.
- Native hub offers official YouTube app / HTTPS browser search and home.
  Valid watch, youtu.be, Shorts, live, embed URL or 11-character ID opens
  the in-app official IFrame player (only content YouTube permits embedding).
- The official IFrame has unmodified controls/branding, a correct app-based
  Referer, no autoplay, no download/extraction, and native fullscreen.
  Leaving playback destroys the WebView rather than playing in background.
- YouTube external account and playlist browsing use the official app/site.
- Same-package private activity, normal Android screen (not projection,
  AAOS, car mode or Fermata mirror); standard FLAG_SECURE.
- Release pipeline: 32 Android runtime checks (21 unchanged + 11 YouTube),
  including IFrame readiness and actual playback progression of the sample
  referenced in Google's official IFrame API docs. Network/video availability
  may cause failure and prevent distribution; no synthetic permission bypass.
- Real release/emulator run is pending; no APK built in the authoring environment.

V1.4 AYAZ RADYO
- Native radio section, separate from the TV and YouTube catalogues.
- Radio Browser live catalogue downloaded into each release APK via HTTPS,
  refreshed when opened after 24h and explicitly on request. Prior cached
  directory retained if refresh fails; synthetic catalogue forbidden in release.
- Turkey / World / Favorites, numbered logos, Turkish search across names/tags,
  alphabetical default, tap-to-order persistent ordering, hide failed stations.
  Portrait and two-pane landscape; center swipe next/previous, play/pause/stop.
- Media3 ExoPlayer + private MediaSessionService, audio focus, media notifications,
  foreground-service lifecycle and bounded reconnect. Audio can remain playing
  after returning to Fermata; stop using radio controls. No audio is copied.
- Signaling and logo URLs are candidate public resources; missing or
  unsupported logos get initials, failed streams are marked/hidden. Never
  certify every station merely based on Radio Browser's last health check.
- System audio controls may work through MediaSession; the custom station
  selection UI is not an official Android Auto media catalogue; no car/mirror
  restrictions bypass. Real hardware testing remains necessary.
- 48 mandatory Android runtime checks, including real public MP3 radio playing,
  remote artwork, pause/resume, favorites saved, background session retention.
  Library lookup, fixture tests and CI are distinct. No release APK made locally.

V1.5 LEVO MUSIC
- Native music centre in the same phone/tablet app. The earlier TV, Yandex,
  YouTube, radio and upstream folders/media remain intact.
- Discovers exported standard MediaBrowserService/MediaLibraryService apps
  via narrow manifest queries plus active external media sessions if the user
  enables optional Android notification-listener access. No list of apps is
  transmitted, notification contents are not inspected or collected, and
  no QUERY_ALL_PACKAGES permission is introduced. Discovery is not proof that
  an app is approved for Android Auto. Actual installed apps are inspected
  at runtime on the user's own device, not from this authoring environment.
- Shows app labels/icons, launch buttons, media title/artist/album/duration
  and available artwork. Attempts to browse explicitly shared media libraries
  and play permitted items via standard MediaBrowser/MediaSession protocols.
  Playback commands are enabled according to the external session's actions.
  Restricted libraries/accounts remain in their official apps; no extraction
  or access to protected audio. Missing artwork falls back to a music glyph.
- Local music: system multi-file picker, saved content URIs where permission
  persists, up to 400 files, queue, shuffle, repeat, seek, favorites, album art,
  background Media3 MediaSessionService, audio focus and noisy-signal handling.
  Removing a list entry does not delete the underlying file.
- Real 10-band PCM equalizer in the local ExoPlayer audio sink: 31 Hz to
  16 kHz, eight named presets, -9 to +6 dB adjustment, settings persist.
  RBJ peaking biquads, combined-response headroom, final PCM saturation,
  short crossfade for profile changes, actual RMS level meter (not a fake
  spectrum). Unsupported sample rates/format or non-PCM playback must not
  be presented as processed. Effects are NOT applied to Spotify, YouTube
  Music or other apps' audio; no global session-0 hack, no audio capture.
- Default EQ off; user may choose Mutlu/Canli (uplifting sound) or other
  subjective profiles. No claim that equalization changes mood medically.
- Detailed custom interface remains for phone/tablet/parked/passenger use;
  no custom driver-screen projection or AAOS approval claimed. Android Auto
  audio integration of third-party providers is controlled by those apps.
- Twenty-four new runtime checks (72 total): actual local MP3, embedded ID3
  title/artist/album-cover, decoded PCM advancement and physical sample
  transformation counter, controls, preference persistence and foreground
  background session; test-only external app implements a real platform
  MediaBrowserService and plays a generated tone, verifying external
  discovery/library/metadata/art/play/pause protocol. The system document
  picker request is intercepted with a real MediaStore content URI in CI;
  manual picker UX and persistence after reboot still need real-device QA.
  Generated fixture asset and test service are only in the test APK.
- No Android SDK/Gradle/emulator or GitHub access in author environment;
  release Android build/runtime gate still pending.
