"""
Droply - Universal Local Media Downloader
Application Entry Point and Desktop Window Launcher
"""

import os
import sys

# Apply Windows junction/mount-point hardening and prioritize self-updated engine
try:
    from engine.win_hardening import apply_windows_hardening, get_app_data_dir
    apply_windows_hardening()
    _engine_updates = str(get_app_data_dir() / "engine_updates")
except Exception:
    _engine_updates = os.path.join(os.environ.get("LOCALAPPDATA", os.path.expanduser("~")), "Droply", "engine_updates")
    if os.path.isdir(_engine_updates) and _engine_updates not in sys.path:
        sys.path.insert(0, _engine_updates)

# Safe stream redirection for PyInstaller --noconsole / --windowed mode on Windows
class SafeStream:
    def __init__(self, target_file=None):
        self.target_file = target_file

    def write(self, data):
        if self.target_file:
            try:
                self.target_file.write(str(data))
                self.target_file.flush()
            except Exception:
                pass

    def flush(self):
        if self.target_file:
            try:
                self.target_file.flush()
            except Exception:
                pass

    def isatty(self):
        return False


class MirrorStream:
    """Mirrors stream writes to both original output and log file."""
    def __init__(self, orig, log):
        self.orig = orig
        self.log = log

    def write(self, data):
        try:
            self.orig.write(data)
        except Exception:
            pass
        try:
            self.log.write(str(data))
            self.log.flush()
        except Exception:
            pass

    def flush(self):
        try:
            self.orig.flush()
        except Exception:
            pass
        try:
            self.log.flush()
        except Exception:
            pass

    def isatty(self):
        return getattr(self.orig, "isatty", lambda: False)()


_log_file = None
if sys.platform == "win32":
    try:
        log_dir = os.path.join(os.environ.get("LOCALAPPDATA", os.path.expanduser("~")), "Droply")
        os.makedirs(log_dir, exist_ok=True)
        _log_file = open(os.path.join(log_dir, "droply.log"), "a", encoding="utf-8", errors="replace")
    except Exception:
        _log_file = None

if sys.stdout is None:
    sys.stdout = SafeStream(_log_file)
elif getattr(sys, "frozen", False) and _log_file:
    sys.stdout = MirrorStream(sys.stdout, _log_file)

if sys.stderr is None:
    sys.stderr = SafeStream(_log_file)
elif getattr(sys, "frozen", False) and _log_file:
    sys.stderr = MirrorStream(sys.stderr, _log_file)

import time
import socket
import argparse
import threading
import webbrowser
import uvicorn
from typing import Optional

# On Windows, instantly hide any attached console window so no terminal appears
if sys.platform == "win32":
    try:
        import ctypes
        if "--console" not in sys.argv and "--debug" not in sys.argv:
            hwnd = ctypes.windll.kernel32.GetConsoleWindow()
            if hwnd:
                ctypes.windll.user32.ShowWindow(hwnd, 0)
    except Exception:
        pass

from server.api import app


def get_resource_path(relative_path: str) -> str:
    """Resolves path for development and PyInstaller bundled assets."""
    if getattr(sys, "frozen", False):
        base_dir = getattr(sys, "_MEIPASS", os.path.dirname(sys.executable))
    else:
        base_dir = os.path.dirname(os.path.abspath(__file__))
    target = os.path.join(base_dir, relative_path)
    if os.path.exists(target):
        return target
    exe_dir_target = os.path.join(os.path.dirname(sys.executable), relative_path)
    if os.path.exists(exe_dir_target):
        return exe_dir_target
    return os.path.abspath(relative_path)


def is_port_in_use(port: int, host: str = "127.0.0.1") -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        return s.connect_ex((host, port)) == 0


def find_available_port(start_port: int = 8765) -> int:
    port = start_port
    while port < start_port + 50:
        if not is_port_in_use(port):
            return port
        port += 1
    return start_port


