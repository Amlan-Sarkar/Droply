"""
Droply - Queue & Download Manager
Coordinates concurrent download jobs, batch queues, status tracking,
cancellation, real pause/resume, persistent queue recovery, and SSE broadcasts.
"""

import os
import json
import time
import uuid
import shutil
import tempfile
import threading
from pathlib import Path
from typing import Dict, Any, List, Optional, Callable
from concurrent.futures import ThreadPoolExecutor

from .providers.registry import registry
from .providers.ytdlp_provider import YtDlpProvider
from .settings_manager import settings_manager
from .history_manager import history_manager
from .file_manager import format_bytes, get_default_download_dir
from .win_hardening import get_config_dir


class DownloadPausedException(Exception):
    """Raised when a download task is paused by user to gracefully halt execution while keeping partial files intact."""
    pass


class DownloadTask:
    def __init__(
        self,
        url: str,
        title: str = "Analyzing...",
        platform: str = "Unknown",
        thumbnail: str = "",
        format_id: str = "",
        format_label: str = "Best Quality",
        is_audio: bool = False,
        audio_format: str = "mp3",
        output_dir: str = "",
        task_id: str = None,
        expected_size_str: str = "",
        expected_bytes: int = 0
    ):
        self.id = task_id or str(uuid.uuid4())
        self.url = url
        self.title = title
        self.platform = platform
        self.thumbnail = thumbnail
        self.format_id = format_id
        self.format_label = format_label
        self.is_audio = is_audio
        self.audio_format = audio_format
        self.output_dir = output_dir or settings_manager.get("download_dir", get_default_download_dir())
        self.expected_size_str = expected_size_str
        self.expected_bytes = expected_bytes

        self.status = "queued"  # queued, downloading, processing, completed, failed, cancelled, paused
        self.percent = 0.0
        self.downloaded_bytes = 0
        self.total_bytes = 0
        self.speed_str = "-- KB/s"
        self.eta_str = "--:--"
        self.error_friendly = None
        self.error_suggestion = None
        self.error_technical = None
        self.error_code = None
        self.error_source = None
        self.file_path = None
        self.filename = None
        self.file_size = 0
        self.file_size_str = ""
        self.output_stem: Optional[str] = None
        self.created_at = time.time()
        self.completed_at = None

        self._cancelled = False
        self._paused = False

    def cancel(self):
        self._cancelled = True
        self._paused = False
        self.status = "cancelled"

    def is_cancelled(self) -> bool:
        return self._cancelled

    def pause(self):
        self._paused = True
        self.status = "paused"

    def resume(self):
        self._paused = False
        self._cancelled = False
        self.status = "queued"

    def is_paused(self) -> bool:
        return self._paused

    def to_dict(self) -> Dict[str, Any]:
        return {
            "id": self.id,
            "url": self.url,
            "title": self.title,
            "platform": self.platform,
            "thumbnail": self.thumbnail,
            "format_id": self.format_id,
            "format_label": self.format_label,
            "is_audio": self.is_audio,
            "audio_format": self.audio_format,
            "output_dir": self.output_dir,
            "status": self.status,
            "percent": self.percent,
            "downloaded_bytes": self.downloaded_bytes,
            "downloaded_str": format_bytes(self.downloaded_bytes),
            "total_bytes": self.total_bytes,
            "total_str": format_bytes(self.total_bytes) if self.total_bytes > 0 else "Unknown",
            "expected_size_str": self.expected_size_str,
            "expected_bytes": self.expected_bytes,
            "speed_str": self.speed_str,
            "eta_str": self.eta_str,
            "error_friendly": self.error_friendly,
            "error_suggestion": self.error_suggestion,
            "error_technical": self.error_technical,
            "error_code": self.error_code,
            "error_source": self.error_source,
            "file_path": self.file_path,
            "filename": self.filename,
            "file_size": self.file_size,
            "file_size_str": self.file_size_str,
            "created_at": self.created_at,
        }

    def to_persist_dict(self) -> Dict[str, Any]:
        data = self.to_dict()
        data["output_stem"] = self.output_stem
        data["completed_at"] = self.completed_at
        return data

    @classmethod
    def from_persist_dict(cls, data: Dict[str, Any]) -> "DownloadTask":
        t = cls(
            url=data.get("url", ""),
            title=data.get("title", "Media"),
            platform=data.get("platform", "Unknown"),
            thumbnail=data.get("thumbnail", ""),
            format_id=data.get("format_id", ""),
            format_label=data.get("format_label", "Best Quality"),
            is_audio=bool(data.get("is_audio", False)),
            audio_format=data.get("audio_format", "mp3"),
            output_dir=data.get("output_dir", ""),
            task_id=data.get("id"),
            expected_size_str=data.get("expected_size_str", ""),
            expected_bytes=int(data.get("expected_bytes") or 0),
        )
        raw_status = data.get("status", "queued")
        if raw_status in ("downloading", "processing"):
            # Resume interrupted tasks automatically unless user explicitly paused
            raw_status = "queued"
        t.status = raw_status
        t._paused = (raw_status == "paused")
        t._cancelled = (raw_status == "cancelled")
        t.percent = float(data.get("percent") or 0.0)
        t.downloaded_bytes = int(data.get("downloaded_bytes") or 0)
        t.total_bytes = int(data.get("total_bytes") or 0)
        t.speed_str = data.get("speed_str") or "-- KB/s"
        t.eta_str = data.get("eta_str") or "--:--"
        t.error_friendly = data.get("error_friendly")
        t.error_suggestion = data.get("error_suggestion")
        t.error_technical = data.get("error_technical")
        t.error_code = data.get("error_code")
        t.error_source = data.get("error_source")
        t.file_path = data.get("file_path")
        t.filename = data.get("filename")
        t.file_size = int(data.get("file_size") or 0)
        t.file_size_str = data.get("file_size_str") or ""
        t.output_stem = data.get("output_stem")
        t.created_at = float(data.get("created_at") or time.time())
        t.completed_at = data.get("completed_at")
        return t


