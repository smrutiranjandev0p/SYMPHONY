#!/usr/bin/env python3
"""Capture real SYMPHONY Play-variant phone screenshots on a clean emulator."""
from __future__ import annotations

import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ADB = os.environ.get("ADB", "adb")
OUT = Path(os.environ.get("SCREENSHOT_DIR", "play-store-screenshots"))
PACKAGE = "com.symphony.app"
TRACK = "SYMPHONY Local Demo Track"


def command(args: list[str], *, check: bool = True, text: bool = True, timeout: float = 45.0):
    try:
        result = subprocess.run(args, capture_output=True, text=text, timeout=timeout)
    except subprocess.TimeoutExpired as exc:
        raise RuntimeError(f"Command timed out after {timeout}s: {' '.join(args)}") from exc
    if check and result.returncode != 0:
        detail = result.stderr if text else "binary command failed"
        raise RuntimeError(f"Command failed ({result.returncode}): {' '.join(args)}\\n{detail}")
    return result


def adb(*args: str, check: bool = True, timeout: float = 45.0):
    return command([ADB, *args], check=check, timeout=timeout)


_EMULATOR_RECOVERY_ATTEMPTED = False
_EMULATOR_RECOVERY_PROCESS = None
AVD_NAME = "SYMPHONY_Pixel_6_API_36"


def _emulator_pid_alive() -> bool:
    """Best-effort QEMU process check used only in failure diagnostics."""
    for proc in Path("/proc").glob("[0-9]*"):
        try:
            comm = (proc / "comm").read_text(encoding="utf-8").strip().lower()
            if "qemu-system" in comm or comm == "emulator":
                stat = (proc / "stat").read_text(encoding="utf-8")
                state = stat.rsplit(")", 1)[1].strip().split()[0]
                if state != "Z":
                    return True
        except (OSError, IndexError):
            continue
    return False


def ensure_device_online(timeout: int = 90) -> None:
    """Recover the ADB server, but never silently launch a replacement emulator."""
    deadline = time.time() + timeout
    started = time.time()
    last_state = "unknown"
    last_probe_error = ""
    offline_reconnect_attempted = False
    adb_server_restart_attempted = False
    shell_probe_failures = 0
    adb("start-server", check=False, timeout=8)

    while time.time() < deadline:
        state = adb("get-state", check=False, timeout=8)
        last_state = (state.stdout or state.stderr or "unknown").strip()

        if state.returncode == 0 and last_state == "device":
            try:
                boot = adb("shell", "getprop", "sys.boot_completed", check=False, timeout=15)
                if boot.returncode == 0 and (boot.stdout or "").strip() == "1":
                    writable = adb("shell", "test", "-w", "/data/local/tmp", check=False, timeout=15)
                    if writable.returncode == 0:
                        return
                    last_probe_error = (writable.stderr or writable.stdout or "device temp directory is not writable").strip()
                else:
                    last_probe_error = (boot.stderr or boot.stdout or "Android framework is still booting").strip()
            except RuntimeError as exc:
                last_probe_error = str(exc)

            shell_probe_failures += 1
            if (
                shell_probe_failures >= 3
                and time.time() - started >= 8
                and not adb_server_restart_attempted
            ):
                adb("kill-server", check=False, timeout=8)
                adb("start-server", check=False, timeout=8)
                adb_server_restart_attempted = True
                print("ADB recovery: restarted host ADB server after repeated closed shell probes")
            time.sleep(2)
            continue

        shell_probe_failures = 0
        if "offline" in last_state.casefold() and not offline_reconnect_attempted:
            adb("reconnect", "offline", check=False, timeout=8)
            offline_reconnect_attempted = True

        if (
            time.time() - started >= 20
            and not adb_server_restart_attempted
            and ("offline" in last_state.casefold() or "no devices" in last_state.casefold())
        ):
            adb("kill-server", check=False, timeout=8)
            adb("start-server", check=False, timeout=8)
            adb_server_restart_attempted = True
            print("ADB recovery: restarted host ADB server for a stale emulator transport")

        time.sleep(2)

    devices = adb("devices", "-l", check=False, timeout=8)
    raise RuntimeError(
        f"Android emulator did not become shell-ready within {timeout}s; "
        f"last state={last_state!r}; qemu_alive={_emulator_pid_alive()}; "
        f"last shell probe={last_probe_error!r}; "
        f"ADB devices={(devices.stdout or devices.stderr).strip()}. "
        "No replacement emulator was launched, so an emulator exit cannot be mistaken for a valid screenshot."
    )


