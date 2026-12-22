package jam

import (
	"bufio"
	"crypto/sha1"
	"encoding/base64"
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"strings"
	"sync"
	"time"
)

const (
	wsTextMessage   = 1
	wsBinaryMessage = 2
	wsCloseMessage  = 8
	wsPingMessage   = 9
	wsPongMessage   = 10
	websocketGUID   = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
)

var errWebSocketClosed = errors.New("websocket connection closed")

type websocketUpgrader struct {
	CheckOrigin func(*http.Request) bool
}

type wsConn struct {
	conn       net.Conn
	reader     *bufio.Reader
	writer     *bufio.Writer
	writeMu    sync.Mutex
	readLimit  int64
	pongHandle func(string) error
}

func (u websocketUpgrader) Upgrade(w http.ResponseWriter, r *http.Request) (*wsConn, error) {
	if !strings.EqualFold(r.Header.Get("Upgrade"), "websocket") || !headerHasToken(r.Header, "Connection", "upgrade") {
		http.Error(w, "websocket upgrade required", http.StatusBadRequest)
		return nil, errors.New("not a websocket upgrade")
	}
	if r.Header.Get("Sec-WebSocket-Version") != "13" {
		w.Header().Set("Sec-WebSocket-Version", "13")
		http.Error(w, "unsupported websocket version", http.StatusBadRequest)
		return nil, errors.New("unsupported websocket version")
	}
	key := strings.TrimSpace(r.Header.Get("Sec-WebSocket-Key"))
	decoded, err := base64.StdEncoding.DecodeString(key)
	if err != nil || len(decoded) != 16 {
		http.Error(w, "invalid websocket key", http.StatusBadRequest)
		return nil, errors.New("invalid websocket key")
	}
	if u.CheckOrigin != nil && !u.CheckOrigin(r) {
		http.Error(w, "origin not allowed", http.StatusForbidden)
		return nil, errors.New("websocket origin rejected")
	}
	hijacker, ok := w.(http.Hijacker)
	if !ok {
		http.Error(w, "websocket upgrade unavailable", http.StatusInternalServerError)
		return nil, errors.New("response writer cannot hijack connection")
	}
	conn, rw, err := hijacker.Hijack()
	if err != nil {
		return nil, err
	}
	hash := sha1.Sum([]byte(key + websocketGUID))
	accept := base64.StdEncoding.EncodeToString(hash[:])
	if _, err = rw.WriteString("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n"); err != nil {
		_ = conn.Close()
		return nil, err
	}
	if err = rw.Flush(); err != nil {
		_ = conn.Close()
		return nil, err
	}
	return &wsConn{conn: conn, reader: rw.Reader, writer: rw.Writer, readLimit: 1 << 20}, nil
}

func headerHasToken(header http.Header, key, token string) bool {
	for _, value := range header.Values(key) {
		for _, part := range strings.Split(value, ",") {
			if strings.EqualFold(strings.TrimSpace(part), token) {
				return true
			}
		}
	}
	return false
}

func (c *wsConn) SetReadLimit(limit int64)                  { c.readLimit = limit }
func (c *wsConn) SetReadDeadline(deadline time.Time) error  { return c.conn.SetReadDeadline(deadline) }
func (c *wsConn) SetWriteDeadline(deadline time.Time) error { return c.conn.SetWriteDeadline(deadline) }
func (c *wsConn) SetPongHandler(handler func(string) error) { c.pongHandle = handler }
func (c *wsConn) Close() error                              { return c.conn.Close() }

