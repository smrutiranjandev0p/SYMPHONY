package jam

import (
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"strings"
	"time"
)

const (
	writeWait  = 8 * time.Second
	pongWait   = 60 * time.Second
	pingPeriod = 25 * time.Second
	maxMessage = 16 * 1024
)

func newClient(conn websocketConn, hub *Hub) *Client {
	return &Client{conn: conn, send: make(chan []byte, 128), userID: randomID(), hub: hub}
}

func randomID() string {
	b := make([]byte, 12)
	if _, err := rand.Read(b); err != nil {
		return time.Now().UTC().Format("150405.000000000")
	}
	return hex.EncodeToString(b)
}

func (c *Client) sendEnvelope(kind string, payload any) {
	data, err := json.Marshal(envelope{Type: kind, Payload: mustJSON(payload)})
	if err != nil {
		return
	}
	c.mu.Lock()
	if c.closed {
		c.mu.Unlock()
		return
	}
	select {
	case c.send <- data:
	default:
		c.closed = true
		close(c.send)
		c.mu.Unlock()
		_ = c.conn.Close()
		return
	}
	c.mu.Unlock()
}

func mustJSON(value any) json.RawMessage {
	b, _ := json.Marshal(value)
	return b
}

type rateWindow struct {
	Started time.Time
	Count   int
}

func (c *Client) allowRate(key string, limit int, window time.Duration) (bool, time.Duration) {
	c.rateMu.Lock()
	defer c.rateMu.Unlock()
	if c.rates == nil {
		c.rates = make(map[string]rateWindow)
	}
	now := time.Now()
	entry := c.rates[key]
	if entry.Started.IsZero() || now.Sub(entry.Started) >= window {
		c.rates[key] = rateWindow{Started: now, Count: 1}
		return true, 0
	}
	if entry.Count >= limit {
		return false, window - now.Sub(entry.Started)
	}
	entry.Count++
	c.rates[key] = entry
	return true, 0
}

func (c *Client) enforceMessageRate(kind string) bool {
	var key string
	var limit int
	var window time.Duration
	switch kind {
	case "create_room":
		key, limit, window = "room_create", 4, time.Minute
	case "join_room":
		key, limit, window = "room_join", 8, time.Minute
	case "send_chat":
		key, limit, window = "chat", 8, 10*time.Second
	case "playback_action":
		key, limit, window = "playback", 60, 10*time.Second
	case "queue_update":
		key, limit, window = "queue", 5, 10*time.Second
	case "change_room_mode", "grant_host", "revoke_host", "transfer_host":
		key, limit, window = "room_control", 10, time.Minute
	case "ping":
		key, limit, window = "ping", 5, time.Minute
	default:
		return true
	}
	allowed, retry := c.allowRate(key, limit, window)
	if !allowed {
		retryMS := retry.Milliseconds()
		c.sendEnvelope("error", map[string]any{
			"code": "message_rate_limited", "message": "Please slow down and try again",
			"retry_after_ms": retryMS, "retry_at_ms": time.Now().Add(retry).UnixMilli(),
		})
	}
	return allowed
}

func (c *Client) writePump() {
	ticker := time.NewTicker(pingPeriod)
	defer func() {
		ticker.Stop()
		_ = c.conn.Close()
	}()
	for {
		select {
		case message, ok := <-c.send:
			_ = c.conn.SetWriteDeadline(time.Now().Add(writeWait))
			if !ok {
				_ = c.conn.WriteMessage(wsCloseMessage, []byte{})
				return
			}
			if err := c.conn.WriteMessage(wsTextMessage, message); err != nil {
				return
			}
		case <-ticker.C:
			_ = c.conn.SetWriteDeadline(time.Now().Add(writeWait))
			if err := c.conn.WriteMessage(wsPingMessage, nil); err != nil {
				return
			}
		}
	}
}

