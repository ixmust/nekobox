# NekoBox + Tsubasa + CNS

本地 Android 构建 **`tsubasa.18-cns.3`（版本码 254）** 使用 [SagerNet/sing-box testing · `744473e9`](https://github.com/SagerNet/sing-box/tree/744473e946427f6558e5c8a8422d51bc171f06a8)，保留 CNS 双栈回退并将 Tsubasa 独立引擎升级至 `312.25`（含高丢包提速修复与 QUIC Look 选项）。导入新版服务端生成的 `-dual` 链接即可启用 IPv6 优先、IPv4 自动回退。已有 `cns.1` 单栈节点也可手动补填备用 IPv4。见 [CNS 双栈配置](#cns-双栈配置)。

## 上游与本地差异

直接上游已于 2026-12-27 同步至 [3915610/nekobox-tsubasa · main · `4e531e70`](https://github.com/3915610/nekobox-tsubasa/tree/4e531e70)（`1.4.2-tsubasa.18`，内含 `312.25` 与高丢包提速修复版 `tsubasa-engine.aar`、QUIC Look 界面及 PolyForm `LICENSE`/`NOTICE`）。该分支源自 [MatsuriDayo/NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)，已提供 Tsubasa 独立引擎、VPN 接入和端口跳跃。

2026-12-26 按文件内容核对，**新增 13 个文件，修改 36 个，无删除**。含上游跟踪的两份 AAR，忽略根 README、Gradle/Kotlin 缓存、构建目录和换行符差异。

| 范围 | 本地变化 |
| --- | --- |
| CNS | 新增[节点模型、链接转换和编辑页](app/src/main/java/moe/matsuri/nb4a/proxy/cns)，接入 Clash YAML 和原生出站。`cns.2` 增加 `fallback_ipv4`，支持 IPv6 建连或握手失败后回退 IPv4。服务端参考 [mmmdbybyd/CNS v0.4.3](https://github.com/mmmdbybyd/CNS/tree/5077eacdc2de49104fe2564b0607e06ba621102c)。 |
| 其他协议和配置 | 新增 [Snell v4/v6](app/src/main/java/moe/matsuri/nb4a/proxy/snell)，补齐 VLESS 的 `encryption`、ECH 查询域名以及 V2Ray 和 Shadowsocks 的 Mux / Brutal 选项。新增[旧配置迁移和 HTTP 请求头解析](app/src/main/java/nbhttp)。 |
| 数据与版本 | [Room 数据库](app/src/main/java/io/nekohasekai/sagernet/database/SagerDatabase.kt)从版本 6 升到 8，声明 6 → 7 → 8 自动迁移。本地构建版本码从 250 升为 253。 |
| 原生库 | [libcore.aar](app/libs/libcore.aar) 已更新到 `testing-744473e9`，注册原生 CNS 和 Tsubasa 入站、出站。[tsubasa-engine.aar](app/libs/tsubasa-engine.aar) 中的 ARM64 原生库也与上游不同，`classes.jar` 一致。仅凭二进制差异无法确定引擎的源码改动。 |

[早期同步记录](upstream_sync_notes.md)以引入 CNS 前的 APK 为参照。当前版本的包名、签名核对和文件摘要见[下载与安装](#下载与安装)。

## 相关仓库

| 用途 | 仓库 | 下载 / 使用 |
| --- | --- | --- |
| Android 客户端 | [3915610/nekobox-tsubasa](https://github.com/3915610/nekobox-tsubasa) | [下载 APK（Releases）](https://github.com/3915610/nekobox-tsubasa/releases) |
| Windows / macOS 客户端 | [3915610/v2rayN](https://github.com/3915610/v2rayN) | [下载 Windows x64 / macOS ZIP（Releases，macOS 未真机验）](https://github.com/3915610/v2rayN/releases) |
| 服务端协议与一键部署 | [3915610/tsubasa](https://github.com/3915610/tsubasa) | 见下方一键部署命令 |

在 Linux 服务端执行以下命令部署 **Tsubasa**，完成后将输出的导入链接复制到客户端。CNS 节点需要单独部署 CNS 服务。

```bash
curl -fsSL https://raw.githubusercontent.com/3915610/tsubasa/main/deploy/install.sh | sudo bash -s --
```

## 特性速览

- **CNS** 支持手动配置、`cns://` 链接和 Clash 格式 YAML 导入。TCP 和启用后的 UDP 均可在建立隧道时从 IPv6 回退到 IPv4。
- **节点接入**：支持链接导入和手动添加。Tsubasa 使用独立引擎建立 UDP 隧道，支持 FEC 前向纠错、Obfs 混淆和 1–16 条路径。
- **流量接入**：可通过 Android VPN 接入，使用分应用代理选择哪些应用走隧道，也可为应用单独设置本地 SOCKS5 / HTTP 代理。
- **端口跳跃**：按设定间隔轮换新会话的握手端口，先建立新会话，再排空旧会话。
- **连接状态**：通知栏显示隧道速率和累计流量，节点列表显示流量统计；连接后可在界面底部测试延迟。

## 下载与安装

本次核验的文件为 `NekoBox-1.4.2-singbox-1.15.0-testing.744473e9-tsubasa.18-cns.3-arm64-v8a.apk`（版本码 `254`）。包名 `moe.nb4a`，仅支持 `arm64-v8a`，最低 Android 8.0（API 26），目标 Android 15（API 35），内置 `geosite` 和 `geoip`。上方 Releases 链接指向上游项目，本地构建以文件名和 SHA-256 为准。

- **升级**　本工作区的 `cns.2`（252）、`cns.3`（253）与 `tsubasa.18-cns.3`（254）均通过 APK v2 验签与 16KB `zipalign -c -P 16 4`，使用相同的本地 Android Debug 证书（SHA-256 `4566cba602943db75f74383683aa58bba087a691c02c719d133599e85db89d56`），可直接覆盖安装。来自其他渠道的同名应用需先核对签名，签名不同无法直接覆盖。
- **备份与回退**　建议升级前导出备份。保留的 `cns.1`–`cns.3`（251–253）版本码更低，常规安装不能直接降级。需要回退时先确认旧版可用的备份，卸载会清除本机应用数据。归档 AAR 供重新构建使用。

本地 `tsubasa.18-cns.3`（254）APK 的 SHA-256 为 `5f07b1353cc71ad9fa174aa42d77dd38c4c6a2646efc0c3b15818e793412a8e9`（`33,214,356` 字节，由 GitHub Actions `rebuild_libcore=true` 重建并通过 v2 验签与 16KB `zipalign`）；包内 `libtsubasajni.so`（`c06049339bd0add7fc581274fe290b8ed2e362282778f1040d20c649877c9e21`，经 `tools/fixelf.py` 修复）与基于最新 `sing-box`（`312.25`）重建的 `libgojni.so`（`a6dacf52cff24821337803ea674efe72bbe3bfa7a3cb376604188924695a3a55`）均已核对一致。

### cns.3 内核更新与验证

- 保留 HTTP `del_host`、GeoIP/Geosite 规则、选择器回调、延迟测试、流量统计和 Android 套接字保护。Android 生成的旧式单对端 WireGuard 出站在启动时转换为端点，无需改写数据库。
- 普通 Tsubasa 节点仍使用独立引擎。自定义 sing-box 配置还可以使用原生 `tsubasa`。与 252 相比，`libtsubasajni.so`、`geoip.db`、`geosite.db`、`yacd.zip` 和 AAR 内的 `classes.jar` 均未改变。
- 通过 24 项 Go 测试和 6 项 Linux 隔离网络配置启动检查。APK 内原生库与对应 AAR 逐字节一致。未连接 Android 设备，尚未实测覆盖安装、VPN 授权、网络切换或真机转发。
- 同一工作区的内核源码、补丁、复现脚本及测试日志位于 `../cns-core-archive/cns.3/`。构建应用时使用 `app/libs/libcore.aar`，运行 `./gradlew -Pabi=arm64-v8a :app:assembleOssRelease`。

## CNS 双栈配置

### 直接导入双栈链接

使用新版 `tsubasa-cns-server` 部署脚本时，自动探测到公网 IPv6 和 IPv4 后会显示「CNS 双栈导入链接」。从中复制对应端口的整行 `cns://` 链接，粘贴导入并选中名称以 `-dual` 结尾的节点即可。链接已包含 `fallback_ipv4`，无需手动填写。

如需重新查看，可在服务端运行新版 `sudo tsubasa-cns-manage --show`，或查看 `/etc/cns/client-link-dual.txt`。原有单栈链接仍可使用。

### 手动设置固定 IPv6 和备用 IPv4

1. 新建或编辑 **CNS** 节点，在服务器地址填 IPv6，例如 `2001:db8::10`，端口单独填 `23333`。
2. 在「IPv6 不可用时的备用 IPv4」填 `192.0.2.10`，只填地址。两端需在相同 TCP 端口提供兼容的 CNS 服务，使用相同的密码、Key 和 UDP 标识。分别导入两条单栈链接不会自动配对。
3. 按服务端填写密码，Key 默认 `Meng`。需要 UDP 时打开「启用 UDP」，确认服务端支持对应标识（默认 `httpUDP`）。UDP 数据包也通过 TCP 隧道转发。

以下两种导入方式等效。示例地址和密码需替换，链接中的密码应做 URL 编码。IPv6 在链接中用方括号包裹。修改已有链接时，在 `#` 前的查询串中追加 `&fallback_ipv4=192.0.2.10`，若没有查询串则以 `?` 开头。

```text
cns://example-pass@[2001:db8::10]:23333?udp=1&fallback_ipv4=192.0.2.10#CNS-Dual
```

```yaml
proxies:
  - name: CNS-Dual
    type: cns
    server: "2001:db8::10"
    port: 23333
    fallback-ipv4: "192.0.2.10"
    password: "example-pass"
    udp: true
```

本客户端的 YAML 导入也接受 `fallback_ipv4`。链接和内核 JSON 使用下划线形式。主地址为 IPv4 或域名时请留空备用字段，填入域名、带端口的 IPv4 或 `0.0.0.0` 也会导致内核拒绝配置。

### 双栈域名

保留服务器域名，留空备用 IPv4。若希望优先走 IPv6，请在「域名策略（服务器地址）」选择 `prefer_ipv6`，并确保解析器能返回 AAAA 和 A 记录。该设置也影响其他域名节点。订阅的「强制解析」会将域名改写为单个 IP，需保留域名时请关闭。

常规连接中，服务器策略 `auto` 会转换为 `prefer_ipv4`。仅允许单一地址族或由远端解析时，不能保证本地先试 IPv6 再试 IPv4。延迟测试使用单独的解析设置，实际连接顺序请以新建隧道的日志为准。

### 回退与排查

- 每条新隧道按候选顺序尝试。IPv6 后有 IPv4 候选时，IPv6 的 TCP 拨号和 CNS 握手合计最多 **2 秒**。若调用方有截止时间，还会取剩余时间的一半作为上限。拒绝连接、网络不可达或握手失败可提前回退，调用已取消或超时则停止。
- TCP 接通后的 CONNECT 握手另有 **5 秒**上限，同时受前述更短时限约束。握手成功即解除计时。应用数据只交给成功建立的隧道，传输中断不会触发重放或迁移。IPv6 恢复后新隧道重新优先尝试 IPv6，已有 IPv4 隧道继续使用原连接。
- 将日志级别设为 `debug`，新建连接后查找 `CNS IPv6 unavailable, trying IPv4`。这表示开始尝试 IPv4，是否成功还需看后续日志和实际流量。若两端均失败，检查双栈 TCP 监听、防火墙、端口、密码和 Key。分享日志时请隐藏地址和凭据。

## Tsubasa 快速开始

1. **导入节点**：复制服务端输出的整条 `tsubasa://import/v1/<Base64URL 编码的 JSON>` 链接，在客户端粘贴导入。也可手动新建 Tsubasa 节点，按服务端配置填写地址、端口、密码和 Obfs 等参数。
2. **启动连接**：选中节点并启动 VPN。若只需部分应用走隧道，使用分应用代理设置。
3. **验证连接**：连接后使用界面底部的延迟测试，在通知栏查看隧道速率。需要本地代理的应用可使用 `127.0.0.1:2080`；SOCKS5 和 HTTP 共用端口，实际端口以客户端设置为准。

## Tsubasa 端口跳跃

`Port Range` 决定**跳到哪里**，`Port Hop Seconds` 决定**多久跳一次**。只填端口段不会启用跳跃；间隔为 `0` 时关闭，启用时至少为 `5` 秒。

例如，将端口段设为 `15300-15307`、间隔设为 `30`。客户端每 30 秒将**新会话的握手目的端口**推进到下一个端口，到段尾后回到段首。**从 versionCode 250 起，到点即跳，空闲时也跳。** 切换时先建立新会话，再排空旧会话（make-before-break），已有数据流不会因正常轮换而中断。

| 用法 | 客户端填写 | 服务端配合 |
| --- | --- | --- |
| 固定单端口 | 端口填服务端入口；端口段留空，间隔填 `0` | 监听该 UDP 端口 |
| 小段跳跃 | 可在端口字段直接填 `15300-15307`，保存时自动拆分；另填间隔，如 `30` | 逐口监听并放行 `15300-15307/UDP` |
| 大段跳跃 | 按部署结果填入口端口，`Port Range` 填 `30000-50000`，间隔如 `30` | 单口监听，用 iptables `REDIRECT` 将整段 UDP 转到入口，并在云安全组放行 |

**两端都要配置。** 客户端填写端口段不会让服务端自动监听；段内端口如果既未监听，也未重定向到入口，该端口上的握手就不会被接收。

## Tsubasa 节点与导入参数

导入链接中 `/v1/` 之后是经 Base64URL 编码的 JSON。链接含节点密码，请按凭据保管。

| 节点字段 | JSON 字段 | 填写说明 |
| --- | --- | --- |
| 格式版本 | `v` | v1 链接填整数 `1` |
| 节点名称 | `name` | 在列表中显示的名称 |
| 服务器、端口 | `servers` | 字符串数组，如 `["example.com:15300"]`；首项也可写成 `host:起-止` |
| 密码 | `password` | 与服务端一致 |
| FEC | `fec` | 布尔值，控制前向纠错 |
| Obfs | `obfs` | 布尔值，须与服务端的混淆设置一致 |
| Paths | `paths` | 路径数，整数 `1`–`16`；单路径也可跳跃 |
| Port Range | `portRange` | 字符串，格式为 `起-止`，如 `15300-15307` |
| Port Hop Seconds | `portHopSeconds` | 整数秒；`0` 关闭，启用时至少为 `5` |

## Tsubasa 已知限制

- **路由**：Tsubasa（tu）节点是全流量隧道，进入 VPN 的流量不经过 sing-box 路由，因此规则分流和链式代理不起作用。分应用代理仍然有效：它控制的是哪些应用进入 VPN。
- **本地代理**：隧道本身使用 UDP，但本地 SOCKS5 / HTTP 代理不支持 UDP 转发。
- **统计与测试**：不显示直连速率，不支持 TCP ping。请使用通知栏的隧道速率、节点列表流量统计和连接后的底部延迟测试。
- **跳跃范围**：跳跃不能解决整个 IP 或整段 UDP 被限速的问题，也不能保证首次连接在入口不可达时成功。

## Tsubasa 日志排查

1. 将日志级别设为 **`debug`**，然后重连；设为 `none` 时日志页为空白。
2. 在 `config` 行核对实际生效的 `portRange` 和 `portHopSeconds`，等待一个跳跃间隔，再看 `port hop` 行记录的端口变化。
3. 若端口在推进但连接不稳，结合 `loss`、`rtt`、`fec` 数值检查链路，并核对服务端监听、重定向和云安全组。服务端可加 `-v` 查看会话日志。

服务端重启后，客户端的 silent 检测可触发重连。恢复会话不沿用旧 FEC / rate 状态，并重发 keepalive / Tell，以降低握手成功但数据传输未恢复的风险。

## 反馈

请到 [客户端 Issues](https://github.com/3915610/nekobox-tsubasa/issues) 提交问题，注明版本、端口模式和相关日志片段。请勿公开真实节点地址、密码或完整导入链接。

许可证：客户端采用 GPL-3.0；Tsubasa 引擎采用 PolyForm Noncommercial，商用需另获授权。
