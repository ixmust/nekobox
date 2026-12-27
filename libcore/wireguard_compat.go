package libcore

import (
	"context"
	"errors"
	"net/netip"
	"strconv"

	"github.com/sagernet/sing-box/adapter"
	"github.com/sagernet/sing-box/adapter/outbound"
	C "github.com/sagernet/sing-box/constant"
	"github.com/sagernet/sing-box/log"
	"github.com/sagernet/sing-box/option"
	"github.com/sagernet/sing/common/json/badoption"
)

// WireGuardFmt.kt emits a single peer in the pre-endpoint outbound format.
// Decode that shape only in the Android registry. Native endpoints stay intact.
type androidWireGuard struct {
	option.DialerOptions
	option.ServerOptions
	Address      badoption.Listable[netip.Prefix] `json:"local_address"`
	PrivateKey   string                           `json:"private_key"`
	PublicKey    string                           `json:"peer_public_key"`
	PreSharedKey string                           `json:"pre_shared_key,omitempty"`
	Reserved     []byte                           `json:"reserved,omitempty"`
	MTU          uint32                           `json:"mtu,omitempty"`
	Workers      int                              `json:"workers,omitempty"`
}

func registerAndroidWireGuard(r *outbound.Registry) {
	outbound.Register(r, C.TypeWireGuard, func(context.Context, adapter.Router, log.ContextLogger, string, androidWireGuard) (adapter.Outbound, error) {
		return nil, errors.New("unconverted Android WireGuard profile")
	})
}

func migrateAndroidWireGuard(o *option.Options) error {
	first := -1
	for i, out := range o.Outbounds {
		if _, ok := out.Options.(*androidWireGuard); ok {
			first = i
			break
		}
	}
	if first < 0 {
		return nil
	}
	// Preserve implicit numeric tags and the original first outbound when
	// removing an entry changes the order in which sing-box picks its default.
	kept := o.Outbounds[:0]
	for i, out := range o.Outbounds {
		if out.Tag == "" {
			out.Tag = strconv.Itoa(i)
		}
		wg, ok := out.Options.(*androidWireGuard)
		if !ok {
			kept = append(kept, out)
			continue
		}
		if wg.Server == "" || wg.ServerPort == 0 || len(wg.Address) == 0 || wg.PublicKey == "" {
			return errors.New("incomplete Android WireGuard profile")
		}
		if i == 0 {
			if o.Route == nil {
				o.Route = &option.RouteOptions{}
			}
			if o.Route.Final.Tag == "" {
				o.Route.Final.Tag = out.Tag
			}
		}
		ep := &option.WireGuardEndpointOptions{
			DialerOptions: wg.DialerOptions, Address: wg.Address, PrivateKey: wg.PrivateKey,
			MTU: wg.MTU, Workers: wg.Workers,
			Peers: []option.WireGuardPeer{{
				Address: wg.Server, Port: wg.ServerPort, PublicKey: wg.PublicKey,
				PreSharedKey: wg.PreSharedKey, Reserved: wg.Reserved,
			}},
		}
		o.Endpoints = append(o.Endpoints, option.Endpoint{Type: C.TypeWireGuard, Tag: out.Tag, Options: ep})
	}
	o.Outbounds = kept
	return nil
}
