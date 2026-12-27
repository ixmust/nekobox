package libcore

import (
	"bufio"
	"fmt"
	"io"
	"net"
	"strings"
	"testing"

	"github.com/sagernet/sing-box/protocol/cns"
)

func TestLibcoreNativeOutboundsParityAndCNSE2E(t *testing.T) {
	// Start a mock CNS TCP echo server
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	defer ln.Close()
	cnsPort := ln.Addr().(*net.TCPAddr).Port

	go func() {
		for {
			conn, err := ln.Accept()
			if err != nil {
				return
			}
			go func(c net.Conn) {
				defer c.Close()
				r := bufio.NewReader(c)
				var req strings.Builder
				for {
					line, err := r.ReadString('\n')
					if err != nil {
						return
					}
					req.WriteString(line)
					if line == "\r\n" {
						break
					}
				}
				_, _ = c.Write([]byte("HTTP/1.1 200 Connection established\r\nConnection: keep-alive\r\n\r\n"))
				cnsConn := cns.NewCnsConn(c, "secret-pass")
				_, _ = io.Copy(cnsConn, cnsConn)
			}(conn)
		}
	}()

	// Verify CNS + Snell + HTTP(del_host) + VLESS(PQ encryption) + ECH(query_server_name) + Mux(Brutal) all decode & start cleanly
	cfg := fmt.Sprintf(`{
  "log": {"level": "error"},
  "outbounds": [
    {
      "type": "cns",
      "tag": "proxy",
      "server": "127.0.0.1",
      "server_port": %d,
      "key": "Meng",
      "password": "secret-pass",
      "flag": "httpUDP",
      "udp": true,
      "headers": {"Host": "camouflage.example"}
    },
    {
      "type": "snell",
      "tag": "snell-v4",
      "server": "127.0.0.1",
      "server_port": 443,
      "version": 4,
      "psk": "test-psk",
      "obfs_mode": "http",
      "obfs_host": "example.com"
    },
    {
      "type": "http",
      "tag": "http-delhost",
      "server": "127.0.0.1",
      "server_port": 8080,
      "path": "/tunnel",
      "del_host": true,
      "headers": {"X-Test": "1"}
    },
    {
      "type": "vless",
      "tag": "vless-pq",
      "server": "127.0.0.1",
      "server_port": 443,
      "uuid": "00000000-0000-0000-0000-000000000001",
      "tls": {
        "enabled": true,
        "server_name": "example.com",
        "ech": {
          "enabled": true,
          "query_server_name": "dns.example.com"
        }
      },
      "multiplex": {
        "enabled": true,
        "protocol": "h2mux",
        "max_connections": 4,
        "min_streams": 2,
        "brutal": {
          "enabled": true,
          "up_mbps": 50,
          "down_mbps": 100
        }
      }
    },
    {"type": "direct", "tag": "direct"}
  ]
}`, cnsPort)

	inst, err := NewSingBoxInstance(cfg, nil)
	if err != nil {
		t.Fatalf("NewSingBoxInstance failed: %v", err)
	}
	defer inst.Close()
	if err := inst.Start(); err != nil {
		t.Fatalf("BoxInstance.Start failed: %v", err)
	}

	// Dial through the native sing-box CNS outbound!
	proxyOb, ok := inst.Outbound().Outbound("proxy")
	if !ok {
		t.Fatal("missing proxy outbound")
	}
	conn, err := proxyOb.DialContext(t.Context(), "tcp", parseSocksaddrForTest("example.com:80"))
	if err != nil {
		t.Fatalf("CNS DialContext failed: %v", err)
	}
	defer conn.Close()

	msg := "hello native sing-box cns!"
	if _, err := conn.Write([]byte(msg)); err != nil {
		t.Fatal(err)
	}
	buf := make([]byte, len(msg))
	if _, err := io.ReadFull(conn, buf); err != nil {
		t.Fatal(err)
	}
	if string(buf) != msg {
		t.Fatalf("echo = %q, want %q", buf, msg)
	}
}