def run_server(host: str, port: int):
    """Runs Uvicorn server with safe logging configuration."""
    try:
        config = uvicorn.Config(
            app=app,
            host=host,
            port=port,
            log_level="warning",
            access_log=False,
            log_config=None,  # Safe: do not override logging with raw console StreamHandlers
            ws="none"
        )
        server = uvicorn.Server(config)
        server.run()
    except Exception as e:
        sys.stderr.write(f"DroplyServer exception: {e}\n")


try:
    import pyi_splash  # type: ignore
except ImportError:
    pyi_splash = None


def close_splash():
    """Safely dismisses the PyInstaller splash screen as soon as the interface is ready."""
    global pyi_splash
    if pyi_splash is not None:
        try:
            if hasattr(pyi_splash, "is_alive") and pyi_splash.is_alive():
                pyi_splash.close()
            elif hasattr(pyi_splash, "close"):
                pyi_splash.close()
        except Exception:
            pass
        pyi_splash = None


class NativeSplashManager:
    """
    Native Windows splash window matching Droply droplet design with real,
    dynamic progress tracking as the engine and interface boot up.
    """
    def __init__(self):
        self.root = None
        self._ready_event = threading.Event()
        self._stop_event = threading.Event()
        self._target_progress = 15.0
        self._status = "Starting engine..."
        self.thread = None
        if sys.platform == "win32" and "--headless" not in sys.argv:
            try:
                self.thread = threading.Thread(target=self._run, daemon=True, name="DroplyNativeSplash")
                self.thread.start()
                self._ready_event.wait(0.6)
            except Exception:
                pass

    def _run(self):
        try:
            import tkinter as tk
            from PIL import Image, ImageTk

            self.root = tk.Tk()
            self.root.overrideredirect(True)
            self.root.configure(bg='#0a0d14')
            try:
                self.root.attributes('-topmost', True)
            except Exception:
                pass

            base_path = get_resource_path("assets/splash_base.png")
            if not os.path.exists(base_path):
                base_path = get_resource_path("assets/splash.png")

            w, h = 720, 540
            pil_img = None
            if os.path.exists(base_path):
                pil_img = Image.open(base_path)
                if pil_img.width > 960 or pil_img.height > 720:
                    pil_img = pil_img.resize((w, h), Image.Resampling.LANCZOS)
                else:
                    w, h = pil_img.size

            sw = self.root.winfo_screenwidth()
            sh = self.root.winfo_screenheight()
            x = (sw - w) // 2
            y = (sh - h) // 2
            self.root.geometry(f'{w}x{h}+{x}+{y}')

            canvas = tk.Canvas(self.root, width=w, height=h, bg='#050814', highlightthickness=0)
            canvas.pack(fill='both', expand=True)

            bg_image = None
            if pil_img is not None:
                bg_image = ImageTk.PhotoImage(pil_img)
                canvas.create_image(0, 0, image=bg_image, anchor='nw')

            bar_x = int(w * (139.0 / 720.0))
            bar_y = int(h * (420.0 / 540.0))
            bar_w = int(w * (442.0 / 720.0))
            bar_h = max(8, int(h * (14.0 / 540.0)))
            cap_r = bar_h / 2.0
            pill_color = '#02c5ff'

            left_cap = canvas.create_oval(bar_x, bar_y, bar_x + bar_h, bar_y + bar_h, fill=pill_color, outline='')
            progress_rect = canvas.create_rectangle(bar_x + cap_r, bar_y, bar_x + cap_r, bar_y + bar_h, fill=pill_color, outline='')
            right_cap = canvas.create_oval(bar_x, bar_y, bar_x + bar_h, bar_y + bar_h, fill=pill_color, outline='')
            status_item = canvas.create_text(w // 2, int(h * (461.0 / 540.0)), text=self._status, fill='#c8dcff', font=('Segoe UI', 10))

            self._ready_event.set()

            def _update_bar(pct: float):
                fill_w = max(bar_h, int(bar_w * (pct / 100.0)))
                end_x = bar_x + fill_w
                canvas.coords(left_cap, bar_x, bar_y, bar_x + bar_h, bar_y + bar_h)
                canvas.coords(progress_rect, bar_x + cap_r, bar_y, max(bar_x + cap_r, end_x - cap_r), bar_y + bar_h)
                canvas.coords(right_cap, end_x - bar_h, bar_y, end_x, bar_y + bar_h)

            current_pct = 10.0
            _update_bar(current_pct)
            while not self._stop_event.is_set():
                if current_pct < self._target_progress:
                    current_pct = min(self._target_progress, current_pct + 2.0)
                    _update_bar(current_pct)

                canvas.itemconfig(status_item, text=self._status)
                self.root.update()
                time.sleep(0.016)

            self.root.destroy()
        except Exception:
            pass

    def update_progress(self, percent: float, text: Optional[str] = None):
        self._target_progress = max(self._target_progress, percent)
        if text:
            self._status = text

    def close(self):
        self._stop_event.set()


def format_tray_status_tooltip(tasks) -> str:
    """Formats a concise Win32 tray tooltip (<=127 chars) from current queue tasks."""
    if not tasks:
        return "Droply — Local Media Downloader"
    active = [t for t in tasks if getattr(t, "status", None) in ("downloading", "processing")]
    queued = [t for t in tasks if getattr(t, "status", None) == "queued"]
    paused = [t for t in tasks if getattr(t, "status", None) == "paused"]

    if active:
        avg_pct = sum(max(0.0, min(100.0, float(getattr(t, "percent", 0.0) or 0.0))) for t in active) / len(active)
        label = f"Droply — {len(active)} downloading ({avg_pct:.0f}%)"
        if queued:
            label += f" • {len(queued)} queued"
        return label[:127]
    if queued:
        return f"Droply — {len(queued)} queued"[:127]
    if paused:
        avg_pct = sum(max(0.0, min(100.0, float(getattr(t, "percent", 0.0) or 0.0))) for t in paused) / len(paused)
        return f"Droply — {len(paused)} paused ({avg_pct:.0f}%)"[:127]
    return "Droply — Local Media Downloader"


def main():
    parser = argparse.ArgumentParser(description="Droply - Universal Local Media Downloader")
    parser.add_argument("--host", default="127.0.0.1", help="Host interface (default: 127.0.0.1)")
    parser.add_argument("--port", type=int, default=8765, help="Port to run on (default: 8765)")
    parser.add_argument("--web", action="store_true", help="Launch in standard web browser instead of native window")
    parser.add_argument("--headless", action="store_true", help="Run server only without opening GUI or browser")
    args = parser.parse_args()

    splash = NativeSplashManager()
    close_splash() # Handover from PyInstaller boot splash to live progress splash
    splash.update_progress(20, "Starting engine...")

    port = args.port
    if is_port_in_use(port, args.host):
        port = find_available_port(port)

    app_url = f"http://{args.host}:{port}"
    print(f"==================================================")
    print(f"  Droply - Universal Local Media Engine")
    print(f"  Running at: {app_url}")
    print(f"==================================================")

    # Start FastAPI server in a background daemon thread
    server_thread = threading.Thread(
        target=run_server,
        args=(args.host, port),
        daemon=True,
        name="DroplyServer"
    )
    server_thread.start()
    splash.update_progress(40, "Spinning up local API server...")

    # Launch non-essential background tasks in parallel without delaying the UI transition
    def _prewarm_background_tasks():
        try:
            from engine.providers.ytdlp_provider import get_yt_dlp
            get_yt_dlp()
        except Exception:
            pass

    threading.Thread(target=_prewarm_background_tasks, daemon=True, name="DroplyEnginePrewarm").start()

    # Wait for server to come online
    server_ready = False
    for _ in range(100):
        if not server_thread.is_alive():
            print("Fatal error: DroplyServer background thread terminated.")
            break
        if is_port_in_use(port, args.host):
            server_ready = True
            break
        splash.update_progress(55, "Connecting media services...")
        time.sleep(0.04)

    splash.update_progress(75, "Preparing interface...")

    if args.headless:
        splash.close()
        close_splash()
        print("Server running in headless mode. Press Ctrl+C to stop.")
        try:
            while True:
                time.sleep(1)
        except KeyboardInterrupt:
            print("\nShutting down Droply.")
            sys.exit(0)

    if args.web:
        splash.close()
        close_splash()
        print(f"Opening browser at: {app_url}")
        webbrowser.open(app_url)
        try:
            while True:
                time.sleep(1)
        except KeyboardInterrupt:
            print("\nShutting down Droply.")
            sys.exit(0)

    # Attempt native desktop window via pywebview
    try:
        import webview
        icon_path = get_resource_path("Droply.ico")
        if not os.path.exists(icon_path):
            icon_path = None

        print("Launching native Windows desktop application window...")
        # Create window hidden so no black/blank canvas flash appears while WebView2 warms up
        window = webview.create_window(
            title="Droply",
            url=app_url,
            width=1180,
            height=820,
            min_size=(920, 640),
            text_select=True,
            background_color='#0a0d14',
            hidden=True
        )

        window_revealed = False

        def reveal_window():
            nonlocal window_revealed
            if not window_revealed:
                window_revealed = True
                splash.update_progress(100, "Services Online")
                time.sleep(0.12)
                splash.close()
                try:
                    if window is not None:
                        window.show()
                except Exception:
                    pass
                close_splash()

        if window is not None:
            # Reveal the window as soon as the DOM & CSS are loaded
            window.events.loaded += lambda: reveal_window()

        # Resilient fallback timer: reveal window after 1.5s if loaded event is missed
        def _fallback_reveal():
            time.sleep(1.5)
            reveal_window()

        threading.Thread(target=_fallback_reveal, daemon=True, name="DroplyRevealFallback").start()

        def set_win32_window_icon():
            """Ensures the Droply icon is set on the Win32 window handle and taskbar."""
            if sys.platform == "win32" and icon_path and os.path.exists(icon_path):
                time.sleep(0.6)
                try:
                    import ctypes
                    user32 = ctypes.windll.user32
                    IMAGE_ICON = 1
                    LR_LOADFROMFILE = 0x00000010
                    LR_DEFAULTSIZE = 0x00000040
                    WM_SETICON = 0x0080
                    ICON_SMALL = 0
                    ICON_BIG = 1

                    h_icon = user32.LoadImageW(
                        None,
                        icon_path,
                        IMAGE_ICON,
                        0,
                        0,
                        LR_LOADFROMFILE | LR_DEFAULTSIZE
                    )
                    if h_icon:
                        hwnd = user32.FindWindowW(None, "Droply")
                        if hwnd:
                            user32.SendMessageW(hwnd, WM_SETICON, ICON_BIG, h_icon)
                            user32.SendMessageW(hwnd, WM_SETICON, ICON_SMALL, h_icon)
                except Exception:
                    pass

        threading.Thread(target=set_win32_window_icon, daemon=True).start()

        def on_window_ready():
            """Called once the pywebview GUI thread is running."""
            splash.close()
            close_splash()

        # Pure-Win32 System Tray support for background playlist downloads (zero external dependencies)
        explicit_quit = False
        tray_controller = None

        class Win32TrayController:
            """Lightweight Windows notification-area icon and context menu using ctypes."""

            WM_APP = 0x8000
            WM_TRAYICON = WM_APP + 20
            WM_COMMAND = 0x0111
            WM_DESTROY = 0x0002
            WM_LBUTTONUP = 0x0202
            WM_LBUTTONDBLCLK = 0x0203
            WM_RBUTTONUP = 0x0205
            NIM_ADD = 0x00000000
            NIM_MODIFY = 0x00000001
            NIM_DELETE = 0x00000002
            NIF_MESSAGE = 0x00000001
            NIF_ICON = 0x00000002
            NIF_TIP = 0x00000004
            NIF_INFO = 0x00000010
            NIIF_INFO = 0x00000001
            MF_STRING = 0x00000000
            MF_SEPARATOR = 0x00000800
            TPM_RIGHTBUTTON = 0x0002
            TPM_NONOTIFY = 0x0080
            TPM_RETURNCMD = 0x0100
            ID_TRAY_OPEN = 1001
            ID_TRAY_QUIT = 1002

            def __init__(self, ico_path, on_open, on_quit):
                self.ico_path = ico_path
                self.on_open = on_open
                self.on_quit = on_quit
                self._hwnd = None
                self._nid = None
                self._thread = None
                self._wndproc_ref = None
                self._lock = threading.Lock()
                self._started = False

            def start(self):
                if self._started or sys.platform != "win32":
                    return
                self._started = True
                self._thread = threading.Thread(target=self._run_loop, daemon=True, name="DroplyTray")
                self._thread.start()

            def _run_loop(self):
                try:
                    import ctypes
                    from ctypes import wintypes

                    user32 = ctypes.windll.user32
                    shell32 = ctypes.windll.shell32
                    kernel32 = ctypes.windll.kernel32
                    is_64 = ctypes.sizeof(ctypes.c_void_p) == 8
                    LRESULT = ctypes.c_int64 if is_64 else ctypes.c_long
                    WPARAM = ctypes.c_uint64 if is_64 else ctypes.c_uint
                    LPARAM = ctypes.c_int64 if is_64 else ctypes.c_long
                    WNDPROCTYPE = ctypes.WINFUNCTYPE(LRESULT, wintypes.HWND, wintypes.UINT, WPARAM, LPARAM)

                    user32.DefWindowProcW.argtypes = [wintypes.HWND, wintypes.UINT, WPARAM, LPARAM]
                    user32.DefWindowProcW.restype = LRESULT

                    class WNDCLASSW(ctypes.Structure):
                        _fields_ = [
                            ("style", wintypes.UINT),
                            ("lpfnWndProc", WNDPROCTYPE),
                            ("cbClsExtra", ctypes.c_int),
                            ("cbWndExtra", ctypes.c_int),
                            ("hInstance", wintypes.HINSTANCE),
                            ("hIcon", wintypes.HICON),
                            ("hCursor", wintypes.HANDLE),
                            ("hbrBackground", wintypes.HBRUSH),
                            ("lpszMenuName", wintypes.LPCWSTR),
                            ("lpszClassName", wintypes.LPCWSTR),
                        ]

                    class NOTIFYICONDATAW(ctypes.Structure):
                        _fields_ = [
                            ("cbSize", wintypes.DWORD),
                            ("hWnd", wintypes.HWND),
                            ("uID", wintypes.UINT),
                            ("uFlags", wintypes.UINT),
                            ("uCallbackMessage", wintypes.UINT),
                            ("hIcon", wintypes.HICON),
                            ("szTip", wintypes.WCHAR * 128),
                            ("dwState", wintypes.DWORD),
                            ("dwStateMask", wintypes.DWORD),
                            ("szInfo", wintypes.WCHAR * 256),
                            ("uTimeoutOrVersion", wintypes.UINT),
                            ("szInfoTitle", wintypes.WCHAR * 64),
                            ("dwInfoFlags", wintypes.DWORD),
                        ]

                    def wnd_proc(hwnd, msg, wparam, lparam):
                        if msg == self.WM_TRAYICON:
                            if lparam in (self.WM_LBUTTONUP, self.WM_LBUTTONDBLCLK):
                                self.on_open()
                            elif lparam == self.WM_RBUTTONUP:
                                hmenu = user32.CreatePopupMenu()
                                if hmenu:
                                    user32.AppendMenuW(hmenu, self.MF_STRING, self.ID_TRAY_OPEN, "Open Droply")
                                    user32.AppendMenuW(hmenu, self.MF_SEPARATOR, 0, None)
                                    user32.AppendMenuW(hmenu, self.MF_STRING, self.ID_TRAY_QUIT, "Quit Droply")
                                    pt = wintypes.POINT()
                                    user32.GetCursorPos(ctypes.byref(pt))
                                    user32.SetForegroundWindow(hwnd)
                                    cmd = user32.TrackPopupMenu(
                                        hmenu,
                                        self.TPM_RIGHTBUTTON | self.TPM_NONOTIFY | self.TPM_RETURNCMD,
                                        pt.x,
                                        pt.y,
                                        0,
                                        hwnd,
                                        None,
                                    )
                                    user32.DestroyMenu(hmenu)
                                    if cmd == self.ID_TRAY_OPEN:
                                        self.on_open()
                                    elif cmd == self.ID_TRAY_QUIT:
                                        self.on_quit()
                            return 0
                        elif msg == self.WM_DESTROY:
                            user32.PostQuitMessage(0)
                            return 0
                        return user32.DefWindowProcW(hwnd, msg, wparam, lparam)

                    self._wndproc_ref = WNDPROCTYPE(wnd_proc)
                    hinst = kernel32.GetModuleHandleW(None)
                    cls_name = f"DroplyTrayMsgWin_{os.getpid()}"
                    wc = WNDCLASSW()
                    wc.lpfnWndProc = self._wndproc_ref
                    wc.hInstance = hinst
                    wc.lpszClassName = cls_name
                    user32.RegisterClassW(ctypes.byref(wc))

                    hwnd = user32.CreateWindowExW(0, cls_name, "DroplyTray", 0, 0, 0, 0, 0, None, None, hinst, None)
                    self._hwnd = hwnd
                    if not hwnd:
                        return

                    hicon = None
                    if self.ico_path and os.path.exists(self.ico_path):
                        hicon = user32.LoadImageW(None, self.ico_path, 1, 16, 16, 0x00000010)
                    if not hicon:
                        hicon = user32.LoadIconW(None, 32512)  # IDI_APPLICATION fallback

                    nid = NOTIFYICONDATAW()
                    nid.cbSize = ctypes.sizeof(NOTIFYICONDATAW)
                    nid.hWnd = hwnd
                    nid.uID = 1
                    nid.uFlags = self.NIF_MESSAGE | self.NIF_ICON | self.NIF_TIP
                    nid.uCallbackMessage = self.WM_TRAYICON
                    nid.hIcon = hicon
                    nid.szTip = "Droply — Local Media Downloader"
                    self._nid = nid
                    shell32.Shell_NotifyIconW(self.NIM_ADD, ctypes.byref(nid))

                    msg = wintypes.MSG()
                    while user32.GetMessageW(ctypes.byref(msg), None, 0, 0) > 0:
                        user32.TranslateMessage(ctypes.byref(msg))
                        user32.DispatchMessageW(ctypes.byref(msg))
                except Exception as tray_err:
                    print(f"Tray initialization notice: {tray_err}")

            def update_tooltip(self, tip: str):
                with self._lock:
                    if not self._nid or not self._hwnd or sys.platform != "win32":
                        return
                    try:
                        import ctypes
                        self._nid.uFlags = self.NIF_TIP
                        self._nid.szTip = (tip or "Droply")[:127]
                        ctypes.windll.shell32.Shell_NotifyIconW(self.NIM_MODIFY, ctypes.byref(self._nid))
                    except Exception:
                        pass

            def show_balloon(self, title: str, message: str):
                with self._lock:
                    if not self._nid or not self._hwnd or sys.platform != "win32":
                        return
                    try:
                        import ctypes
                        self._nid.uFlags = self.NIF_INFO
                        self._nid.szInfoTitle = (title or "Droply")[:63]
                        self._nid.szInfo = (message or "")[:255]
                        self._nid.dwInfoFlags = self.NIIF_INFO
                        ctypes.windll.shell32.Shell_NotifyIconW(self.NIM_MODIFY, ctypes.byref(self._nid))
                    except Exception:
                        pass

            def stop(self):
                try:
                    import ctypes
                    with self._lock:
                        if self._nid and sys.platform == "win32":
                            ctypes.windll.shell32.Shell_NotifyIconW(self.NIM_DELETE, ctypes.byref(self._nid))
                        if self._hwnd and sys.platform == "win32":
                            ctypes.windll.user32.PostMessageW(self._hwnd, self.WM_DESTROY, 0, 0)
                        self._nid = None
                        self._hwnd = None
                except Exception:
                    self._nid = None
                    self._hwnd = None

        window_hidden_to_tray = False
        tray_hide_tip_shown = False

        def _restore_window():
            nonlocal window_hidden_to_tray
            window_hidden_to_tray = False
            try:
                if window is not None:
                    window.show()
                    window.restore()
            except Exception:
                pass

        def _quit_from_tray():
            nonlocal explicit_quit
            explicit_quit = True
            if tray_controller is not None:
                tray_controller.stop()
            try:
                if window is not None:
                    window.destroy()
            except Exception:
                pass

        tray_queue_listener = None
        if sys.platform == "win32" and window is not None:
            tray_controller = Win32TrayController(icon_path, _restore_window, _quit_from_tray)
            tray_controller.start()

            last_tray_tip = [""]
            last_tip_time = [0.0]

            def _on_queue_tray_event(payload):
                try:
                    event_name = payload.get("event") if isinstance(payload, dict) else None
                    if event_name not in ("task_progress", "task_updated", "task_completed", "task_failed", "task_cancelled", "task_added", "task_removed", "queue_cleared"):
                        return
                    from engine.queue_manager import queue_manager
                    from engine.settings_manager import settings_manager

                    now = time.time()
                    if event_name != "task_progress" or (now - last_tip_time[0] >= 0.8):
                        tip = format_tray_status_tooltip(queue_manager.get_all_tasks())
                        if tip != last_tray_tip[0]:
                            last_tray_tip[0] = tip
                            last_tip_time[0] = now
                            tray_controller.update_tooltip(tip)

                    if event_name == "task_completed" and bool(settings_manager.get("notifications", True)):
                        task_info = payload.get("task") or {}
                        title = str(task_info.get("title") or "Media download")
                        if window_hidden_to_tray:
                            tray_controller.show_balloon("Download Complete", f"{title[:90]} finished cleanly.")
                except Exception:
                    pass

            try:
                from engine.queue_manager import queue_manager
                tray_queue_listener = _on_queue_tray_event
                queue_manager.add_listener(tray_queue_listener)
            except Exception:
                tray_queue_listener = None

            def _on_window_closing():
                nonlocal window_hidden_to_tray, tray_hide_tip_shown
                try:
                    from engine.settings_manager import settings_manager
                    if not explicit_quit and bool(settings_manager.get("minimize_to_tray", False)):
                        window_hidden_to_tray = True
                        window.hide()
                        if not tray_hide_tip_shown:
                            tray_hide_tip_shown = True
                            tray_controller.show_balloon(
                                "Droply Minimized to Tray",
                                "Downloads continue in the background. Right-click the tray icon to quit."
                            )
                        return False
                except Exception:
                    pass
                if tray_controller is not None:
                    tray_controller.stop()
                return True

            window.events.closing += _on_window_closing

        try:
            webview.start(on_window_ready, gui="edgechromium", icon=icon_path)
        except Exception:
            webview.start(on_window_ready, icon=icon_path)
        if tray_queue_listener is not None:
            try:
                from engine.queue_manager import queue_manager
                queue_manager.remove_listener(tray_queue_listener)
            except Exception:
                pass
        if tray_controller is not None:
            tray_controller.stop()
        splash.close()
        close_splash()
        print("Desktop application window closed.")
    except Exception as e:
        splash.close()
        close_splash()
        print(f"Native window encountered: {e}. Falling back to default browser...")
        webbrowser.open(app_url)
        try:
            while True:
                time.sleep(1)
        except KeyboardInterrupt:
            print("\nShutting down Droply.")
            sys.exit(0)


if __name__ == "__main__":
    main()


