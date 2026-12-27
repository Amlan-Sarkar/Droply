"""
Droply - Milestone A Hardening, Updater, Queue Persistence, and Library Tests
"""

import os
import sys
import time
import shutil
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

root_dir = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(root_dir))

from fastapi.testclient import TestClient
from server.api import app, AUTH_TOKEN, is_valid_netscape_cookie_file
from engine.file_manager import sanitize_filename, is_safe_subpath
from engine.runtime_updater import parse_semver, is_version_newer, is_trusted_github_url
from engine.queue_manager import QueueManager
from engine.providers.ytdlp_provider import (
    YtDlpProvider,
    map_ytdlp_error,
    clear_media_info_cache,
)

client = TestClient(app, headers={"X-Auth-Token": AUTH_TOKEN})


class TestMilestoneAHardeningAndEngine(unittest.TestCase):

    def setUp(self):
        self.temp_dir = tempfile.mkdtemp()

    def tearDown(self):
        shutil.rmtree(self.temp_dir, ignore_errors=True)

    def test_semver_and_trusted_urls(self):
        self.assertEqual(parse_semver("v1.4.4"), (1, 4, 4))
        self.assertTrue(is_version_newer("v1.4.5", "1.4.4"))
        self.assertTrue(is_version_newer("2026.12.12", "2026.8.19"))
        self.assertFalse(is_version_newer("1.4.4", "1.4.4"))

        self.assertTrue(is_trusted_github_url("https://github.com/Amlan-Sarkar/Droply/releases/download/v1.4.4/Droply-Setup.exe"))
        self.assertTrue(is_trusted_github_url("https://objects.githubusercontent.com/abc"))
        self.assertFalse(is_trusted_github_url("http://github.com/insecure"))
        self.assertFalse(is_trusted_github_url("https://evil.example.com/Droply-Setup.exe"))

    def test_windows_reserved_filename_and_subpath_guards(self):
        self.assertEqual(sanitize_filename("CON"), "CON_media")
        self.assertEqual(sanitize_filename("nul"), "nul_media")

        root = Path(self.temp_dir) / "dl"
        sub = root / "Playlist" / "video.mp4"
        sub.parent.mkdir(parents=True, exist_ok=True)
        sub.write_text("ok")
        outside = Path(self.temp_dir) / "secret.txt"
        outside.write_text("no")

        self.assertTrue(is_safe_subpath(sub, root))
        self.assertFalse(is_safe_subpath(outside, root))

    def test_structured_error_mapping(self):
        err_403 = map_ytdlp_error("HTTP Error 403: Forbidden")
        self.assertEqual(err_403["code"], "ENGINE_OUTDATED")
        self.assertEqual(err_403["source"], "app")
        self.assertIn("rejected", err_403["friendly"].lower())

        err_429 = map_ytdlp_error("HTTP Error 429: Too Many Requests")
        self.assertEqual(err_429["code"], "RATE_LIMITED")
        self.assertEqual(err_429["source"], "network")

        err_live = map_ytdlp_error("This live event will begin in 10 minutes")
        self.assertEqual(err_live["code"], "LIVE_STREAM")
        self.assertEqual(err_live["source"], "platform")

    def test_opus_free_mp4_selector_on_windows(self):
        provider = YtDlpProvider()
        sel, sort = provider._build_video_format_selector("1080p", has_ffmpeg=True, avoid_opus=True)
        self.assertIn("acodec!=opus", sel)
        self.assertIn("1080", sel)
        self.assertIsNotNone(sort)

        sel_no_avoid, _ = provider._build_video_format_selector("1080p", has_ffmpeg=True, avoid_opus=False)
        self.assertNotIn("acodec!=opus", sel_no_avoid)

    def test_metadata_cache_ttl(self):
        clear_media_info_cache()
        provider = YtDlpProvider()
        fake_info = {
            "id": "abc123",
            "title": "Cached Video",
            "uploader": "Tester",
            "duration": 60,
            "formats": [
                {"format_id": "137", "vcodec": "avc1", "acodec": "none", "height": 1080, "width": 1920, "filesize": 10_000_000},
                {"format_id": "140", "vcodec": "none", "acodec": "mp4a.40.2", "ext": "m4a", "abr": 128, "filesize": 1_000_000},
            ],
        }
        with patch("yt_dlp.YoutubeDL") as mock_ydl_cls:
            mock_ydl_cls.return_value.__enter__.return_value.extract_info.return_value = fake_info
            meta1 = provider.get_metadata("https://www.youtube.com/watch?v=abc123")
            meta2 = provider.get_metadata("https://www.youtube.com/watch?v=abc123")
            self.assertEqual(meta1.title, "Cached Video")
            self.assertEqual(meta2.title, "Cached Video")
            self.assertEqual(mock_ydl_cls.return_value.__enter__.return_value.extract_info.call_count, 1)
        clear_media_info_cache()

    def test_queue_persistence_and_stem_scoped_cleanup(self):
        cfg = Path(self.temp_dir) / "cfg"
        dl_dir = Path(self.temp_dir) / "downloads"
        dl_dir.mkdir(parents=True, exist_ok=True)

        qm = QueueManager(config_dir=cfg)
        qm._running = False

        t1 = qm.add_task(url="https://example.com/1.mp4", title="First", output_dir=str(dl_dir))
        t1.output_stem = "First"
        t1.status = "paused"
        t1._paused = True

        t2 = qm.add_task(url="https://example.com/2.mp4", title="Second", output_dir=str(dl_dir))
        t2.output_stem = "Second"
        t2.status = "downloading"
        qm._save_persisted_queue()

        # Stem-scoped cleanup removes only t1's .part, keeping t2's .part intact
        (dl_dir / "First.mp4.part").write_text("p1")
        (dl_dir / "Second.mp4.part").write_text("p2")
        qm.cancel_task(t1.id)
        self.assertFalse((dl_dir / "First.mp4.part").exists())
        self.assertTrue((dl_dir / "Second.mp4.part").exists())

        # Reloading restores paused as paused and downloading as queued
        qm2 = QueueManager(config_dir=cfg)
        qm2._running = False
        reloaded_t2 = qm2.get_task(t2.id)
        self.assertIsNotNone(reloaded_t2)
        self.assertEqual(reloaded_t2.status, "queued")
        self.assertEqual(reloaded_t2.output_stem, "Second")

    def test_api_security_headers_host_and_docs_disabled(self):
        resp = client.get("/docs")
        self.assertEqual(resp.status_code, 404)

        resp_bad_host = client.get("/api/settings", headers={"Host": "evil.com"})
        self.assertEqual(resp_bad_host.status_code, 403)

        resp_ok = client.get("/api/system/status")
        self.assertEqual(resp_ok.status_code, 200)
        self.assertEqual(resp_ok.headers.get("x-content-type-options"), "nosniff")
        self.assertEqual(resp_ok.headers.get("x-frame-options"), "DENY")
        data = resp_ok.json()
        self.assertIn("deno_ready", data)
        self.assertIn("engine_channel", data)
        self.assertIn("ytdlp_ejs_version", data)

    def test_cookie_netscape_validation_and_delete(self):
        self.assertFalse(is_valid_netscape_cookie_file("not a cookie file"))
        self.assertTrue(is_valid_netscape_cookie_file(".youtube.com\tTRUE\t/\tTRUE\t1750000000\tSID\tval\n"))

        bad_resp = client.post("/api/auth/cookies/upload", json={"content": "invalid garbage text"})
        self.assertEqual(bad_resp.status_code, 400)

        del_resp = client.delete("/api/auth/cookies")
        self.assertEqual(del_resp.status_code, 200)
        self.assertEqual(del_resp.json()["status"], "success")

    def test_engine_channel_endpoints(self):
        r1 = client.get("/api/system/engine-channel")
        self.assertEqual(r1.status_code, 200)
        self.assertIn(r1.json()["channel"], ("stable", "nightly"))

        bad = client.post("/api/system/engine-channel", json={"channel": "canary"})
        self.assertEqual(bad.status_code, 400)

        ok = client.post("/api/system/engine-channel", json={"channel": "nightly"})
        self.assertEqual(ok.status_code, 200)
        self.assertEqual(ok.json()["channel"], "nightly")

        # Restore default stable
        client.post("/api/system/engine-channel", json={"channel": "stable"})

    def test_library_files_and_traversal_guard(self):
        dl_dir = Path(self.temp_dir) / "lib_dl"
        dl_dir.mkdir(parents=True, exist_ok=True)
        media = dl_dir / "sample_video.mp4"
        media.write_bytes(b"0" * 1024)

        outside = Path(self.temp_dir) / "outside.mp4"
        outside.write_bytes(b"1" * 1024)

        orig_settings = client.get("/api/settings").json()
        try:
            client.post("/api/settings", json={"settings": {"download_dir": str(dl_dir)}})
            r_list = client.get("/api/library/files")
            self.assertEqual(r_list.status_code, 200)
            names = [i["name"] for i in r_list.json()["items"]]
            self.assertIn("sample_video.mp4", names)

            # Traversal delete outside download_dir must be rejected with 403
            r_forbid = client.delete(f"/api/library/file?path={outside}")
            self.assertEqual(r_forbid.status_code, 403)
            self.assertTrue(outside.exists())

            # Valid delete inside download_dir succeeds
            r_del = client.delete(f"/api/library/file?path={media}")
            self.assertEqual(r_del.status_code, 200)
            self.assertFalse(media.exists())
        finally:
            client.post("/api/settings", json={"settings": {"download_dir": orig_settings["download_dir"]}})

    def test_milestone_b_web_ui_elements_and_settings_roundtrip(self):
        resp = client.get("/")
        self.assertEqual(resp.status_code, 200)
        html = resp.text
        for element_id in (
            "quick-cookie-browser",
            "quick-engine-channel",
            "clipboard-detect-pill",
            "error-source-badge",
            "error-code-chip",
            "btn-error-update-engine",
            "btn-error-install-ffmpeg",
            "btn-lib-view-history",
            "btn-lib-view-files",
            "setting-embed-metadata",
            "setting-download-subtitles",
            "setting-subtitle-langs",
            "setting-engine-channel",
            "diag-deno",
        ):
            self.assertIn(f'id="{element_id}"', html)
        self.assertIn("__DROPLY_AUTH_TOKEN__", html)

        # Verify Milestone B settings keys round-trip cleanly
        orig = client.get("/api/settings").json()
        try:
            upd = client.post(
                "/api/settings",
                json={
                    "settings": {
                        "embed_metadata": False,
                        "download_subtitles": True,
                        "subtitle_langs": "en,es",
                        "engine_channel": "nightly",
                    }
                },
            )
            self.assertEqual(upd.status_code, 200)
            saved = upd.json()
            self.assertFalse(saved["embed_metadata"])
            self.assertTrue(saved["download_subtitles"])
            self.assertEqual(saved["subtitle_langs"], "en,es")
            self.assertEqual(saved["engine_channel"], "nightly")
        finally:
            client.post(
                "/api/settings",
                json={
                    "settings": {
                        "embed_metadata": orig.get("embed_metadata", True),
                        "download_subtitles": orig.get("download_subtitles", False),
                        "subtitle_langs": orig.get("subtitle_langs", "en"),
                        "engine_channel": orig.get("engine_channel", "stable"),
                    }
                },
            )

    def test_v146_features_filename_templates_and_bulk_library_delete(self):
        from engine.providers.ytdlp_provider import resolve_ytdlp_filename_template
        import wave

        self.assertEqual(resolve_ytdlp_filename_template("{uploader} - {title}"), "%(uploader,channel|Creator).50B - %(title).140B")
        self.assertEqual(resolve_ytdlp_filename_template("{upload_date} - {title}"), "%(upload_date>%Y-%m-%d|Unknown)s - %(title).140B")
        self.assertEqual(resolve_ytdlp_filename_template("{playlist_index} - {title}"), "%(playlist_index|01)s - %(title).140B")

        resp = client.get("/")
        self.assertEqual(resp.status_code, 200)
        for element_id in (
            "setting-filename-template",
            "setting-sponsorblock",
            "setting-minimize-to-tray",
            "setting-subtitle-chips",
            "setting-subtitle-custom",
            "settings-autosave-status",
            "chk-lib-select-all",
            "btn-lib-bulk-delete",
        ):
            self.assertIn(f'id="{element_id}"', resp.text)

        provider_src = (Path(__file__).resolve().parent.parent / "engine" / "providers" / "ytdlp_provider.py").read_text(encoding="utf-8")
        self.assertIn("writeautomaticsub", provider_src)
        self.assertIn("FFmpegEmbedSubtitle", provider_src)

        dl_dir = Path(self.temp_dir) / "bulk_dl"
        dl_dir.mkdir(parents=True, exist_ok=True)
        wav_path = dl_dir / "tone.wav"
        with wave.open(str(wav_path), "wb") as wf:
            wf.setnchannels(1)
            wf.setsampwidth(2)
            wf.setframerate(8000)
            wf.writeframes(b"\x00\x00" * 16000)  # 2 seconds

        extra_mp4 = dl_dir / "clip.mp4"
        extra_mp4.write_bytes(b"0" * 512)
        outside = Path(self.temp_dir) / "outside_bulk.mp4"
        outside.write_bytes(b"1" * 512)

        orig = client.get("/api/settings").json()
        try:
            client.post("/api/settings", json={"settings": {"download_dir": str(dl_dir)}})
            r_list = client.get("/api/library/files")
            self.assertEqual(r_list.status_code, 200)
            items_by_name = {i["name"]: i for i in r_list.json()["items"]}
            self.assertIn("tone.wav", items_by_name)
            self.assertEqual(items_by_name["tone.wav"]["duration_str"], "00:02")

            # Bulk delete deletes valid paths and blocks traversal outside download_dir
            r_bulk = client.post(
                "/api/library/files/delete",
                json={"paths": [str(wav_path), str(extra_mp4), str(outside)]},
            )
            self.assertEqual(r_bulk.status_code, 200)
            body = r_bulk.json()
            self.assertEqual(body["deleted_count"], 2)
            self.assertFalse(wav_path.exists())
            self.assertFalse(extra_mp4.exists())
            self.assertTrue(outside.exists())
            self.assertEqual(len(body["errors"]), 1)

            # Verify v1.4.6 settings keys round-trip cleanly
            upd = client.post(
                "/api/settings",
                json={
                    "settings": {
                        "filename_template": "{uploader} - {title}",
                        "sponsorblock_remove": True,
                        "minimize_to_tray": True,
                        "subtitle_langs": "en,hi,ja",
                    }
                },
            )
            self.assertEqual(upd.status_code, 200)
            saved = upd.json()
            self.assertEqual(saved["filename_template"], "{uploader} - {title}")
            self.assertTrue(saved["sponsorblock_remove"])
            self.assertTrue(saved["minimize_to_tray"])
            self.assertEqual(saved["subtitle_langs"], "en,hi,ja")
        finally:
            client.post(
                "/api/settings",
                json={
                    "settings": {
                        "download_dir": orig["download_dir"],
                        "filename_template": orig.get("filename_template", "{title}"),
                        "sponsorblock_remove": orig.get("sponsorblock_remove", False),
                        "minimize_to_tray": orig.get("minimize_to_tray", False),
                        "subtitle_langs": orig.get("subtitle_langs", "en"),
                    }
                },
            )


if __name__ == "__main__":
    unittest.main()