func (c *wsConn) ReadMessage() (int, []byte, error) {
	var messageType byte
	var message []byte
	fragmented := false
	for {
		fin, opcode, payload, err := c.readFrame()
		if err != nil {
			return 0, nil, err
		}
		switch opcode {
		case wsPingMessage:
			if err := c.WriteMessage(wsPongMessage, payload); err != nil {
				return 0, nil, err
			}
			continue
		case wsPongMessage:
			if c.pongHandle != nil {
				if err := c.pongHandle(string(payload)); err != nil {
					return 0, nil, err
				}
			}
			continue
		case wsCloseMessage:
			_ = c.WriteMessage(wsCloseMessage, payload)
			return 0, nil, errWebSocketClosed
		case wsTextMessage, wsBinaryMessage:
			if fragmented {
				return 0, nil, errors.New("nested websocket fragments")
			}
			messageType = opcode
			message = append(message, payload...)
			fragmented = !fin
			if fin {
				return int(messageType), message, nil
			}
		case 0:
			if !fragmented {
				return 0, nil, errors.New("unexpected websocket continuation")
			}
			message = append(message, payload...)
			if int64(len(message)) > c.readLimit {
				return 0, nil, errors.New("websocket message too large")
			}
			if fin {
				return int(messageType), message, nil
			}
		default:
			return 0, nil, fmt.Errorf("unsupported websocket opcode %d", opcode)
		}
		if int64(len(message)) > c.readLimit {
			return 0, nil, errors.New("websocket message too large")
		}
	}
}

func (c *wsConn) readFrame() (bool, byte, []byte, error) {
	var header [2]byte
	if _, err := io.ReadFull(c.reader, header[:]); err != nil {
		return false, 0, nil, err
	}
	fin := header[0]&0x80 != 0
	if header[0]&0x70 != 0 {
		return false, 0, nil, errors.New("websocket extensions are not negotiated")
	}
	opcode := header[0] & 0x0f
	masked := header[1]&0x80 != 0
	if !masked {
		return false, 0, nil, errors.New("client websocket frame must be masked")
	}
	length := uint64(header[1] & 0x7f)
	if length == 126 {
		var ext [2]byte
		if _, err := io.ReadFull(c.reader, ext[:]); err != nil {
			return false, 0, nil, err
		}
		length = uint64(binary.BigEndian.Uint16(ext[:]))
	} else if length == 127 {
		var ext [8]byte
		if _, err := io.ReadFull(c.reader, ext[:]); err != nil {
			return false, 0, nil, err
		}
		length = binary.BigEndian.Uint64(ext[:])
		if length>>63 != 0 {
			return false, 0, nil, errors.New("invalid websocket frame length")
		}
	}
	if length > uint64(c.readLimit) {
		return false, 0, nil, errors.New("websocket frame too large")
	}
	if opcode >= 8 && (!fin || length > 125) {
		return false, 0, nil, errors.New("invalid websocket control frame")
	}
	var mask [4]byte
	if _, err := io.ReadFull(c.reader, mask[:]); err != nil {
		return false, 0, nil, err
	}
	payload := make([]byte, int(length))
	if _, err := io.ReadFull(c.reader, payload); err != nil {
		return false, 0, nil, err
	}
	for i := range payload {
		payload[i] ^= mask[i&3]
	}
	return fin, opcode, payload, nil
}

func (c *wsConn) WriteMessage(messageType int, data []byte) error {
	if messageType != wsTextMessage && messageType != wsBinaryMessage && messageType != wsCloseMessage && messageType != wsPingMessage && messageType != wsPongMessage {
		return errors.New("invalid websocket message type")
	}
	if messageType >= 8 && len(data) > 125 {
		return errors.New("websocket control frame too large")
	}
	c.writeMu.Lock()
	defer c.writeMu.Unlock()
	var header [10]byte
	header[0] = 0x80 | byte(messageType)
	length := len(data)
	headerSize := 2
	switch {
	case length < 126:
		header[1] = byte(length)
	case length <= 65535:
		header[1] = 126
		binary.BigEndian.PutUint16(header[2:4], uint16(length))
		headerSize = 4
	default:
		header[1] = 127
		binary.BigEndian.PutUint64(header[2:10], uint64(length))
		headerSize = 10
	}
	if _, err := c.writer.Write(header[:headerSize]); err != nil {
		return err
	}
	if _, err := c.writer.Write(data); err != nil {
		return err
	}
	return c.writer.Flush()
}
