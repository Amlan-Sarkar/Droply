"""
Droply - Windows Path & Runtime Hardening
Mitigates Windows untrusted mount point / junction errors (WinError 448)
and resolves canonical user data directories for engine/runtime binaries.
"""

import os
import sys
import logging
from pathlib import Path

logger = logging.getLogger("Droply.Hardening")

_HARDENING_APPLIED = False
_orig_realpath = getattr(os.path, "_orig_realpath", os.path.realpath)
os.path._orig_realpath = _orig_realpath


def _safe_realpath(path, *args, **kwargs):
    """
    Hardened wrapper around os.path.realpath that prevents crashes on Windows
    when encountering untrusted reparse points / junctions (WinError 448)
    or corrupted symlinks.
    """
    try:
        return _orig_realpath(path, *args, **kwargs)
    except OSError:
        try:
            return os.path.abspath(path)
        except Exception:
            return str(path)


def sanitize_system_path() -> None:
    """
    Inspects os.environ['PATH'] on Windows and resolves or drops untrusted
    junction/mount points (such as NVM .nodejs) that trigger WinError 448.
    """
    if os.name != "nt":
        return

    path_env = os.environ.get("PATH", "")
    if not path_env:
        return

    cleaned = []
    seen = set()
    for entry in path_env.split(os.pathsep):
        entry_clean = entry.strip().strip("\"'")
        if not entry_clean:
            continue

        normed = os.path.normcase(entry_clean)
        if normed in seen:
            continue
        seen.add(normed)

        try:
            _orig_realpath(entry_clean)
            cleaned.append(entry_clean)
        except OSError as exc:
            replacement = None
            try:
                target = os.readlink(entry_clean)
                if not os.path.isabs(target):
                    target = os.path.join(os.path.dirname(entry_clean), target)
                if os.path.exists(target):
                    replacement = target
            except Exception:
                replacement = None

            if replacement:
                cleaned.append(replacement)
            else:
                logger.warning(f"Excluded broken/untrusted PATH entry '{entry_clean}': {exc}")

    os.environ["PATH"] = os.pathsep.join(cleaned)


def patch_ytdlp_jsruntime() -> None:
    """Defensively wraps yt_dlp's JS runtime exe finder against WinError 448."""
    try:
        import yt_dlp.utils._jsruntime as _jsruntime

        if getattr(_jsruntime, "_droply_patched", False):
            return
        orig_find_exe = getattr(_jsruntime, "_orig_find_exe", _jsruntime._find_exe)
        _jsruntime._orig_find_exe = orig_find_exe

        def _safe_find_exe(basename: str) -> str:
            try:
                return orig_find_exe(basename)
            except OSError:
                return basename

        _jsruntime._find_exe = _safe_find_exe
        _jsruntime._droply_patched = True
    except Exception:
        pass


def get_app_data_dir() -> Path:
    """
    Returns Droply's runtime binary & engine update directory
    (%LOCALAPPDATA%\\Droply on Windows, ~/.droply elsewhere).
    """
    override = os.environ.get("DROPLY_DATA_DIR", "").strip()
    if override:
        p = Path(override)
        p.mkdir(parents=True, exist_ok=True)
        return p

    if os.name == "nt":
        localappdata = os.environ.get("LOCALAPPDATA") or os.environ.get("APPDATA")
        if localappdata:
            p = Path(localappdata) / "Droply"
            p.mkdir(parents=True, exist_ok=True)
            return p

    try:
        import platformdirs
        p = Path(platformdirs.user_data_dir("Droply", appauthor=False))
        p.mkdir(parents=True, exist_ok=True)
        return p
    except Exception:
        p = Path.home() / ".droply"
        p.mkdir(parents=True, exist_ok=True)
        return p


def get_config_dir() -> Path:
    """
    Returns Droply's user config/history/cookies directory (~/.droply by default
    to preserve backwards compatibility with existing installations).
    """
    override = os.environ.get("DROPLY_CONFIG_DIR", "").strip()
    if override:
        p = Path(override)
        p.mkdir(parents=True, exist_ok=True)
        return p
    p = Path.home() / ".droply"
    p.mkdir(parents=True, exist_ok=True)
    return p


def apply_windows_hardening() -> None:
    """Applies path hardening and ensures engine_updates takes sys.path priority."""
    global _HARDENING_APPLIED
    os.path.realpath = _safe_realpath

    if not _HARDENING_APPLIED:
        sanitize_system_path()
        _HARDENING_APPLIED = True

    try:
        engine_updates = str(get_app_data_dir() / "engine_updates")
        if os.path.isdir(engine_updates) and engine_updates not in sys.path:
            sys.path.insert(0, engine_updates)
    except Exception:
        pass

    patch_ytdlp_jsruntime()
