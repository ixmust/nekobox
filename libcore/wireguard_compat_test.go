package libcore

import (
	"testing"
)

func TestAndroidWireGuardProfile(t *testing.T) {
	const config = `{"outbounds":[{"type":"wireguard","tag":"proxy","server":"127.0.0.1","server_port":51820,"local_address":["10.0.0.2/32"],"private_key":"AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=","peer_public_key":"AgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgI=","reserved":"AQID","mtu":1408,"domain_strategy":"prefer_ipv4"},{"type":"direct","tag":"direct"}]}`
	inst, err := NewSingBoxInstance(config, nil)
	if err != nil {
		t.Fatal(err)
	}
	defer inst.Close()
	if err = inst.Start(); err != nil {
		t.Fatal(err)
	}
	if def := inst.Outbound().Default(); def.Tag() != "proxy" || def.Type() != "wireguard" {
		t.Fatalf("unexpected default %s %s", def.Tag(), def.Type())
	}
}
