"""
Droply - Self-Healing Runtime Updater
Manages automatic installation & periodic updates of:
  1. Deno JS runtime (every 30 days) for YouTube n/sig challenge solving
  2. yt-dlp + yt-dlp-ejs pure-Python wheels (every 24 hours, Stable or Nightly)
  3. On-demand FFmpeg binary fallback installation
"""

import io
import os
import re
import sys
import json
import time
import shutil
import zipfile
import logging
import platform
import importlib
import threading
import subprocess
import urllib.request
from pathlib import Path
from typing import Dict, Any, Optional, Tuple
from urllib.parse import urlparse

from .win_hardening import get_app_data_dir

logger = logging.getLogger("Droply.RuntimeUpdater")

_DENO_LOCK = threading.Lock()
_ENGINE_LOCK = threading.Lock()

_DENO_CHECK_INTERVAL_SEC = 30 * 24 * 60 * 60  # 30 days
_ENGINE_CHECK_INTERVAL_SEC = 24 * 60 * 60     # 24 hours
_ENGINE_PACKAGES = ("yt-dlp", "yt-dlp-ejs")
VALID_CHANNELS = ("stable", "nightly")

TRUSTED_GITHUB_HOSTS = (
    "github.com",
    "objects.githubusercontent.com",
    "release-assets.githubusercontent.com",
    "api.github.com",
)


def parse_semver(version_str: str) -> Tuple[int, ...]:
    """Extracts numeric version components from tags like 'v1.4.4' or '2026.12.12'."""
    if not version_str:
        return (0, 0, 0)
    clean = str(version_str).strip().lstrip("vV")
    parts = re.findall(r"\d+", clean)
    if not parts:
        return (0, 0, 0)
    return tuple(int(p) for p in parts)


def is_version_newer(remote_version: str, local_version: str) -> bool:
    """Returns True if remote_version is strictly greater than local_version."""
    remote_tuple = parse_semver(remote_version)
    local_tuple = parse_semver(local_version)
    max_len = max(len(remote_tuple), len(local_tuple))
    r_pad = remote_tuple + (0,) * (max_len - len(remote_tuple))
    l_pad = local_tuple + (0,) * (max_len - len(local_tuple))
    return r_pad > l_pad


def is_trusted_github_url(url: str) -> bool:
    """Validates that download URLs use HTTPS on official GitHub domains."""
    try:
        parsed = urlparse(url.strip())
        return parsed.scheme.lower() == "https" and parsed.netloc.lower() in TRUSTED_GITHUB_HOSTS
    except Exception:
        return False


def get_bin_dir() -> Path:
    d = get_app_data_dir() / "bin"
    d.mkdir(parents=True, exist_ok=True)
    return d


def get_engine_updates_dir() -> Path:
    d = get_app_data_dir() / "engine_updates"
    d.mkdir(parents=True, exist_ok=True)
    if str(d) not in sys.path:
        sys.path.insert(0, str(d))
    return d


# --------------------------------------------------------------------------
# Deno JS Runtime Management
# --------------------------------------------------------------------------
def _get_deno_asset_name() -> str:
    machine = (platform.machine() or "").lower()
    is_arm64 = machine in ("arm64", "aarch64")
    if os.name == "nt":
        return "deno-aarch64-pc-windows-msvc.zip" if is_arm64 else "deno-x86_64-pc-windows-msvc.zip"
    if platform.system().lower() == "darwin":
        return "deno-aarch64-apple-darwin.zip" if is_arm64 else "deno-x86_64-apple-darwin.zip"
    return "deno-aarch64-unknown-linux-gnu.zip" if is_arm64 else "deno-x86_64-unknown-linux-gnu.zip"


def get_deno_path() -> Optional[str]:
    """Locates Deno binary across Droply bin dir, PATH, and standard user locations."""
    exe_name = "deno.exe" if os.name == "nt" else "deno"
    candidates = [
        get_bin_dir() / exe_name,
        get_app_data_dir() / exe_name,
    ]
    which_deno = shutil.which("deno") or shutil.which("deno.exe")
    if which_deno:
        candidates.append(Path(which_deno))

    localappdata = os.environ.get("LOCALAPPDATA", "")
    if localappdata:
        candidates.append(Path(localappdata) / exe_name)
    candidates.append(Path.home() / ".deno" / "bin" / exe_name)

    for cand in candidates:
        try:
            if cand and cand.is_file():
                return str(cand.resolve())
        except Exception:
            continue
    return None


