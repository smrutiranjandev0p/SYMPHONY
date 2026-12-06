package jam

import (
	"bufio"
	"encoding/base64"
	"encoding/binary"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

func TestHealthAndInvite(t *testing.T) {
	s := NewServer(NewHub(), Config{})
	mux := s.Handler()

	health := httptest.NewRecorder()
	mux.ServeHTTP(health, httptest.NewRequest("GET", "/health", nil))
	if health.Code != 200 || !strings.Contains(health.Body.String(), `"service":"symphony-jam"`) {
		t.Fatalf("unexpected health response: %d %s", health.Code, health.Body.String())
	}

	invite := httptest.NewRecorder()
	mux.ServeHTTP(invite, httptest.NewRequest("GET", "/?code=abc123", nil))
	for _, want := range []string{"Join room ABC123 on SYMPHONY Jam", "symphony://jam?code="} {
		if !strings.Contains(invite.Body.String(), want) {
			t.Fatalf("invite page missing %q", want)
		}
	}
}

func TestRoomsEndpointIncludesPermanentRooms(t *testing.T) {
	s := NewServer(NewHub(), Config{})
	rec := httptest.NewRecorder()
	s.Handler().ServeHTTP(rec, httptest.NewRequest("GET", "/rooms", nil))
	if rec.Code != 200 {
		t.Fatalf("expected 200, got %d", rec.Code)
	}
	var body struct {
		Rooms []RoomInfo `json:"rooms"`
	}
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	seen := map[string]bool{}
	for _, room := range body.Rooms {
		seen[room.Code] = true
	}
	if !seen["INDIA"] || !seen["WORLD"] {
		t.Fatalf("permanent rooms missing: %+v", body.Rooms)
	}
}

type RoomInfo struct {
	Code string `json:"code"`
}

func TestHostOnlyPermissionsAndChatReply(t *testing.T) {
	h := NewHub()
	host := &Client{send: make(chan []byte, 16), userID: "host", name: "Host", hub: h}
	room, err := h.createRoom(host, createRoomRequest{Name: "Host", RoomMode: "host_only"})
	if err != nil {
		t.Fatal(err)
	}
	guest := &Client{send: make(chan []byte, 16), userID: "guest", name: "Guest", hub: h}
	if _, err := h.join(guest, joinRoomRequest{RoomCode: room.Code, Name: "Guest"}); err != nil {
		t.Fatal(err)
	}
	// Drain the join acknowledgement and the host-side presence event.
	<-guest.send
	<-host.send

	guest.playbackAction(playbackRequest{Action: "pause", PositionMS: 123})
	var rejected envelope
	if err := json.Unmarshal(<-guest.send, &rejected); err != nil {
		t.Fatal(err)
	}
	if rejected.Type != "error" {
		t.Fatalf("expected permission error, got %q", rejected.Type)
	}

	host.sendChat(chatRequest{Text: "First message"})
	var message envelope
	for i := 0; i < 2; i++ {
		if err := json.Unmarshal(<-guest.send, &message); err != nil {
			t.Fatal(err)
		}
		if message.Type == "chat_message" {
			break
		}
	}
	var posted ChatMessage
	if err := json.Unmarshal(message.Payload, &posted); err != nil {
		t.Fatal(err)
	}
	replyID := posted.ID
	// Discard the first chat broadcast addressed to the host.
	<-host.send
	guest.sendChat(chatRequest{Text: "Reply", ReplyToID: &replyID})
	var replyEnvelope envelope
	if err := json.Unmarshal(<-host.send, &replyEnvelope); err != nil {
		t.Fatal(err)
	}
	if replyEnvelope.Type != "chat_message" {
		t.Fatalf("expected chat message, got %s", replyEnvelope.Type)
	}
	var reply ChatMessage
	if err := json.Unmarshal(replyEnvelope.Payload, &reply); err != nil {
		t.Fatal(err)
	}
	if reply.ReplyTo == nil || reply.ReplyTo.ID != posted.ID {
		t.Fatalf("reply reference missing: %+v", reply.ReplyTo)
	}
}

func TestHostMigrationWhenHostLeaves(t *testing.T) {
	h := NewHub()
	first := &Client{send: make(chan []byte, 16), userID: "first", name: "First", hub: h}
	room, err := h.createRoom(first, createRoomRequest{Name: "First"})
	if err != nil {
		t.Fatal(err)
	}
	second := &Client{send: make(chan []byte, 16), userID: "second", name: "Second", hub: h}
	if _, err := h.join(second, joinRoomRequest{RoomCode: room.Code, Name: "Second"}); err != nil {
		t.Fatal(err)
	}
	h.leave(first)
	room.mu.Lock()
	defer room.mu.Unlock()
	if room.HostID != "second" {
		t.Fatalf("expected second participant to become host, got %s", room.HostID)
	}
}

func TestCleanRoomCode(t *testing.T) {
	if got := cleanRoomCode(" ab-c 12 "); got != "ABC12" {
		t.Fatalf("unexpected code: %q", got)
	}
}

func TestWebSocketHandshakeAndCreateRoomProtocol(t *testing.T) {
	server := httptest.NewServer(NewServer(NewHub(), Config{}).Handler())
	defer server.Close()

	address := strings.TrimPrefix(server.URL, "http://")
	conn, err := net.Dial("tcp", address)
	if err != nil {
		t.Fatal(err)
	}
	defer conn.Close()
	_ = conn.SetDeadline(time.Now().Add(3 * time.Second))

	key := base64.StdEncoding.EncodeToString([]byte("0123456789abcdef"))
	_, err = fmt.Fprintf(conn, "GET /ws HTTP/1.1\r\nHost: %s\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: %s\r\nSec-WebSocket-Version: 13\r\n\r\n", address, key)
	if err != nil {
		t.Fatal(err)
	}
	reader := bufio.NewReader(conn)
	status, err := reader.ReadString('\n')
	if err != nil {
		t.Fatal(err)
	}
	if !strings.Contains(status, "101 Switching Protocols") {
		t.Fatalf("unexpected websocket response: %s", status)
	}
	for {
		line, err := reader.ReadString('\n')
		if err != nil {
			t.Fatal(err)
		}
		if line == "\r\n" {
			break
		}
	}

	payload := []byte(`{"type":"create_room","payload":{"name":"Test Host","room_mode":"collaborative"}}`)
	mask := []byte{0x12, 0x34, 0x56, 0x78}
	frame := []byte{0x81}
	if len(payload) < 126 {
		frame = append(frame, byte(0x80|len(payload)))
	} else {
		frame = append(frame, 0x80|126, byte(len(payload)>>8), byte(len(payload)))
	}
	frame = append(frame, mask...)
	for i, b := range payload {
		frame = append(frame, b^mask[i&3])
	}
	if _, err := conn.Write(frame); err != nil {
		t.Fatal(err)
	}

	var header [2]byte
	if _, err := io.ReadFull(reader, header[:]); err != nil {
		t.Fatal(err)
	}
	if header[0]&0x0f != wsTextMessage {
		t.Fatalf("expected text frame, got opcode %d", header[0]&0x0f)
	}
	length := int(header[1] & 0x7f)
	if length == 126 {
		var ext [2]byte
		if _, err := io.ReadFull(reader, ext[:]); err != nil {
			t.Fatal(err)
		}
		length = int(binary.BigEndian.Uint16(ext[:]))
	}
	response := make([]byte, length)
	if _, err := io.ReadFull(reader, response); err != nil {
		t.Fatal(err)
	}
	var message envelope
	if err := json.Unmarshal(response, &message); err != nil {
		t.Fatal(err)
	}
	if message.Type != "room_created" {
		t.Fatalf("expected room_created, got %s: %s", message.Type, response)
	}
}

func TestPermanentRoomCooldownIsReturnedToClient(t *testing.T) {
	h := NewHub()
	client := &Client{send: make(chan []byte, 16), userID: "public-listener", name: "Listener", hub: h}
	if _, err := h.join(client, joinRoomRequest{RoomCode: "INDIA", Name: "Listener"}); err != nil {
		t.Fatal(err)
	}
	<-client.send // Initial sync_state.
	client.playbackAction(playbackRequest{Action: "pause", PositionMS: 100})
	var first envelope
	if err := json.Unmarshal(<-client.send, &first); err != nil {
		t.Fatal(err)
	}
	if first.Type != "sync_playback" {
		t.Fatalf("first pause should be accepted, got %s", first.Type)
	}

	client.playbackAction(playbackRequest{Action: "pause", PositionMS: 200})
	var cooldown envelope
	if err := json.Unmarshal(<-client.send, &cooldown); err != nil {
		t.Fatal(err)
	}
	if cooldown.Type != "cooldown" {
		t.Fatalf("expected cooldown notice, got %s", cooldown.Type)
	}
	var rejected envelope
	if err := json.Unmarshal(<-client.send, &rejected); err != nil {
		t.Fatal(err)
	}
	if rejected.Type != "error" || !strings.Contains(string(rejected.Payload), "rate_limited") {
		t.Fatalf("expected rate limited error, got %+v", rejected)
	}
}

func TestPermanentStationModeAndAdminHandoff(t *testing.T) {
 h := NewHub()
 room := h.room("INDIA")
 if room == nil || !room.Permanent || !room.Radio || !room.StationAuto { t.Fatalf("permanent station defaults are incorrect: %+v", room) }
 first := &Client{send: make(chan []byte, 32), userID: "listener-1", name: "First", hub: h}
 if _, err := h.join(first, joinRoomRequest{RoomCode: "INDIA", Name: "First"}); err != nil { t.Fatal(err) }
 var syncEnvelope envelope
 if err := json.Unmarshal(<-first.send, &syncEnvelope); err != nil { t.Fatal(err) }
 var initial map[string]any
 if err := json.Unmarshal(syncEnvelope.Payload, &initial); err != nil { t.Fatal(err) }
 if initial["radio"] != true || initial["station_auto"] != true { t.Fatalf("sync_state should mark public station as radio/auto: %+v", initial) }
 second := &Client{send: make(chan []byte, 32), userID: "listener-2", name: "Second", hub: h}
 if _, err := h.join(second, joinRoomRequest{RoomCode: "INDIA", Name: "Second"}); err != nil { t.Fatal(err) }
 <-second.send
 <-first.send
 first.changeHost("transfer_host", second.userID)
 var sawStationMode bool
 for i := 0; i < 3; i++ {
  var msg envelope
  if err := json.Unmarshal(<-first.send, &msg); err != nil { t.Fatal(err) }
  if msg.Type == "station_mode" {
   var mode map[string]any
   if err := json.Unmarshal(msg.Payload, &mode); err != nil { t.Fatal(err) }
   if mode["auto"] != false || mode["admin_id"] != second.userID || mode["admin_name"] != "Second" { t.Fatalf("unexpected station admin payload: %+v", mode) }
   sawStationMode = true
  }
 }
 if !sawStationMode { t.Fatal("station_mode notification was not broadcast") }
 room.mu.Lock()
 if room.HostID != second.userID || room.StationAuto { t.Fatalf("handoff did not set the station admin: host=%s auto=%t", room.HostID, room.StationAuto) }
 room.mu.Unlock()
 h.leave(second)
 room.mu.Lock()
 defer room.mu.Unlock()
 if room.HostID != first.userID || !room.StationAuto { t.Fatalf("station did not return to auto mode after admin left: host=%s auto=%t", room.HostID, room.StationAuto) }
}

func TestClientMessageRateLimit(t *testing.T) {
 client := &Client{send: make(chan []byte, 16), userID: "rate-test"}
 for i := 0; i < 8; i++ { if !client.enforceMessageRate("send_chat") { t.Fatalf("chat message %d unexpectedly rate limited", i+1) } }
 if client.enforceMessageRate("send_chat") { t.Fatal("ninth chat message should be rate limited in a 10-second window") }
 var msg envelope
 if err := json.Unmarshal(<-client.send, &msg); err != nil { t.Fatal(err) }
 if msg.Type != "error" || !strings.Contains(string(msg.Payload), "message_rate_limited") { t.Fatalf("expected rate limit error, got %+v", msg) }
}

func TestValidTrackRejectsUnsafeArtworkURL(t *testing.T) {
 track := &Track{ID: "track-1", Title: "Test", Artist: "Artist", ArtworkURL: "javascript:alert(1)"}
 if validTrack(track) { t.Fatal("javascript artwork URL should be rejected") }
 track.ArtworkURL = "https://example.com/artwork.jpg"
 if !validTrack(track) { t.Fatal("valid HTTPS artwork URL should be accepted") }
}
