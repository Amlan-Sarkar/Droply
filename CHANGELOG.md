# Changelog

All notable changes to Droply will be documented in this file.

## [1.4.10]

- **Build Security & F-Droid Alignment (Android):**
  - Upgraded the Android Gradle wrapper (`gradle-wrapper.jar`, `gradlew`, and `gradlew.bat`) to match **Gradle 8.7** cleanly with executable POSIX line endings (`LF`).
  - Added explicit `distributionSha256Sum` verification to `android/gradle/wrapper/gradle-wrapper.properties` so distribution downloads are cryptographically verified during clean builds and F-Droid packaging scans.

## [1.4.9]

- **Cyberpunk Theme Redesign (Cyan & Magenta):**
  - Updated **Android** (`CyberpunkPalette` + Compose components) so the Cyberpunk theme pairs Electric Cyan (`#06B6D4`) with Neon Magenta (`#EC4899`) across gradient CTA buttons, active download progress bars, engine channel & playlist badges, capability tiles, switches, `AUDIO`/`VIDEO` history pills, and top-bar accents.
  - Updated **Windows Desktop** (`web/css/style.css` + `web/index.html`) to `Cyberpunk Neon` with a split Cyan/Magenta theme swatch, dual-tone ambient glow, magenta focus borders, and active navigation/chip highlights.
  - Fixed the Android Settings theme chip label (`Cyberpunk`) with dual-color preview dots so it no longer truncates on compact screens.
- **Continuous Integration:**
  - Added automated GitHub Actions CI verification (`ci.yml`) building the Android release APK and running Desktop Engine & API tests on every push to `main`.

## [1.4.8]

- **Windows Desktop Polish:**
  - Added **Live System Tray Progress & Completion Balloons** (`Win32TrayController`): tray hover tooltips dynamically reflect active download counts and progress percentages, and hiding/minimizing to tray triggers native completion balloon notifications.
  - Added **Drag-and-Drop URL Analysis**: drag any media link from a browser straight onto the Droply window to paste and analyze it immediately.
  - Refreshed the boot splash (`splash.png` / `splash_base.png` at `720x540`) with an aligned rounded capsule progress bar.
- **Android Native Upgrades:**
  - Added **In-App APK Self-Updater**: check for updates inside Android and download + launch the signed `.apk` installer directly with live progress (`UpdateManager` + `FileProvider`).
  - Fixed Android update version detection (`BuildConfig.VERSION_NAME` instead of hardcoded version string).
  - Fixed `DownloadTracker` persistence so `thumbnailUrl` (and `savedFilePath`) remain visible in **Downloads** across app restarts.
  - Improved startup and resume feedback (`Connecting...`, `Starting...`, `Resuming...`) during initial `yt-dlp` extraction.

## [1.4.7]

- **Windows Desktop Polish:**
  - Added **Live System Tray Progress & Completion Balloons** (`Win32TrayController`): tray hover tooltips dynamically reflect active download counts and progress percentages, and hiding/minimizing to tray triggers native completion balloon notifications.
  - Added **Drag-and-Drop URL Analysis**: drag any media link from a browser straight onto the Droply window to paste and analyze it immediately.
  - Refreshed the boot splash (`splash.png` / `splash_base.png` at `720x540`) with an aligned rounded capsule progress bar.
- **Android Native Upgrades:**
  - Added **In-App APK Self-Updater**: check for updates inside Android and download + launch the signed `.apk` installer directly with live progress (`UpdateManager` + `FileProvider`).
  - Fixed Android update version detection (`BuildConfig.VERSION_NAME` instead of hardcoded version string).
  - Fixed `DownloadTracker` persistence so `thumbnailUrl` (and `savedFilePath`) remain visible in **Downloads** across app restarts.
  - Improved startup and resume feedback (`Connecting...`, `Starting...`, `Resuming...`) during initial `yt-dlp` extraction.

## [1.4.6]

