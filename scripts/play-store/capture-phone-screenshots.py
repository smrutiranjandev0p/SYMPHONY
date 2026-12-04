#!/usr/bin/env python3
"""Capture real SYMPHONY Play-variant phone screenshots on a clean emulator."""
from __future__ import annotations

import os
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
    """Detect the live emulator/QEMU process even when Android's wrapper exits."""
    def is_emulator_process(pid: str) -> bool:
        if not pid.isdigit():
            return False
        proc = Path(f"/proc/{pid}")
        try:
            stat = (proc / "stat").read_text(encoding="utf-8")
            # The state is the first field after the final ')' in comm.
            state = stat.rsplit(")", 1)[1].strip().split()[0]
            if state == "Z":
                return False
            cmdline = (proc / "cmdline").read_bytes().lower().replace(b"\x00", b" ")
        except (OSError, IndexError):
            return False
        # The emulator wrapper and qemu-system child can have different argv.
        # The screenshot runner starts only one AVD, so either process is a
        # sufficient signal that the VM must not be launched a second time.
        return b"qemu-system" in cmdline or b"/emulator" in cmdline or cmdline.startswith(b"emulator ")

    # First trust the exact PID launched by the workflow when it is still alive.
    launched_pid = os.environ.get("SYMPHONY_EMULATOR_PID", "")
    if is_emulator_process(launched_pid):
        return True

    # Android Emulator publishes a PID marker in this runtime directory. Its
    # PID points at QEMU even when the short-lived launcher has already exited.
    runtime_dir = Path(os.environ.get("XDG_RUNTIME_DIR", f"/run/user/{os.getuid()}"))
    running_dir = runtime_dir / "avd" / "running"
    try:
        for marker in running_dir.glob("pid_*.ini"):
            pid = marker.stem.removeprefix("pid_")
            if is_emulator_process(pid):
                return True
    except OSError:
        pass

    # Last resort for this dedicated single-emulator CI job: find any emulator
    # or QEMU process without requiring the AVD name to survive in argv.
    for cmdline_path in Path("/proc").glob("[0-9]*/cmdline"):
        pid = cmdline_path.parent.name
        if is_emulator_process(pid):
            return True
    return False


def _restart_emulator_after_exit() -> None:
    """One bounded recovery when the hosted runner unexpectedly loses the emulator process."""
    global _EMULATOR_RECOVERY_ATTEMPTED, _EMULATOR_RECOVERY_PROCESS
    if _EMULATOR_RECOVERY_ATTEMPTED:
        return
    _EMULATOR_RECOVERY_ATTEMPTED = True
    android_home = Path(os.environ.get("ANDROID_HOME", "/usr/local/lib/android/sdk"))
    emulator_bin = android_home / "emulator" / "emulator"
    if not emulator_bin.is_file():
        raise RuntimeError(f"Android emulator binary not found: {emulator_bin}")
    args = [
        str(emulator_bin), "-avd", AVD_NAME,
        "-no-window", "-no-audio", "-no-boot-anim",
        "-gpu", "swiftshader_indirect", "-accel", "on",
        "-no-snapshot", "-no-metrics",
        "-memory", "4096", "-cores", "4",
        "-camera-back", "none", "-camera-front", "none",
    ]
    log_path = Path("/tmp/symphony-emulator-recovery.log")
    log = log_path.open("ab")
    _EMULATOR_RECOVERY_PROCESS = subprocess.Popen(
        args, stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT,
        start_new_session=True,
    )
    os.environ["SYMPHONY_EMULATOR_PID"] = str(_EMULATOR_RECOVERY_PROCESS.pid)
    print(f"ADB recovery: relaunched exited emulator as PID {_EMULATOR_RECOVERY_PROCESS.pid}")


