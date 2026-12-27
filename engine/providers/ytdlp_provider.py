"""
Droply - Universal yt-dlp Provider
Harnesses yt-dlp, Deno JS runtime, curl_cffi, and local FFmpeg to extract metadata,
detect qualities, merge video/audio streams, and convert audio formats across 1,000+ platforms.
"""

import os
import re
import sys
import copy
import time
import shutil
import logging
import importlib
import threading
from pathlib import Path
from typing import List, Dict, Any, Callable, Optional
from urllib.parse import urlparse

from .base import BaseProvider, MediaMetadata, MediaFormat, ProviderCapabilities
from ..file_manager import sanitize_filename, get_unique_filename, format_bytes, format_seconds, resolve_existing_path
from ..runtime_updater import get_deno_path, get_bin_dir, sync_engine_packages
from ..win_hardening import patch_ytdlp_jsruntime

logger = logging.getLogger("Droply.YtDlpProvider")

_yt_dlp = None


def get_yt_dlp():
    """Lazy loader for yt-dlp to dramatically accelerate application cold boot."""
    global _yt_dlp
    if _yt_dlp is None:
        import yt_dlp
        patch_ytdlp_jsruntime()
        _yt_dlp = yt_dlp
    return _yt_dlp


try:
    import imageio_ffmpeg
except ImportError:
    imageio_ffmpeg = None


PLATFORM_PATTERNS = [
    (r'(?:youtube\.com|youtu\.be)', 'YouTube'),
    (r'(?:twitter\.com|x\.com)', 'Twitter / X'),
    (r'tiktok\.com', 'TikTok'),
    (r'reddit\.com', 'Reddit'),
    (r'instagram\.com', 'Instagram'),
    (r'vimeo\.com', 'Vimeo'),
    (r'soundcloud\.com', 'SoundCloud'),
    (r'twitch\.tv', 'Twitch'),
    (r'facebook\.com|fb\.watch', 'Facebook'),
    (r'dailymotion\.com', 'Dailymotion'),
    (r'pinterest\.com', 'Pinterest'),
    (r'bandcamp\.com', 'Bandcamp'),
    (r'bilibili\.com|b23\.tv', 'Bilibili'),
    (r'threads\.net', 'Threads'),
    (r'bluesky\.app|bsky\.app', 'Bluesky'),
]

# Thread-safe 5-minute TTL cache for metadata extraction
_MEDIA_INFO_CACHE: Dict[str, tuple[float, MediaMetadata]] = {}
_CACHE_LOCK = threading.Lock()
_CACHE_TTL_SECONDS = 300.0
_MAX_PLAYLIST_ITEMS = 500


def clear_media_info_cache() -> None:
    """Clears cached media metadata."""
    with _CACHE_LOCK:
        _MEDIA_INFO_CACHE.clear()


def is_youtube_url(url: str) -> bool:
    u = (url or "").lower()
    return "youtube.com" in u or "youtu.be" in u


def map_ytdlp_error(raw_err: Any) -> Dict[str, str]:
    """
    Transforms raw yt-dlp error into a structured diagnostic payload:
    {code, friendly, suggestion, technical, source}.
    """
    raw_str = str(raw_err)
    clean = re.sub(r'\x1b\[[0-9;]*[a-zA-Z]', '', raw_str).strip()
    err = clean.lower()

    if "requested format is not available" in err:
        return {
            "code": "FORMAT_UNAVAILABLE",
            "friendly": "The requested video format or quality is not available from the source.",
            "suggestion": "Try selecting a different resolution (e.g. 1080p, 720p) or an audio-only format.",
            "technical": raw_str,
            "source": "platform",
        }
    if "drm" in err or "protected" in err:
        return {
            "code": "DRM_PROTECTED",
            "friendly": "This media is protected by DRM (Digital Rights Management) and cannot be downloaded.",
            "suggestion": "DRM-encrypted media streams cannot be decrypted.",
            "technical": raw_str,
            "source": "platform",
        }
    if "confirm you're not a bot" in err or "not a bot" in err or "bot verification" in err or "sign in to confirm" in err:
        return {
            "code": "BOT_CHECK",
            "friendly": "YouTube anti-bot verification challenge triggered.",
            "suggestion": "YouTube is challenging automated requests from this network. Select a signed-in browser or upload cookies.txt in Droply Settings (~/.droply/cookies.txt) to bypass this check.",
            "technical": raw_str,
            "source": "platform",
        }
    if "private video" in err or "this video is private" in err:
        return {
            "code": "PRIVATE_VIDEO",
            "friendly": "This media is private or requires account login to view.",
            "suggestion": "Make sure the URL is accessible and the media is public, or provide session cookies in Settings.",
            "technical": raw_str,
            "source": "platform",
        }
    if "age-restricted" in err or "confirm your age" in err or "sign in to view" in err:
        return {
            "code": "AGE_RESTRICTED",
            "friendly": "This media is age-restricted and requires an authenticated account.",
            "suggestion": "Select your signed-in browser or provide cookies.txt in Settings to authenticate locally.",
            "technical": raw_str,
            "source": "platform",
        }
    if "members-only" in err or "members only" in err or "join this channel" in err:
        return {
            "code": "MEMBERS_ONLY",
            "friendly": "This video is restricted to channel members only.",
            "suggestion": "If you are a member, select your signed-in browser or cookies.txt in Settings.",
            "technical": raw_str,
            "source": "platform",
        }
    if "video is unavailable" in err or "this video is unavailable" in err or "unavailable" in err:
        return {
            "code": "UNAVAILABLE",
            "friendly": "This media is unavailable.",
            "suggestion": "Please check the URL for typos (such as digit '0' vs letter 'O') or verify that the video has not been deleted or restricted.",
            "technical": raw_str,
            "source": "platform",
        }
    if "sign in" in err or "login" in err:
        return {
            "code": "PRIVATE_VIDEO",
            "friendly": "This media is private or requires account login to view.",
            "suggestion": "Make sure the URL is accessible and the media is public, or provide session cookies in Settings.",
            "technical": raw_str,
            "source": "platform",
        }
    if "is a live stream" in err or "live event will begin" in err or "premieres in" in err or "live event has ended" in err:
        return {
            "code": "LIVE_STREAM",
            "friendly": "This media is currently streaming live or is an upcoming premiere.",
            "suggestion": "Wait until the live broadcast ends and the full recording is published.",
            "technical": raw_str,
            "source": "platform",
        }
    if "http error 429" in err or "too many requests" in err or "rate-limit" in err:
        return {
            "code": "RATE_LIMITED",
            "friendly": "The source platform is temporarily rate-limiting requests (HTTP 429).",
            "suggestion": "Wait a couple of minutes before trying again or authenticate with browser cookies.",
            "technical": raw_str,
            "source": "network",
        }
    if "ffmpeg is not installed" in err or "ffprobe not found" in err or "ffmpeg not found" in err:
        return {
            "code": "FFMPEG_MISSING",
            "friendly": "FFmpeg media processor was not found on your computer.",
            "suggestion": "Install FFmpeg from Settings or restart Droply to auto-restore FFmpeg.",
            "technical": raw_str,
            "source": "system",
        }
    if "untrusted mount point" in err or "winerror 448" in err:
        return {
            "code": "UNTRUSTED_MOUNT_POINT",
            "friendly": "Windows blocked a broken junction or mount point in your system PATH (WinError 448).",
            "suggestion": "Check broken symlinks/NVM junctions in your system PATH or restart Droply.",
            "technical": raw_str,
            "source": "system",
        }
    if (
        "403" in err
        or "forbidden" in err
        or "unable to extract" in err
        or "signature extraction failed" in err
        or "n challenge solving failed" in err
    ):
        return {
            "code": "ENGINE_OUTDATED",
            "friendly": "Download unavailable. The source server rejected the request or updated its stream signature (403 Forbidden).",
            "suggestion": "Click 'Update Engine' or retry — Droply can automatically refresh yt-dlp and Deno to resolve platform changes.",
            "technical": raw_str,
            "source": "app",
        }
    if "404" in err or "not found" in err or "deleted" in err:
        return {
            "code": "NOT_FOUND",
            "friendly": "Media not found. The content may have been deleted or the link is incorrect.",
            "suggestion": "Verify that the URL exists and is publicly accessible in a web browser.",
            "technical": raw_str,
            "source": "platform",
        }
    if "geo" in err or "country" in err:
        return {
            "code": "GEO_BLOCKED",
            "friendly": "This media is geo-restricted and not available in your region.",
            "suggestion": "This content is blocked in your geographical location. Connect to a VPN (such as Cloudflare WARP, ProtonVPN, or Windscribe) in an unrestricted region.",
            "technical": raw_str,
            "source": "platform",
        }
    if "unreachable" in err or "connection" in err or "timed out" in err or "timeout" in err or "refused" in err or "reset by peer" in err:
        return {
            "code": "CONNECTION_TIMEOUT",
            "friendly": "Network connection timed out or was blocked by host/ISP.",
            "suggestion": "If this platform is restricted or banned by your ISP/region (e.g. TikTok, Reddit, or ISP filters), connect to a VPN (such as Cloudflare WARP or ProtonVPN).",
            "technical": raw_str,
            "source": "network",
        }
    if "unsupported url" in err:
        return {
            "code": "UNSUPPORTED_URL",
            "friendly": "This URL is not recognized or not currently supported.",
            "suggestion": "Ensure the URL starts with https:// and points to a supported platform.",
            "technical": raw_str,
            "source": "platform",
        }

    return {
        "code": "UNKNOWN",
        "friendly": "An error occurred while accessing the media resource.",
        "suggestion": "Make sure the URL is accessible and the media is public.",
        "technical": raw_str,
        "source": "platform",
    }