- **Windows Desktop Workflow & Controls:**
  - Added **Close to System Tray** (`minimize_to_tray`) using native Windows tray integration so long playlist downloads continue running cleanly in the background.
  - Added **Filename Naming Format** presets in Settings (`{title}`, `{uploader} - {title}`, `{upload_date} - {title}`, `{playlist_index} - {title}`) wired directly into `yt-dlp` output templates.
  - Replaced manual "Save Preferences" clicking with **Instant Auto-Save Settings** across all desktop preferences and toggles.
  - Added optional **SponsorBlock** toggle (`Skip Sponsor Segments`) for YouTube downloads.
  - Removed subtitle download/embedding toggles and options across Windows and Android to avoid YouTube caption endpoint (`HTTP 429`) rate-limiting and keep downloads fast and reliable.
  - Enriched **Library & History → Files on Disk** cards with duration badges (`MP4`/`M4A`/`WAV`/history metadata) and quality labels, plus checkboxes and traversal-safe **Bulk Delete** (`POST /api/library/files/delete`).
- **Android Native Enhancements:**
  - Added **Thumbnails in Downloads Sheet** on active and recent download cards via Coil (`AsyncImage`).
  - Added **Skip Sponsor Segments (SponsorBlock)** toggle in Android Settings.
- **Release Security & Integrity:**
  - Added automatic **SHA-256 checksums** (`SHA256SUMS.txt` and release notes verification table) to GitHub Releases.

## [1.4.5]

- **Windows Download Engine & Reliability Upgrades:**
  - Upgraded `yt-dlp` core (`>=2026.12.12`) with bundled `yt-dlp-ejs` JavaScript challenge solvers, automatic **Deno** runtime setup & periodic sync, and `curl_cffi` TLS impersonation.
  - Added Windows junction/App Execution Alias (`WinError 448`) path hardening, Windows reserved filename sanitization, and persistent queue state across app restarts (`queue.json`).
  - Added true byte-level pause/resume (`continuedl`), 403/outdated-extractor auto-retry, 5-minute metadata caching, per-task isolated cookie files, and **Stable / Nightly** engine channel switching.
  - Added optional embedded media metadata tags, cover art, and multi-language subtitle embedding.
- **Desktop UI & Library Improvements:**
  - Added inline **Auth / Cookies** and **Engine Channel** quick selectors plus non-intrusive clipboard URL detection on window focus.
  - Added a live **Files on Disk** Library view with **All / Video / Audio** filtering, synced thumbnails, traversal-safe file deletion, and stabilized horizontal layout across tab switches.
  - Added structured error source/code badges with 1-click fixes (Update Engine & Retry, 1-Click FFmpeg Install, and Cookie Settings shortcut).
  - Fixed Windows Explorer "Open Containing Folder" argument quoting for paths containing spaces, eliminated duplicate progress cards on single downloads, and unified dark theme styling across all dropdowns.
- **Android Native Rewrite (Experimental):**
  - Rebuilt the Android app in native **Kotlin + Jetpack Compose** powered by `youtubedl-android` (`yt-dlp` + embedded FFmpeg NDK) with background foreground downloads, 0%–100% progress reporting, and Scoped Storage integration.
  - Added selectable **Download Location** options in Settings (**Media Library** `Movies/Droply` & `Music/Droply`, **Downloads/Droply**, or a custom SAF folder via `OpenDocumentTree`).
  - Added Droply branding, switchable themes (**Neon Midnight**, **OLED Pure Black**, **Cyberpunk Cyan**), 10 video/audio quality options (`2160p` down to `480p`, `MP3`, `M4A`, `OPUS`, `WAV`), SAF `cookies.txt` import, and structured error quick actions.

## [1.4.4]

- **Android Resting Cat & Empty State Proportions:**
  - Applied strict scale constraints to the idle resting cat illustration on Android mobile viewports (`76px × 42px`), preventing fullscreen expansion on high-DPI displays.
  - Centered welcome media instructions with clean, balanced line-height and typography.
- **Subtle Outline Cat-Face Divider:**
  - Replaced the solid neon green sleeping cat accent with a delicate, geometric outline cat-face divider featuring whisker details and subtle gradient hairlines.
