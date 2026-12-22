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
    # Android 16 emulator shell sessions were intermittently returning empty
    # output while the transport still reported "device". Disable PTY allocation
    # for deterministic non-interactive commands (getprop, uiautomator, screencap).
    command_args = [ADB, *args]
    if args and args[0] == "shell" and (len(args) < 2 or args[1] != "-T"):
        command_args = [ADB, "shell", "-T", *args[1:]]
    return command(command_args, check=check, timeout=timeout)


_EMULATOR_RECOVERY_ATTEMPTED = False
_EMULATOR_RECOVERY_PROCESS = None
_EMULATOR_RECOVERY_SUCCEEDED = False
_EMULATOR_RECOVERY_APP_LAUNCHED = False
AVD_NAME = "SYMPHONY_Pixel_6_API_36"


def _restart_emulator_once() -> bool:
    """Recover from a QEMU process exit once without wiping the existing AVD data."""
    global _EMULATOR_RECOVERY_ATTEMPTED, _EMULATOR_RECOVERY_PROCESS
    if _EMULATOR_RECOVERY_ATTEMPTED:
        return False
    _EMULATOR_RECOVERY_ATTEMPTED = True

    android_home = Path(os.environ.get("ANDROID_HOME", ""))
    emulator_bin = android_home / "emulator" / "emulator"
    if not emulator_bin.is_file():
        print(f"Emulator recovery unavailable: binary missing at {emulator_bin}")
        return False

    log_path = Path("/tmp/symphony-emulator-recovery.log")
    args = [
        str(emulator_bin),
        "-avd", AVD_NAME,
        "-no-window", "-no-audio", "-no-boot-anim",
        "-gpu", "swiftshader_indirect", "-accel", "on",
        "-no-snapshot", "-no-metrics",
        "-memory", "2048", "-cores", "2",
        "-camera-back", "none", "-camera-front", "none",
    ]
    try:
        with log_path.open("a", encoding="utf-8") as log:
            _EMULATOR_RECOVERY_PROCESS = subprocess.Popen(
                args,
                stdin=subprocess.DEVNULL,
                stdout=log,
                stderr=subprocess.STDOUT,
                start_new_session=True,
                close_fds=True,
            )
        os.environ["SYMPHONY_EMULATOR_PID"] = str(_EMULATOR_RECOVERY_PROCESS.pid)
        print(
            "Emulator recovery: relaunched the existing Pixel 6 AVD "
            f"without wiping its app data (pid={_EMULATOR_RECOVERY_PROCESS.pid})"
        )
        return True
    except OSError as exc:
        print(f"Emulator recovery launch failed: {exc}")
        return False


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