func (c *Client) readPump() {
	defer func() {
		c.hub.leave(c)
		c.mu.Lock()
		if !c.closed {
			c.closed = true
			close(c.send)
		}
		c.mu.Unlock()
		_ = c.conn.Close()
	}()
	c.conn.SetReadLimit(maxMessage)
	_ = c.conn.SetReadDeadline(time.Now().Add(pongWait))
	c.conn.SetPongHandler(func(string) error {
		return c.conn.SetReadDeadline(time.Now().Add(pongWait))
	})
	for {
		messageType, message, err := c.conn.ReadMessage()
		if err != nil {
			return
		}
		if messageType != wsTextMessage {
			c.sendError("invalid_message", "Only text JSON messages are supported")
			return
		}
		c.handleMessage(message)
	}
}

func (c *Client) handleMessage(data []byte) {
	var msg envelope
	if err := json.Unmarshal(data, &msg); err != nil {
		c.sendError("invalid_message", "Message must be valid JSON")
		return
	}
	if !c.enforceMessageRate(msg.Type) {
		return
	}
	switch msg.Type {
	case "create_room":
		var req createRoomRequest
		if err := decodePayload(msg.Payload, &req); err != nil {
			c.sendError("invalid_payload", "Invalid room request")
			return
		}
		if c.room != nil {
			c.hub.leave(c)
		}
		room, err := c.hub.createRoom(c, req)
		if err != nil {
			c.sendError("room_creation_failed", err.Error())
			return
		}
		c.sendEnvelope("room_created", map[string]any{
			"room_code": room.Code, "user_id": c.userID, "name": c.name,
			"is_host": true, "room_mode": room.Mode,
		})
	case "join_room":
		var req joinRoomRequest
		if err := decodePayload(msg.Payload, &req); err != nil {
			c.sendError("invalid_payload", "Invalid room request")
			return
		}
		if _, err := c.hub.join(c, req); err != nil {
			c.sendError("room_not_found", err.Error())
		}
	case "leave_room":
		c.hub.leave(c)
	case "send_chat":
		var req chatRequest
		if err := decodePayload(msg.Payload, &req); err != nil {
			c.sendError("invalid_payload", "Invalid chat message")
			return
		}
		c.sendChat(req)
	case "playback_action":
		var req playbackRequest
		if err := decodePayload(msg.Payload, &req); err != nil {
			c.sendError("invalid_payload", "Invalid playback action")
			return
		}
		c.playbackAction(req)
	case "change_room_mode":
		var req roomModeRequest
		if err := decodePayload(msg.Payload, &req); err != nil {
			c.sendError("invalid_payload", "Invalid room mode")
			return
		}
		c.changeRoomMode(req)
	case "grant_host", "revoke_host", "transfer_host":
		var req hostRequest
		if err := decodePayload(msg.Payload, &req); err != nil {
			c.sendError("invalid_payload", "Invalid host request")
			return
		}
		c.changeHost(msg.Type, req.UserID)
	case "queue_update":
		var req queueRequest
		if err := decodePayload(msg.Payload, &req); err != nil {
			c.sendError("invalid_payload", "Invalid queue")
			return
		}
		c.updateQueue(req)
	case "station_mode":
		c.sendError("unsupported_message", "Station mode is controlled by the station host")
	case "ping":
		c.sendEnvelope("pong", map[string]any{"client_time_ms": 0, "server_time_ms": time.Now().UnixMilli()})
	default:
		c.sendError("unknown_message", "Unsupported message type")
	}
}

func (c *Client) sendError(code, message string) {
	c.sendEnvelope("error", map[string]any{"code": code, "message": message})
}

