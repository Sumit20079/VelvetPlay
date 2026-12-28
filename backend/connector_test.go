package main

import (
	"context"
	"encoding/json"
	"io"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/gorilla/websocket"
	"github.com/modelcontextprotocol/go-sdk/mcp"

	"github.com/KabirSinghBhatia/BitChord/backend/config"
)

const testKey = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff"

func connectorServer(t *testing.T) *httptest.Server {
	t.Helper()
	mux := http.NewServeMux()
	mux.HandleFunc("GET /ws/phone", handlePhone)
	mux.HandleFunc("/c/{address}/mcp", handleConnector(newConnector()))
	ts := httptest.NewServer(corsMiddleware(mux))
	t.Cleanup(ts.Close)
	return ts
}

func dialPhone(ts *httptest.Server, key string) (*websocket.Conn, *http.Response, error) {
	return websocket.DefaultDialer.Dial("ws"+strings.TrimPrefix(ts.URL, "http")+"/ws/phone", http.Header{"Authorization": {"Bearer " + key}})
}

// openPhone answers every question with the tool's name and what it was given.
func openPhone(t *testing.T, ts *httptest.Server, key string) *websocket.Conn {
	t.Helper()
	conn, _, err := dialPhone(ts, key)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { conn.Close() })
	go func() {
		for {
			var q struct {
				ID   int64           `json:"id"`
				Tool string          `json:"tool"`
				Args json.RawMessage `json:"args"`
			}
			if conn.ReadJSON(&q) != nil {
				return
			}
			switch q.Tool {
			case "control":
				_ = conn.WriteJSON(map[string]any{"id": q.ID, "error": "Nothing is playing."})
			case "library": // never answered
			default:
				_ = conn.WriteJSON(map[string]any{"id": q.ID, "text": q.Tool + " " + string(q.Args)})
			}
		}
	}()
	for i := 0; phones.find(addressOf(key)) == nil; i++ {
		if i > 100 {
			t.Fatal("phone never arrived")
		}
		time.Sleep(10 * time.Millisecond)
	}
	return conn
}

func text(r *mcp.CallToolResult) string { return r.Content[0].(*mcp.TextContent).Text }

func TestConnectorAsksThePhone(t *testing.T) {
	ts := connectorServer(t)
	conn := openPhone(t, ts, testKey)
	ctx := context.Background()
	client := mcp.NewClient(&mcp.Implementation{Name: "test"}, nil)
	s, err := client.Connect(ctx, &mcp.StreamableClientTransport{Endpoint: ts.URL + "/c/" + addressOf(testKey) + "/mcp", DisableStandaloneSSE: true}, nil)
	if err != nil {
		t.Fatal(err)
	}
	defer s.Close()
	list, err := s.ListTools(ctx, nil)
	if err != nil || len(list.Tools) != len(connectorTools) {
		t.Fatalf("tools: %v %v", list, err)
	}
	for _, tool := range list.Tools {
		if tool.Annotations == nil || tool.Annotations.DestructiveHint == nil {
			t.Errorf("%s says nothing about what it may do", tool.Name)
		}
	}
	got, err := s.CallTool(ctx, &mcp.CallToolParams{Name: "search", Arguments: map[string]any{"query": "rain"}})
	if err != nil || got.IsError || text(got) != `search {"query":"rain"}` {
		t.Fatalf("search: %+v %v", got, err)
	}
	got, err = s.CallTool(ctx, &mcp.CallToolParams{Name: "control", Arguments: map[string]any{"action": "next"}})
	if err != nil || !got.IsError || text(got) != "Nothing is playing." {
		t.Fatalf("a refusal should be passed on: %+v %v", got, err)
	}
	was := config.ConnectorAnswerMs
	config.ConnectorAnswerMs = 80
	got, err = s.CallTool(ctx, &mcp.CallToolParams{Name: "library", Arguments: map[string]any{"what": "liked"}})
	config.ConnectorAnswerMs = was
	if err != nil || !got.IsError || !strings.Contains(text(got), "didn't answer") {
		t.Fatalf("silence: %+v %v", got, err)
	}
	conn.Close()
	for i := 0; phones.find(addressOf(testKey)) != nil && i < 100; i++ {
		time.Sleep(10 * time.Millisecond)
	}
	got, err = s.CallTool(ctx, &mcp.CallToolParams{Name: "now_playing"})
	if err != nil || !got.IsError || text(got) != phoneAsleep {
		t.Fatalf("a closed app: %+v %v", got, err)
	}
}