def ensure_app_foreground(label: str) -> None:
    """Refuse to save a screenshot when Android has returned to the launcher or splash."""
    activities = adb("shell", "dumpsys", "activity", "activities", check=False, timeout=20)
    windows = adb("shell", "dumpsys", "window", "windows", check=False, timeout=20)
    activity_text = (activities.stdout or "") + "\n" + (activities.stderr or "")
    window_text = (windows.stdout or "") + "\n" + (windows.stderr or "")
    resumed = re.search(
        r"(?:mResumedActivity|topResumedActivity)[^\n]{0,300}" + re.escape(PACKAGE),
        activity_text,
        flags=re.IGNORECASE,
    )
    focused = re.search(r"mCurrentFocus[^\n]{0,300}" + re.escape(PACKAGE), window_text, flags=re.IGNORECASE)
    if not (resumed or focused):
        focus_lines = [
            line.strip() for line in (activity_text + "\n" + window_text).splitlines()
            if "ResumedActivity" in line or "topResumedActivity" in line or "mCurrentFocus" in line
        ]
        raise RuntimeError(
            f"Refusing {label} screenshot: {PACKAGE} is not the resumed/foreground app. "
            f"Foreground diagnostics: {' | '.join(focus_lines[-6:]) or 'no focused activity reported'}"
        )


def wait(seconds: float = 1.4) -> None:
    time.sleep(seconds)


def ui_tree() -> ET.Element:
    """Read accessibility nodes without using adb exec-out or shared storage."""
    remote = "/data/local/tmp/symphony-window.xml"
    local = Path("/tmp/symphony-window.xml")
    last_error = "no attempt"
    for _ in range(3):
        try:
            ensure_device_online(timeout=35)
            dump = adb("shell", "uiautomator", "dump", remote, check=False, timeout=35)
            if dump.returncode != 0:
                last_error = (dump.stderr or dump.stdout or "uiautomator dump failed").strip()
                time.sleep(2)
                continue
            pull = adb("pull", remote, str(local), check=False, timeout=25)
            if pull.returncode != 0 or not local.is_file():
                last_error = (pull.stderr or pull.stdout or "could not pull accessibility hierarchy").strip()
                time.sleep(2)
                continue
            return ET.fromstring(local.read_text(encoding="utf-8"))
        except (RuntimeError, ET.ParseError, OSError) as exc:
            last_error = str(exc)
            time.sleep(2)
    raise RuntimeError(f"Could not read UIAutomator hierarchy after 3 attempts: {last_error}")


def visible_ui_text(root: ET.Element) -> list[str]:
    values = []
    for node in root.iter():
        text_value = node.attrib.get("text", "").strip()
        desc = node.attrib.get("content-desc", "").strip()
        if text_value:
            values.append(text_value)
        if desc:
            values.append(desc)
    return values


def wait_for_text(*needles: str, timeout: int = 35, forbidden: tuple[str, ...] = ()) -> list[str]:
    """Wait until expected visible UI text appears and known loading/splash text clears."""
    expected = [value.casefold() for value in needles]
    blocked = [value.casefold() for value in forbidden]
    deadline = time.time() + timeout
    latest: list[str] = []
    while time.time() < deadline:
        ensure_app_foreground("screen validation")
        root = ui_tree()
        latest = visible_ui_text(root)
        combined = " | ".join(latest).casefold()
        if any(value in combined for value in expected) and not any(value in combined for value in blocked):
            return latest
        time.sleep(2)
    raise RuntimeError(
        f"Screen validation timed out after {timeout}s; expected one of {needles!r}, "
        f"forbidden={forbidden!r}; visible UI text={latest[:70]!r}"
    )


