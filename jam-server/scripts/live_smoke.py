#!/usr/bin/env python3
"""Live HTTP + WebSocket acceptance smoke test for the SYMPHONY Jam beta.

Uses only Python's standard library so it runs on a clean GitHub Actions runner.
"""
from __future__ import annotations

import base64
import hashlib
import json
import os
import socket
import ssl
import struct
import time
import urllib.error
import urllib.parse
import urllib.request


BASE_URL = os.environ.get(
    "SYMPHONY_JAM_BASE_URL", "https://symphony-jam-pyqf.onrender.com"
).rstrip("/")
WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"


def http_get(path: str, timeout: int = 12) -> bytes:
    request = urllib.request.Request(
        BASE_URL + path, headers={"User-Agent": "SYMPHONY-Jam-Live-Smoke/1.0"}
    )
    with urllib.request.urlopen(request, timeout=timeout) as response:
        if response.status != 200:
            raise RuntimeError(f"GET {path}: HTTP {response.status}")
        return response.read()


def wait_for_health() -> None:
    deadline = time.monotonic() + 300
    last_error: Exception | None = None
    while time.monotonic() < deadline:
        try:
            health = json.loads(http_get("/health"))
            if health.get("service") == "symphony-jam" and health.get("status") == "healthy":
                if health.get("version") != "0.1.1":
                    raise RuntimeError(f"Unexpected Jam version: {health.get('version')!r}")
                print(f"HTTP health: PASS (version {health['version']})")
                return
            last_error = RuntimeError(f"Unexpected health response: {health!r}")
        except (OSError, urllib.error.URLError, TimeoutError, RuntimeError) as exc:
            last_error = exc
        time.sleep(5)
    raise RuntimeError(f"Jam health did not become ready within 5 minutes: {last_error}")


def recv_exact(sock: ssl.SSLSocket, size: int) -> bytes:
    chunks = bytearray()
    while len(chunks) < size:
        part = sock.recv(size - len(chunks))
        if not part:
            raise ConnectionError("WebSocket closed unexpectedly")
        chunks.extend(part)
    return bytes(chunks)


def send_frame(sock: ssl.SSLSocket, opcode: int, payload: bytes) -> None:
    mask = os.urandom(4)
    length = len(payload)
    header = bytearray([0x80 | opcode])
    if length < 126:
        header.append(0x80 | length)
    elif length <= 0xFFFF:
        header.append(0x80 | 126)
        header.extend(struct.pack("!H", length))
    else:
        header.append(0x80 | 127)
        header.extend(struct.pack("!Q", length))
    masked = bytes(value ^ mask[index % 4] for index, value in enumerate(payload))
    sock.sendall(bytes(header) + mask + masked)


def connect_websocket() -> ssl.SSLSocket:
    parsed = urllib.parse.urlparse(BASE_URL)
    if parsed.scheme != "https" or not parsed.hostname:
        raise RuntimeError("The live smoke test requires an https:// service URL")
    raw = socket.create_connection((parsed.hostname, parsed.port or 443), timeout=12)
    sock = ssl.create_default_context().wrap_socket(raw, server_hostname=parsed.hostname)
    key = base64.b64encode(os.urandom(16)).decode("ascii")
    request = (
        f"GET /ws HTTP/1.1\r\n"
        f"Host: {parsed.hostname}\r\n"
        "Upgrade: websocket\r\n"
        "Connection: Upgrade\r\n"
        f"Sec-WebSocket-Key: {key}\r\n"
        "Sec-WebSocket-Version: 13\r\n\r\n"
    )
    sock.sendall(request.encode("ascii"))
    response = bytearray()
    while not response.endswith(b"\r\n\r\n"):
        chunk = sock.recv(1)
        if not chunk or len(response) > 8192:
            sock.close()
            raise ConnectionError("Invalid WebSocket handshake response")
        response.extend(chunk)
    lines = response.decode("latin1").split("\r\n")
    if not lines[0].startswith("HTTP/1.1 101 "):
        sock.close()
        raise RuntimeError(f"WebSocket upgrade rejected: {lines[0]}")
    headers = {}
    for line in lines[1:]:
        if ":" in line:
            name, value = line.split(":", 1)
            headers[name.strip().lower()] = value.strip()
    expected = base64.b64encode(hashlib.sha1((key + WS_GUID).encode()).digest()).decode()
    if headers.get("sec-websocket-accept") != expected:
        sock.close()
        raise RuntimeError("WebSocket Sec-WebSocket-Accept validation failed")
    sock.settimeout(12)
    return sock