def _get_deno_version(deno_exe: str) -> Optional[str]:
    try:
        kwargs: Dict[str, Any] = {"capture_output": True, "text": True, "timeout": 10}
        if os.name == "nt":
            kwargs["creationflags"] = 0x08000000  # CREATE_NO_WINDOW
        proc = subprocess.run([deno_exe, "--version"], **kwargs)
        if proc.returncode == 0 and proc.stdout:
            m = re.search(r"deno\s+(\d+\.\d+\.\d+)", proc.stdout)
            if m:
                return m.group(1)
    except Exception:
        pass
    return None


def _download_deno_binary(target_exe: Path, timeout: int = 90) -> Optional[str]:
    exe_name = target_exe.name
    asset_name = _get_deno_asset_name()
    url = f"https://github.com/denoland/deno/releases/latest/download/{asset_name}"
    tmp_exe = target_exe.parent / f"{exe_name}.tmp"

    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Droply-App"})
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            data = resp.read()

        with zipfile.ZipFile(io.BytesIO(data)) as zf:
            member = next((n for n in zf.namelist() if n.endswith(exe_name) or Path(n).name == exe_name), None)
            if not member:
                logger.warning(f"Could not find '{exe_name}' inside {asset_name}.")
                return None
            with zf.open(member) as src, open(tmp_exe, "wb") as dst:
                shutil.copyfileobj(src, dst)

        if os.name != "nt":
            os.chmod(tmp_exe, 0o755)
        os.replace(tmp_exe, target_exe)
        return str(target_exe.resolve())
    except Exception as exc:
        logger.warning(f"Deno download failed: {exc}")
        try:
            if tmp_exe.exists():
                tmp_exe.unlink()
        except Exception:
            pass
        return None


def ensure_deno_installed(timeout: int = 90, check_update: bool = False) -> Optional[str]:
    """
    Ensures Deno is installed in Droply's bin dir.
    When check_update=True, refreshes once every 30 days if a newer Deno release exists.
    """
    exe_name = "deno.exe" if os.name == "nt" else "deno"
    target_exe = get_bin_dir() / exe_name
    check_file = get_app_data_dir() / "deno_update_check.json"

    with _DENO_LOCK:
        existing = get_deno_path()
        if not existing:
            installed = _download_deno_binary(target_exe, timeout=timeout)
            if installed:
                try:
                    check_file.write_text(json.dumps({"last_check": time.time()}), encoding="utf-8")
                except Exception:
                    pass
            return installed

        if not check_update:
            return existing

        now = time.time()
        try:
            if check_file.exists():
                meta = json.loads(check_file.read_text(encoding="utf-8"))
                if now - float(meta.get("last_check", 0)) < _DENO_CHECK_INTERVAL_SEC:
                    return existing
        except Exception:
            pass

        try:
            req = urllib.request.Request(
                "https://api.github.com/repos/denoland/deno/releases/latest",
                headers={"User-Agent": "Droply-App", "Accept": "application/vnd.github.v3+json"},
            )
            with urllib.request.urlopen(req, timeout=10) as resp:
                data = json.loads(resp.read().decode("utf-8"))
            latest_tag = (data.get("tag_name") or "").lstrip("vV")
            try:
                check_file.write_text(json.dumps({"last_check": now}), encoding="utf-8")
            except Exception:
                pass

            if latest_tag:
                current_ver = _get_deno_version(existing) or "0.0.0"
                if is_version_newer(latest_tag, current_ver):
                    updated = _download_deno_binary(target_exe, timeout=timeout)
                    if updated:
                        return updated
        except Exception as exc:
            logger.debug(f"Periodic Deno update check skipped: {exc}")

        return existing


# --------------------------------------------------------------------------
# yt-dlp + yt-dlp-ejs Engine Package Sync (Stable & Nightly)
# --------------------------------------------------------------------------
def get_installed_pkg_version(pkg_name: str) -> str:
    if pkg_name == "yt-dlp":
        try:
            import yt_dlp
            v = getattr(getattr(yt_dlp, "version", None), "__version__", None) or getattr(yt_dlp, "__version__", None)
            if v and str(v).lower() != "installed":
                return str(v)
        except Exception:
            pass
    try:
        import importlib.metadata as meta
        v = meta.version(pkg_name)
        if v and str(v).lower() != "installed":
            return str(v)
    except Exception:
        pass
    return "0.0.0"


