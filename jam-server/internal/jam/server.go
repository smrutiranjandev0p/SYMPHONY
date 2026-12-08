package jam

import (
	"embed"
	"encoding/json"
	"html/template"
	"net/http"
	"net/url"
	"strings"
	"time"
)

//go:embed web/index.html
var inviteFiles embed.FS

type Config struct {
	PublicBaseURL  string
	AllowedOrigins []string
}

type Server struct {
	hub      *Hub
	config   Config
	upgrader websocketUpgrader
	invite   *template.Template
}

func NewServer(hub *Hub, config Config) *Server {
	if hub == nil {
		hub = NewHub()
	}
	page, _ := inviteFiles.ReadFile("web/index.html")
	return &Server{
		hub:      hub,
		config:   config,
		upgrader: websocketUpgrader{CheckOrigin: func(r *http.Request) bool { return originAllowed(r, config.AllowedOrigins) }},
		invite:   template.Must(template.New("invite").Parse(string(page))),
	}
}

func originAllowed(r *http.Request, allowed []string) bool {
	origin := strings.TrimSpace(r.Header.Get("Origin"))
	if origin == "" { // Native SYMPHONY clients do not send a browser Origin header.
		return true
	}
	u, err := url.Parse(origin)
	if err != nil {
		return false
	}
	if strings.EqualFold(u.Host, r.Host) {
		return true
	}
	for _, candidate := range allowed {
		if strings.EqualFold(strings.TrimSpace(candidate), origin) {
			return true
		}
	}
	return false
}

func (s *Server) Handler() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /health", s.health)
	mux.HandleFunc("GET /rooms", s.rooms)
	mux.HandleFunc("GET /ws", s.websocket)
	mux.HandleFunc("GET /", s.invitePage)
	return securityHeaders(mux)
}

func securityHeaders(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("X-Content-Type-Options", "nosniff")
		w.Header().Set("Referrer-Policy", "strict-origin-when-cross-origin")
		w.Header().Set("X-Frame-Options", "DENY")
		w.Header().Set("Permissions-Policy", "camera=(), microphone=(), geolocation=()")
		next.ServeHTTP(w, r)
	})
}

func (s *Server) health(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{
		"service": "symphony-jam", "status": "healthy", "version": "0.1.1",
		"timestamp": time.Now().UTC().Format(time.RFC3339),
	})
}

func (s *Server) rooms(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Cache-Control", "public, max-age=5")
	w.Header().Set("Access-Control-Allow-Origin", "*") // This endpoint exposes room names and counts only.
	writeJSON(w, http.StatusOK, map[string]any{"rooms": s.hub.roomsSnapshot()})
}

func (s *Server) websocket(w http.ResponseWriter, r *http.Request) {
	conn, err := s.upgrader.Upgrade(w, r)
	if err != nil {
		return
	}
	client := newClient(conn, s.hub)
	go client.writePump()
	client.readPump()
}

func (s *Server) invitePage(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodGet {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	code := cleanRoomCode(r.URL.Query().Get("code"))
	if len(code) < 3 {
		code = ""
	}
	title := "SYMPHONY Jam — Listen Together"
	description := "Create a room, invite friends, and listen together in SYMPHONY."
	if code != "" {
		title = "Join room " + code + " on SYMPHONY Jam"
		description = "Join SYMPHONY Jam room " + code + " and listen together in real time."
	}
	baseURL := strings.TrimRight(strings.TrimSpace(s.config.PublicBaseURL), "/")
	if baseURL == "" {
		scheme := "http"
		if r.TLS != nil || strings.EqualFold(r.Header.Get("X-Forwarded-Proto"), "https") {
			scheme = "https"
		}
		baseURL = scheme + "://" + r.Host
	}
	canonicalURL := baseURL + "/"
	if code != "" {
		canonicalURL += "?code=" + url.QueryEscape(code)
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Cache-Control", "no-cache")
	_ = s.invite.Execute(w, map[string]string{"Title": title, "Description": description, "Code": code, "CanonicalURL": canonicalURL})
}

func writeJSON(w http.ResponseWriter, status int, value any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(value)
}
