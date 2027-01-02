<div align="center">

<img src="assets/logo.png" width="200" alt="Droply Logo">

## Your media. Your quality. Your library

*A local-first video, audio, and social media downloader for Windows and Android.*

*Download Videos, Reels, Shorts, playlists, albums, and audio from YouTube, Instagram, TikTok, Facebook, Reddit, X, Bilibili, and 1,000+ supported media sites at full quality — with live progress and speed tracking.*

[![Latest Release](https://img.shields.io/badge/Release-v1.4.10-6366f1.svg?style=flat-square)](https://github.com/Amlan-Sarkar/Droply/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-00d2ff.svg?style=flat-square)](LICENSE)
[![Platform: Windows](https://img.shields.io/badge/Windows-10%20%7C%2011%20(Stable)-0078d4.svg?style=flat-square&logo=windows)](https://github.com/Amlan-Sarkar/Droply/releases)
[![Platform: Android](https://img.shields.io/badge/Android-7.0%2B%20(Stable)-3ddc84.svg?style=flat-square&logo=android)](https://github.com/Amlan-Sarkar/Droply/releases)
[![Execution: 100% Local](https://img.shields.io/badge/Privacy-100%25%20Local-10b981.svg?style=flat-square)](https://github.com/Amlan-Sarkar/Droply)
[![Listed in ToolIndex](https://toolindex.org/badges/droply.svg)](https://toolindex.org/tools/droply/)
[![Add to Obtainium](https://img.shields.io/badge/Obtainium-1--Tap%20Install-6438B5.svg?style=flat-square)](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fadd%2Fhttps%3A%2F%2Fgithub.com%2FAmlan-Sarkar%2FDroply)

[**Get Droply**](#get-droply) · [**Explore Features**](#built-for-your-downloads) · [**Supported Sources**](#where-droply-works) · [**How to Use**](#using-droply)

<sub>*If Droply saves you time, leaving a ⭐ on GitHub helps more people discover it!*</sub>

</div>

---

## ✧ Why Droply?

Media downloads shouldn't require juggling browser tabs, managing scattered files, or guessing how long a download will take.

Droply brings media extraction, quality selection, download management, and file organization into one interface. Paste a supported link, inspect the available media, choose your preferred format, and follow the download from start to finish.

- **Choose your format:** Select available video resolutions or extract audio in supported formats.
- **Keep collections organized:** Download playlists and albums into dedicated folders.
- **Handle multiple links:** Queue multiple URLs and track their progress together.
- **See every download in motion:** Monitor progress, speed, downloaded size, and estimated time remaining.
- **Make it yours:** Customize download preferences, choose a theme, and revisit your local download history.
- **Keep control local:** Download operations run on your device without built-in analytics or third-party proxy routing.

---

<a id="built-for-your-downloads"></a>

## ✦ Built for your downloads

<table>
<tr>
<td width="50%" valign="top">

### 🎬 Video & Audio

Select from available resolutions, including 4K/2160p, 2K/1440p, 1080p, 720p, 480p, 360p where supported. Choose the best available format or inspect available containers and estimated file sizes.

Extract audio as MP3 (320 kbps), Apple AAC in M4A, Opus, or uncompressed WAV, with optional metadata and cover-art embedding.

</td>
<td width="50%" valign="top">

### 📚 Playlists & Albums

Detect supported playlist and album URLs, inspect item counts and dynamic size estimates, and organize downloads into a dedicated folder named after the playlist.

Keep related media together instead of scattering individual files across your download directory.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### ⚡ Live Tracking & Pause/Resume

Follow downloads with a live progress bar, speed in MB/s, downloaded bytes, and dynamic ETA. Pause and resume active downloads cleanly without restarting from scratch, backed by persistent queue recovery across restarts.

A breathing local services indicator also displays real-time engine connectivity and status.

</td>
<td width="50%" valign="top">

### 📥 Batch Queue, Clipboard & Drag-and-Drop

Add multiple URLs on separate lines or separated by commas, drag a link straight from your browser onto the Droply window, or one-click analyze links detected from your clipboard.

Droply parses valid links, applies global presets, and processes queues concurrently.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🗂️ Local Library & Disk Files

Switch cleanly between **History** and live **Files on Disk**, filter by **All / Video / Audio**, view thumbnails, duration, and quality badges, select multiple files for **Bulk Delete**, or open containing folders safely.

Filename presets (`{title}`, `{uploader} - {title}`, `{upload_date} - {title}`, `{playlist_index} - {title}`) and sanitization preserve clean titles while stripping Windows-reserved names and invalid characters.

</td>
<td width="50%" valign="top">

### ⚡ Hardened Runtime & Fast Boot

Instant splash feedback on launch paired with real-time startup progress and **WinError 448** Windows path hardening.

Includes automatic **Deno** JS runtime management, `yt-dlp-ejs` challenge solvers, and `curl_cffi` TLS impersonation out of the box.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🍪 Bot Challenge & 1-Click Fixes

Inline **Auth / Cookies** and **Engine Channel (`Stable` / `Nightly`)** selectors let you switch browser cookies or Netscape `cookies.txt` right from the downloader.

Categorized error cards offer 1-click fixes for engine updates, FFmpeg setup, and cookie auth.

</td>
<td width="50%" valign="top">

### 🌐 Regional Network Resilience

Smart error detection identifies country-level ISP blocks and geo-restrictions, providing actionable guidance for seamless downloads with VPNs like Cloudflare WARP or ProtonVPN.

</td>
</tr>
</table>

<div align="center">
  <img src="assets/splash.png" width="520" alt="Droply Native Splash Screen" style="border-radius: 14px; box-shadow: 0 12px 35px rgba(0,0,0,0.6); margin: 18px 0;">
</div>

### More built in

- **In-app updates:** Check for new Droply releases and install updates directly inside the application on both Windows and Android.
- **Engine channels & maintenance:** Switch between **Stable** and **Nightly** yt-dlp channels and update the core engine + Deno runtime inside the app.
- **403 / Extractor Auto-Retry:** Automatically refreshes outdated yt-dlp extractors on HTTP 403 / signature errors and retries downloads seamlessly.
- **Close to System Tray:** Optionally hide Droply to the Windows notification area with live progress tooltips and completion balloon alerts while queued playlists finish in the background.
- **SponsorBlock:** Optional YouTube sponsor-segment removal (`--sponsorblock-remove`) to skip sponsor reads and self-promos cleanly.
- **Flexible download settings:** Customize default download directory, filename presets, quality/audio presets, metadata embedding, themes (**Neon Midnight**, **OLED Pure Black**, **Cyberpunk Neon**), and concurrent download limits — with **instant auto-save** on every change.
- **SHA-256 release verification:** Every GitHub Release publishes `SHA256SUMS.txt` alongside Windows and Android packages so downloads can be verified cleanly.
- **Local-first execution:** No built-in telemetry, analytics, or external tracking.

---

<a id="get-droply"></a>

## ⬇️ Get Droply

Droply provides pre-compiled packages for Windows and Android. Development tools and a separate Python installation are not required for the packaged releases.

### 🪟 Windows — Stable

*The primary Droply experience, powered by the full Windows download engine.*

| Package | Format | Download (v1.4.10) | Latest Mirror |
| :--- | :--- | :--- | :--- |
| **Droply Setup** *(Recommended)* | `.exe` Modern Installer | [**Download v1.4.10**](https://github.com/Amlan-Sarkar/Droply/releases/download/v1.4.10/Droply-Setup.exe) | [Latest Installer Mirror](https://github.com/Amlan-Sarkar/Droply/releases/latest/download/Droply-Setup.exe) |
| **Droply Portable** | Standalone `.zip` | [**Download v1.4.10**](https://github.com/Amlan-Sarkar/Droply/releases/download/v1.4.10/Droply-Windows-x64.zip) | [Latest ZIP Mirror](https://github.com/Amlan-Sarkar/Droply/releases/latest/download/Droply-Windows-x64.zip) |

#### Install or launch

- **A. Setup Installer:**
  1. Download **`Droply-Setup.exe`**.
  2. Run the installer and follow the prompts. Droply installs into your user profile without requiring administrator prompts.
  3. Launch from the Start Menu, Windows Search, or desktop shortcut. Supports clean, seamless updates.
- **B. Portable Archive:**
  1. Download **`Droply-Windows-x64.zip`**.
  2. Extract the archive to your preferred folder.
  3. Run **`Droply.exe`**. No installation required—runs from any folder or USB drive.

#### Windows compatibility

| Requirement | Details |
| :--- | :--- |
| **Operating system** | Windows 10, version 1809 or later, or Windows 11 |
| **Architecture** | x86_64 |
| **Interface dependency** | Microsoft Edge WebView2 *(with automatic browser fallback)* |
| **Framework** | .NET Framework 4.5+ |
| **Media engine** | yt-dlp with bundled FFmpeg |
| **Media capabilities** | High-resolution stream merging, audio conversion, playlist folders |
| **Desktop integration** | Native taskbar integration, badges & Win32 System Tray mode |
| **Testing note** | Tested on Windows 11 |

[Browse all Windows releases →](https://github.com/Amlan-Sarkar/Droply/releases)

---

### 🤖 Android — Native Edition (Stable)

*A native Android edition rebuilt in Kotlin + Jetpack Compose with `youtubedl-android`, bringing Droply's local-first download workflow cleanly to mobile.*

| Package | Supported Architectures | Direct Package | Releases & Auto-Update |
| :--- | :--- | :--- | :--- |
| **Droply for Android** | `arm64-v8a`, `armeabi-v7a` | [**Download APK (v1.4.10)**](https://github.com/Amlan-Sarkar/Droply/releases/download/v1.4.10/Droply-Android.apk) | [All Releases](https://github.com/Amlan-Sarkar/Droply/releases) · Obtainium (`github.com/Amlan-Sarkar/Droply`) |

#### Installation

- **Direct APK:**
  1. Download **`Droply-Android.apk`** to your device.
  2. Open the APK file and allow *"Install unknown apps"* if prompted.
  3. Launch Droply from your app drawer, or use the Android **Share** menu from any supported app to send links straight to Droply.
- **Obtainium (Recommended for Auto-Updates):**
  - [**1-Tap Add Droply to Obtainium →**](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fadd%2Fhttps%3A%2F%2Fgithub.com%2FAmlan-Sarkar%2FDroply) *(opens Obtainium on Android and pre-fills everything automatically)*
  - Or open [Obtainium](https://obtainium.imranr.dev/) → **Add App** and paste **`https://github.com/Amlan-Sarkar/Droply`** (`fastlane/metadata/android/en-US` is included for store metadata).

#### Android compatibility

| Requirement | Details |
| :--- | :--- |
| **Minimum operating system** | Android 7.0 Nougat, API 24+ |
| **Architectures** | `arm64-v8a`, `armeabi-v7a` |
| **User interface** | Native Kotlin + Jetpack Compose (with Neon Midnight, OLED Pure Black, Cyberpunk Neon themes) |
| **Media engine** | `youtubedl-android` (`yt-dlp` + embedded FFmpeg NDK) |
| **Current capabilities** | Adaptive resolutions (up to 4K / 1440p / 1080p), 4 audio codecs (`MP3`, `M4A`, `OPUS`, `WAV`), metadata tags, SponsorBlock toggle, persisted downloads-sheet thumbnails, selectable download location, in-app APK updates, and SAF `cookies.txt` auth |
| **Storage location** | **Media Library** (`Movies/Droply` & `Music/Droply` default), **Downloads/Droply**, or any **Custom SAF folder** |
| **Preferences storage** | Persistent native Android `SharedPreferences` |
| **Status** | Stable native Kotlin + Jetpack Compose edition (`CI` signed build) |

> [!NOTE]
> **Android Storage & Playback:**
> By default, downloads are published to Android's public MediaStore (`Movies/Droply` for videos and `Music/Droply` for audio) so they appear immediately in Gallery, Music, VLC, and Files apps—or switch **Download Location** in Settings to `Downloads/Droply` or any custom folder via Android's Storage Access Framework (`OpenDocumentTree`). Tapping **Play / Open** inside **Downloads** launches your installed media players cleanly.

---

<a id="where-droply-works"></a>

## 🌐 Where Droply works

Droply uses yt-dlp to extract supported media across 1,000+ sites. Actual compatibility, available streams, and maximum quality depend on the source website and individual media link.

| Source | Supported media | Quality and behavior |
| :--- | :--- | :--- |
| **YouTube** | Videos, Shorts, music, playlists | Up to 4K UHD 60fps on Windows, with automatic high-bitrate video/audio stream merging |
| **Instagram** | Reels, Stories, posts, carousels | MP4 video clips and high-resolution images where available |
| **TikTok** | Video posts and audio clips | High-definition video streams without platform watermarks where supported |
| **X / Twitter** | Video tweets, clips, GIF loops | Best available progressive MP4 bitrate streams |
| **Facebook** | Public watch videos and Reels | High-definition and standard MP4 streams |
| **Reddit** | Hosted videos (`v.redd.it`) | Automatic video and audio track merging |
| **Bilibili** | Videos and animation clips | High-resolution streaming media |
| **Vimeo** | Showcase and portfolio videos | Adaptive MP4 streams |
| **SoundCloud** | Audio tracks and full albums | High-quality audio extraction |
| **Direct links** | `.mp4`, `.webm`, `.mp3`, `.wav` | Accelerated streaming chunk downloads |

---

<a id="using-droply"></a>

## 🎯 Using Droply

### 🪟 Windows Desktop Guide

#### 1. Single Media Download

1. **Copy a link:** Copy any media URL (YouTube, Instagram, TikTok, Reddit, X, Facebook, etc.).
2. **Paste & Analyze:** Paste into the input field, drag a link from your browser onto the window, or click **Paste**, then click **Analyze** (or press Enter).
3. **Select Quality:**
   - **Video Mode:** Select *Best Available (Auto)*, *4K UHD (2160p)*, *2K QHD (1440p)*, *Full HD (1080p)*, *HD (720p)*, or *SD (480p)*.
   - **Audio Mode:** Choose *MP3 (320 kbps HQ)*, *M4A (Apple AAC)*, *OPUS (Web Audio)*, or *WAV (Lossless PCM)*.
4. **Download & Resume:** Click **Download** to monitor real-time speed (MB/s), downloaded bytes, and dynamic ETA—and **Pause / Resume** anytime.
5. **Access Media:** Click **Play / Open File**, **Open Containing Folder**, or switch to **Library & History → Files on Disk** to filter, inspect file details, or single/bulk delete saved files.

#### 2. Playlists, Albums & Series

1. Paste a playlist or series link. Droply parses all tracks and displays total duration and item count.
2. Choose your quality preset (4K, 2K, 1080p, 720p, 480p, Best Auto, or Audio). Estimated sizes accurately reflect combined stream bitrates.
3. Droply automatically creates a dedicated subfolder named after the playlist in your download directory.

#### 3. Batch Downloads & Queue Management

1. Click **Batch** in the Downloader input bar and paste multiple URLs (one per line).
2. Apply a global quality preset and click download to process the queue.

---

### 🤖 Android Mobile Guide

#### 1. Quick Download & System Share Menu

- **Option A (In-App):** Open Droply on Android, paste any link (or batch links), and tap **Analyze**. Choose from 10 video/audio quality tiers and tap **Download to Device**.
- **Option B (System Share):** In YouTube, Instagram, Twitter/X, or TikTok, tap **Share** and select **Droply**. Droply opens, auto-analyzes the media, and prepares your download immediately.

#### 2. Downloads & Settings Sheets

- Tap the **Downloads** icon in the top bar (or active bottom progress bar) to pause/resume active tasks, manage the **AUTO-FIFO Queue**, filter recent downloads by **All / Video / Audio**, and open saved files in your preferred player.
- Tap the **Settings** gear icon to switch themes (**Neon Midnight**, **OLED Pure Black**, **Cyberpunk Neon**), select **Stable / Nightly** engine channels, choose your **Download Location** (**Media Library**, **Downloads**, or a **Custom** SAF folder), toggle metadata & **SponsorBlock**, or import `cookies.txt`.

#### 3. Media Player Launching & File Access

- **Play / Open:** Opens saved files from `Movies/Droply`, `Music/Droply`, `Downloads/Droply`, or your chosen custom folder in installed video or music players (VLC, MX Player, Google Photos, etc.).

#### 4. Importing cookies.txt via SAF

- If a site challenges requests with bot verification or age gates, tap **Import cookies.txt** right in **Settings** (or on the error banner) to select your Netscape `cookies.txt` using Android's system file picker. [See step-by-step instructions below →](#bot-bypass-android)

---

<a id="bot-bypass-and-auth"></a>

## 🍪 Bypassing YouTube "Sign In to Confirm You're Not a Bot"

YouTube occasionally challenges anonymous requests from downloaders with anti-bot verification checks (`Sign in to confirm you're not a bot`). Droply provides built-in solutions for both Windows and Android:

### 🪟 Windows Desktop Setup

#### Option 1 (Easiest) — Local Browser Session Extraction

1. Open **Settings** in Droply.
2. Under **Browser Session Extraction**, select **Auto-Probe Installed Browsers** or choose your installed browser (e.g., **Firefox**, **Brave**, **Vivaldi**, **Edge**, or **Chrome**).
3. Droply will automatically use your existing browser session to authenticate requests.

#### Option 2 (Persistent & Portable) — cookies.txt Import

1. In your browser (Chrome, Edge, or Firefox), install the extension **Get cookies.txt LOCALLY**.
2. Log into YouTube, click the extension icon, and export your cookies as `cookies.txt`.
3. In Droply **Settings**, click **Browse...** or **Upload...** under **Persistent cookies.txt File** and select your file.
4. Your cookies are saved securely on your PC in `~/.droply/cookies.txt` (or `%LOCALAPPDATA%\Droply\cookies.txt`) and never transmitted anywhere else.

---

<a id="bot-bypass-android"></a>

### 🤖 Android Setup (SAF `cookies.txt` Import)

On Android, Droply supports standard Netscape `cookies.txt` files via Android's Storage Access Framework (SAF):

1. **Export cookies:**
   - **From Desktop:** In Chrome, Edge, or Firefox, install the extension **Get cookies.txt LOCALLY**, log into YouTube, export `cookies.txt`, and transfer it to your phone.
   - **From Mobile:** Use a mobile browser supporting extensions (such as **Firefox for Android** or **Kiwi Browser**), export `cookies.txt` to your device.
2. **Import in Droply:**
   - Open **Settings** (gear icon) in Droply on Android (or tap **Import cookies.txt** on an auth error card).
   - Tap **Import cookies.txt** and pick your exported `.txt` file.
3. **Private Storage:**
   Droply validates the Netscape format and copies it into private app storage (`filesDir/droply_cookies.txt`), passing it to `yt-dlp` automatically until you tap **Clear**.

---

<a id="regional-bans-advisory"></a>

## 🌐 Regional Bans & VPN Advisory

> [!WARNING]
> **Platform Bans (e.g., TikTok in India, regional geo-blocks):**  
> If an online platform is banned or restricted by your country's government or Internet Service Providers (ISPs), connection attempts will silently time out (*"Connection timed out or was blocked by host/ISP"*).

To download media from banned or region-locked platforms:

- **Turn on a VPN** connected to an unrestricted region (e.g. **Cloudflare WARP**, **ProtonVPN**, or **Windscribe**).
- Or configure a system HTTP/SOCKS5 proxy before launching Droply. Droply will immediately route traffic through the active connection.

---

## ⚙️ Under the hood

Droply combines a local interface with its media extraction engine and supporting tools:

| Component | Role |
| :--- | :--- |
| **yt-dlp + yt-dlp-ejs + Deno** | Media extraction, JS challenge solving, and resumable downloading |
| **curl_cffi** | Browser TLS fingerprint impersonation on Windows |
| **FFmpeg** | Stream merging, audio transcoding, metadata & cover-art embedding (Windows & Android NDK) |
| **Microsoft Edge WebView2 + FastAPI** | Windows desktop interface and localhost API/SSE backend |
| **Kotlin + Jetpack Compose (`youtubedl-android`)** | Native Android UI, foreground download service, MediaStore & SAF storage integration |

---

## ⚖️ Privacy & responsible use

Droply is an open-source utility designed for personal archival, educational, and authorized fair-use purposes.

### 🛡️ Security & Privacy Architecture

- **Localhost-Only & Host Validation:** Backend server strictly binds to `127.0.0.1`, validates `Host` headers against localhost, and disables `/docs` and `/openapi.json` in production.
- **Dynamic Authentication Token:** All `/api/*` and SSE (`/api/events/stream`) endpoints require a cryptographic `X-Auth-Token` generated at startup.
- **Cross-Site Attack Protection & Input Validation:** Requests with external `Origin` headers or `Sec-Fetch-Site: cross-site` are rejected with `403`, and uploaded `cookies.txt` files are validated for Netscape format.
- **Command Injection & Traversal Prevention:** File launch and reveal calls use `os.startfile()` and `shell=False` `explorer.exe` arguments alongside strict `is_safe_subpath()` checks on library reads/deletes.
- **Input Bounding:** Hard limits on URL lengths (2048 chars), directory paths (1000 chars), and playlist items (500 items ceiling) protect system memory against denial-of-service abuse.
- **Zero Telemetry:** No third-party analytics, ads, or external cloud telemetry requests.

### Copyright and platform terms

Users are solely responsible for complying with applicable copyright laws and website Terms of Service. Droply does not bypass DRM (Digital Rights Management), decrypt subscription-protected streams, or circumvent private authentication walls. Only download media you own or are authorized to access and save.

---

## 💬 Feedback & community

- 🐛 **Issues & feature requests:** [Open an issue on GitHub](https://github.com/Amlan-Sarkar/Droply/issues)
- 🚀 **Releases & updates:** [Browse all Droply releases](https://github.com/Amlan-Sarkar/Droply/releases)
- 📂 **Source code:** [Explore the Droply repository](https://github.com/Amlan-Sarkar/Droply)

---

## 📄 License

Droply is distributed under the [MIT License](LICENSE).

<div align="center">
<br>

Made with care, a little curiosity, and a feline friend. 🐈  
**Yours Truly, Droply**

</div>
