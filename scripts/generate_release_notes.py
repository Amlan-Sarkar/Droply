import sys
import os
import re

def main():
    tag = sys.argv[1] if len(sys.argv) > 1 else "v1.4.6"
    ver = tag.lstrip("v")
    
    notes = ""
    # Look for CHANGELOG.md in current directory or parent
    candidates = [
        "CHANGELOG.md",
        os.path.join(os.path.dirname(os.path.dirname(__file__)), "CHANGELOG.md")
    ]
    for c in candidates:
        if os.path.exists(c):
            with open(c, "r", encoding="utf-8") as f:
                content = f.read()
            pattern = rf"##\s*\[?{re.escape(ver)}\]?[^\n]*\n(.*?)(?=\n##|\Z)"
            m = re.search(pattern, content, re.DOTALL)
            if m:
                notes = m.group(1).strip()
                break
    
    if not notes:
        notes = "- **Maintenance & Polish:** Engine and UI stability enhancements."

    # Verify if Droply-Android.apk was compiled and is present in release assets
    has_apk = (
        os.path.exists("Droply-Android.apk")
        or os.path.exists(os.path.join("release-assets", "Droply-Android.apk"))
    )

    if has_apk:
        android_link = f"[Download Droply-Android.apk](https://github.com/Amlan-Sarkar/Droply/releases/download/{tag}/Droply-Android.apk)"
    else:
        android_link = f"⚠️ *APK artifact not attached to this build.* [All Releases](https://github.com/Amlan-Sarkar/Droply/releases)"

    checksums_block = ""
    sums_path = os.path.join("release-assets", "SHA256SUMS.txt")
    if os.path.exists(sums_path):
        rows = []
        with open(sums_path, "r", encoding="utf-8") as sf:
            for line in sf:
                parts = line.strip().split(maxsplit=1)
                if len(parts) == 2:
                    digest, fname = parts[0], os.path.basename(parts[1])
                    rows.append(f"| `{fname}` | `{digest}` |")
        if rows:
            checksums_block = (
                "\n---\n\n### 🔐 Verification Checksums (SHA-256)\n\n"
                "| File | SHA-256 Digest |\n"
                "| :--- | :--- |\n"
                + "\n".join(rows)
                + f"\n\n*Full checksums file also attached: [SHA256SUMS.txt](https://github.com/Amlan-Sarkar/Droply/releases/download/{tag}/SHA256SUMS.txt)*\n"
            )

    body = f"""### 🚀 What's New in this Release:
{notes}

---

### 🪟 Windows (Stable)

| Platform | Package | Direct Link |
| :--- | :--- | :--- |
| 🪟 **Windows 10 / 11** | **Setup Wizard (Recommended)** | [Download Droply-Setup.exe](https://github.com/Amlan-Sarkar/Droply/releases/download/{tag}/Droply-Setup.exe) |
| 🪟 **Windows 10 / 11** | Standalone Portable ZIP | [Download Droply-Windows-x64.zip](https://github.com/Amlan-Sarkar/Droply/releases/download/{tag}/Droply-Windows-x64.zip) |

*Tested on Windows 10/11. Run `Droply-Setup.exe` for per-user setup with Start Menu and Desktop shortcuts (no administrator rights needed), or extract the portable zip and run `Droply.exe`.*

---

### 🤖 Android (Experimental — Native Kotlin + Jetpack Compose)

| Platform | Package | Direct Link |
| :--- | :--- | :--- |
| 🤖 **Android 7.0+ (ARM64 / ARMv7)** | Signed Release APK | {android_link} |

> [!NOTE]
> **Android Experimental Preview:** Rebuilt on native Jetpack Compose + `youtubedl-android` (`yt-dlp` + embedded FFmpeg NDK) with background foreground downloads, selectable storage (**Media Library**, `Downloads/Droply`, or custom SAF folders), SAF `cookies.txt` import, SponsorBlock, multi-language subtitles, multi-codec audio, and switchable Droply themes. Please report any device-specific issues!{checksums_block}
"""
    output_path = "release_body.md"
    with open(output_path, "w", encoding="utf-8") as f:
        f.write(body)
    print(f"Generated {output_path} for {tag} successfully.")

if __name__ == "__main__":
    main()