- **Theme-Adaptive "Analyze" Button with Dynamic Loading State:**
  - Upgraded the Analyze button from hardcoded neon green to dynamic theme-adaptive gradient and glow (`var(--accent-gradient)` / `var(--accent-glow)`).
  - Added real-time analysis transition: button color smoothly shifts to a muted translucent neutral state with an animated circular spinner icon and *"Analyzing..."* progress indicator, seamlessly returning to the primary state once metadata fetching resolves.
- **Interactive Android Mobile Bottom Navigation:**
  - Connected responsive bottom navigation bar tabs (**Downloader**, **History**, **Settings**) to the tab router, enabling smooth pane switching on mobile devices.
- **Update Modal Dimension Constraints:**
  - Resolved oversized SVG icon and external link badge expansion inside the "Check for Updates" modal on Android.
  - Applied strict constraints and responsive styling for release note cards, version badges, and action buttons.

## [1.4.3]

- **Android ForegroundService (Background Download Resilience):**
  - Implemented `DownloadForegroundService` with `FOREGROUND_SERVICE_DATA_SYNC` and CPU WakeLock.
  - Prevents downloads from terminating or freezing when switching apps or turning off/locking the screen.
  - Displays real-time throttled progress in the Android notification drawer with direct Cancel controls and tap-to-open actions upon completion.
- **Android MediaStore Automatic Indexing:**
  - Introduced `MediaStoreHelper` utilizing `MediaScannerConnection` and system broadcast triggers.
  - Downloaded `.mp4`, `.mkv`, `.webm` videos and `.mp3`, `.m4a` audio files now register in Android's MediaStore immediately, making them appear instantly in Google Photos, Samsung Gallery, and music players.
- **Android ARM64 FFmpeg NDK Integration:**
  - Configured native library packaging (`android:extractNativeLibs="true"` and `jniLibs/arm64-v8a` sourceSets).
  - Integrated executable permission enforcement and automated engine path resolution, allowing Android devices with an ARM64 FFmpeg package to merge 1080p, 1440p, and 4K video+audio YouTube streams.
- **Native Windows Splash Screen with Real-Time Progress Bar:**
  - Replaced redundant in-app HTML splash overlay with a native Windows splash screen featuring the Droply droplet emblem and a live, moving progress bar tracking actual engine initialization (*"Starting engine..."*, *"Spinning up local API server..."*, *"Connecting media services..."*).
  - Automatically closes as soon as WebView2 renders, transitioning the user straight into the download interface with zero artificial delays.
- **Cat Icon Polish & Reversion:**
  - Restored the clean minimalist cat-face outline icon (`.cat-face-divider-svg`) across header and UI accents.
- **Cross-Platform Pause & Resume (Windows & Android):**
  - Instant pause and resume capabilities for active downloads and queued items.
  - Keeps partial `.part` download files intact on pause, enabling byte-level resumption via HTTP Range requests without re-downloading from scratch.
  - Added dedicated toggle button (⏸ Pause / ▶ Resume) in single active download card and queue list.
- **Android Settings & Preference Persistence Fix:**
  - Resolved an unhandled null-reference error where missing desktop DOM elements crashed settings saving on mobile.
  - Preferences (theme, concurrent downloads, audio format, notifications) now save reliably to `SharedPreferences` and persist across restarts.
  - Expanded concurrent downloads slider up to 5 simultaneous streams and boosted Android thread pool to 8 workers.
- **Android Download Engine Recovery & Progressive Streams:**
  - Added fallback to progressive single-file MP4 containers (`best[ext=mp4]/best`) and native M4A audio when FFmpeg is not bundled on the device, eliminating post-processing merge failures.
  - Corrected error event routing so download exceptions display immediately in the UI rather than remaining stuck on "Starting...".
- **Android UI & Text Tailoring:**
  - Dropped "Universal Media Downloader" header tagline on Android for a cleaner, compact title bar.
  - Cleaned link input labels to "Paste Media Link" and placeholder to "Paste video or audio link (supports playlists & batches)".
  - Dropped Nordic Slate theme across desktop and Android, defaulting cleanly to Neon Midnight.
  - Replaced generic orange YouTube detected badge icon with a clean, text-only source badge.
  - Updated settings wording from "Desktop Notifications" to "Download Notifications" and "desktop aesthetic" to "appearance".