func (c *Client) sendChat(req chatRequest) {
	room := c.room
	if room == nil {
		c.sendError("not_in_room", "Join a room before sending chat")
		return
	}
	text := strings.TrimSpace(req.Text)
	if text == "" {
		return
	}
	if len([]rune(text)) > maxChatLength {
		c.sendError("message_too_long", "Chat messages must be 800 characters or fewer")
		return
	}
	message := ChatMessage{ID: randomID(), UserID: c.userID, UserName: c.name, Text: text, Timestamp: time.Now().UnixMilli()}
	room.mu.Lock()
	message.IsHost = room.isHostLocked(c.userID)
	if req.ReplyToID != nil {
		for _, previous := range room.ChatHistory {
			if previous.ID == *req.ReplyToID {
				message.ReplyTo = &ChatReply{ID: previous.ID, UserID: previous.UserID, UserName: previous.UserName, Text: previous.Text}
				break
			}
		}
	}
	room.ChatHistory = append(room.ChatHistory, message)
	if len(room.ChatHistory) > maxChatMessages {
		room.ChatHistory = append([]ChatMessage(nil), room.ChatHistory[len(room.ChatHistory)-maxChatMessages:]...)
	}
	room.mu.Unlock()
	broadcastRoom(room, "chat_message", message)
}

func (c *Client) playbackAction(req playbackRequest) {
	room := c.room
	if room == nil {
		c.sendError("not_in_room", "Join a room before controlling playback")
		return
	}
	switch req.Action {
	case "play", "pause", "seek", "change_track", "skip_next", "queue_add":
	default:
		c.sendError("invalid_action", "Unsupported playback action")
		return
	}
	room.mu.Lock()
	if room.Mode == "host_only" && !room.isHostLocked(c.userID) {
		room.mu.Unlock()
		c.sendError("host_only", "Only the host can control playback in this room")
		return
	}
	now := time.Now()
	if room.Permanent && cooldownAction(req.Action) {
		if retryAt := room.Cooldowns[c.userID]; retryAt.After(now) {
			retryAtMS := retryAt.UnixMilli()
			retryAfterMS := retryAt.Sub(now).Milliseconds()
			room.mu.Unlock()
			c.sendEnvelope("cooldown", map[string]any{"retry_at_ms": retryAtMS, "window_ms": 60_000})
			c.sendEnvelope("error", map[string]any{"code": "rate_limited", "message": "Please wait before changing the public room again", "retry_after_ms": retryAfterMS, "retry_at_ms": retryAtMS})
			return
		}
		room.Cooldowns[c.userID] = now.Add(time.Minute)
	}
	if req.PositionMS < 0 {
		req.PositionMS = 0
	}
	if req.PositionMS > 24*60*60*1000 {
		req.PositionMS = 24 * 60 * 60 * 1000
	}
	nowMS := now.UnixMilli()
	room.Playback.PositionMS = req.PositionMS
	room.Playback.ServerTimeMS = nowMS
	room.Playback.Revision++
	payload := map[string]any{
		"action": req.Action, "from_user_id": c.userID,
		"position_ms": req.PositionMS, "server_time_ms": nowMS,
		"is_playing": room.Playback.IsPlaying, "revision": room.Playback.Revision,
	}
	switch req.Action {
	case "play":
		room.Playback.IsPlaying = true
		payload["is_playing"] = true
	case "pause":
		room.Playback.IsPlaying = false
		payload["is_playing"] = false
	case "change_track":
		if !validTrack(req.Track) {
			room.mu.Unlock()
			c.sendError("invalid_track", "Track details are incomplete or contain invalid fields")
			return
		}
		room.Playback.CurrentTrack = req.Track
		room.Playback.IsPlaying = req.IsPlaying
		payload["track"] = req.Track
		payload["is_playing"] = req.IsPlaying
	case "queue_add":
		if !validTrack(req.Track) {
			room.mu.Unlock()
			c.sendError("invalid_track", "Track details are incomplete or contain invalid fields")
			return
		}
		if len(room.Playback.Queue) < maxQueueTracks {
			room.Playback.Queue = append(room.Playback.Queue, *req.Track)
		}
		queuePayload := map[string]any{"queue": room.Playback.Queue, "host_id": room.HostID}
		room.mu.Unlock()
		broadcastRoom(room, "queue_updated", queuePayload)
		return
	}
	room.mu.Unlock()
	broadcastRoom(room, "sync_playback", payload)
}

