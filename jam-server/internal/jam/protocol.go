package jam

import (
	"encoding/json"
	"net/url"
	"strings"
)

type envelope struct {
	Type    string          `json:"type"`
	Payload json.RawMessage `json:"payload,omitempty"`
}

type createRoomRequest struct {
	Name     string `json:"name"`
	RoomMode string `json:"room_mode"`
}

type joinRoomRequest struct {
	RoomCode string `json:"room_code"`
	Name     string `json:"name"`
}

type chatRequest struct {
	Text      string  `json:"text"`
	ReplyToID *string `json:"reply_to_id"`
}

type playbackRequest struct {
	Action       string  `json:"action"`
	Track        *Track  `json:"track"`
	PositionMS   int64   `json:"position_ms"`
	ClientTimeMS int64   `json:"client_time_ms"`
	IsPlaying    bool    `json:"is_playing"`
	Queue        []Track `json:"queue"`
}

type hostRequest struct {
	UserID string `json:"user_id"`
}

type roomModeRequest struct {
	RoomMode string `json:"room_mode"`
}

type queueRequest struct {
	Queue []Track `json:"queue"`
}

type Track struct {
	ID          string `json:"id"`
	Title       string `json:"title"`
	Artist      string `json:"artist"`
	Album       string `json:"album,omitempty"`
	ArtworkURL  string `json:"artwork_url,omitempty"`
	DurationMS  *int64 `json:"duration_ms,omitempty"`
	Source      string `json:"source,omitempty"`
	SuggestedBy string `json:"suggested_by,omitempty"`
}

type PlaybackState struct {
	CurrentTrack *Track  `json:"current_track"`
	PositionMS   int64   `json:"position_ms"`
	ServerTimeMS int64   `json:"server_time_ms"`
	IsPlaying    bool    `json:"is_playing"`
	Queue        []Track `json:"queue"`
	Revision     int64   `json:"revision"`
}

type Participant struct {
	UserID   string `json:"user_id"`
	Name     string `json:"name"`
	IsHost   bool   `json:"is_host"`
	IsCoHost bool   `json:"is_cohost"`
	JoinedAt int64  `json:"joined_at"`
}

type ChatReply struct {
	ID       string `json:"id"`
	UserID   string `json:"user_id"`
	UserName string `json:"user_name"`
	Text     string `json:"text"`
}

type ChatMessage struct {
	ID        string     `json:"id"`
	UserID    string     `json:"user_id"`
	UserName  string     `json:"user_name"`
	IsHost    bool       `json:"is_host"`
	Text      string     `json:"text"`
	Timestamp int64      `json:"timestamp"`
	ReplyTo   *ChatReply `json:"reply_to,omitempty"`
}

func decodePayload(raw json.RawMessage, dst any) error {
	if len(raw) == 0 || string(raw) == "null" {
		return nil
	}
	return json.Unmarshal(raw, dst)
}

func normalizeName(name string) string {
	name = strings.TrimSpace(name)
	if name == "" {
		name = "Listener"
	}
	runes := []rune(name)
	if len(runes) > 32 {
		name = string(runes[:32])
	}
	return name
}

func normalizeRoomMode(mode string) string {
	if mode == "host_only" {
		return mode
	}
	return "collaborative"
}

func cleanRoomCode(code string) string {
	code = strings.ToUpper(strings.TrimSpace(code))
	var out strings.Builder
	for _, r := range code {
		if (r >= 'A' && r <= 'Z') || (r >= '0' && r <= '9') {
			out.WriteRune(r)
		}
	}
	if out.Len() > 12 {
		return out.String()[:12]
	}
	return out.String()
}


func validTrack(track *Track) bool {
	if track == nil || strings.TrimSpace(track.ID) == "" || strings.TrimSpace(track.Title) == "" {
		return false
	}
	if len(track.ID) > 256 || len(track.Title) > 200 || len(track.Artist) > 200 || len(track.Album) > 200 || len(track.Source) > 64 || len(track.SuggestedBy) > 32 || len(track.ArtworkURL) > 2048 {
		return false
	}
	if track.DurationMS != nil && (*track.DurationMS < 0 || *track.DurationMS > 48*60*60*1000) {
		return false
	}
	if track.ArtworkURL != "" {
		u, err := url.ParseRequestURI(track.ArtworkURL)
		if err != nil || (u.Scheme != "https" && u.Scheme != "http") || u.Host == "" {
			return false
		}
	}
	return true
}