def click_text(*needles: str, timeout: int = 20) -> bool:
    """Tap the lowest matching text node; bottom-nav labels can share names with page titles."""
    wanted = [value.casefold() for value in needles]
    deadline = time.time() + timeout
    while time.time() < deadline:
        root = ui_tree()
        parents = {child: parent for parent in root.iter() for child in parent}
        candidates = []
        for node in root.iter():
            label = " ".join((node.attrib.get("text", ""), node.attrib.get("content-desc", ""))).casefold()
            if not label or not any(value == label or value in label for value in wanted):
                continue
            target = node
            while target is not None and target.attrib.get("clickable") != "true":
                target = parents.get(target)
            if target is None:
                target = node
            bounds = target.attrib.get("bounds", "")
            match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds.strip())
            if not match:
                continue
            x1, y1, x2, y2 = map(int, match.groups())
            candidates.append((y2, (x1 + x2) // 2, (y1 + y2) // 2, label))
        if candidates:
            _, x, y, label = max(candidates, key=lambda item: item[0])
            adb("shell", "input", "tap", str(x), str(y), timeout=15)
            print(f"Tapped UI node {label!r} at ({x}, {y})")
            wait(6)
            return True
        wait(1)
    return False


def capture(name: str, *expected_text: str, forbidden: tuple[str, ...] = ()) -> None:
    """Save a screenshot only after app foreground and visible-page validation."""
    path = OUT / f"{name}.png"
    remote = f"/data/local/tmp/symphony-{name}.png"
    last_error = "no attempt"
    for attempt in range(1, 4):
        try:
            ensure_device_online(timeout=90)
            ensure_app_foreground(name)
            if expected_text:
                wait_for_text(*expected_text, timeout=35, forbidden=forbidden)
            adb("shell", "rm", "-f", remote, check=False, timeout=10)
            shot = adb("shell", "screencap", "-p", remote, check=False, timeout=120)
            if shot.returncode != 0:
                last_error = (shot.stderr or shot.stdout or "device screencap failed").strip()
                time.sleep(3)
                continue
            pull = adb("pull", remote, str(path), check=False, timeout=120)
            if pull.returncode != 0:
                last_error = (pull.stderr or pull.stdout or "adb pull failed").strip()
                time.sleep(2)
                continue
            data = path.read_bytes() if path.is_file() else b""
            if not data.startswith(b"\x89PNG\r\n\x1a\n") or len(data) < 40_000:
                last_error = f"PNG missing or too small ({len(data)} bytes)"
                time.sleep(2)
                continue
            ensure_app_foreground(name)
            print(f"Captured validated app screen {path} ({len(data)} bytes; attempt {attempt})")
            return
        except (RuntimeError, OSError) as exc:
            last_error = str(exc)
            time.sleep(2)
    raise RuntimeError(f"Validated screenshot {name} failed after 3 attempts: {last_error}")


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    ensure_device_online(timeout=120)

    # The synthetic track is staged on the device for media-scanner visibility;
    # the Play UI still requires the user-facing SAF folder grant before import.
    source = Path("/tmp/symphony-demo-track.mp3")
    if not source.is_file():
        raise RuntimeError("Synthetic demo track was not prepared by the workflow")
    adb("shell", "mkdir", "-p", "/sdcard/Music/SYMPHONY")
    command([ADB, "push", str(source), "/sdcard/Music/SYMPHONY/symphony-demo.mp3"])
    adb(
        "shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
        "-d", "file:///sdcard/Music/SYMPHONY/symphony-demo.mp3", check=False,
    )
    adb("shell", "pm", "grant", PACKAGE, "android.permission.READ_MEDIA_AUDIO", check=False)
    adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS", check=False)

    adb("shell", "monkey", "-p", PACKAGE, "1")
    wait(18)
    ensure_device_online(timeout=60)
    ensure_app_foreground("initial Flow launch")
    wait_for_text("Your music, in motion.", "Your music", timeout=45)

    # Capture the default Flow surface. All further navigation uses the
    # accessibility node bounds rather than guessed coordinates.
    capture("01-flow", "Your music, in motion.", "Your music")

    if not click_text("Home"):
        raise RuntimeError("Could not find the Home bottom-navigation control")
    ensure_app_foreground("Home navigation")
    capture("02-home", "Statistics", forbidden=("Loading your listening history",))

    if not click_text("Library"):
        raise RuntimeError("Could not find the Library bottom-navigation control")
    ensure_app_foreground("Library navigation")
    capture("03-library", "No playlists yet", "Playlists", "Library")

    if not click_text("Statistics"):
        raise RuntimeError("Could not find the Statistics bottom-navigation control")
    ensure_app_foreground("Statistics navigation")
    capture("04-statistics", "Listening Stats")

    images = sorted(OUT.glob("*.png"))
    if len(images) != 4:
        raise RuntimeError(f"Captured {len(images)} PNG files; exactly four validated app screenshots are required")

    # Attach capture telemetry and the app's final runtime log for owner review.
    telemetry = []
    for name in ("01-flow", "02-home", "03-library", "04-statistics"):
        activity = adb("shell", "dumpsys", "activity", "activities", check=False, timeout=20)
        telemetry.append(f"[{name}]\\n{(activity.stdout or activity.stderr).strip()[:5000]}")
    (OUT / "CAPTURE-TELEMETRY.txt").write_text("\\n\\n".join(telemetry), encoding="utf-8")
    (OUT / "CAPTURE-NOTES.txt").write_text(
        "SYMPHONY Play edition v2.6.1 (versionCode 47)\\n"
        "Captured on a clean Android 16 / API 36 Pixel 6 emulator.\\n"
        "All four images were checked against the resumed SYMPHONY activity before and after capture.\\n"
        "Each destination was checked through Android accessibility text before its PNG was saved.\\n"
        "No launcher, emulator boot, or splash-screen images are accepted as app screenshots.\\n"
        "Review these images before using them as public Play Store listing assets.\\n",
        encoding="utf-8",
    )
    log = adb("logcat", "-d", "-v", "threadtime", "-t", "3500", check=False, timeout=30)
    (OUT / "APP-LOGCAT.txt").write_text(log.stdout or log.stderr or "No logcat output", encoding="utf-8")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:
        print(f"SCREENSHOT_CAPTURE_ERROR: {exc}", file=sys.stderr)
        sys.exit(1)