def humanize_error(raw_err: str) -> Dict[str, str]:
    """Backwards-compatible error mapper returning friendly, suggestion, and technical."""
    mapped = map_ytdlp_error(raw_err)
    return {
        "friendly": mapped["friendly"],
        "suggestion": mapped["suggestion"],
        "technical": mapped["technical"],
    }


def _raise_mapped_error(raw_err: Any) -> None:
    d = map_ytdlp_error(raw_err)
    raise ValueError(f"{d['friendly']}|SPLIT|{d['suggestion']}|SPLIT|{d['technical']}|SPLIT|{d['code']}|SPLIT|{d['source']}")


_YT_TEMPLATE_TOKEN_MAP = {
    "{title}": "%(title).140B",
    "{uploader}": "%(uploader,channel|Creator).50B",
    "{upload_date}": "%(upload_date>%Y-%m-%d|Unknown)s",
    "{playlist_index}": "%(playlist_index|01)s",
}


def resolve_ytdlp_filename_template(template: str) -> str:
    """Converts a Droply filename preset into a safe yt-dlp output template stem."""
    raw = (template or "{title}").strip()
    if not raw:
        return ""
    sanitized = re.sub(r'[<>:"/\\|?*]', "_", raw).strip()
    for token, ytdlp_token in _YT_TEMPLATE_TOKEN_MAP.items():
        sanitized = sanitized.replace(token, ytdlp_token)
    return sanitized


