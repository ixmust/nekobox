package libcore

import (
	"fmt"
	"net"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/sagernet/sing-box/nekoutils"
)

// Exercise the Android-specific registry, selector callback, URL probe and
// tracker. The test only connects to loopback and uses real protocol peers.
func TestAndroidProtocolUpgrade(t *testing.T) {
	target := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusNoContent)
	}))
	defer target.Close()
	tcp, err := net.Listen("tcp4", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	cnsPort := tcp.Addr().(*net.TCPAddr).Port
	tcp.Close()
	udp, err := net.ListenPacket("udp4", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	tsPort := udp.LocalAddr().(*net.UDPAddr).Port
	udp.Close()
	cfg := fmt.Sprintf(`{
      "inbounds":[
        {"type":"cns","tag":"ci","listen":"127.0.0.1","listen_port":%[1]d,"password":"local-test","udp":true},
        {"type":"tsubasa","tag":"ti","listen":"127.0.0.1","listen_port":%[2]d,"password":"local-test"}
      ],
      "outbounds":[
        {"type":"selector","tag":"proxy","outbounds":["direct","cn","ts"]},
        {"type":"direct","tag":"direct"},
        {"type":"cns","tag":"cn","server":"::1","fallback_ipv4":"127.0.0.1","server_port":%[1]d,"password":"local-test","udp":true},
        {"type":"tsubasa","tag":"ts","server":"127.0.0.1","server_port":%[2]d,"password":"local-test","calibrate":false,"pmtu":false}
      ],
      "route":{"rules":[{"inbound":["ci","ti"],"outbound":"direct"}],"final":"proxy"}
    }`, cnsPort, tsPort)
	old := nekoutils.Selector_OnProxySelected
	defer func() { nekoutils.Selector_OnProxySelected = old }()
	var event string
	nekoutils.Selector_OnProxySelected = func(sel, tag string) { event = sel + "/" + tag }
	inst, err := NewSingBoxInstance(cfg, nil)
	if err != nil {
		t.Fatal(err)
	}
	defer inst.Close()
	inst.SetV2rayStats("proxy")
	if err := inst.Start(); err != nil {
		t.Fatal(err)
	}
	if inst.SelectOutbound("missing") {
		t.Fatal("accepted unknown node")
	}
	for _, tag := range []string{"cn", "ts", "direct"} {
		if !inst.SelectOutbound(tag) || event != "proxy/"+tag {
			t.Fatalf("selector %s event %q", tag, event)
		}
		if _, err := UrlTest(inst, target.URL, 8000); err != nil {
			t.Fatalf("%s probe: %v", tag, err)
		}
		up, down := inst.QueryStats("proxy", "uplink"), inst.QueryStats("proxy", "downlink")
		if up <= 0 || down <= 0 {
			t.Fatalf("%s traffic up=%d down=%d", tag, up, down)
		}
		t.Logf("%s URL probe OK, up=%d down=%d", tag, up, down)
	}
	inst.Sleep()
	inst.Wake()
	inst.CloseIdleConnections()
}