- **Update System Modal Synchronization:**
  - Fixed non-functional "Check for updates" icon on Android by syncing modern update modal markup and adding full null-safety to update dialog handlers.
- **Real-Time SSE Telemetry Stream:**
  - Desktop UI now connects to a unified Server-Sent Events stream (`/api/events/stream`) with heartbeat monitoring and state synchronization.

## [1.4.2]

- **Android Download Engine Queue & Completion Fix:** Resolved an indentation defect in `droply_engine.py` where download completion logic and callbacks were trapped inside an exception handling block. Downloads on Android now properly emit completion events, unblocking consecutive downloads, playlists, and batch queue tasks.
- **Android Native Media Player & Direct Download Folder Navigation:**
  - Restricted `openFile()` MIME types specifically to audio and video (`video/*`, `audio/*`), opening the system chooser with "Play Media With" and preventing non-media apps (Maps, Calendar, LinkedIn, etc.) from intercepting playback.
  - Re-routed `openDownloadFolder()` directly to the Droply downloads directory (`Download/Droply`) using `DocumentsContract` and `DownloadManager.ACTION_VIEW_DOWNLOADS`, avoiding generic file pickers.
- **Android Bot Verification & Cookie Authentication:** Added automated discovery and parsing for Netscape `cookies.txt` on Android storage (`Download/Droply/cookies.txt` and `Download/cookies.txt`), passing it to the embedded engine to bypass YouTube bot-verification and age-restricted challenges.
- **Playlist Quality Presets & Mixed-Resolution Ceiling Behavior:**
  - Added `2160p (4K UHD)` and `1440p (2K QHD)` preset options to playlist and batch download quality selectors.
  - Calibrated playlist bitrate and size estimations (fixing the inverted Best Auto ~5.5 Mbps estimation so 4K > 2K > 1080p).
  - Clarified and verified yt-dlp format ceiling logic (`bestvideo[height<=2160]+bestaudio/.../best`): in playlists containing mixed resolutions (some 4K, some 1080p, some 720p), the selected quality acts as a maximum ceiling. Videos offering 4K download in 4K, while videos topping out at lower resolutions automatically and gracefully download at their highest available stream without errors.
- **Persistent Mobile Preferences:** Added native Android `SharedPreferences` bridge (`saveSetting` and `getSetting`) to preserve user settings, active tab, and quality preferences across app reboots.
- **Android Mobile UI Polish:**
  - Updated primary action button labels for mobile clarity: "Fetch Details" -> "Analyze", "Download to Phone" -> "Download".
  - Cleaned up subtitle font to a modern sans-serif.
  - Added dedicated mobile bottom navigation bar (`Downloader`, `History`, `Settings`) for thumb-friendly mobile navigation.
  - Scoped hover effects under `@media (hover: hover)` to eliminate sticky touch highlight states on mobile buttons.
  - Normalized Instagram Reels duration display from `00:00` to `"Clip"` / `"Format: Media Clip"`.
- **Windows Startup Delay & Splash Screen Polish:**
  - Added `--splash assets/icon.png` in PyInstaller build workflow.
  - Deferred splash closing until the WebView2 window is painted (`on_window_ready`), eliminating the black window flash on Windows startup.
  - Ensured smooth in-app warmup transitions with guaranteed minimum display timing.

## [1.4.1]

- **Android APK Build Pipeline Fix:** Resolved the Chaquopy build failure on Ubuntu CI runners by removing the rigid `buildPython "python3"` fallback that was executing Python 3.12 instead of the required Python 3.11 environment.
- **Persistent Release Keystore & In-Place Updates:** Configured a dedicated, persistent release signing keystore with both v1 (JAR) and v2 (Full APK Signature) schemes enabled. This ensures that every future release maintains signature continuity across builds, eliminating the "App not installed as package appears to be invalid" / update conflict error.
- **Dynamic Release Notes & Mirror Resiliency:** Updated release notes generator to dynamically inspect compiled assets, preventing broken 404 download links on releases if an artifact is missing. Updated README links accordingly.
- **Code Cleanliness & Warning Elimination:** Removed redundant `str()` calls in `server/api.py` version probing.