def get_ytdlp_version() -> str:
    v = get_installed_pkg_version("yt-dlp")
    return v if v != "0.0.0" else "unknown"


def _fetch_latest_pypi_wheel(pkg_name: str, timeout: int = 15) -> Tuple[str, str]:
    req = urllib.request.Request(
        f"https://pypi.org/pypi/{pkg_name}/json",
        headers={"User-Agent": "Droply-Updater"},
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    version = str(data.get("info", {}).get("version", "")).strip()
    urls = data.get("urls", [])
    whl_url = None
    for entry in urls:
        fn = entry.get("filename", "")
        if fn.endswith(".whl") and "none-any" in fn:
            whl_url = entry.get("url")
            break
    if not whl_url and urls:
        for entry in urls:
            if entry.get("filename", "").endswith(".whl"):
                whl_url = entry.get("url")
                break
    if not version or not whl_url:
        raise RuntimeError(f"Could not locate wheel for {pkg_name} on PyPI.")
    return version, whl_url


def _fetch_latest_nightly_wheel(timeout: int = 15) -> Tuple[str, str]:
    req = urllib.request.Request(
        "https://api.github.com/repos/yt-dlp/yt-dlp-nightly-builds/releases/latest",
        headers={"User-Agent": "Droply-Updater", "Accept": "application/vnd.github.v3+json"},
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    version = (data.get("tag_name") or "").lstrip("vV")
    for asset in data.get("assets", []):
        name = asset.get("name", "")
        if name.endswith(".whl") and "none-any" in name:
            return version, asset.get("browser_download_url", "")
    raise RuntimeError("Could not locate yt-dlp nightly wheel asset on GitHub.")


def _cleanup_old_dist_info(engine_dir: Path, pkg_prefix: str) -> None:
    if not engine_dir.exists():
        return
    for entry in engine_dir.iterdir():
        if entry.is_dir() and entry.name.startswith(pkg_prefix) and (
            entry.name.endswith(".dist-info") or entry.name.endswith(".data")
        ):
            try:
                shutil.rmtree(entry)
            except Exception:
                pass


def sync_engine_packages(force: bool = False, channel: Optional[str] = None) -> Dict[str, Any]:
    """
    Syncs yt-dlp and yt-dlp-ejs wheels into engine_updates with backup/rollback safety.
    Rate-limited to once every 24h unless force=True.
    """
    from .settings_manager import settings_manager

    active_channel = str(channel or settings_manager.get("engine_channel", "stable")).strip().lower()
    if active_channel not in VALID_CHANNELS:
        active_channel = "stable"

    app_data = get_app_data_dir()
    engine_dir = get_engine_updates_dir()
    check_file = app_data / "engine_update_check.json"
    backup_dir = app_data / "engine_updates_backup"

    with _ENGINE_LOCK:
        now = time.time()
        if not force and check_file.exists():
            try:
                meta = json.loads(check_file.read_text(encoding="utf-8"))
                if (
                    meta.get("channel", "stable") == active_channel
                    and (now - float(meta.get("last_check", 0))) < _ENGINE_CHECK_INTERVAL_SEC
                ):
                    return {
                        "status": "skipped",
                        "reason": "checked_recently",
                        "channel": active_channel,
                        "version": get_ytdlp_version(),
                    }
            except Exception:
                pass

        prev_version = get_ytdlp_version()
        updated_pkgs: Dict[str, str] = {}

        try:
            pending = []
            for pkg in _ENGINE_PACKAGES:
                installed = get_installed_pkg_version(pkg)
                if pkg == "yt-dlp" and active_channel == "nightly":
                    try:
                        latest, whl_url = _fetch_latest_nightly_wheel()
                    except Exception as n_err:
                        logger.warning(f"Nightly lookup failed, falling back to stable PyPI: {n_err}")
                        latest, whl_url = _fetch_latest_pypi_wheel(pkg)
                else:
                    latest, whl_url = _fetch_latest_pypi_wheel(pkg)

                if force or is_version_newer(latest, installed):
                    # When force=True and already equal on same version, skip redundant download unless channel changed
                    if installed == "0.0.0" or is_version_newer(latest, installed) or active_channel == "nightly":
                        pending.append((pkg, installed, latest, whl_url))

            try:
                check_file.write_text(
                    json.dumps({"last_check": now, "channel": active_channel}),
                    encoding="utf-8",
                )
            except Exception:
                pass

            if not pending:
                return {
                    "status": "success",
                    "already_up_to_date": True,
                    "channel": active_channel,
                    "previous_version": prev_version,
                    "version": prev_version,
                    "message": f"yt-dlp core engine is already up to date ({prev_version}).",
                    "updated": {},
                }

            if backup_dir.exists():
                shutil.rmtree(backup_dir)
            if engine_dir.exists():
                shutil.copytree(engine_dir, backup_dir)

            for pkg, installed, latest, whl_url in pending:
                dl_req = urllib.request.Request(whl_url, headers={"User-Agent": "Droply-Updater"})
                with urllib.request.urlopen(dl_req, timeout=45) as resp:
                    raw_bytes = resp.read()
                _cleanup_old_dist_info(engine_dir, pkg.replace("-", "_") + "-")
                with zipfile.ZipFile(io.BytesIO(raw_bytes)) as zf:
                    zf.extractall(str(engine_dir))
                updated_pkgs[pkg] = f"{installed} -> {latest}"

            importlib.invalidate_caches()
            if str(engine_dir) not in sys.path:
                sys.path.insert(0, str(engine_dir))

            try:
                import yt_dlp
                if hasattr(yt_dlp, "version"):
                    importlib.reload(yt_dlp.version)
                importlib.reload(yt_dlp)
            except Exception:
                pass

            new_version = get_ytdlp_version()
            return {
                "status": "success",
                "already_up_to_date": False,
                "channel": active_channel,
                "previous_version": prev_version,
                "version": new_version,
                "message": f"Updated engine packages ({', '.join(f'{k}: {v}' for k, v in updated_pkgs.items())})!",
                "updated": updated_pkgs,
            }

        except Exception as exc:
            logger.error(f"Engine update failed, rolling back: {exc}")
            if backup_dir.exists():
                try:
                    if engine_dir.exists():
                        shutil.rmtree(engine_dir)
                    shutil.copytree(backup_dir, engine_dir)
                except Exception as rb_err:
                    logger.error(f"Rollback error: {rb_err}")
            return {
                "status": "error",
                "channel": active_channel,
                "message": f"Engine update failed: {exc}",
            }
        finally:
            if backup_dir.exists():
                try:
                    shutil.rmtree(backup_dir)
                except Exception:
                    pass


def install_ffmpeg_fallback() -> Dict[str, Any]:
    """
    Attempts on-demand FFmpeg installation on Windows (winget first, then yt-dlp/FFmpeg-Builds ZIP)
    into Droply's managed bin directory.
    """
    from .providers.ytdlp_provider import YtDlpProvider

    existing = YtDlpProvider()._locate_ffmpeg()
    if existing and Path(existing).is_file():
        return {"status": "success", "ffmpeg_path": existing, "message": "FFmpeg is already installed and ready."}

    if os.name != "nt":
        return {"status": "error", "message": "Automated FFmpeg installer is only supported on Windows."}

    no_window = 0x08000000
    try:
        subprocess.run(
            ["winget", "install", "Gyan.FFmpeg", "--accept-package-agreements", "--accept-source-agreements", "--silent"],
            capture_output=True,
            timeout=45,
            creationflags=no_window,
        )
        detected = YtDlpProvider()._locate_ffmpeg()
        if detected and Path(detected).is_file():
            return {"status": "success", "ffmpeg_path": detected, "message": "FFmpeg installed via winget!"}
    except Exception:
        pass

    target_exe = get_bin_dir() / "ffmpeg.exe"
    tmp_exe = get_bin_dir() / "ffmpeg.exe.tmp"
    url = "https://github.com/yt-dlp/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-win64-gpl.zip"
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Droply-App"})
        with urllib.request.urlopen(req, timeout=120) as resp:
            data = resp.read()
        with zipfile.ZipFile(io.BytesIO(data)) as zf:
            member = next((n for n in zf.namelist() if n.endswith("/ffmpeg.exe") or n == "ffmpeg.exe"), None)
            if not member:
                return {"status": "error", "message": "ffmpeg.exe not found in downloaded archive."}
            with zf.open(member) as src, open(tmp_exe, "wb") as dst:
                shutil.copyfileobj(src, dst)
        os.replace(tmp_exe, target_exe)
        return {"status": "success", "ffmpeg_path": str(target_exe), "message": "FFmpeg downloaded and ready!"}
    except Exception as exc:
        try:
            if tmp_exe.exists():
                tmp_exe.unlink()
        except Exception:
            pass
        return {"status": "error", "message": f"Failed to install FFmpeg: {exc}"}
