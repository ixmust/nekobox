package libcore

import M "github.com/sagernet/sing/common/metadata"

func parseSocksaddrForTest(addr string) M.Socksaddr {
	return M.ParseSocksaddr(addr)
}
