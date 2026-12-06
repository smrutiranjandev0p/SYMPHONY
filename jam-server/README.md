# SYMPHONY Jam Server

An independently authored, self-hostable listening-room service for the SYMPHONY Android app. It implements the existing SYMPHONY Jam wire contract and does not depend on the third-party LastWave Jam server.

## Scope in v0.1.0

- WebSocket rooms with short invitation codes
- Permanent INDIA and WORLD rooms
- Collaborative and host-only playback permissions
- Playback state broadcasts with server timestamps and revision counters
- In-room chat with reply snapshots and a 50-message history
- Shared queue publication (up to five tracks)
- Host/co-host changes and host migration on disconnect
- SYMPHONY-branded invite page with symphony://jam deep links
- Health and room-count endpoints

## Local development

Requires Go 1.23 or newer.

    go test -race ./...
    go vet ./...
    go run ./cmd/server

The server listens on :8080 by default.

## Endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| GET | /health | Health response |
| GET | /rooms | Public room codes, names and participant counts |
| GET | /ws | WebSocket API |
| GET | /?code=ROOM | Invitation page and Android deep link |

## Configuration

- PORT (default 8080)
- PUBLIC_BASE_URL (canonical public invitation origin)
- JAM_ALLOWED_ORIGINS (comma-separated browser origins)

Native clients without an Origin header are allowed. Browser clients must be same-origin or listed in JAM_ALLOWED_ORIGINS.

## Deployment status

This code is published on an isolated feature branch for review. It is not deployed yet. Room state is currently in-memory and disappears when the process restarts. Before public launch, add persistent storage, per-IP rate limits, abuse controls, monitoring, TLS via the hosting proxy, and perform two-device acceptance tests.

Do not change the Android production endpoint until a public HTTPS/WSS host is live and acceptance tests pass.