def receive_json(sock: ssl.SSLSocket) -> dict:
    fragments = bytearray()
    message_opcode = None
    while True:
        first, second = recv_exact(sock, 2)
        fin = bool(first & 0x80)
        opcode = first & 0x0F
        length = second & 0x7F
        if length == 126:
            length = struct.unpack("!H", recv_exact(sock, 2))[0]
        elif length == 127:
            length = struct.unpack("!Q", recv_exact(sock, 8))[0]
        if length > 1024 * 1024:
            raise RuntimeError("Server frame exceeds 1 MiB")
        mask = recv_exact(sock, 4) if second & 0x80 else None
        payload = recv_exact(sock, length) if length else b""
        if mask:
            payload = bytes(value ^ mask[index % 4] for index, value in enumerate(payload))
        if opcode == 0x9:  # Respond to server ping frames.
            send_frame(sock, 0xA, payload)
            continue
        if opcode == 0x8:
            raise ConnectionError("Server closed the WebSocket")
        if opcode in (0x1, 0x2):
            message_opcode = opcode
            fragments = bytearray(payload)
        elif opcode == 0x0 and message_opcode is not None:
            fragments.extend(payload)
        elif opcode == 0xA:
            continue
        else:
            raise RuntimeError(f"Unexpected WebSocket opcode: {opcode}")
        if fin:
            if message_opcode != 0x1:
                raise RuntimeError("Expected a text JSON WebSocket message")
            return json.loads(fragments.decode("utf-8"))


def send_json(sock: ssl.SSLSocket, message: dict) -> None:
    send_frame(sock, 0x1, json.dumps(message, separators=(",", ":")).encode("utf-8"))


def wait_for_type(sock: ssl.SSLSocket, expected: str) -> dict:
    deadline = time.monotonic() + 12
    while time.monotonic() < deadline:
        message = receive_json(sock)
        if message.get("type") == expected:
            return message
    raise TimeoutError(f"Timed out waiting for WebSocket message {expected!r}")


def main() -> None:
    wait_for_health()

    rooms = json.loads(http_get("/rooms"))
    room_codes = {room.get("code") for room in rooms.get("rooms", [])}
    if not {"INDIA", "WORLD"}.issubset(room_codes):
        raise RuntimeError(f"Permanent rooms missing from /rooms: {room_codes!r}")
    print("HTTP room directory: PASS (INDIA and WORLD)")

    invite = http_get("/?code=SMOKE12").decode("utf-8", "replace")
    if "<title>Join room SMOKE12 on SYMPHONY Jam</title>" not in invite or "open.href = 'symphony://jam?code=' + encodeURIComponent(code)" not in invite:
        raise RuntimeError("Invite page metadata title or dynamic SYMPHONY deep-link template is missing")
    print("HTTP invite page: PASS")

    host = guest = None
    try:
        host = connect_websocket()
        guest = connect_websocket()

        send_json(host, {"type": "create_room", "payload": {"name": "CI Host", "room_mode": "collaborative"}})
        created = wait_for_type(host, "room_created")
        code = created.get("payload", {}).get("room_code")
        if not code:
            raise RuntimeError(f"room_created did not contain room_code: {created!r}")

        send_json(guest, {"type": "join_room", "payload": {"room_code": code, "name": "CI Guest"}})
        wait_for_type(guest, "sync_state")
        wait_for_type(host, "user_joined")
        print("WebSocket create/join + participant sync: PASS")

        send_json(guest, {"type": "send_chat", "payload": {"text": "live-smoke-test"}})
        host_chat = wait_for_type(host, "chat_message")
        guest_chat = wait_for_type(guest, "chat_message")
        if host_chat.get("payload", {}).get("text") != "live-smoke-test":
            raise RuntimeError("Host did not receive the chat broadcast")
        if guest_chat.get("payload", {}).get("text") != "live-smoke-test":
            raise RuntimeError("Sender did not receive the chat broadcast")
        print("WebSocket two-client chat broadcast: PASS")

        send_json(host, {"type": "playback_action", "payload": {"action": "play", "position_ms": 0, "is_playing": True}})
        host_playback = wait_for_type(host, "sync_playback")
        guest_playback = wait_for_type(guest, "sync_playback")
        for event in (host_playback, guest_playback):
            payload = event.get("payload", {})
            if payload.get("action") != "play" or payload.get("is_playing") is not True:
                raise RuntimeError(f"Unexpected playback sync event: {event!r}")
        print("WebSocket two-client playback sync: PASS")
    finally:
        for sock in (guest, host):
            if sock is not None:
                try:
                    sock.close()
                except OSError:
                    pass

    print("SYMPHONY Jam live smoke test: ALL CHECKS PASSED")


if __name__ == "__main__":
    main()