## [1.4.0]

- **Engine Version Normalization:** Resolved a cosmetic issue where the status indicator showed `Engine vinstalled` instead of the genuine yt-dlp core version. The engine now inspects package metadata, module version attributes, and `yt_dlp.version.__version__` for robust version resolution.
- **Bilibili Thumbnail Hotlink Proxy:** Fixed thumbnail loading for Bilibili links caused by CDN hotlinking restrictions (HTTP 403 Forbidden). Added `no-referrer` policies and a backend streaming proxy (`/api/proxy/thumbnail`) with Bilibili referer headers.
- **Opus & M4A Format Disambiguation:** Rewrote audio stream parsing to independently extract native AAC/M4A streams vs Opus/WebM streams, displaying true format-specific bitrates and download footprints (~128 kbps vs ~160 kbps) rather than identical sizes.
- **Transparent Audio Download UI:** The active download card and queue now display stream transfer metrics alongside expected encoded target sizes (e.g. `44.2 MB (Stream • Target ~105.6 MB)`) with a dedicated `Encoding MP3...` badge and status indicator during FFmpeg post-processing.
- **Splash Screen Overhaul & Flash Elimination:** Eliminated the multi-stage visual glitch on launch. Fixed the bright white WebView2 canvas flash by initializing windows with dark mode background brushes, dismissed external Tkinter splashes, and implemented a smooth in-app CSS shimmer warmup card.
- **Codebase Sanitization & Legacy Cleanup:** Purged redundant icon boilerplate files (`apple-touch-icon.png`, `icon-192.png`, `icon-512.png`), removed dead non-Windows platform branches, eliminated unused `aiofiles` dependency, added ProGuard configuration for Android, and unified all internal identifiers and thread naming to Droply.
- **Platform Scope Formalization:** Cleaned all legacy Apple/iOS webclip meta tags and non-Windows file helpers to strictly align Droply with Windows (Desktop) and Android (Mobile).

## [1.3.9]

- **Integrated Authentication & Cookie Manager:** Added full dual-mode authentication support to seamlessly bypass YouTube anti-bot verification challenges ("Sign in to confirm you're not a bot") and access member-only or restricted media.
- **Browser Profile Session Extraction:** Automatically probes and extracts session cookies directly from installed local browser profiles (Mozilla Firefox, Brave Browser, Vivaldi, Google Chrome, Microsoft Edge, Opera) to authenticate downloads without manual export.
- **Persistent & Portable `cookies.txt` Import:** Added native file browsing, direct in-app upload, and automatic path detection for Netscape `cookies.txt` files (safely stored locally in `~/.droply/cookies.txt` or `%LOCALAPPDATA%\Droply\cookies.txt`).
- **Granular Error Humanization & Typo Diagnostics:** Transformed raw yt-dlp error traces into clear, actionable advice. Anti-bot challenges, video typos / unavailable media (e.g. distinguishing digit '0' vs letter 'O' in video IDs), private videos, and DRM restrictions are now accurately distinguished with dedicated quick-action remediation buttons.
- **Regional Bans & VPN Advisory:** Added intelligent detection for country-level ISP blocks and geo-restrictions (e.g. TikTok, Reddit, or regional ISP filters) with actionable VPN connection guidance (Cloudflare WARP, ProtonVPN, Windscribe) in the UI, Settings, and documentation.
- **Media Card Authentication Status Badge:** The media preview card and engine diagnostics card now display live authentication status (e.g. `🍪 cookies.txt Active` or `🍪 FIREFOX Session Active`).

## [1.3.8]