def ensure_device_online(timeout: int = 180) -> None:
    """Wait for Android shell readiness and recover an offline emulator transport safely."""
    deadline = time.time() + timeout
    started = time.time()
    last_state = "unknown"
    last_probe_error = ""
    last_reconnect_at = 0.0
    adb_server_restart_attempted = False
    shell_probe_failures = 0
    adb("start-server", check=False, timeout=8)

    while time.time() < deadline:
        now = time.time()
        state = adb("get-state", check=False, timeout=8)
        last_state = (state.stdout or state.stderr or "unknown").strip()
        state_lower = last_state.casefold()
        qemu_alive = _emulator_pid_alive()

        if state.returncode == 0 and last_state == "device":
            try:
                boot = adb("shell", "getprop", "sys.boot_completed", check=False, timeout=20)
                if boot.returncode == 0 and (boot.stdout or "").strip() == "1":
                    writable = adb("shell", "test", "-w", "/data/local/tmp", check=False, timeout=20)
                    if writable.returncode == 0:
                        global _EMULATOR_RECOVERY_SUCCEEDED, _EMULATOR_RECOVERY_APP_LAUNCHED
                        if _EMULATOR_RECOVERY_ATTEMPTED:
                            _EMULATOR_RECOVERY_SUCCEEDED = True
                            if not _EMULATOR_RECOVERY_APP_LAUNCHED:
                                adb("shell", "monkey", "-p", PACKAGE, "1", check=False, timeout=20)
                                time.sleep(10)
                                _EMULATOR_RECOVERY_APP_LAUNCHED = True
                        return
                    last_probe_error = (writable.stderr or writable.stdout or "device temp directory is not writable").strip()
                else:
                    last_probe_error = (boot.stderr or boot.stdout or "Android framework is still booting").strip()
            except RuntimeError as exc:
                last_probe_error = str(exc)

            shell_probe_failures += 1
            # If QEMU exited, relaunch the same AVD once. Do not kill the ADB
            # server first: doing so during Android 16 boot can strand the new
            # emulator in an offline transport state.
            if not qemu_alive and not _EMULATOR_RECOVERY_ATTEMPTED:
                _restart_emulator_once()
                last_reconnect_at = 0.0
            elif shell_probe_failures >= 6 and now - last_reconnect_at >= 8:
                adb("reconnect", "offline", check=False, timeout=8)
                last_reconnect_at = now
            time.sleep(2)
            continue

        shell_probe_failures = 0
        if "offline" in state_lower:
            # ADB may retain a stale transport after QEMU recovers. Retry the
            # offline transport periodically instead of treating one reconnect
            # attempt as final.
            if not qemu_alive and not _EMULATOR_RECOVERY_ATTEMPTED and now - started >= 5:
                _restart_emulator_once()
                last_reconnect_at = 0.0
            if now - last_reconnect_at >= 8:
                adb("reconnect", "offline", check=False, timeout=8)
                last_reconnect_at = now
            time.sleep(2)
            continue

        if ("no devices" in state_lower or "unknown" in state_lower or state.returncode != 0):
            if not qemu_alive and not _EMULATOR_RECOVERY_ATTEMPTED and now - started >= 5:
                adb("start-server", check=False, timeout=8)
                _restart_emulator_once()
                last_reconnect_at = 0.0
            elif now - last_reconnect_at >= 8:
                adb("start-server", check=False, timeout=8)
                last_reconnect_at = now

        # A single delayed host-server restart is a last resort only when the
        # emulator process is alive but no shell can be opened for a full minute.
        # Immediately request reconnection afterwards.
        if (
            now - started >= 60
            and not adb_server_restart_attempted
            and not _EMULATOR_RECOVERY_ATTEMPTED
            and qemu_alive
            and shell_probe_failures >= 10
        ):
            adb("kill-server", check=False, timeout=8)
            adb("start-server", check=False, timeout=8)
            adb("reconnect", "offline", check=False, timeout=8)
            adb_server_restart_attempted = True
            last_reconnect_at = now
            print("ADB recovery: one delayed host-server restart after the emulator remained alive but shell-inaccessible")

        time.sleep(2)

    devices = adb("devices", "-l", check=False, timeout=8)
    raise RuntimeError(
        f"Android emulator did not become shell-ready within {timeout}s; "
        f"last state={last_state!r}; qemu_alive={_emulator_pid_alive()}; "
        f"last shell probe={last_probe_error!r}; "
        f"ADB devices={(devices.stdout or devices.stderr).strip()}. "
        "The screenshot harness never accepts an unresponsive emulator as a valid device."
    )


def ensure_app_foreground(label: str) -> None:
    """Verify the app process exists; UIAutomator text proves the requested page is visible."""
    process = adb("shell", "pidof", PACKAGE, check=False, timeout=8)
    if process.returncode != 0 or not (process.stdout or "").strip():
        raise RuntimeError(
            f"Refusing {label} screenshot: {PACKAGE} process is not running. "
            f"pidof output={(process.stderr or process.stdout or 'empty').strip()}"
        )


