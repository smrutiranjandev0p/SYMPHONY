package jam

import (
	"crypto/rand"
	"errors"
	"fmt"
	"sort"
	"strings"
	"sync"
	"time"
)

const (
	maxChatMessages = 50
	maxChatLength   = 800
	maxQueueTracks  = 5
	roomCodeChars   = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
)

type Hub struct {
	mu    sync.RWMutex
	rooms map[string]*Room
}

type Room struct {
	mu           sync.Mutex
	Code         string
	Name         string
	Permanent    bool
	Mode         string
	HostID       string
	CoHostID     string
	Participants map[string]*Client
	JoinedAt     map[string]time.Time
	Playback     PlaybackState
	ChatHistory  []ChatMessage
	Cooldowns    map[string]time.Time
	Radio        bool
	StationAuto  bool
}

type Client struct {
	conn   websocketConn
	hub    *Hub
	send   chan []byte
	mu     sync.Mutex
	room   *Room
	userID string
	name   string
	closed bool
	rateMu sync.Mutex
	rates  map[string]rateWindow
}

// websocketConn is the small subset used by Client; it keeps the hub easy to test.
type websocketConn interface {
	WriteMessage(messageType int, data []byte) error
	ReadMessage() (messageType int, data []byte, err error)
	SetReadLimit(limit int64)
	SetReadDeadline(t time.Time) error
	SetPongHandler(h func(string) error)
	SetWriteDeadline(t time.Time) error
	Close() error
}

func NewHub() *Hub {
	h := &Hub{rooms: make(map[string]*Room)}
	h.rooms["INDIA"] = newRoom("INDIA", "India", true, "collaborative")
	h.rooms["WORLD"] = newRoom("WORLD", "International", true, "collaborative")
	return h
}

func newRoom(code, name string, permanent bool, mode string) *Room {
	return &Room{
		Code: code, Name: name, Permanent: permanent, Mode: normalizeRoomMode(mode),
		Participants: make(map[string]*Client), JoinedAt: make(map[string]time.Time),
		Playback: PlaybackState{Queue: []Track{}}, ChatHistory: []ChatMessage{}, Cooldowns: make(map[string]time.Time),
		Radio: permanent, StationAuto: true,
	}
}

func (h *Hub) createRoom(c *Client, req createRoomRequest) (*Room, error) {
	name := normalizeName(req.Name)
	h.mu.Lock()
	defer h.mu.Unlock()
	code, err := h.newCodeLocked()
	if err != nil {
		return nil, err
	}
	if len(h.rooms) >= 1002 { // Includes the two permanent rooms.
		return nil, errors.New("the Jam service is at its room limit; try again later")
	}
	room := newRoom(code, "", false, req.RoomMode)
	room.Participants[c.userID] = c
	room.JoinedAt[c.userID] = time.Now()
	room.HostID = c.userID
	c.name = name
	c.room = room
	h.rooms[code] = room
	return room, nil
}

func (h *Hub) newCodeLocked() (string, error) {
	for attempt := 0; attempt < 20; attempt++ {
		buf := make([]byte, 6)
		if _, err := rand.Read(buf); err != nil {
			return "", err
		}
		var b strings.Builder
		for _, value := range buf {
			b.WriteByte(roomCodeChars[int(value)%len(roomCodeChars)])
		}
		code := b.String()
		if _, exists := h.rooms[code]; !exists {
			return code, nil
		}
	}
	return "", errors.New("could not allocate a room code")
}

func (h *Hub) room(code string) *Room {
	h.mu.RLock()
	defer h.mu.RUnlock()
	return h.rooms[cleanRoomCode(code)]
}

func (h *Hub) join(c *Client, req joinRoomRequest) (*Room, error) {
	code := cleanRoomCode(req.RoomCode)
	if len(code) < 3 || len(code) > 12 {
		return nil, errors.New("Enter a valid room code")
	}
	if c.room != nil {
		h.leave(c)
	}
	room := h.room(code)
	if room == nil {
		return nil, errors.New("That Jam room does not exist or has ended")
	}
	c.name = normalizeName(req.Name)
	c.room = room

	room.mu.Lock()
	if len(room.Participants) >= 100 {
		room.mu.Unlock()
		c.room = nil
		return nil, errors.New("This Jam room has reached its listener limit")
	}
	room.Participants[c.userID] = c
	room.JoinedAt[c.userID] = time.Now()
	if room.HostID == "" {
		room.HostID = c.userID
	}
	participants := room.participantsLocked()
	state := room.syncStateLocked(c)
	room.mu.Unlock()

	c.sendEnvelope("sync_state", state)
	for _, participant := range participants {
		if participant.UserID == c.userID {
			continue
		}
		if other := room.client(participant.UserID); other != nil {
			other.sendEnvelope("user_joined", participant)
		}
	}
	return room, nil
}

func (r *Room) client(userID string) *Client {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.Participants[userID]
}

