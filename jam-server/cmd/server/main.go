package main

import (
	"log/slog"
	"net/http"
	"os"
	"strings"
	"time"

	"github.com/smrutiranjandev0p/symphony-jam/internal/jam"
)

func main() {
	port := strings.TrimSpace(os.Getenv("PORT"))
	if port == "" {
		port = "8080"
	}

	hub := jam.NewHub()
	server := jam.NewServer(hub, jam.Config{
		PublicBaseURL:  strings.TrimSpace(os.Getenv("PUBLIC_BASE_URL")),
		AllowedOrigins: splitCSV(os.Getenv("JAM_ALLOWED_ORIGINS")),
	})

	httpServer := &http.Server{
		Addr:              ":" + port,
		Handler:           server.Handler(),
		ReadHeaderTimeout: 5 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	slog.Info("SYMPHONY Jam server starting", "port", port)
	if err := httpServer.ListenAndServe(); err != nil && err != http.ErrServerClosed {
		slog.Error("server stopped", "error", err)
		os.Exit(1)
	}
}

func splitCSV(raw string) []string {
	var values []string
	for _, part := range strings.Split(raw, ",") {
		if value := strings.TrimSpace(part); value != "" {
			values = append(values, value)
		}
	}
	return values
}
