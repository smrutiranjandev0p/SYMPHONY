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

## Beta deployment

The service is deployed on Render in Singapore on the Free plan:

- Base URL: https://symphony-jam-pyqf.onrender.com
- Health: https://symphony-jam-pyqf.onrender.com/health
- Room directory: https://symphony-jam-pyqf.onrender.com/rooms
- WebSocket: wss://symphony-jam-pyqf.onrender.com/ws
- Render dashboard: https://dashboard.render.com/web/srv-dcalfgavcj2c73abmke0

The deployment build completed and Render confirmed the Go server process started. The GitHub Actions workflow also runs a live HTTP and two-client WebSocket smoke test against this beta URL after each feature-branch push.

Render's Free service can spin down after inactivity and can restart at any time. A restart disconnects participants and clears the in-memory room state. Free usage has monthly runtime limits, so this is a beta/test deployment path, not a guarantee of always-on production hosting.

A Railway configuration is also included for self-hosting or a future alternative deployment.

## Operational limitations and rollout gate

Room state is in-memory: permanent station definitions are recreated after restart, but active participants, chat, queue, and playback state are not persisted. Current throttles are per WebSocket connection; they do not replace edge-level per-IP limits or abuse monitoring.

The Android app's production defaults remain `wss://jam.clashgram.org/ws` and `https://jam.clashgram.org`. Do not replace those defaults until the live smoke test is green and two-device Android acceptance tests pass. Before public rollout, add persistent room state, per-IP/edge protection, monitoring, and a documented retention policy.