class QueueManager:
    def __init__(self, config_dir: Optional[Path] = None):
        self.tasks: Dict[str, DownloadTask] = {}
        self.task_order: List[str] = []
        self._lock = threading.Lock()
        self._executor = ThreadPoolExecutor(max_workers=5, thread_name_prefix="droply_worker")
        self._listeners: List[Callable[[Dict[str, Any]], None]] = []
        self._running = True

        self._config_dir = config_dir if config_dir is not None else get_config_dir()
        self._config_dir.mkdir(parents=True, exist_ok=True)
        self._queue_file = self._config_dir / "queue.json"
        self._load_persisted_queue()

        # Background worker loop thread
        self._worker_thread = threading.Thread(target=self._process_queue_loop, daemon=True)
        self._worker_thread.start()

    def _load_persisted_queue(self) -> None:
        if not self._queue_file.exists():
            return
        try:
            raw = json.loads(self._queue_file.read_text(encoding="utf-8"))
            if not isinstance(raw, list):
                return
            for entry in raw[:100]:
                if not isinstance(entry, dict) or not entry.get("url"):
                    continue
                task = DownloadTask.from_persist_dict(entry)
                self.tasks[task.id] = task
                self.task_order.append(task.id)
        except Exception:
            pass

    def _save_persisted_queue(self) -> None:
        try:
            with self._lock:
                snapshot = [
                    self.tasks[tid].to_persist_dict()
                    for tid in self.task_order[:100]
                    if tid in self.tasks
                ]
            tmp_file = self._queue_file.with_suffix(".tmp")
            tmp_file.write_text(json.dumps(snapshot, indent=2), encoding="utf-8")
            os.replace(tmp_file, self._queue_file)
        except Exception:
            pass

    def add_listener(self, callback: Callable[[Dict[str, Any]], None]):
        if callback not in self._listeners:
            self._listeners.append(callback)

    def remove_listener(self, callback: Callable[[Dict[str, Any]], None]):
        if callback in self._listeners:
            self._listeners.remove(callback)

    def _broadcast(self, event_type: str, task: DownloadTask):
        data = {
            "event": event_type,
            "task": task.to_dict()
        }
        for listener in list(self._listeners):
            try:
                listener(data)
            except Exception:
                pass

    def _broadcast_event(self, event_type: str, payload: Dict[str, Any]):
        data = {
            "event": event_type,
            **payload
        }
        for listener in list(self._listeners):
            try:
                listener(data)
            except Exception:
                pass

    def add_task(
        self,
        url: str,
        title: str = "",
        platform: str = "",
        thumbnail: str = "",
        format_id: str = "",
        format_label: str = "Best Quality",
        is_audio: bool = False,
        audio_format: str = "mp3",
        output_dir: str = "",
        expected_size_str: str = "",
        expected_bytes: int = 0
    ) -> DownloadTask:
        with self._lock:
            if not platform:
                platform = registry.detect_platform(url)
            if not title:
                title = f"{platform} Media"

            task = DownloadTask(
                url=url,
                title=title,
                platform=platform,
                thumbnail=thumbnail,
                format_id=format_id,
                format_label=format_label,
                is_audio=is_audio,
                audio_format=audio_format,
                output_dir=output_dir,
                expected_size_str=expected_size_str,
                expected_bytes=expected_bytes
            )
            self.tasks[task.id] = task
            self.task_order.insert(0, task.id)
        self._save_persisted_queue()
        self._broadcast("task_added", task)
        return task

    def get_task(self, task_id: str) -> Optional[DownloadTask]:
        return self.tasks.get(task_id)

    def get_all_tasks(self) -> List[Dict[str, Any]]:
        with self._lock:
            return [self.tasks[tid].to_dict() for tid in self.task_order if tid in self.tasks]

    def _cleanup_partial_files(self, task: DownloadTask):
        try:
            if not task.output_dir or not os.path.isdir(task.output_dir):
                return
            # Check if another active task is downloading into the same directory
            with self._lock:
                other_active = any(
                    t.id != task.id and t.output_dir == task.output_dir and t.status in ("downloading", "processing", "paused")
                    for t in self.tasks.values()
                )
            for fn in os.listdir(task.output_dir):
                if not (fn.endswith('.part') or '.temp' in fn):
                    continue
                if task.output_stem:
                    if not fn.startswith(task.output_stem):
                        continue
                elif other_active:
                    # Avoid deleting another concurrent task's partial file when stem is unknown
                    continue
                fp = os.path.join(task.output_dir, fn)
                if os.path.isfile(fp):
                    os.remove(fp)
        except Exception:
            pass

    def cancel_task(self, task_id: str) -> bool:
        task = None
        with self._lock:
            task = self.tasks.get(task_id)
            if task:
                task.cancel()
        if task:
            self._cleanup_partial_files(task)
            self._save_persisted_queue()
            self._broadcast("task_updated", task)
            return True
        return False

    def pause_task(self, task_id: str) -> bool:
        with self._lock:
            task = self.tasks.get(task_id)
            if task and task.status in ("downloading", "processing", "queued"):
                task.pause()
                self._broadcast("task_updated", task)
                changed = True
            else:
                changed = False
        if changed:
            self._save_persisted_queue()
        return changed

    def resume_task(self, task_id: str) -> bool:
        with self._lock:
            task = self.tasks.get(task_id)
            if task and task.status == "paused":
                task.resume()
                self._broadcast("task_updated", task)
                changed = True
            else:
                changed = False
        if changed:
            self._save_persisted_queue()
        return changed

    def retry_task(self, task_id: str) -> bool:
        task = None
        with self._lock:
            task = self.tasks.get(task_id)
            if task and task.status in ("failed", "cancelled"):
                task.status = "queued"
                task._cancelled = False
                task._paused = False
                task.percent = 0.0
                task.downloaded_bytes = 0
                task.output_stem = None
                task.error_friendly = None
                task.error_suggestion = None
                task.error_technical = None
                task.error_code = None
                task.error_source = None
            else:
                task = None
        if task:
            self._cleanup_partial_files(task)
            self._save_persisted_queue()
            self._broadcast("task_updated", task)
            return True
        return False

    def remove_task(self, task_id: str) -> bool:
        removed_task = None
        with self._lock:
            if task_id in self.tasks:
                removed_task = self.tasks[task_id]
                if removed_task.status == "downloading":
                    removed_task.cancel()
                del self.tasks[task_id]
                if task_id in self.task_order:
                    self.task_order.remove(task_id)
        if removed_task:
            self._save_persisted_queue()
            self._broadcast("task_removed", removed_task)
            return True
        return False

    def clear_finished(self):
        with self._lock:
            to_remove = [tid for tid, t in self.tasks.items() if t.status in ("completed", "failed", "cancelled")]
            for tid in to_remove:
                del self.tasks[tid]
                if tid in self.task_order:
                    self.task_order.remove(tid)
        self._save_persisted_queue()
        self._broadcast_event("queue_cleared", {"cleared_count": len(to_remove)})

    def _process_queue_loop(self):
        """Monitors queue and submits queued tasks up to max_concurrent_downloads."""
        while self._running:
            time.sleep(0.3)
            max_concurrent = int(settings_manager.get("max_concurrent_downloads", 3))

            with self._lock:
                active_count = sum(1 for t in self.tasks.values() if t.status in ("downloading", "processing"))
                if active_count >= max_concurrent:
                    continue

                task_to_run = None
                for tid in reversed(self.task_order):
                    t = self.tasks[tid]
                    if t.status == "queued":
                        task_to_run = t
                        t.status = "downloading"
                        break

            if task_to_run:
                self._broadcast("task_updated", task_to_run)
                self._executor.submit(self._execute_task, task_to_run)

    def _execute_task(self, task: DownloadTask):
        temp_cookie_path: Optional[str] = None
        try:
            provider = registry.get_provider_for_url(task.url)

            # Create per-task isolated cookie copy so concurrent yt-dlp tasks never corrupt shared jar
            if isinstance(provider, YtDlpProvider):
                src_cookie = provider._locate_cookie_file()
                if src_cookie and os.path.isfile(src_cookie):
                    try:
                        fd, tmp_c = tempfile.mkstemp(prefix=f"droply_cookie_{task.id[:8]}_", suffix=".txt")
                        os.close(fd)
                        shutil.copy2(src_cookie, tmp_c)
                        temp_cookie_path = tmp_c
                    except Exception:
                        temp_cookie_path = None

            if task.title == "Analyzing..." or not task.thumbnail:
                try:
                    meta = provider.get_metadata(task.url)
                    task.title = meta.title
                    task.platform = meta.platform
                    task.thumbnail = meta.thumbnail
                    self._broadcast("task_updated", task)
                except Exception:
                    pass

            last_progress_emit = [0.0]
            last_percent = [-1.0]

            def progress_callback(info: Dict[str, Any]):
                task.status = info.get("status", "downloading")
                task.percent = info.get("percent", task.percent)
                task.downloaded_bytes = info.get("downloaded_bytes", task.downloaded_bytes)
                task.total_bytes = info.get("total_bytes", task.total_bytes)
                task.speed_str = info.get("speed_str", task.speed_str)
                task.eta_str = info.get("eta_str", task.eta_str)

                now = time.time()
                pct = task.percent
                if (now - last_progress_emit[0] >= 0.1) or (abs(pct - last_percent[0]) >= 0.5) or pct >= 100.0:
                    last_progress_emit[0] = now
                    last_percent[0] = pct
                    self._broadcast("task_progress", task)

            def check_stop():
                if task.is_paused():
                    raise DownloadPausedException("Download paused by user.")
                return task.is_cancelled()

            def on_stem_assigned(stem: str):
                task.output_stem = stem
                self._save_persisted_queue()

            download_kwargs: Dict[str, Any] = {
                "url": task.url,
                "format_id": task.format_id,
                "output_dir": task.output_dir,
                "filename_template": settings_manager.get("filename_template", "{title}"),
                "is_audio": task.is_audio,
                "audio_format": task.audio_format,
                "on_progress": progress_callback,
                "cancel_check": check_stop,
                "title": task.title,
            }
            if isinstance(provider, YtDlpProvider):
                download_kwargs["cookie_file"] = temp_cookie_path
                download_kwargs["chosen_stem"] = task.output_stem
                download_kwargs["on_stem_assigned"] = on_stem_assigned
                download_kwargs["sponsorblock_remove"] = bool(settings_manager.get("sponsorblock_remove", False))

            res = provider.download(**download_kwargs)

            task.status = "completed"
            task.percent = 100.0
            task.file_path = res.get("file_path")
            task.filename = res.get("filename")
            task.file_size = res.get("file_size", 0)
            task.file_size_str = res.get("file_size_str", "")
            task.completed_at = time.time()
            self._save_persisted_queue()
            self._broadcast("task_completed", task)

            history_manager.add_entry({
                "id": task.id,
                "title": task.title,
                "url": task.url,
                "platform": task.platform,
                "filename": task.filename,
                "file_path": task.file_path,
                "file_size": task.file_size,
                "file_size_str": task.file_size_str,
                "format_label": task.format_label,
                "duration_str": res.get("duration_str", ""),
                "is_audio": task.is_audio,
                "thumbnail": task.thumbnail,
                "status": "completed",
            })

        except DownloadPausedException:
            task.status = "paused"
            self._save_persisted_queue()
            self._broadcast("task_updated", task)
            return

        except Exception as e:
            if task.is_paused():
                task.status = "paused"
                self._save_persisted_queue()
                self._broadcast("task_updated", task)
                return
            if task.is_cancelled():
                task.status = "cancelled"
                self._cleanup_partial_files(task)
                self._save_persisted_queue()
                self._broadcast("task_updated", task)
                return

            err_str = str(e)
            friendly = err_str
            suggestion = ""
            technical = err_str
            err_code = "UNKNOWN"
            err_source = "platform"

            if "|SPLIT|" in err_str:
                parts = err_str.split("|SPLIT|")
                friendly = parts[0]
                if len(parts) >= 5:
                    suggestion, technical, err_code, err_source = parts[1], parts[2], parts[3], parts[4]
                elif len(parts) >= 3:
                    suggestion, technical = parts[1], parts[2]
                elif len(parts) == 2:
                    technical = parts[1]

            self._cleanup_partial_files(task)
            task.status = "failed"
            task.error_friendly = friendly
            task.error_suggestion = suggestion
            task.error_technical = technical
            task.error_code = err_code
            task.error_source = err_source
            self._save_persisted_queue()
            self._broadcast("task_failed", task)
        finally:
            if temp_cookie_path and os.path.exists(temp_cookie_path):
                try:
                    os.remove(temp_cookie_path)
                except Exception:
                    pass


queue_manager = QueueManager()