def ensure_device_online(timeout: int = 90) -> None:
    """Poll ADB properly and recover once if the emulator process itself exited."""
    global _EMULATOR_RECOVERY_ATTEMPTED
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
            # ADB can keep reporting "device" even after its shell transport
            # has closed. After repeated closed probes, restart the host ADB
            # server once while preserving the running QEMU process.
            try:
                boot = adb("shell", "getprop", "sys.boot_completed", check=False, timeout=25)
                if boot.returncode == 0 and (boot.stdout or "").strip() == "1":
                    writable = adb("shell", "test", "-w", "/data/local/tmp", check=False, timeout=20)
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
                and time.time() - started >= 10
                and not adb_server_restart_attempted
            ):
                adb("kill-server", check=False, timeout=8)
                adb("start-server", check=False, timeout=8)
                adb_server_restart_attempted = True
                offline_reconnect_attempted = True
                print("ADB recovery: restarted host ADB server after repeated closed shell probes")
            time.sleep(2)
            continue

        shell_probe_failures = 0

        # A single reconnect is safer than repeatedly resetting an offline
        # emulator transport on every polling iteration.
        if "offline" in last_state.casefold() and not offline_reconnect_attempted:
            adb("reconnect", "offline", check=False, timeout=8)
            offline_reconnect_attempted = True

        # If QEMU is still alive but the host ADB server has a stale transport,
        # restart the host server once. Do not restart the emulator itself.
        if (
            "offline" in last_state.casefold()
            and time.time() - started >= 25
            and not adb_server_restart_attempted
            and _emulator_pid_alive()
        ):
            adb("kill-server", check=False, timeout=8)
            adb("start-server", check=False, timeout=8)
            adb_server_restart_attempted = True
            offline_reconnect_attempted = True

        # Do not block on 'adb wait-for-device' here: that used to throw after
        # eight seconds and abort the recovery loop before its full timeout.
        if time.time() - started >= 12 and not _emulator_pid_alive() and not _EMULATOR_RECOVERY_ATTEMPTED:
            _restart_emulator_after_exit()
            adb("start-server", check=False, timeout=8)

        time.sleep(2)

    devices = adb("devices", "-l", check=False, timeout=8)
    raise RuntimeError(
        f"Android emulator did not return online within {timeout}s; last state={last_state!r}; "
        f"emulator_pid_alive={_emulator_pid_alive()}. "
        f"last shell readiness probe={last_probe_error!r}. "
        f"ADB devices: {(devices.stdout or devices.stderr).strip()}"
    )


def wait(seconds: float = 1.4) -> None:
    time.sleep(seconds)


def ui_tree() -> ET.Element:
    last_error = "no attempt"
    for attempt in range(1, 6):
        try:
            ensure_device_online(timeout=35)
            dump = adb(
                "shell", "uiautomator", "dump", "/sdcard/symphony-window.xml",
                check=False, timeout=25,
            )
            if dump.returncode != 0:
                last_error = (dump.stderr or dump.stdout or "uiautomator dump failed").strip()
                time.sleep(2)
                continue
            result = command(
                [ADB, "exec-out", "cat", "/sdcard/symphony-window.xml"],
                check=False, timeout=20,
            )
            if result.returncode != 0 or not result.stdout.strip():
                last_error = (result.stderr or "empty UI hierarchy").strip()
                time.sleep(2)
                continue
            return ET.fromstring(result.stdout)
        except (RuntimeError, ET.ParseError) as exc:
            last_error = str(exc)
            time.sleep(2)
    raise RuntimeError(f"Could not read UIAutomator hierarchy after 5 recovery attempts: {last_error}")


def click_text(*needles: str, timeout: int = 12) -> bool:
    wanted = [x.casefold() for x in needles]
    deadline = time.time() + timeout
    while time.time() < deadline:
        root = ui_tree()
        parents = {child: parent for parent in root.iter() for child in parent}
        for node in root.iter():
            label = " ".join((node.attrib.get("text", ""), node.attrib.get("content-desc", ""))).casefold()
            if not label or not any(x in label for x in wanted):
                continue
            target = node
            while target is not None and target.attrib.get("clickable") != "true":
                target = parents.get(target)
            if target is None:
                target = node
            bounds = target.attrib.get("bounds", "")
            if not bounds:
                continue
            try:
                left_top, right_bottom = bounds.strip("[]").split("][")
                x1, y1 = map(int, left_top.split(","))
                x2, y2 = map(int, right_bottom.split(","))
            except ValueError:
                continue
            adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
            wait()
            return True
        wait(0.7)
    return False