func (r *Room) participantsLocked() []Participant {
	ids := make([]string, 0, len(r.Participants))
	for id := range r.Participants {
		ids = append(ids, id)
	}
	sort.Slice(ids, func(i, j int) bool { return r.JoinedAt[ids[i]].Before(r.JoinedAt[ids[j]]) })
	out := make([]Participant, 0, len(ids))
	for _, id := range ids {
		c := r.Participants[id]
		out = append(out, Participant{
			UserID: id, Name: c.name, IsHost: id == r.HostID || id == r.CoHostID,
			IsCoHost: id == r.CoHostID, JoinedAt: r.JoinedAt[id].UnixMilli(),
		})
	}
	return out
}

func (r *Room) syncStateLocked(c *Client) map[string]any {
	return map[string]any{
		"room_code": r.Code, "user_id": c.userID, "name": c.name,
		"is_host": c.userID == r.HostID || c.userID == r.CoHostID,
		"host_id": r.HostID, "cohost_id": r.CoHostID,
		"permanent": r.Permanent, "room_name": r.Name, "radio": r.Radio, "station_auto": r.StationAuto,
		"room_mode": r.Mode, "playback": r.Playback,
		"participants": r.participantsLocked(), "chat_history": append([]ChatMessage(nil), r.ChatHistory...),
	}
}

func (h *Hub) leave(c *Client) {
	if c == nil || c.room == nil {
		return
	}
	room := c.room
	room.mu.Lock()
	if room.Participants[c.userID] == nil {
		room.mu.Unlock()
		c.room = nil
		return
	}
	wasMainHost := c.userID == room.HostID
	wasAnyHost := room.isHostLocked(c.userID)
	wasCoHost := c.userID == room.CoHostID
	wasStationAdmin := room.Permanent && wasMainHost && !room.StationAuto
	name := c.name
	delete(room.Participants, c.userID)
	delete(room.JoinedAt, c.userID)
	c.room = nil
	if c.userID == room.CoHostID {
		room.CoHostID = ""
	}
	if wasMainHost {
		if room.CoHostID != "" && room.Participants[room.CoHostID] != nil {
			room.HostID = room.CoHostID
			room.CoHostID = ""
		} else {
			room.HostID = earliestParticipantLocked(room)
		}
		if room.Permanent {
			room.StationAuto = true
		}
	}
	participants := room.participantsLocked()
	total := len(participants)
	host := room.Participants[room.HostID]
	hostID := room.HostID
	coHostID := room.CoHostID
	stationAuto := room.StationAuto
	if total == 0 && room.Permanent {
		room.HostID = ""
		room.CoHostID = ""
		room.StationAuto = true
		stationAuto = true
	}
	if total == 0 && !room.Permanent {
		h.mu.Lock()
		delete(h.rooms, room.Code)
		h.mu.Unlock()
	}
	room.mu.Unlock()

	left := map[string]any{"user_id": c.userID, "name": name, "is_host": wasAnyHost, "total_users": total}
	broadcastRoom(room, "user_left", left)
	if wasMainHost && hostID != "" {
		newHostName := ""
		if host != nil {
			newHostName = host.name
		}
		broadcastRoom(room, "host_changed", map[string]any{
			"new_host_id": hostID, "new_host_name": newHostName,
			"user_id": hostID, "name": newHostName, "host_id": hostID, "cohost_id": coHostID,
		})
		broadcastRoom(room, "cohost_changed", map[string]any{"host_id": hostID, "cohost_id": coHostID})
	} else if wasCoHost {
		broadcastRoom(room, "cohost_changed", map[string]any{"host_id": hostID, "cohost_id": coHostID})
	}
	if wasStationAdmin {
		adminID, adminName := "", ""
		if !stationAuto && host != nil {
			adminID, adminName = hostID, host.name
		}
		broadcastRoom(room, "station_mode", map[string]any{"auto": stationAuto, "admin_id": adminID, "admin_name": adminName})
	}
}

func earliestParticipantLocked(room *Room) string {
	var id string
	var joined time.Time
	for userID, at := range room.JoinedAt {
		if id == "" || at.Before(joined) {
			id, joined = userID, at
		}
	}
	return id
}

func broadcastRoom(room *Room, kind string, payload any) {
	room.mu.Lock()
	clients := make([]*Client, 0, len(room.Participants))
	for _, c := range room.Participants {
		clients = append(clients, c)
	}
	room.mu.Unlock()
	for _, c := range clients {
		c.sendEnvelope(kind, payload)
	}
}

func (h *Hub) roomsSnapshot() []map[string]any {
	h.mu.RLock()
	rooms := make([]*Room, 0, len(h.rooms))
	for _, room := range h.rooms {
		rooms = append(rooms, room)
	}
	h.mu.RUnlock()
	out := make([]map[string]any, 0, len(rooms))
	for _, room := range rooms {
		room.mu.Lock()
		out = append(out, map[string]any{"code": room.Code, "name": room.Name, "participants": len(room.Participants)})
		room.mu.Unlock()
	}
	sort.Slice(out, func(i, j int) bool { return fmt.Sprint(out[i]["code"]) < fmt.Sprint(out[j]["code"]) })
	return out
}

func (r *Room) isHostLocked(userID string) bool {
	return userID != "" && (userID == r.HostID || userID == r.CoHostID)
}