// The form before July 2026, which starts with a greeting. What Claude sends today may be either.
func TestConnectorOldForm(t *testing.T) {
	ts := connectorServer(t)
	openPhone(t, ts, testKey)
	post := func(body string) (int, string) {
		req, _ := http.NewRequest("POST", ts.URL+"/c/"+addressOf(testKey)+"/mcp", strings.NewReader(body))
		req.Header.Set("Content-Type", "application/json")
		req.Header.Set("Accept", "application/json, text/event-stream")
		// Not to be believed: only the path says which phone.
		req.Header.Set(phoneHeader, addressOf("somebody else"))
		res, err := http.DefaultClient.Do(req)
		if err != nil {
			t.Fatal(err)
		}
		defer res.Body.Close()
		b, _ := io.ReadAll(res.Body)
		return res.StatusCode, string(b)
	}
	for _, version := range []string{"2025-03-26", "2025-06-18", "2025-11-25"} {
		code, body := post(`{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"` + version + `","capabilities":{},"clientInfo":{"name":"x","version":"1"}}}`)
		if code != 200 || !strings.Contains(body, version) {
			t.Fatalf("greeting %s: %d %s", version, code, body)
		}
	}
	if code, body := post(`{"jsonrpc":"2.0","method":"notifications/initialized"}`); code != 202 {
		t.Fatalf("notice: %d %s", code, body)
	}
	code, body := post(`{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"play","arguments":{"ids":["a"]}}}`)
	if code != 200 || !strings.Contains(body, `play {\"ids\":[\"a\"]}`) {
		t.Fatalf("play: %d %s", code, body)
	}
}

func TestConnectorKeepsPhonesApart(t *testing.T) {
	ts := connectorServer(t)
	if _, res, err := dialPhone(ts, "short"); err == nil || res.StatusCode != http.StatusUnauthorized {
		t.Fatal("a made-up key was let in")
	}
	// The address in the link is not a key: whoever has it can't take the phone's place.
	if _, res, err := dialPhone(ts, addressOf(testKey)); err == nil || res.StatusCode != http.StatusUnauthorized {
		t.Fatal("the link was taken for the key")
	}
	res, err := http.Post(ts.URL+"/c/nonsense/mcp", "application/json", strings.NewReader("{}"))
	if err != nil || res.StatusCode != http.StatusNotFound {
		t.Fatalf("a bad address: %v %v", res, err)
	}
	first := openPhone(t, ts, testKey)
	second, _, err := dialPhone(ts, testKey)
	if err != nil {
		t.Fatal(err)
	}
	defer second.Close()
	_ = first.SetReadDeadline(time.Now().Add(2 * time.Second))
	// The first is closed; its own reader notices, and the address still answers to the second.
	time.Sleep(100 * time.Millisecond)
	if phones.find(addressOf(testKey)) == nil {
		t.Fatal("the newer socket was dropped with the older")
	}
	was := config.ConnectorMaxPhones
	config.ConnectorMaxPhones = 1
	defer func() { config.ConnectorMaxPhones = was }()
	other, _, err := dialPhone(ts, strings.Repeat("ab", 32))
	if err != nil {
		t.Fatal(err)
	}
	defer other.Close()
	if _, _, err := other.ReadMessage(); !websocket.IsCloseError(err, websocket.CloseTryAgainLater) {
		t.Fatalf("a full book: %v", err)
	}
}

// The same as addressIsTheServers in the app's ConnectorTest.
func TestConnectorAddress(t *testing.T) {
	if got := addressOf(testKey); got != "3b252c37c0c6df2491fa3415c19775da" {
		t.Fatal(got)
	}
}