func cooldownAction(action string) bool {
	switch action {
	case "pause", "skip_next":
		return true
	default:
		return false
	}
}

func (c *Client) changeRoomMode(req roomModeRequest) {
	room := c.room
	if room == nil {
		c.sendError("not_in_room", "Join a room first")
		return
	}
	room.mu.Lock()
	if !room.isHostLocked(c.userID) {
		room.mu.Unlock()
		c.sendError("host_only", "Only a host can change the room mode")
		return
	}
	room.Mode = normalizeRoomMode(req.RoomMode)
	mode := room.Mode
	room.mu.Unlock()
	broadcastRoom(room, "room_mode_changed", map[string]any{"room_mode": mode, "changed_by": c.userID})
}

func (c *Client) changeHost(kind, targetID string) {
	room := c.room
	if room == nil {
		c.sendError("not_in_room", "Join a room first")
		return
	}
	room.mu.Lock()
	if c.userID != room.HostID {
		room.mu.Unlock()
		c.sendError("host_only", "Only the main host can change room hosts")
		return
	}
	if kind == "grant_host" {
		if room.Participants[targetID] == nil || targetID == room.HostID {
			room.mu.Unlock()
			c.sendError("invalid_user", "Choose another participant in this room")
			return
		}
		room.CoHostID = targetID
	} else if kind == "revoke_host" {
		if targetID == room.HostID {
			room.mu.Unlock()
			c.sendError("invalid_user", "The main host cannot be revoked")
			return
		}
		if room.CoHostID == targetID {
			room.CoHostID = ""
		}
	} else {
		if room.Participants[targetID] == nil || targetID == room.HostID {
			room.mu.Unlock()
			c.sendError("invalid_user", "Choose another participant in this room")
			return
		}
		room.HostID = targetID
		if room.CoHostID == targetID {
			room.CoHostID = ""
		}
		if room.Permanent {
			room.StationAuto = false
		}
	}
	hostID, coHostID := room.HostID, room.CoHostID
	hostName := room.Participants[hostID].name
	stationMode := map[string]any{"auto": room.StationAuto, "admin_id": "", "admin_name": ""}
	if room.Permanent && !room.StationAuto {
		stationMode["admin_id"] = hostID
		stationMode["admin_name"] = hostName
	}
	room.mu.Unlock()
	broadcastRoom(room, "host_changed", map[string]any{
		"new_host_id": hostID, "new_host_name": hostName,
		"user_id": hostID, "name": hostName, "host_id": hostID, "cohost_id": coHostID,
	})
	broadcastRoom(room, "cohost_changed", map[string]any{"host_id": hostID, "cohost_id": coHostID})
	if room.Permanent && kind == "transfer_host" {
		broadcastRoom(room, "station_mode", stationMode)
	}
}

func (c *Client) updateQueue(req queueRequest) {
	room := c.room
	if room == nil {
		c.sendError("not_in_room", "Join a room first")
		return
	}
	room.mu.Lock()
	if c.userID != room.HostID {
		room.mu.Unlock()
		c.sendError("host_only", "Only the main host can publish the shared queue")
		return
	}
	if len(req.Queue) > maxQueueTracks {
		req.Queue = req.Queue[:maxQueueTracks]
	}
	for _, track := range req.Queue {
		if !validTrack(&track) {
			room.mu.Unlock()
			c.sendError("invalid_track", "Shared queue contains an invalid track")
			return
		}
	}
	room.Playback.Queue = append([]Track(nil), req.Queue...)
	payload := map[string]any{"queue": room.Playback.Queue, "host_id": room.HostID}
	room.mu.Unlock()
	broadcastRoom(room, "queue_updated", payload)
}
