# NekoBox-Tsubasa 上游同步与功能完善说明文档

> 对应基准：`NekoBox 1.4.2`（`sing-box 1.15.0-alpha.16`）与 `nekobox-tsubasa` 分支  
> 文档日期：2026-12-25

> **适用版本**　本文记录引入 CNS 前的 `tsubasa.15` 同步工作。第 2、6 节的库大小、指纹和 Debug APK 仅适用于当时的构建。`tsubasa.15-cns.2`（252）使用含 CNS 补丁的 `libcore.aar`，与上游原版内核有差异。当前安装包和双栈配置见 [客户端说明](README.md#下载与安装)。

---

## 1. 背景与同步目标

本次工作对比了上游 `NekoBox-1.4.2-singbox-1.15.0-alpha.16-arm64-v8a.apk` 与当前 `nekobox-tsubasa-main` 仓库的完整差异，将上游针对 `sing-box 1.15.0-alpha.16` 新增的客户端协议与高级传输特性完整移植到本项目中，同时确保：

1. **保留 Tsubasa 全部已有功能**（含 `TYPE_TSUBASA` 节点、`libtsubasajni.so` 核心、原生 HTTP 扩展及握手诊断功能）。
2. **向后兼容旧版数据库与节点序列化数据**，覆盖安装后现有节点与分组可平滑迁移。
3. **项目可离线顺利编译并输出可运行 APK**。

---

## 2. 上游 APK 与当前仓库差异对比

### 2.1 底层原生内核（`.so`）核对

- 上游 APK 与本项目内置 `app/libs/libcore.aar` 解包得到的 `lib/arm64-v8a/libgojni.so` 字节大小（`43,973,816 bytes`）与校验指纹完全一致。
- 本项目同时打包了 `lib/arm64-v8a/libtsubasajni.so`（`12,843,656 bytes`）。
- 结论：底层 `sing-box 1.15.0-alpha.16` 核心能力已就绪，缺失部分集中在 Android 客户端层的数据模型、配置序列化、订阅解析、Outbound 构造及设置界面。

### 2.2 已有能力确认（无需重复引入）

- **HTTP 自定义握手与迁移**：上游 APK 中的 `nbhttp/HttpPatch.java` 包含反射/字节码修补逻辑；本项目已在 Kotlin 源码中原生实现了 HTTP `path`、`headers`、`delHost`、`http_handshake_debug`（CONNECT 握手诊断）以及干净的 `nbhttp/CfgMigrate.java`，并仅保留 30 行精简版 `nbhttp/HttpPatch.java`（提供纯静态 `parseHeaders(String)` 供 `V2RayFmt.kt` 调用），不引入反射/UI 补丁逻辑。

### 2.3 上游新增但本项目原先缺失的功能

| 功能模块 | 说明 |
| --- | --- |
| **Snell 协议（v4 / v6）** | 协议数据模型、URI 编解码、Clash YAML 订阅导入、sing-box Outbound 构造、独立配置页及新增节点菜单入口 |
| **VLESS 后量子加密层** | `vlessEncryption` 参数解析/导出、sing-box `Outbound_VLESSOptions.encryption` 映射及设置页配置项 |
| **ECH 查询域名** | `echQueryServerName` 参数、`OutboundECHOptions.query_server_name` 映射及 Clash `ech-opts.query-server-name` 解析 |
| **Mux 进阶复用与 Brutal** | 支持 `max_streams` / `connections` 两种复用模式（含 `max_connections`、`min_streams`）及 `BrutalOptions`（上行/下行带宽 Mbps） |
| **Shadowsocks Mux + Brutal** | 为 Shadowsocks 节点补齐与 V2Ray 统一的 Mux 复用及 Brutal 拥塞控制能力与界面 |

---

## 3. 核心改动与实现细节

### 3.1 sing-box 配置模型扩展

- 文件：`app/src/main/java/moe/matsuri/nb4a/SingBoxOptions.java`
- 改动内容：
  - 新增 `BrutalOptions`（`enabled`、`up_mbps`、`down_mbps`）。
  - `MultiplexOptions` 新增 `brutal` 字段。
  - `OutboundECHOptions` 新增 `query_server_name` 字段。
  - `Outbound_VLESSOptions` 新增 `encryption` 字段。

### 3.2 Snell 协议完整支持（v4 / v6）

- 新增文件：
  - `app/src/main/java/moe/matsuri/nb4a/proxy/snell/SnellBean.java`：定义 `psk`、`version`（默认 `4`，支持 `4` / `6`）、`obfsMode`（`none` / `http` / `tls`）、`obfsHost`、`mode`（`default` / `unshaped` / `unsafe-raw`）、`userKey`、`reuse` 及 Kryo 序列化逻辑。
  - `app/src/main/java/moe/matsuri/nb4a/proxy/snell/SnellFmt.kt`：实现 `parseSnell`（`snell://` 链接解析）、`SnellBean.toUri`（标准链接导出）及 `buildSingBoxOutboundSnellBean`（sing-box Outbound 构建）。
  - `app/src/main/java/moe/matsuri/nb4a/proxy/snell/SnellSettingsActivity.kt`：Snell 节点编辑页面。
  - `app/src/main/res/xml/snell_preferences.xml`：Snell 参数配置布局。
- 接入点：
  - `ProxyEntity.kt`：新增 `TYPE_SNELL = 24` 与 `snellBean` 数据库列，接入 `putByteArray`、`displayType`、`requireBean`、`toStdLink`、`putBean`、`settingIntent`。
  - `KryoConverters.java`：新增 `snellDeserialize(byte[] bytes)`。
  - `TypeMap.kt`：注册 `this["snell"] = ProxyEntity.TYPE_SNELL`。
  - `ConfigBuilder.kt`：在 Outbound 分发逻辑中接入 `SnellBean -> buildSingBoxOutboundSnellBean(bean)`。
  - `Formats.kt`：在链接解析入口支持 `snell://`。
  - `RawUpdater.kt`：在 Clash YAML 订阅解析中新增 `"snell"` 类型，支持 `psk`、`version`、`reuse`、`userkey` / `user-key`、`mode` 及 `obfs-opts`（`mode`、`host`）。
  - `AndroidManifest.xml`、`res/menu/add_profile_menu.xml`、`ConfigurationFragment.kt`：注册 `SnellSettingsActivity` 及“添加配置 -> Snell”菜单入口。

### 3.3 VLESS 后量子加密层与 ECH 查询域名

- `StandardV2RayBean.java`：新增 `vlessEncryption` 与 `echQueryServerName` 字段。
- `V2RayFmt.kt`：
  - 解析 `vless://` 链接中的 `encryption` 参数（含原始链接兜底处理），并在 `toUriVMessVLESSTrojan` 中回写。
  - 构造 sing-box Outbound 时写入 `Outbound_VLESSOptions.encryption` 与 `OutboundECHOptions.query_server_name`。
- `RawUpdater.kt`：
  - Clash YAML 中为 VLESS 节点解析 `encryption` 字段（忽略空值或 `none`）。
  - Clash YAML `ech-opts` 中新增解析 `query-server-name`。
- `standard_v2ray_preferences.xml` & `StandardV2RaySettingsActivity.kt`：
  - VLESS 节点展示并绑定 `vlessEncryption` 输入项。
  - TLS/ECH 区域新增并绑定 `echQueryServerName` 输入项。

### 3.4 统一 Mux 进阶模式与 Brutal 拥塞控制

- `StandardV2RayBean.java`：新增 `muxMode`（`0 = max_streams`，`1 = connections`）、`muxMaxConnections`、`muxMinStreams`、`muxBrutal`、`muxBrutalUpMbps`、`muxBrutalDownMbps`。
- `ShadowsocksBean.java`：新增完整 Mux/Brutal 字段集（`enableMux`、`muxPadding`、`muxType`、`muxConcurrency`、`muxMode`、`muxMaxConnections`、`muxMinStreams`、`muxBrutal`、`muxBrutalUpMbps`、`muxBrutalDownMbps`）。
- `ProxyEntity.kt`：重构 `singMux()`，通过统一的 `buildMuxOptions(...)` 同时支持 `TYPE_SS`、`TYPE_VMESS`、`TYPE_TROJAN`，按 `muxMode` 输出 `max_streams` 或 `max_connections` + `min_streams`，并在满足条件时附带 `BrutalOptions`。
- `RawUpdater.kt`：在 Clash YAML `smux` 解析中补齐 `max-connections`、`min-streams`（自动切换 `muxMode = 1`）及 `brutal-opts`（`enabled`、`up`、`down`）。
- `shadowsocks_preferences.xml` & `ShadowsocksSettingsActivity.kt`：新增 `serverMuxCategory` 分类并绑定全部 10 项 Mux/Brutal 控件（`muxMode` 图标复用项目内置 `@drawable/ic_action_settings`）。
- `standard_v2ray_preferences.xml` & `StandardV2RaySettingsActivity.kt`：补齐并绑定 `muxMode`、`muxMaxConnections`、`muxMinStreams`、`muxBrutal`、`muxBrutalUpMbps`、`muxBrutalDownMbps`。

### 3.5 资源与多语言本地化

- `app/src/main/res/values/arrays.xml`：新增 `mux_mode`、`snell_version_entry(_value)`、`snell_obfs_entry(_value)`、`snell_mode_entry(_value)`。
- `app/src/main/res/values/strings.xml` 与 `app/src/main/res/values-zh-rCN/strings.xml`：同步补齐英文与简体中文词条（`action_snell`、`snell_*`、`vless_encryption*`、`ech_query_server_name`、`mux_mode`、`mux_max_connections`、`mux_min_streams`、`mux_brutal*`）。

### 3.6 二次审查修复与全量功能补齐

- **HTTP Outbound 序列化收敛**（`V2RayFmt.kt`）：仅当 `path` 非空白且 `delHost == true` 时写入 `Outbound_HTTPOptions.path` 与 `del_host`，对齐 Go 侧 `omitempty` 语义并避免普通 HTTP 配置导出冗余/非标准字段。
- **HTTP URI 解析与空安全**（`HttpFmt.kt`）：修正 `del_host=0` / `del_host=false` 误判为 `true` 的问题，并补全 `toUri()` 空安全检查。
- **偏好缓存串值修复**（`PreferenceBinding.kt`）：对齐上游 APK 修复，在 `writeToCache()` 遇到 `null` 字段时主动 `remove(cacheName)`，避免上一节点的缓存值泄漏到当前编辑节点。
- **设置页与握手诊断优化**（`StandardV2RaySettingsActivity.kt`、`ShadowsocksSettingsActivity.kt`）：
  - 编辑 HTTP 节点时隐藏无效的 `serverMuxCategory`；为 `headers` 输入框启用 `TYPE_TEXT_FLAG_NO_SUGGESTIONS`；为 V2Ray 与 Shadowsocks 的数字型 Mux/Brutal 输入项绑定 `EditTextPreferenceModifiers.Number`。
  - `runHttpHandshakeDiag()` 补齐空地址/非法端口校验、“① 当前实现”附带自定义请求头且避免重复 `Host` 头、`pathHost` 为空时跳过无效“⑥ 目标”探测。
- **Shadowrocket 链接归一化移植**（`V2RayFmt.kt`）：补齐上游 APK 的 `normalizeShadowrocketLink` / `rebuildShadowrocketLink`，支持导入 Shadowrocket Base64 格式的 `vless://` / `vmess://` 链接。
- **Clash YAML 订阅解析补全**（`RawUpdater.kt`）：
  - `"http"` 节点补齐 `path`、`headers`（Map / String）、`del-host` / `del_host`。
  - `"ss"` 节点补齐完整 `smux` + `brutal-opts` 解析，并与 V2Ray 同步支持 `smux.protocol`（`h2mux` / `smux` / `yamux`）。
  - `"snell"` 节点 `reuse` 兼容 `"true"` 与 `"1"`。
- **Kryo 序列化空值保护**（`SnellBean.java`、`ShadowsocksBean.java`、`StandardV2RayBean.java`）：`serialize()` 中对包装类型 `Integer`/`Boolean` 增加空值兜底，避免未初始化对象序列化拆箱 NPE。

---

## 4. 兼容性与数据迁移设计

1. **避免协议 Type ID 冲突**：
   - 上游 NekoBox 将 `TYPE_SNELL` 设为 `23`，而本项目中 `23` 已被 `TYPE_TSUBASA` 占用。
   - 本次将 `TYPE_SNELL` 定为 **`24`**，确保现有用户的 Tsubasa 节点记录不受任何影响。
2. **Room 数据库自动迁移**：
   - `SagerDatabase.kt` 数据库版本号从 `6` 升级至 `7`，声明 `@AutoMigration(from = 6, to = 7)`。
   - 编译期由 KSP 自动生成并验证了 `app/schemas/io.nekohasekai.sagernet.database.SagerDatabase/7.json`（新增可空列 `snellBean`）。
3. **Kryo 二进制序列化向后兼容**：
   - `StandardV2RayBean` 序列化版本由 `4` 升级至 `6`（反序列化分别判断 `version >= 5`、`version >= 6`，旧版数据安全回退默认值）。
   - `ShadowsocksBean` 序列化版本由 `2` 升级至 `3`（反序列化判断 `version >= 3`）。

---

## 5. 完整变更文件清单

### 新增文件

- `app/src/main/java/moe/matsuri/nb4a/proxy/snell/SnellBean.java`
- `app/src/main/java/moe/matsuri/nb4a/proxy/snell/SnellFmt.kt`
- `app/src/main/java/moe/matsuri/nb4a/proxy/snell/SnellSettingsActivity.kt`
- `app/src/main/res/xml/snell_preferences.xml`
- `app/schemas/io.nekohasekai.sagernet.database.SagerDatabase/7.json`（KSP 自动生成）

### 修改文件

- `app/src/main/java/moe/matsuri/nb4a/SingBoxOptions.java`
- `app/src/main/java/io/nekohasekai/sagernet/database/ProxyEntity.kt`
- `app/src/main/java/io/nekohasekai/sagernet/database/SagerDatabase.kt`
- `app/src/main/java/io/nekohasekai/sagernet/fmt/ConfigBuilder.kt`
- `app/src/main/java/io/nekohasekai/sagernet/fmt/KryoConverters.java`
- `app/src/main/java/io/nekohasekai/sagernet/fmt/TypeMap.kt`
- `app/src/main/java/io/nekohasekai/sagernet/fmt/shadowsocks/ShadowsocksBean.java`
- `app/src/main/java/io/nekohasekai/sagernet/fmt/v2ray/StandardV2RayBean.java`
- `app/src/main/java/io/nekohasekai/sagernet/fmt/v2ray/V2RayFmt.kt`
- `app/src/main/java/io/nekohasekai/sagernet/group/RawUpdater.kt`
- `app/src/main/java/io/nekohasekai/sagernet/ktx/Formats.kt`
- `app/src/main/java/io/nekohasekai/sagernet/ui/ConfigurationFragment.kt`
- `app/src/main/java/io/nekohasekai/sagernet/ui/profile/ShadowsocksSettingsActivity.kt`
- `app/src/main/java/io/nekohasekai/sagernet/ui/profile/StandardV2RaySettingsActivity.kt`
- `app/src/main/res/menu/add_profile_menu.xml`
- `app/src/main/res/values/arrays.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-zh-rCN/strings.xml`
- `app/src/main/res/xml/shadowsocks_preferences.xml`
- `app/src/main/res/xml/standard_v2ray_preferences.xml`
- `app/src/main/AndroidManifest.xml`

---

## 6. 构建环境与编译验证记录

### 6.1 构建依赖要求

- **JDK**：JDK 17（需包含完整 `javac` 工具链）
- **Android SDK**：`compileSdk = 35`，`buildToolsVersion = "35.0.1"`
- **Gradle**：`8.10.2`

### 6.2 编译命令示例（Linux / WSL2）

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export ANDROID_HOME=~/android-sdk
export PATH="$JAVA_HOME/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"

gradle :app:assembleOssDebug --offline --no-daemon
```

### 6.3 验证结果

- **构建状态**：`BUILD SUCCESSFUL`（退出码 `0`）
- **输出产物**：`app/build/outputs/apk/oss/debug/NekoBox-1.4.2-singbox-1.15.0-alpha.16-tsubasa.15-arm64-v8a-debug.apk`（`39,793,510 bytes`，SHA-256 `ac095e2958609737cfc9bb0a86fd489893d95fea848ff4c5c136829de525ecc6`）
- **包内完整性校验**：
  - `lib/arm64-v8a/libgojni.so`（`43,973,816 bytes`，与上游 APK 完全一致）
  - `lib/arm64-v8a/libtsubasajni.so`（`12,843,656 bytes`）
  - `assets/geoip.db`、`assets/geosite.db`、`assets/yacd.zip` 等路由与面板资源完整
  - DEX 符号核对：`normalizeShadowrocketLink`、`rebuildShadowrocketLink`、`del_host`、`parseHeaders`、`buildSingBoxOutboundSnellBean` 均已打入产物
  - Room Schema `7.json` 生成成功，自动迁移配置校验通过

---

## 7. 后续建议

- 如需发布正式签名包，可在配置签名参数后执行 `:app:assembleOssRelease`（或对应 `play` / `fdroid` / `preview` 变体）。
- 建议在真机或模拟器上重点回归以下场景：
  1. 从旧版覆盖安装后，确认已有 Tsubasa、VLESS、Shadowsocks 节点能正常读取且不崩溃。
  2. 新建并导入 `snell://` 链接与 Clash YAML 中的 `snell` 节点，检查生成的 sing-box 配置。
  3. 测试 VLESS 后量子加密参数、ECH `query_server_name` 及 Shadowsocks / V2Ray 的 Mux `connections` + Brutal 配置导出。
