# SYMPHONY Jam Server

An independently authored, self-hostable listening-room service for the SYMPHONY Android app. It implements the SYMPHONY Jam WebSocket contract and does not depend on the third-party LastWave Jam server.

## Scope in v0.1.1

- WebSocket rooms with short invitation codes
- Permanent INDIA and WORLD radio rooms with station-mode state
- Collaborative and host-only playback permissions
- Playback broadcasts with server timestamps and revision counters
- In-room chat with a 50-message history and reply snapshots
- Shared queue publication (up to five tracks)
- Host/co-host changes, station admin handoff, and host migration on disconnect
- Per-connection request throttles, listener/room caps, and track metadata validation
- SYMPHONY-branded invite page with `symphony://jam` deep links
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

## No-cost beta deployment

The repository includes a Render Blueprint at the repository root. Connect the repo to Render and create a Blueprint from `render.yaml`. It provisions a Free Docker web service, configures `/health` as the health check, and listens on Render's port 10000.

Render's Free service can spin down after inactivity and can restart at any time. WebSocket message traffic from active rooms prevents idle spin-down, but a restart disconnects participants and clears the in-memory room state. Free usage has monthly runtime limits, so this is a beta/test deployment path, not a guarantee of always-on production hosting.

A Railway configuration is also included. Railway's Free plan has a small monthly resource allowance and services sleep when idle.

## Deployment status

The service is published on an isolated feature branch and is not deployed yet. Room state is in-memory: permanent station definitions are recreated after restart, but active participants, chat, queue, and playback state are not persisted. Current throttles are per WebSocket connection; they do not replace edge-level per-IP limits or abuse monitoring.

Do not change the Android production endpoint until an HTTPS/WSS host is live, health checks pass, and two-device Android acceptance tests pass. Before public rollout, add persistent room state, per-IP/edge protection, monitoring, and a documented retention policy.