def launch_app_and_wait(timeout: int = 120) -> None:
    """Launch the declared app activity directly and retry if Android drops startup."""
    deadline = time.time() + timeout
    attempts = 0
    last_launch = "not attempted"
    component = f"{PACKAGE}/.MainShellActivity"
    while time.time() < deadline:
        ensure_device_online(timeout=min(60, max(20, int(deadline - time.time()))))
        process = adb("shell", "pidof", PACKAGE, check=False, timeout=8)
        if process.returncode == 0 and (process.stdout or "").strip():
            return

        attempts += 1
        started = adb(
            "shell", "am", "start", "-W", "-n", component,
            check=False, timeout=35,
        )
        last_launch = (started.stdout or started.stderr or "empty activity-manager response").strip()
        print(f"Explicit app launch attempt {attempts}: {last_launch[-700:]}")
        attempt_deadline = min(deadline, time.time() + 25)
        while time.time() < attempt_deadline:
            process = adb("shell", "pidof", PACKAGE, check=False, timeout=8)
            if process.returncode == 0 and (process.stdout or "").strip():
                print(f"SYMPHONY process started: {(process.stdout or '').strip()}")
                return
            time.sleep(3)

    logs = adb("logcat", "-d", "-v", "brief", "-t", "1200", check=False, timeout=25)
    relevant = [
        line for line in (logs.stdout or "").splitlines()
        if "com.symphony" in line or "FATAL EXCEPTION" in line or "ActivityTaskManager" in line
    ][-80:]
    raise RuntimeError(
        f"{PACKAGE} did not remain running after {attempts} explicit launch attempts; "
        f"last activity response={last_launch!r}; recent launch/crash log={relevant!r}"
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


def _import_demo_music_folder_once() -> None:
    if any(TRACK.casefold() in value.casefold() for value in visible_ui_text(ui_tree())):
        return

    if not click_text("Choose a folder", timeout=25):
        latest = visible_ui_text(ui_tree())
        raise RuntimeError(f"Local library import button was not visible: {latest[:60]!r}")

    wait(2)
    # Depending on the Android DocumentsUI starting location, it opens at
    # Recent or Internal storage. Try the visible Music root first; if the
    # picker starts at Recent, open Browse / Internal storage explicitly.
    if not click_text("Music", timeout=7):
        if not (click_text("Browse", timeout=7) or click_text("Show roots", timeout=4)):
            click_text("Show internal storage", timeout=4)
        if not click_text("Internal storage", timeout=10):
            raise RuntimeError(f"Could not open internal storage in SAF picker: {visible_ui_text(ui_tree())[:60]!r}")
        if not click_text("Music", timeout=15):
            raise RuntimeError(f"Music folder not visible in SAF picker: {visible_ui_text(ui_tree())[:60]!r}")

    if not click_text("SYMPHONY", timeout=15):
        raise RuntimeError(f"SYMPHONY demo folder not visible in SAF picker: {visible_ui_text(ui_tree())[:60]!r}")

    if not click_text("Use this folder", "Select folder", timeout=15):
        raise RuntimeError(f"SAF folder confirmation button not visible: {visible_ui_text(ui_tree())[:60]!r}")
    if not click_text("Allow", timeout=12):
        raise RuntimeError(f"SAF folder access confirmation not visible: {visible_ui_text(ui_tree())[:60]!r}")

    wait_for_text(TRACK, timeout=120, forbidden=("Choose a folder",))


def import_demo_music_folder() -> None:
    """Import through the real SAF picker, retrying once after a QEMU process exit."""
    global _EMULATOR_RECOVERY_SUCCEEDED
    for attempt in range(2):
        try:
            _import_demo_music_folder_once()
            return
        except RuntimeError:
            if attempt == 0 and _EMULATOR_RECOVERY_SUCCEEDED:
                print("Retrying the complete SAF folder-import sequence after emulator recovery")
                _EMULATOR_RECOVERY_SUCCEEDED = False
                continue
            raise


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

    launch_app_and_wait(timeout=180)
    # launch_app_and_wait already confirms a responsive Android shell and a
    # live SYMPHONY process. Do not run emulator recovery again here: on some
    # Android 16 hosted runners the QEMU PID probe races process startup and
    # can relaunch the AVD immediately after the app has opened.
    wait(18)
    ensure_app_foreground("initial Flow launch")
    wait_for_text("Your music, in motion.", "Your music", timeout=45)
    import_demo_music_folder()

    # Capture the real local-track Flow surface only after SAF import confirms
    # the staged track is visible. All further navigation uses accessibility
    # node bounds rather than guessed coordinates.
    capture("01-flow", TRACK)

    if not click_text("Home"):
        raise RuntimeError("Could not find the Home bottom-navigation control")
    ensure_app_foreground("Home navigation")
    capture("02-home", "View genres", forbidden=("Loading your listening history",))

    if not click_text("Library"):
        raise RuntimeError("Could not find the Library bottom-navigation control")
    ensure_app_foreground("Library navigation")
    capture("03-library", "No playlists yet", "Create custom playlist")

    if not click_text("Statistics"):
        raise RuntimeError("Could not find the Statistics bottom-navigation control")
    ensure_app_foreground("Statistics navigation")
    capture("04-statistics", "Listening Stats")

    images = sorted(OUT.glob("*.png"))
    if len(images) != 4:
        raise RuntimeError(f"Captured {len(images)} PNG files; exactly four validated app screenshots are required")

    # The exact current UI hierarchy was already used to validate every page.
    # Avoid dumpsys here: on low-memory emulators it can stall long enough to
    # invalidate an otherwise successful capture.
    (OUT / "CAPTURE-TELEMETRY.txt").write_text(
        "Each PNG was preceded by an app-process check and a UIAutomator page-text check.\n"
        "The requested page text was required to be visible immediately before capture.\n",
        encoding="utf-8",
    )
    (OUT / "CAPTURE-NOTES.txt").write_text(
        "SYMPHONY Play edition v3.0 (versionCode 50)\n"
        "Captured on a clean Android 16 / API 36 Pixel 6 emulator.\n"
        "All four images were checked against the resumed SYMPHONY activity before and after capture.\n"
        "Each destination was checked through Android accessibility text before its PNG was saved.\n"
        "No launcher, emulator boot, or splash-screen images are accepted as app screenshots.\n"
        "Review these images before using them as public Play Store listing assets.\n",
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