class YtDlpProvider(BaseProvider):
    def __init__(self):
        self.ffmpeg_path = self._locate_ffmpeg()
        self.js_runtimes = self._locate_js_runtime()

    def _locate_js_runtime(self) -> Dict[str, Any]:
        deno_path = get_deno_path()
        if deno_path:
            return {'deno': {'path': deno_path}}
        node_path = shutil.which("node") or shutil.which("node.exe")
        if node_path:
            return {'node': {'path': node_path}}
        return {}

    def _locate_ffmpeg(self) -> Optional[str]:
        binary_name = "ffmpeg.exe" if os.name == "nt" else "ffmpeg"
        candidates = []

        # 1. Next to executable (PyInstaller onedir root and subfolders)
        if getattr(sys, "frozen", False):
            exe_dir = Path(sys.executable).resolve().parent
            candidates.extend([
                exe_dir / "bin" / binary_name,
                exe_dir / binary_name,
                exe_dir / "_internal" / "bin" / binary_name,
                exe_dir / "_internal" / binary_name,
            ])
            if hasattr(sys, "_MEIPASS"):
                candidates.extend([
                    Path(sys._MEIPASS) / "bin" / binary_name,
                    Path(sys._MEIPASS) / binary_name,
                ])

        # 2. Local repository bin folder & Droply managed bin dir
        proj_dir = Path(__file__).resolve().parent.parent.parent
        candidates.extend([
            proj_dir / "bin" / binary_name,
            proj_dir / binary_name,
            get_bin_dir() / binary_name,
        ])

        # 3. imageio_ffmpeg bundled binary
        if imageio_ffmpeg is not None:
            try:
                img_ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
                if img_ffmpeg and os.path.exists(img_ffmpeg):
                    candidates.append(Path(img_ffmpeg))
            except Exception:
                pass

        # 4. System PATH
        which_path = shutil.which("ffmpeg") or shutil.which("ffmpeg.exe")
        if which_path:
            candidates.append(Path(which_path))

        for cand in candidates:
            try:
                if cand and cand.is_file():
                    return str(cand)
            except Exception:
                continue

        return None

    def can_handle(self, url: str) -> bool:
        try:
            parsed = urlparse(url)
            return bool(parsed.scheme in ("http", "https") and parsed.netloc)
        except Exception:
            return False

    def detect_platform(self, url: str) -> str:
        for pattern, name in PLATFORM_PATTERNS:
            if re.search(pattern, url, re.IGNORECASE):
                return name
        parsed = urlparse(url)
        return parsed.netloc.replace("www.", "").capitalize() if parsed.netloc else "Web Media"

    def is_playlist_url(self, url: str) -> bool:
        if not url:
            return False
        if "list=" in url and ("/playlist" in url or "watch?v=" not in url):
            return True
        if "/playlist" in url or "/sets/" in url or "/album/" in url:
            return True
        return False

    def _locate_cookie_file(self) -> Optional[str]:
        """
        Locates any available cookies.txt file for yt-dlp authentication and bot bypass.
        """
        try:
            from ..settings_manager import settings_manager
            custom_path = settings_manager.get("cookie_file")
            if custom_path and os.path.exists(custom_path) and os.path.getsize(custom_path) > 0:
                return str(custom_path)
        except Exception:
            pass

        localappdata = os.environ.get('LOCALAPPDATA')
        if localappdata:
            local_app_cookie = Path(localappdata) / "Droply" / "cookies.txt"
            if local_app_cookie.exists() and local_app_cookie.stat().st_size > 0:
                return str(local_app_cookie)

        home_cookie = Path.home() / ".droply" / "cookies.txt"
        if home_cookie.exists() and home_cookie.stat().st_size > 0:
            return str(home_cookie)

        app_cookie = Path.cwd() / "cookies.txt"
        if app_cookie.exists() and app_cookie.stat().st_size > 0:
            return str(app_cookie)

        return None

    def _get_cookie_browser(self) -> Optional[str]:
        try:
            from ..settings_manager import settings_manager
            pref = settings_manager.get("cookie_browser", "none")
            if not pref or pref == "none":
                return None
            if pref != "auto":
                return str(pref).lower()
            candidates = ['firefox', 'brave', 'vivaldi', 'edge', 'chrome', 'opera']
            ytdlp_mod = get_yt_dlp()
            for b in candidates:
                try:
                    probe_ydl = ytdlp_mod.YoutubeDL({'cookiesfrombrowser': (b,), 'quiet': True})
                    if len(list(probe_ydl.cookiejar)) > 0:
                        return b
                except Exception:
                    continue
        except Exception:
            pass
        return None

    def _get_ydl_opts(
        self,
        url: str = "",
        is_playlist: bool = False,
        cookie_file: Optional[str] = None,
    ) -> Dict[str, Any]:
        # Refresh JS runtime and FFmpeg dynamically in case background download completed
        self.js_runtimes = self._locate_js_runtime()
        if not self.ffmpeg_path or not os.path.exists(self.ffmpeg_path):
            self.ffmpeg_path = self._locate_ffmpeg()

        opts: Dict[str, Any] = {
            'quiet': True,
            'no_warnings': True,
            'ignoreconfig': True,
            'extract_flat': 'in_playlist' if is_playlist else False,
            'skip_download': True,
            'socket_timeout': 30,
            'retries': 10,
            'fragment_retries': 10,
            'extractor_retries': 5,
            'file_access_retries': 3,
            'concurrent_fragment_downloads': 5,
            'buffersize': 16384,
        }
        if is_youtube_url(url):
            opts['sleep_interval_requests'] = 0.75
        if self.js_runtimes:
            opts['js_runtimes'] = self.js_runtimes
        if not is_playlist:
            opts['noplaylist'] = True
        if self.ffmpeg_path and os.path.exists(self.ffmpeg_path):
            opts['ffmpeg_location'] = self.ffmpeg_path

        active_cookie = cookie_file if (cookie_file and os.path.exists(cookie_file)) else self._locate_cookie_file()
        if active_cookie:
            opts['cookiefile'] = active_cookie
        else:
            cookie_browser = self._get_cookie_browser()
            if cookie_browser:
                opts['cookiesfrombrowser'] = (cookie_browser,)

        return opts

    def get_metadata(self, url: str) -> MediaMetadata:
        clean_url = url.strip()
        active_cookie = self._locate_cookie_file() or ""
        try:
            from ..settings_manager import settings_manager
            cookie_browser_pref = settings_manager.get("cookie_browser", "none")
        except Exception:
            cookie_browser_pref = "none"

        cache_key = f"{clean_url}||{cookie_browser_pref}||{active_cookie}"
        now = time.time()

        with _CACHE_LOCK:
            cached = _MEDIA_INFO_CACHE.get(cache_key)
            if cached and (now - cached[0]) < _CACHE_TTL_SECONDS:
                return copy.deepcopy(cached[1])
            elif cached:
                _MEDIA_INFO_CACHE.pop(cache_key, None)

        is_playlist = self.is_playlist_url(clean_url)
        opts = self._get_ydl_opts(url=clean_url, is_playlist=is_playlist)
        info = None
        last_error = None
        ytdlp_mod = get_yt_dlp()

        # Step 1: Standard extraction with short transient retry
        for attempt in range(2):
            try:
                with ytdlp_mod.YoutubeDL(opts) as ydl:
                    info = ydl.extract_info(clean_url, download=False)
                if info:
                    break
            except Exception as e:
                last_error = e
                if attempt == 0:
                    time.sleep(0.5)
                    continue

        # Step 2: Playlist fallback if single-video extraction failed on playlist URL
        if not info and not is_playlist and ("list=" in clean_url or "playlist" in clean_url):
            try:
                p_opts = self._get_ydl_opts(url=clean_url, is_playlist=True)
                with ytdlp_mod.YoutubeDL(p_opts) as p_ydl:
                    info = p_ydl.extract_info(clean_url, download=False)
            except Exception:
                pass

        # Step 3: YouTube local browser cookie probe if unauthenticated extraction was blocked
        if not info and is_youtube_url(clean_url) and not active_cookie and cookie_browser_pref in ("none", "auto"):
            for candidate in ("edge", "chrome", "firefox", "brave"):
                try:
                    retry_opts = dict(opts)
                    retry_opts['cookiesfrombrowser'] = (candidate,)
                    with ytdlp_mod.YoutubeDL(retry_opts) as retry_ydl:
                        info = retry_ydl.extract_info(clean_url, download=False)
                    if info:
                        break
                except Exception:
                    continue

        # Step 4: YouTube emergency fallback clients
        if not info and is_youtube_url(clean_url):
            try:
                fb_opts = dict(opts)
                fb_opts['extractor_args'] = {'youtube': {'player_client': ['tv_embedded', 'ios', 'android', 'web']}}
                with ytdlp_mod.YoutubeDL(fb_opts) as fb_ydl:
                    info = fb_ydl.extract_info(clean_url, download=False)
            except Exception:
                pass

        if not info and last_error:
            _raise_mapped_error(last_error)

        if not info:
            raise ValueError("No media information could be extracted from this URL.")

        # Build MediaMetadata
        if info.get('_type') == 'playlist' or 'entries' in info:
            raw_entries = info.get('entries') or []
            entries = []
            total_duration = 0
            for idx, entry in enumerate(raw_entries):
                if len(entries) >= _MAX_PLAYLIST_ITEMS:
                    logger.warning(f"Playlist capped at {_MAX_PLAYLIST_ITEMS} items.")
                    break
                if not entry:
                    continue
                eid = str(entry.get('id') or '')
                e_title = entry.get('title') or f"Track {idx + 1}"
                e_url = entry.get('url') or entry.get('webpage_url') or ""
                if not e_url.startswith("http"):
                    e_url = f"https://www.youtube.com/watch?v={eid}" if eid else ""
                e_dur = int(entry.get('duration') or 0)
                total_duration += e_dur
                e_thumb = entry.get('thumbnail') or ""
                if e_thumb.startswith("//"):
                    e_thumb = f"https:{e_thumb}"
                entries.append({
                    "id": eid,
                    "title": e_title,
                    "url": e_url,
                    "duration": e_dur,
                    "duration_str": format_seconds(e_dur),
                    "thumbnail": e_thumb,
                    "uploader": entry.get('uploader') or info.get('uploader') or ""
                })

            playlist_thumb = info.get('thumbnail') or (entries[0]['thumbnail'] if entries else "")
            if playlist_thumb.startswith("//"):
                playlist_thumb = f"https:{playlist_thumb}"
            title = info.get('title') or "Untitled Playlist"
            uploader = info.get('uploader') or info.get('channel') or info.get('creator') or "Unknown Creator"

            playlist_video_formats = [
                MediaFormat(format_id="best", ext="mp4", resolution="Best Quality (Auto)", label="Best Video (Up to 4K / 1080p)", has_video=True, has_audio=True),
                MediaFormat(format_id="2160p", ext="mp4", resolution="2160p 4K", label="4K UHD (2160p)", has_video=True, has_audio=True),
                MediaFormat(format_id="1440p", ext="mp4", resolution="1440p 2K", label="2K QHD (1440p)", has_video=True, has_audio=True),
                MediaFormat(format_id="1080p", ext="mp4", resolution="1080p FHD", label="1080p Full HD", has_video=True, has_audio=True),
                MediaFormat(format_id="720p", ext="mp4", resolution="720p HD", label="720p HD", has_video=True, has_audio=True),
                MediaFormat(format_id="480p", ext="mp4", resolution="480p SD", label="480p Standard", has_video=True, has_audio=True),
            ]
            playlist_audio_formats = [
                MediaFormat(format_id="mp3", ext="mp3", resolution="Audio Only", label="MP3 Universal Audio (320 kbps)", has_video=False, has_audio=True, is_audio_only=True),
                MediaFormat(format_id="m4a", ext="m4a", resolution="Audio Only", label="M4A AAC High Quality", has_video=False, has_audio=True, is_audio_only=True),
                MediaFormat(format_id="wav", ext="wav", resolution="Audio Only", label="Lossless WAV Audio", has_video=False, has_audio=True, is_audio_only=True),
                MediaFormat(format_id="opus", ext="opus", resolution="Audio Only", label="Opus Audio (Best Web Codec)", has_video=False, has_audio=True, is_audio_only=True),
            ]

            meta = MediaMetadata(
                id=str(info.get('id', 'playlist')),
                url=clean_url,
                title=title,
                platform=self.detect_platform(clean_url),
                uploader=uploader,
                uploader_url=info.get('uploader_url') or "",
                duration=total_duration,
                duration_str=format_seconds(total_duration),
                thumbnail=playlist_thumb,
                description=f"Playlist with {len(entries)} items.",
                formats=playlist_video_formats,
                audio_formats=playlist_audio_formats,
                webpage_url=info.get('webpage_url', clean_url),
                original_url=clean_url,
                is_playlist=True,
                playlist_count=len(entries),
                playlist_entries=entries
            )
        else:
            title = info.get('title') or "Untitled Media"
            uploader = info.get('uploader') or info.get('channel') or info.get('creator') or "Unknown Creator"
            uploader_url = info.get('uploader_url') or ""
            duration = int(info.get('duration') or 0)
            duration_str = format_seconds(duration)
            thumbnail = info.get('thumbnail') or ""
            if thumbnail.startswith("//"):
                thumbnail = f"https:{thumbnail}"
            description = info.get('description') or ""
            if len(description) > 300:
                description = description[:300] + "..."

            raw_formats = info.get('formats') or []
            parsed_video_formats = self._parse_video_formats(raw_formats, duration)
            parsed_audio_formats = self._parse_audio_formats(raw_formats, duration)

            meta = MediaMetadata(
                id=str(info.get('id', 'media')),
                url=clean_url,
                title=title,
                platform=self.detect_platform(clean_url),
                uploader=uploader,
                uploader_url=uploader_url,
                duration=duration,
                duration_str=duration_str,
                thumbnail=thumbnail,
                description=description,
                formats=parsed_video_formats,
                audio_formats=parsed_audio_formats,
                webpage_url=info.get('webpage_url', clean_url),
                original_url=clean_url,
                is_playlist=False,
                playlist_count=0,
                playlist_entries=[]
            )

        with _CACHE_LOCK:
            if len(_MEDIA_INFO_CACHE) >= 100:
                oldest_key = min(_MEDIA_INFO_CACHE.keys(), key=lambda k: _MEDIA_INFO_CACHE[k][0])
                _MEDIA_INFO_CACHE.pop(oldest_key, None)
            _MEDIA_INFO_CACHE[cache_key] = (now, copy.deepcopy(meta))

        return meta

    def _parse_video_formats(self, raw_formats: List[Dict[str, Any]], duration: int) -> List[MediaFormat]:
        """
        Groups and deduplicates formats into clean, user-selectable resolutions:
        4K (2160p), 1440p, 1080p, 720p, 480p, 360p, 240p, and Best Available.
        """
        resolutions_found = {}
        has_any_video = False

        best_audio_fs = 0
        for f in raw_formats:
            if f.get('vcodec') == 'none' and f.get('acodec') != 'none':
                fs = f.get('filesize') or f.get('filesize_approx') or 0
                if fs > best_audio_fs:
                    best_audio_fs = fs
        if best_audio_fs == 0 and duration > 0:
            best_audio_fs = int(128 * 1024 * duration / 8)

        def codec_rank(vc: str) -> int:
            if not vc or vc == 'none':
                return 0
            vc_lower = vc.lower()
            if 'av01' in vc_lower or 'av1' in vc_lower:
                return 3
            if 'vp9' in vc_lower or 'vp09' in vc_lower:
                return 2
            if 'avc' in vc_lower or 'h264' in vc_lower:
                return 1
            return 0

        bitrate_map = {
            2160: 3500,
            1440: 1800,
            1080: 950,
            720: 550,
            480: 300,
            360: 180,
            240: 120,
            144: 80
        }

        for f in raw_formats:
            vcodec = f.get('vcodec') or ''
            if vcodec == 'none':
                continue
            has_any_video = True
            h = f.get('height')
            if not h or not isinstance(h, (int, float)):
                continue
            h = int(h)
            if h <= 0:
                continue

            raw_fs = f.get('filesize') or f.get('filesize_approx') or 0
            has_real_fs = (raw_fs > 0)

            if has_real_fs:
                total_fs = raw_fs + (best_audio_fs if f.get('acodec') == 'none' else 0)
            else:
                closest_h = min(bitrate_map.keys(), key=lambda k: abs(k - h))
                vbr = f.get('vbr') or f.get('tbr') or bitrate_map[closest_h]
                if vbr > bitrate_map[closest_h] * 1.5:
                    vbr = bitrate_map[closest_h]
                total_fs = int((vbr + 128) * 1024 * duration / 8) if duration > 0 else 0

            curr = resolutions_found.get(h)
            should_replace = False
            if not curr:
                should_replace = True
            else:
                if has_real_fs and not curr['has_real_fs']:
                    should_replace = True
                elif has_real_fs and curr['has_real_fs']:
                    if codec_rank(vcodec) > codec_rank(curr.get('vcodec')):
                        should_replace = True
                elif not has_real_fs and not curr['has_real_fs']:
                    if (f.get('ext') == 'mp4' and curr.get('ext') != 'mp4') or (codec_rank(vcodec) > codec_rank(curr.get('vcodec'))):
                        should_replace = True

            if should_replace:
                resolutions_found[h] = {
                    'format_id': f.get('format_id'),
                    'height': h,
                    'width': f.get('width', 0),
                    'ext': 'mp4',
                    'filesize': total_fs,
                    'has_real_fs': has_real_fs,
                    'fps': f.get('fps'),
                    'vcodec': vcodec,
                    'acodec': f.get('acodec', ''),
                }

        video_formats: List[MediaFormat] = []
        standard_targets = [2160, 1440, 1080, 720, 480, 360, 240, 144]
        used_heights = set()

        for target_h in standard_targets:
            matched_h = None
            for h in sorted(resolutions_found.keys(), reverse=True):
                if h in used_heights:
                    continue
                if abs(h - target_h) <= (target_h * 0.15):
                    matched_h = h
                    break

            if matched_h is not None:
                used_heights.add(matched_h)
                item = resolutions_found[matched_h]
                tag = f"{target_h}p"
                if target_h >= 2160:
                    tag = "4K UHD (2160p)"
                elif target_h >= 1440:
                    tag = "2K QHD (1440p)"
                elif target_h >= 1080:
                    tag = "1080p FHD"
                elif target_h >= 720:
                    tag = "720p HD"

                fs = item['filesize']
                fs_str = format_bytes(fs) if fs > 0 else "Adaptive"
                selector = f"bestvideo[height<={matched_h}]+bestaudio/bestvideo[height<={matched_h}]+ba/best[height<={matched_h}]/bestvideo[height<={matched_h}]/best"

                video_formats.append(MediaFormat(
                    format_id=selector,
                    ext="mp4",
                    resolution=f"{item.get('width', matched_h*16//9)}x{matched_h}",
                    label=f"{tag} • MP4",
                    filesize_approx=fs,
                    filesize_str=fs_str,
                    vcodec=item.get('vcodec', ''),
                    acodec=item.get('acodec', ''),
                    fps=item.get('fps'),
                    has_video=True,
                    has_audio=True,
                    is_audio_only=False,
                    raw_info=item
                ))

        for h in sorted(resolutions_found.keys(), reverse=True):
            if h not in used_heights and h >= 144:
                item = resolutions_found[h]
                fs = item['filesize']
                selector = f"bestvideo[height<={h}]+bestaudio/bestvideo[height<={h}]+ba/best[height<={h}]/bestvideo[height<={h}]/best"
                video_formats.append(MediaFormat(
                    format_id=selector,
                    ext="mp4",
                    resolution=f"{item.get('width', 0)}x{h}",
                    label=f"{h}p • MP4",
                    filesize_approx=fs,
                    filesize_str=format_bytes(fs) if fs > 0 else "Adaptive",
                    has_video=True,
                    has_audio=True,
                    is_audio_only=False,
                    raw_info=item
                ))

        if video_formats:
            video_formats.insert(0, MediaFormat(
                format_id="bestvideo+bestaudio/bestvideo+ba/best[ext=mp4]/bestvideo/best",
                ext="mp4",
                resolution="Maximum Quality",
                label="Best Available Quality (Recommended)",
                filesize_approx=video_formats[0].filesize_approx,
                filesize_str=video_formats[0].filesize_str,
                has_video=True,
                has_audio=True,
                is_audio_only=False,
                raw_info=video_formats[0].raw_info
            ))
        elif has_any_video:
            video_formats.append(MediaFormat(
                format_id="best",
                ext="mp4",
                resolution="Source",
                label="Best Quality • MP4",
                filesize_approx=0,
                filesize_str="Direct Stream",
                has_video=True,
                has_audio=True,
                is_audio_only=False
            ))

        return video_formats

    def _parse_audio_formats(self, raw_formats: List[Dict[str, Any]], duration: int) -> List[MediaFormat]:
        """
        Creates audio download format options: MP3, M4A, WAV, Opus.
        """
        best_audio_fs = 0
        best_audio_tbr = 0
        best_m4a_fs = 0
        best_m4a_tbr = 0
        best_opus_fs = 0
        best_opus_tbr = 0

        for f in raw_formats:
            if f.get('vcodec') == 'none' and f.get('acodec') != 'none':
                fs = f.get('filesize') or f.get('filesize_approx') or 0
                tbr = f.get('abr') or f.get('tbr') or 0
                ext = (f.get('ext') or '').lower()
                acodec = (f.get('acodec') or '').lower()

                if fs > best_audio_fs:
                    best_audio_fs = fs
                if tbr > best_audio_tbr:
                    best_audio_tbr = tbr

                if ext == 'm4a' or 'mp4a' in acodec or 'aac' in acodec:
                    if fs > best_m4a_fs:
                        best_m4a_fs = fs
                    if tbr > best_m4a_tbr:
                        best_m4a_tbr = tbr

                if 'opus' in acodec or ext in ('webm', 'opus'):
                    if fs > best_opus_fs:
                        best_opus_fs = fs
                    if tbr > best_opus_tbr:
                        best_opus_tbr = tbr

        if best_audio_fs == 0 and duration > 0:
            rate = best_audio_tbr if best_audio_tbr > 0 else 128
            best_audio_fs = int(rate * 1024 * duration / 8)

        net_fs = best_audio_fs if best_audio_fs > 0 else (int(128 * 1024 * duration / 8) if duration > 0 else 0)

        if best_m4a_fs > 0:
            m4a_fs = best_m4a_fs
        elif best_m4a_tbr > 0 and duration > 0:
            m4a_fs = int(best_m4a_tbr * 1024 * duration / 8)
        elif duration > 0:
            m4a_fs = int(128 * 1024 * duration / 8)
        else:
            m4a_fs = net_fs

        if best_opus_fs > 0:
            opus_fs = best_opus_fs
        elif best_opus_tbr > 0 and duration > 0:
            opus_fs = int(best_opus_tbr * 1024 * duration / 8)
        elif duration > 0:
            opus_fs = int(160 * 1024 * duration / 8)
        else:
            opus_fs = net_fs

        wav_fs = int(176400 * duration) if duration > 0 else (net_fs * 10 if net_fs > 0 else 0)
        mp3_fs = int(40000 * duration) if duration > 0 else (net_fs * 2 if net_fs > 0 else 0)

        m4a_kbps = round(best_m4a_tbr) if best_m4a_tbr > 0 else 128
        opus_kbps = round(best_opus_tbr) if best_opus_tbr > 0 else 160

        audio_options = [
            ("mp3", "MP3 Audio (Universal 320 kbps)", mp3_fs, f"{format_bytes(mp3_fs)} • 320 kbps MP3" if mp3_fs > 0 else "320 kbps Universal"),
            ("m4a", "M4A Audio (Apple / AAC Quality)", m4a_fs, f"{format_bytes(m4a_fs)} • Source AAC ({m4a_kbps} kbps)" if m4a_fs > 0 else "Source AAC"),
            ("wav", "WAV Audio (Uncompressed Lossless)", wav_fs, f"{format_bytes(wav_fs)} • 1411 kbps PCM" if wav_fs > 0 else "Lossless PCM"),
            ("opus", "Opus Audio (Best Web Codec)", opus_fs, f"{format_bytes(opus_fs)} • Source Opus ({opus_kbps} kbps)" if opus_fs > 0 else "Source Opus"),
        ]

        return [
            MediaFormat(
                format_id=f"audio_{codec}",
                ext=codec,
                resolution="Audio",
                label=label,
                filesize_approx=fs,
                filesize_str=note,
                has_video=False,
                has_audio=True,
                is_audio_only=True
            )
            for codec, label, fs, note in audio_options
        ]

    def get_formats(self, url: str) -> List[MediaFormat]:
        meta = self.get_metadata(url)
        return meta.formats

    def _build_video_format_selector(self, format_id: str, has_ffmpeg: bool, avoid_opus: bool) -> tuple[str, Optional[List[str]]]:
        audio_sel = '(bestaudio[acodec!=opus]/bestaudio)' if avoid_opus else 'bestaudio'
        f_norm = (format_id or '').strip().lower()

        def tier_selector(max_dim: int) -> tuple[str, List[str]]:
            if has_ffmpeg:
                sel = (
                    f'bestvideo[height<=?{max_dim}]+{audio_sel}/'
                    f'bestvideo[width<=?{max_dim}]+{audio_sel}/'
                    f'best[height<=?{max_dim}]/best[width<=?{max_dim}]/'
                    f'bestvideo[height<=?{max_dim}]/best'
                )
            else:
                sel = f'best[height<=?{max_dim}]/best[width<=?{max_dim}]/best'
            sort = [f'res:{max_dim}', 'fps', 'vcodec:h264:vp9:av01', 'ext:mp4:m4a']
            return sel, sort

        if not f_norm or f_norm in ('best', 'auto', 'default'):
            if has_ffmpeg:
                return f'bestvideo+{audio_sel}/bestvideo+bestaudio/best[ext=mp4]/best', ['res', 'fps', 'vcodec:h264:vp9:av01', 'ext:mp4:m4a']
            return 'best[ext=mp4]/best/bestvideo+bestaudio', None
        if f_norm in ('2160p', '4k'):
            return tier_selector(2160)
        if f_norm in ('1440p', '2k'):
            return tier_selector(1440)
        if f_norm == '1080p':
            return tier_selector(1080)
        if f_norm == '720p':
            return tier_selector(720)
        if f_norm == '480p':
            return tier_selector(480)
        if f_norm == '360p':
            return tier_selector(360)

        # Custom/selector string from format picker (rewrite +bestaudio when avoiding Opus on Windows YouTube)
        if has_ffmpeg:
            sel = format_id
            if avoid_opus and '+bestaudio' in sel:
                sel = sel.replace('+bestaudio', f'+{audio_sel}')
            if '+' in sel and not sel.endswith('/best'):
                sel = f"{sel}/bestvideo+{audio_sel}/best"
            elif not sel.endswith('/best'):
                sel = f"{sel}/best"
            return sel, ['res', 'fps', 'vcodec:h264:vp9:av01', 'ext:mp4:m4a']

        return f"{format_id}/best[ext=mp4]/best/bestvideo+bestaudio", None

    def _cleanup_stem_partials(self, output_dir: str, stem: str) -> None:
        try:
            if not output_dir or not os.path.isdir(output_dir):
                return
            for fn in os.listdir(output_dir):
                is_partial = fn.endswith('.part') or '.temp' in fn
                if not is_partial:
                    continue
                if stem and not fn.startswith(stem):
                    continue
                fp = os.path.join(output_dir, fn)
                if os.path.isfile(fp):
                    os.remove(fp)
        except Exception:
            pass

    def download(
        self,
        url: str,
        format_id: str,
        output_dir: str,
        filename_template: str,
        is_audio: bool,
        audio_format: str,
        on_progress: Callable[[Dict[str, Any]], None],
        cancel_check: Callable[[], bool],
        title: str = "",
        cookie_file: Optional[str] = None,
        chosen_stem: Optional[str] = None,
        on_stem_assigned: Optional[Callable[[str], None]] = None,
        embed_metadata: Optional[bool] = None,
        download_subtitles: Optional[bool] = None,
        subtitle_langs: Optional[str] = None,
        sponsorblock_remove: Optional[bool] = None,
    ) -> Dict[str, Any]:
        os.makedirs(output_dir, exist_ok=True)
        final_file_info: Dict[str, str] = {}
        target_codec = audio_format.lower() if audio_format else "mp3"

        try:
            from ..settings_manager import settings_manager
            if embed_metadata is None:
                embed_metadata = bool(settings_manager.get("embed_metadata", True))
            if download_subtitles is None:
                download_subtitles = bool(settings_manager.get("download_subtitles", False))
            if subtitle_langs is None:
                subtitle_langs = str(settings_manager.get("subtitle_langs", "en") or "en")
            if sponsorblock_remove is None:
                sponsorblock_remove = bool(settings_manager.get("sponsorblock_remove", False))
        except Exception:
            embed_metadata = True if embed_metadata is None else embed_metadata
            download_subtitles = False if download_subtitles is None else download_subtitles
            subtitle_langs = subtitle_langs or "en"
            sponsorblock_remove = False if sponsorblock_remove is None else sponsorblock_remove

        def ytdl_hook(d):
            if cancel_check():
                raise Exception("Download cancelled by user.")

            status = d.get('status')
            if status == 'downloading':
                downloaded = d.get('downloaded_bytes') or 0
                total = d.get('total_bytes') or d.get('total_bytes_estimate') or 0
                speed = d.get('speed') or 0
                eta = d.get('eta') or 0

                percent = round((downloaded / total) * 100, 1) if total > 0 else 0.0
                speed_str = f"{format_bytes(int(speed))}/s" if speed > 0 else "-- KB/s"
                eta_str = format_seconds(int(eta)) if eta > 0 else "--:--"

                on_progress({
                    "status": "downloading",
                    "percent": percent,
                    "downloaded_bytes": downloaded,
                    "total_bytes": total,
                    "speed_str": speed_str,
                    "eta_str": eta_str
                })
            elif status == 'finished':
                fn = d.get('filename')
                if fn:
                    final_file_info['finished_path'] = fn
                    if not resolved_stem and on_stem_assigned:
                        try:
                            on_stem_assigned(Path(fn).stem)
                        except Exception:
                            pass
                on_progress({
                    "status": "processing",
                    "percent": 99.0,
                    "downloaded_bytes": d.get('total_bytes', 0),
                    "total_bytes": d.get('total_bytes', 0),
                    "speed_str": f"Encoding {target_codec.upper()}..." if is_audio else "Merging / Finalizing",
                    "eta_str": "A few seconds"
                })

        def ytdl_postprocessor_hook(d):
            if cancel_check():
                raise Exception("Download cancelled by user.")
            if d.get('status') == 'finished':
                fn = d.get('info_dict', {}).get('filepath') or d.get('filepath')
                if fn and os.path.exists(fn):
                    final_file_info['final_path'] = fn

        # Reuse reserved stem when resuming a paused download; otherwise use custom preset or fresh unique stem
        target_ext = f".{target_codec}" if is_audio else ".mp4"
        normalized_template = (filename_template or "{title}").strip() or "{title}"
        resolved_stem = (chosen_stem or "").strip()
        if not resolved_stem and normalized_template == "{title}":
            clean_title = sanitize_filename(title.strip() if title else "", max_length=150) if title else ""
            if clean_title and clean_title.lower() not in ("analyzing...", "web media", "unknown"):
                unique_name = get_unique_filename(output_dir, f"{clean_title}{target_ext}")
                resolved_stem = Path(unique_name).stem

        if resolved_stem and on_stem_assigned:
            try:
                on_stem_assigned(resolved_stem)
            except Exception:
                pass

        if resolved_stem:
            outtmpl = os.path.join(output_dir, f"{resolved_stem}.%(ext)s")
        elif normalized_template != "{title}":
            tpl_stem = resolve_ytdlp_filename_template(normalized_template)
            outtmpl = os.path.join(output_dir, f"{tpl_stem}.%(ext)s" if tpl_stem else '%(title).150B [%(id)s].%(ext)s')
        else:
            outtmpl = os.path.join(output_dir, '%(title).150B [%(id)s].%(ext)s')

        def _build_download_opts() -> tuple[Dict[str, Any], bool]:
            self.js_runtimes = self._locate_js_runtime()
            if not self.ffmpeg_path or not os.path.exists(self.ffmpeg_path):
                self.ffmpeg_path = self._locate_ffmpeg()

            has_ffmpeg = bool(self.ffmpeg_path and os.path.exists(self.ffmpeg_path))
            is_yt = is_youtube_url(url)
            avoid_opus = (os.name == "nt" and is_yt)

            opts: Dict[str, Any] = {
                'outtmpl': outtmpl,
                'quiet': True,
                'no_warnings': True,
                'ignoreconfig': True,
                'noplaylist': True,
                'updatetime': False,
                'socket_timeout': 30,
                'retries': 10,
                'fragment_retries': 10,
                'extractor_retries': 5,
                'file_access_retries': 3,
                'concurrent_fragment_downloads': 5,
                'buffersize': 16384,
                'overwrites': False,
                'continuedl': True,
                'progress_hooks': [ytdl_hook],
                'postprocessor_hooks': [ytdl_postprocessor_hook],
                'restrictfilenames': False,
            }
            if is_yt:
                opts['sleep_interval_requests'] = 0.75
                opts['sleep_interval'] = 2
                opts['max_sleep_interval'] = 5
            if self.js_runtimes:
                opts['js_runtimes'] = self.js_runtimes
            if sys.platform == 'win32':
                opts['windowsfilenames'] = True

            active_cookie = cookie_file if (cookie_file and os.path.exists(cookie_file)) else self._locate_cookie_file()
            if active_cookie:
                opts['cookiefile'] = active_cookie
            else:
                cookie_browser = self._get_cookie_browser()
                if cookie_browser:
                    opts['cookiesfrombrowser'] = (cookie_browser,)

            postprocessors: List[Dict[str, Any]] = []

            if has_ffmpeg:
                opts['ffmpeg_location'] = self.ffmpeg_path
                cpu_threads = min(os.cpu_count() or 4, 12)
                opts['postprocessor_args'] = {'ffmpeg': ['-threads', str(cpu_threads)]}

            if is_audio:
                if target_codec == 'm4a':
                    opts['format'] = 'bestaudio[ext=m4a]/bestaudio/best'
                elif target_codec == 'opus':
                    opts['format'] = 'bestaudio[ext=webm]/bestaudio/best'
                else:
                    opts['format'] = 'bestaudio/bestaudio[ext=m4a]/bestaudio[ext=webm]/bestaudio/best'
                if has_ffmpeg:
                    postprocessors.append({
                        'key': 'FFmpegExtractAudio',
                        'preferredcodec': target_codec,
                        'preferredquality': '320',
                    })
            else:
                fmt_sel, fmt_sort = self._build_video_format_selector(format_id, has_ffmpeg, avoid_opus)
                opts['format'] = fmt_sel
                if fmt_sort:
                    opts['format_sort'] = fmt_sort
                if has_ffmpeg:
                    opts['merge_output_format'] = 'mp4'

            if sponsorblock_remove and is_yt and has_ffmpeg:
                sb_cats = {'sponsor', 'selfpromo'}
                postprocessors.append({
                    'key': 'SponsorBlock',
                    'categories': sb_cats,
                    'api': 'https://sponsor.ajay.app',
                    'when': 'after_filter',
                })
                postprocessors.append({
                    'key': 'ModifyChapters',
                    'force_keyframes': False,
                    'remove_chapters_patterns': [],
                    'remove_ranges': [],
                    'remove_sponsor_segments': sb_cats,
                    'sponsorblock_chapter_title': '[SponsorBlock]: %(category_names)l',
                })

            if embed_metadata and has_ffmpeg:
                postprocessors.append({'key': 'FFmpegMetadata', 'add_metadata': True})

            if download_subtitles and not is_audio:
                opts['writesubtitles'] = True
                opts['writeautomaticsub'] = True
                opts['subtitleslangs'] = [s.strip() for s in subtitle_langs.split(',') if s.strip()] or ['en']
                opts['subtitlesformat'] = 'srt/best'
                if has_ffmpeg:
                    postprocessors.append({
                        'key': 'FFmpegEmbedSubtitle',
                        'already_have_subtitle': False,
                    })

            if postprocessors:
                opts['postprocessors'] = postprocessors

            return opts, has_ffmpeg

        ytdlp_mod = get_yt_dlp()
        info = None
        used_ydl = None
        has_ffmpeg = False

        for attempt in range(2):
            ydl_opts, has_ffmpeg = _build_download_opts()
            try:
                with ytdlp_mod.YoutubeDL(ydl_opts) as ydl:
                    used_ydl = ydl
                    info = ydl.extract_info(url, download=True)
                break
            except Exception as e:
                # Re-raise pause or cancellation immediately WITHOUT deleting .part files on pause
                if e.__class__.__name__ == "DownloadPausedException" or "paused by user" in str(e).lower():
                    raise

                if cancel_check():
                    self._cleanup_stem_partials(output_dir, resolved_stem)
                    raise Exception("Download cancelled by user.")

                mapped = map_ytdlp_error(e)
                if attempt == 0 and mapped["code"] == "ENGINE_OUTDATED":
                    logger.warning("Hit 403/ENGINE_OUTDATED; refreshing yt-dlp + yt-dlp-ejs and retrying once...")
                    on_progress({
                        "status": "downloading",
                        "percent": 0.0,
                        "downloaded_bytes": 0,
                        "total_bytes": 0,
                        "speed_str": "Refreshing engine...",
                        "eta_str": "--:--",
                    })
                    try:
                        sync_engine_packages(force=True)
                        importlib.reload(ytdlp_mod)
                        continue
                    except Exception as upd_err:
                        logger.warning(f"Auto engine refresh before retry failed: {upd_err}")

                self._cleanup_stem_partials(output_dir, resolved_stem)
                _raise_mapped_error(e)

        # Resolve final output file path
        saved_file = None
        if resolved_stem:
            target_cand = os.path.join(output_dir, f"{resolved_stem}{target_ext}")
            if os.path.exists(target_cand):
                saved_file = target_cand

        if not saved_file and 'final_path' in final_file_info and os.path.exists(final_file_info['final_path']):
            saved_file = final_file_info['final_path']
        elif not saved_file and 'finished_path' in final_file_info and os.path.exists(final_file_info['finished_path']):
            saved_file = final_file_info['finished_path']
        elif not saved_file and info and used_ydl:
            if 'requested_downloads' in info and len(info['requested_downloads']) > 0:
                saved_file = info['requested_downloads'][0].get('filepath')
            if not saved_file or not os.path.exists(saved_file):
                expected = used_ydl.prepare_filename(info)
                if is_audio:
                    base, _ = os.path.splitext(expected)
                    expected = f"{base}.{target_codec}"
                elif has_ffmpeg:
                    base, _ = os.path.splitext(expected)
                    expected = f"{base}.mp4"
                saved_file = resolve_existing_path(expected)

        if not saved_file or not os.path.exists(saved_file):
            if 'final_path' in final_file_info:
                saved_file = resolve_existing_path(final_file_info['final_path'])
            elif 'finished_path' in final_file_info:
                saved_file = resolve_existing_path(final_file_info['finished_path'])

        if not saved_file or not os.path.exists(saved_file):
            files = [os.path.join(output_dir, f) for f in os.listdir(output_dir) if not f.endswith('.part') and os.path.isfile(os.path.join(output_dir, f))]
            if files:
                saved_file = max(files, key=os.path.getmtime)

        if not saved_file or not os.path.exists(saved_file):
            raise Exception("Download completed but destination file could not be located.")

        final_size = os.path.getsize(saved_file)
        filename = os.path.basename(saved_file)

        on_progress({
            "status": "completed",
            "percent": 100.0,
            "downloaded_bytes": final_size,
            "total_bytes": final_size,
            "speed_str": "Finished",
            "eta_str": "00:00"
        })

        duration_sec = int(info.get("duration") or 0) if isinstance(info, dict) else 0
        duration_str = format_seconds(duration_sec) if duration_sec > 0 else ""

        return {
            "file_path": saved_file,
            "filename": filename,
            "file_size": final_size,
            "file_size_str": format_bytes(final_size),
            "duration_str": duration_str,
        }

    def capabilities(self) -> ProviderCapabilities:
        return ProviderCapabilities(
            name="yt-dlp Universal Engine",
            can_extract_metadata=True,
            can_stream_download=True,
            supports_quality_selection=True,
            supports_audio_extraction=True,
            supported_audio_codecs=["mp3", "m4a", "wav", "opus"]
        )