def capture(name: str) -> None:
    """Capture via a device-side PNG file; exec-out can stall on large emulator frames."""
    path = OUT / f"{name}.png"
    # /data/local/tmp is writable by the adb shell identity. Shared-storage
    # (/sdcard) writes intermittently returned EACCES/EPERM after emulator reboot.
    remote = f"/data/local/tmp/symphony-{name}.png"
    last_error = "no attempt"
    for attempt in range(1, 4):
        try:
            ensure_device_online(timeout=90)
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
            print(f"Captured {path} ({len(data)} bytes; attempt {attempt})")
            return
        except (RuntimeError, OSError) as exc:
            last_error = str(exc)
            time.sleep(2)
    raise RuntimeError(f"Screenshot {name} failed after 3 attempts: {last_error}")


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    ensure_device_online(timeout=120)

    # The synthetic track makes the Library and player screens meaningful.
    source = Path("/tmp/symphony-demo-track.mp3")
    if not source.is_file():
        raise RuntimeError("Synthetic demo track was not prepared by the workflow")
    adb("shell", "mkdir", "-p", "/sdcard/Music/SYMPHONY")
    command([ADB, "push", str(source), "/sdcard/Music/SYMPHONY/symphony-demo.mp3"])
    adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
        "-d", "file:///sdcard/Music/SYMPHONY/symphony-demo.mp3", check=False)
    adb("shell", "pm", "grant", PACKAGE, "android.permission.READ_MEDIA_AUDIO", check=False)
    adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS", check=False)

    adb("shell", "monkey", "-p", PACKAGE, "1")
    wait(18)
    ensure_device_online(timeout=60)

    # The screenshot surface is pinned to 1080x2160 in the workflow. Use
    # stable bottom-navigation coordinates instead of UIAutomator: Compose
    # accessibility-tree dumps were intermittently taking the emulator ADB
    # transport offline on this hosted Android 16 image.
    def tap_tab(name: str, x: int) -> None:
        ensure_device_online(timeout=25)
        result = adb("shell", "input", "tap", str(x), "1990", check=False, timeout=20)
        if result.returncode != 0:
            raise RuntimeError(f"Could not select {name} tab: {(result.stderr or result.stdout).strip()}")
        wait(4)

    # First-run guest flow is not shown in the Play variant on this clean
    # install; the app launches directly into its real native navigation.
    capture("01-flow")

    # Bottom-nav centers for a 1080px-wide device: Flow 192, Home 427,
    # Statistics 655, Library 887. Keep taps and screencaps lightweight.
    tap_tab("Home", 427)
    capture("02-home")

    tap_tab("Library", 887)
    # Allow LocalMusicHub/MediaStore to finish its first scan of the seeded MP3.
    wait(6)
    capture("03-library")

    tap_tab("Statistics", 655)
    capture("04-statistics")

    images = sorted(OUT.glob("*.png"))
    if len(images) < 4:
        raise RuntimeError(f"Only {len(images)} real screenshots were captured; need at least four")
    (OUT / "CAPTURE-NOTES.txt").write_text(
        "SYMPHONY Play edition v2.6.1 (versionCode 47)\n"
        "Captured on a clean Android 16 / API 36 Pixel 6 emulator.\n"
        "A synthetic local MP3 was seeded so the Library can scan local audio on first open.\n"
        "Screenshots are direct emulator captures of the actual app; no mock UI was composited.\n"
        "Navigation was driven through the app's visible bottom navigation controls.\n"
        "Review these images before using them as public Play Store listing assets.\n",
        encoding="utf-8",
    )
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:
        print(f"SCREENSHOT_CAPTURE_ERROR: {exc}", file=sys.stderr)
        sys.exit(1)