- **Precise Video & Audio Filesize Estimations:** Calibrated format stream size parsing to prioritize exact network stream sizes reported by yt-dlp over synthetic approximations, factoring in codec efficiency (AV1 / VP9 / H.264) and audio stream overhead. Video size estimates now accurately match downloaded file sizes (e.g. 1080p estimated at ~122 MB vs actual 122 MB, instead of 423 MB).
- **Format-Specific Audio Size Calculations:** Audio download options now compute realistic converted file sizes on disk based on the chosen output codec and media duration. Lossless WAV estimates accurately reflect uncompressed 16-bit 44.1kHz stereo PCM (~500 MB for 50-minute audio vs actual 506 MB), MP3 estimates reflect 320 kbps CBR (~100 MB), and M4A/Opus reflect source audio streams (~44 MB) rather than displaying identical footprints across all formats.
- **Fixed Recent Downloads Blinking & Notification Toast Loop:** Resolved an issue where completed single downloads continuously triggered repetitive "Download completed successfully!" toast notifications and caused the recent downloads list to flicker every 1.5 seconds. Active task IDs are now properly cleared on completion or failure, and queue cards update in-place without rebuilding the DOM.
- **Fixed Library & History Blank Cards:** Resolved a frontend DOM collision where clearing the history list container inadvertently destroyed the empty-state element, causing subsequent history loads to fail with an unhandled null-reference exception. History cards and download summaries now render reliably.
- **Default Quality & Audio Format Settings Enforcement:** Saved user preferences for Default Video Quality (e.g. 4K UHD, 2K QHD, 1080p FHD) and Default Audio Format (e.g. WAV, M4A, MP3, Opus) are now actively respected and pre-selected whenever new media links are analyzed or when toggling between video and audio modes.

## [1.3.7]

- **WebSocket Broadcast Serialization & Live Progress Sync:** Fixed the WebSocket concurrency race condition caused by unsynchronized ASGI send calls across worker threads during yt-dlp download hooks. Download progress, speed, ETA, and completion states now stream live to the UI without freezing at 0.0% ("Starting...").
- **Resolved App Startup Reference Error:** Fixed an unhandled `ReferenceError: container is not defined` in `setupHistory()` that halted frontend initialization, which previously prevented the "Check for Updates" modal, WebSocket listeners, system status pill, and dynamic version detection from activating.
- **Fail-Safe Background Polling Fallback:** Added resilient background task polling every 1.5s during active downloads, ensuring download progress and status transitions reliably complete in the UI even across network changes, socket drops, or local firewall interventions.
- **Instant Cancel & Remove Action Responsiveness:** Queue item and active card "Cancel" and "Remove" (X) buttons now immediately update local UI state, dismiss the active progress card, and clear cancelled tasks from the queue list.
- **Version Alignment & Dynamic Header Badging:** Updated all static version indicators, modal fallbacks, and API version loaders to `v1.3.7`.
- **Intelligent yt-dlp Version Normalization:** Normalized PyPI version comparisons (e.g. `2026.08.19` vs `2026.8.19`) using numerical component tuples so up-to-date core engines are accurately reported.

## [1.3.6]

- **Multi-Quality Re-download Isolation:** Resolved the issue where downloading the same media at a higher/different resolution (e.g., 144p followed by 1080p FHD) completed in 1 second by reusing the previous lower-quality file. Droply now enforces unique target filenames and enables download execution so distinct qualities download to disk independently without collisions.
- **Auto-Dismissal of Failed Download Error Cards:** The "Download unavailable" error card is now automatically dismissed whenever a retry is triggered, when a task transitions to downloading, or when a download finishes.
- **Resilient Open File & Multi-Level Path Resolution:** Escaped and sanitized all HTML attributes for media titles containing quotes or special characters. Added task ID and download folder fallback resolution to ensure "Open" and "Play" buttons in Recent Downloads and History reliably launch the file.
- **Reliable Library & History Rendering:** Added fault-tolerant item rendering in the History & Library tab, safeguarding against non-string format labels and unescaped thumbnail error handlers so every finished download renders cleanly in the list.
- **Transient Handshake & 403 Auto-Retry:** Added automatic retry guards in media metadata extraction and API fetch requests to eliminate transient "source server rejected the request" and connection warnings on initial interaction.
- **Streamlined Completion Interface:** Removed the redundant "Download Another" action button from the download completion card.

## [1.3.5]

- **Accurate Media Size Estimations:** Implemented realistic bitrate caps for high-framerate, VP9, and AV1 video streams (preventing inflated 24+ Mbps estimations) and calibrated audio calculations so format chips display genuine, realistic sizes.
- **Audio-Only Stream Network Footprints:** Audio-only format chips and cards now display genuine download payload sizes (e.g., ~15 MB for full-length high-bitrate audio) and clean descriptive labels rather than video-sized footprint estimates.
- **Socket Timeouts & Anti-Freeze Protections:** Added strict socket timeouts (`15s`), fragment retry loops, and network stall guards in yt-dlp to prevent downloads from hanging indefinitely during network interruptions.
- **Incomplete Stream Merge Prevention & Auto-Cleanup:** Incomplete video streams are never merged with finished audio streams if a connection drops. Temporary and partial files (`.part`, `.temp`) are now automatically purged on cancellation, retry, or failure.
- **Distinct Cancelled vs Failed States:** Updated the download queue interface to visually separate user-cancelled downloads (soft amber) from network or extraction failures (soft red).
- **Unicode Path Resolution for File Actions:** Added normalization for special Unicode punctuation (smart apostrophes, curly quotes) in media titles. "Open File" and "Reveal in Folder" reliably target the exact downloaded file without falling back to the application folder.
- **Synchronized History & Library Metrics:** Excluded failed or cancelled 0-byte ghost entries from the history log and download statistics, ensuring accurate item counts and library disk usage totals.

## [1.3.4]

- **Full Resolution Stream Extraction (Up to 4K / 2160p):** Removed restrictive client overrides that limited media streams to 360p. Droply now detects and offers all available resolutions (4K 2160p, 1440p, 1080p FHD, 720p HD, 480p, 360p, 240p) with seamless fallback so audio merging never caps video resolution.
- **True Audio-Only Downloads & Accurate Size Estimations:** Audio downloads now fetch genuine audio-only streams directly (saving over 100+ MB of network bandwidth per download) rather than downloading entire video streams. Format chips and download cards display accurate estimated sizes and bitrates.
- **Permanent Idle Sleeping Cat & Welcome Cue:** Preserved the sleeping cat artwork and "Ready for media" welcome prompt in static HTML and queue management so it never disappears during sessions, on launch, or after clearing downloads.
- **Refined Windows Desktop Controls:** Removed the mobile-specific "Download to Phone" label in favor of clean desktop action controls ("Download") tailored for Windows.
- **Target Quality Presets for Batch Downloads:** Enforced clean preset identifiers (4K UHD, Full HD 1080p, HD 720p, Best Auto, and Audio Only) that guarantee batch downloads respect the chosen resolution cap and automatically adapt to each link's maximum available quality.

## [1.3.3]

- **Native OS Clipboard Paste:** Direct desktop clipboard reading with zero browser permission popups and no manual prompt dialogs.
- **Intelligent Core Engine Status:** Clear detection of whether the embedded yt-dlp core is already up to date, eliminating misleading duplicate update messages.
- **Accurate Download Progress:** Progress meter displays matching totals upon completion with zero-byte fallback fixes.
- **Seamless Setup & Launch:** Added missing runtime threading imports to ensure smooth installation and startup.

## [1.3.2]

- **Runtime Import Resolution:** Added top-level threading and system imports preventing startup script exceptions.
- **Completion Progress Display:** Synchronized download byte counter to match total archive size on completion.

## [1.3.1]

- **Thread-Safe Download Manager:** Implemented cancellation tokens and generation counters to eliminate race conditions and looping downloads.
- **Installer Verification:** Added tempfile verification for clean Windows setup execution.

## [1.3.0]

- **Refined Cat-Inspired Design:** Minimalist feline outline divider, sleeping kitten idle state in the downloader queue, and cleaned-up UI hints.
- **Theme-Adaptive Interface:** Analyze button, update controls, and security badges automatically harmonize with your active color theme.
- **Live Services Monitor:** Animated breathing pulse indicator displays real-time local background engine connectivity and status.
- **Private by Design:** 100% on-device local processing with zero telemetry, zero analytics, and no external tracking.
- **Core Engine Stability:** Embedded yt-dlp core engine update system with dynamic version detection and seamless restart installer.
