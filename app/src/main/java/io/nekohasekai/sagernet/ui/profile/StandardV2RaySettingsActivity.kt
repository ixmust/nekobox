package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import androidx.appcompat.app.AlertDialog
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.http.HttpBean
import io.nekohasekai.sagernet.fmt.trojan.TrojanBean
import io.nekohasekai.sagernet.fmt.v2ray.StandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.VMessBean
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type
import moe.matsuri.nb4a.ui.SimpleMenuPreference
import java.net.InetSocketAddress
import java.net.Socket

abstract class StandardV2RaySettingsActivity : ProfileSettingsActivity<StandardV2RayBean>() {

    var tmpBean: StandardV2RayBean? = null

    private val pbm = PreferenceBindingManager()
    private val name = pbm.add(PreferenceBinding(Type.Text, "name"))
    private val serverAddress = pbm.add(PreferenceBinding(Type.Text, "serverAddress"))
    private val serverPort = pbm.add(PreferenceBinding(Type.TextToInt, "serverPort"))
    private val uuid = pbm.add(PreferenceBinding(Type.Text, "uuid"))
    private val username = pbm.add(PreferenceBinding(Type.Text, "username"))
    private val password = pbm.add(PreferenceBinding(Type.Text, "password"))
    private val alterId = pbm.add(PreferenceBinding(Type.TextToInt, "alterId"))
    private val encryption = pbm.add(PreferenceBinding(Type.Text, "encryption"))
    private val vlessEncryption = pbm.add(PreferenceBinding(Type.Text, "vlessEncryption"))
    private val type = pbm.add(PreferenceBinding(Type.Text, "type"))
    private val host = pbm.add(PreferenceBinding(Type.Text, "host"))
    private val path = pbm.add(PreferenceBinding(Type.Text, "path"))
    private val headers = pbm.add(PreferenceBinding(Type.Text, "headers"))
    private val delHost = pbm.add(PreferenceBinding(Type.Bool, "delHost"))
    private val packetEncoding = pbm.add(PreferenceBinding(Type.TextToInt, "packetEncoding"))
    private val wsMaxEarlyData = pbm.add(PreferenceBinding(Type.TextToInt, "wsMaxEarlyData"))
    private val earlyDataHeaderName = pbm.add(PreferenceBinding(Type.Text, "earlyDataHeaderName"))
    private val security = pbm.add(PreferenceBinding(Type.Text, "security"))
    private val sni = pbm.add(PreferenceBinding(Type.Text, "sni"))
    private val alpn = pbm.add(PreferenceBinding(Type.Text, "alpn"))
    private val certificates = pbm.add(PreferenceBinding(Type.Text, "certificates"))
    private val allowInsecure = pbm.add(PreferenceBinding(Type.Bool, "allowInsecure"))
    private val utlsFingerprint = pbm.add(PreferenceBinding(Type.Text, "utlsFingerprint"))
    private val realityPubKey = pbm.add(PreferenceBinding(Type.Text, "realityPubKey"))
    private val realityShortId = pbm.add(PreferenceBinding(Type.Text, "realityShortId"))

    private val enableECH = pbm.add(PreferenceBinding(Type.Bool, "enableECH"))
    private val echConfig = pbm.add(PreferenceBinding(Type.Text, "echConfig"))
    private val echQueryServerName = pbm.add(PreferenceBinding(Type.Text, "echQueryServerName"))

    private val enableMux = pbm.add(PreferenceBinding(Type.Bool, "enableMux"))
    private val muxPadding = pbm.add(PreferenceBinding(Type.Bool, "muxPadding"))
    private val muxType = pbm.add(PreferenceBinding(Type.TextToInt, "muxType"))
    private val muxConcurrency = pbm.add(PreferenceBinding(Type.TextToInt, "muxConcurrency"))
    private val muxMode = pbm.add(PreferenceBinding(Type.TextToInt, "muxMode"))
    private val muxMaxConnections = pbm.add(PreferenceBinding(Type.TextToInt, "muxMaxConnections"))
    private val muxMinStreams = pbm.add(PreferenceBinding(Type.TextToInt, "muxMinStreams"))
    private val muxBrutal = pbm.add(PreferenceBinding(Type.Bool, "muxBrutal"))
    private val muxBrutalUpMbps = pbm.add(PreferenceBinding(Type.TextToInt, "muxBrutalUpMbps"))
    private val muxBrutalDownMbps = pbm.add(PreferenceBinding(Type.TextToInt, "muxBrutalDownMbps"))

    override fun StandardV2RayBean.init() {
        if (this is TrojanBean) {
            this@StandardV2RaySettingsActivity.uuid.fieldName = "password"
            this@StandardV2RaySettingsActivity.password.disable = true
        }

        tmpBean = this // copy bean
        pbm.writeToCacheAll(this)
    }

    override fun StandardV2RayBean.serialize() {
        pbm.fromCacheAll(this)
    }

    private lateinit var securityCategory: PreferenceCategory
    private lateinit var tlsCamouflageCategory: PreferenceCategory
    private lateinit var wsCategory: PreferenceCategory
    private lateinit var echCategory: PreferenceCategory

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.standard_v2ray_preferences)
        pbm.setPreferenceFragment(this)
        securityCategory = findPreference(Key.SERVER_SECURITY_CATEGORY)!!
        tlsCamouflageCategory = findPreference(Key.SERVER_TLS_CAMOUFLAGE_CATEGORY)!!
        echCategory = findPreference(Key.SERVER_ECH_CATEORY)!!
        wsCategory = findPreference(Key.SERVER_WS_CATEGORY)!!

        // vmess/vless/http/trojan
        val isHttp = tmpBean is HttpBean
        val isVmess = tmpBean is VMessBean && tmpBean?.isVLESS == false
        val isVless = tmpBean?.isVLESS == true

        serverPort.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }

        alterId.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }

        uuid.preference.summaryProvider = PasswordSummaryProvider

        type.preference.isVisible = !isHttp
        uuid.preference.isVisible = !isHttp
        packetEncoding.preference.isVisible = isVmess || isVless
        alterId.preference.isVisible = isVmess
        encryption.preference.isVisible = isVmess || isVless
        vlessEncryption.preference.isVisible = isVless
        username.preference.isVisible = isHttp
        password.preference.isVisible = isHttp

        if (tmpBean is TrojanBean) {
            uuid.preference.title = resources.getString(R.string.password)
        }

        encryption.preference.apply {
            this as SimpleMenuPreference
            if (isVless) {
                title = resources.getString(R.string.xtls_flow)
                setIcon(R.drawable.ic_baseline_stream_24)
                setEntries(R.array.xtls_flow_value)
                setEntryValues(R.array.xtls_flow_value)
            } else {
                setEntries(R.array.vmess_encryption_value)
                setEntryValues(R.array.vmess_encryption_value)
            }
        }

        // menu with listener

        type.preference.apply {
            updateView(type.readStringFromCache())
            this as SimpleMenuPreference
            setOnPreferenceChangeListener { _, newValue ->
                updateView(newValue as String)
                true
            }
        }

        security.preference.apply {
            updateTls(security.readStringFromCache())
            this as SimpleMenuPreference
            setOnPreferenceChangeListener { _, newValue ->
                updateTls(newValue as String)
                true
            }
        }

        headers.preference.isVisible = isHttp
        delHost.preference.isVisible = isHttp
        findPreference<PreferenceCategory>("serverMuxCategory")?.isVisible = !isHttp
        listOf(
            muxConcurrency,
            muxMaxConnections,
            muxMinStreams,
            muxBrutalUpMbps,
            muxBrutalDownMbps,
        ).forEach {
            (it.preference as EditTextPreference).setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        findPreference<Preference>("http_handshake_debug")?.apply {
            isVisible = isHttp
            setOnPreferenceClickListener {
                runHttpHandshakeDiag()
                true
            }
        }
        if (isHttp) {
            path.preference.apply {
                isVisible = true
                setTitle(R.string.http_path)
            }
            (headers.preference as EditTextPreference).setOnBindEditTextListener { editText ->
                editText.inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                editText.gravity = Gravity.TOP or Gravity.START
                editText.isSingleLine = false
                editText.setLines(6)
            }
        }
    }

    private fun runHttpHandshakeDiag() {
        val bean = tmpBean as? HttpBean ?: return
        val server = serverAddress.readStringFromCache().ifBlank { bean.serverAddress ?: "" }.trim()
        val port = serverPort.readStringToIntFromCache().takeIf { it > 0 } ?: (bean.serverPort ?: 0)
        val reqPath = path.readStringFromCache()
        val customHeaders = nbhttp.HttpPatch.parseHeaders(headers.readStringFromCache())
        val isDelHost = delHost.readBoolFromCache()
        val target = "www.gstatic.com:443"
        val isZh = resources.configuration.locales[0]?.language == "zh"

        if (server.isBlank() || port !in 1..65535) {
            AlertDialog.Builder(this@StandardV2RaySettingsActivity)
                .setTitle(if (isZh) "HTTP 握手诊断" else "HTTP handshake diag")
                .setMessage(
                    if (isZh) "请先填写有效的服务器地址和端口。" else "Please enter a valid server address and port first."
                )
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }

        runOnDefaultDispatcher {
            val lines = ArrayList<String>()
            fun variant(label: String, req: String) {
                val resp = try {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(server, port), 8000)
                        socket.soTimeout = 8000
                        socket.getOutputStream().write(req.toByteArray(Charsets.UTF_8))
                        socket.getOutputStream().flush()
                        val buf = ByteArray(256)
                        val n = socket.getInputStream().read(buf)
                        if (n <= 0) {
                            if (isZh) "<无响应>" else "<no response>"
                        } else {
                            String(buf, 0, n, Charsets.UTF_8).lineSequence().firstOrNull() ?: ""
                        }
                    }
                } catch (e: Exception) {
                    (if (isZh) "错误: " else "error: ") + (e.message ?: e.javaClass.simpleName)
                }
                lines.add("$label\n   → $resp")
                lines.add(
                    (if (isZh) "   [实际字节] " else "   [actual bytes] ") +
                        req.trim().replace("\r\n", " ⏎ ")
                )
            }

            val currentReq = buildString {
                append("CONNECT ").append(target).append(reqPath).append(" HTTP/1.1\r\n")
                val hasCustomHost = customHeaders?.keys?.any { it.equals("Host", ignoreCase = true) } == true
                val hasCustomUA = customHeaders?.keys?.any { it.equals("User-Agent", ignoreCase = true) } == true
                val hasCustomProxyConn = customHeaders?.keys?.any { it.equals("Proxy-Connection", ignoreCase = true) } == true
                if (!isDelHost && !hasCustomHost) {
                    append("Host: ").append(target).append("\r\n")
                }
                customHeaders?.forEach { (k, v) ->
                    if (!(isDelHost && k.equals("Host", ignoreCase = true))) {
                        append(k).append(": ").append(v).append("\r\n")
                    }
                }
                if (!isDelHost && !hasCustomUA) {
                    append("User-Agent: Go-http-client/1.1\r\n")
                }
                if (!hasCustomProxyConn) {
                    append("Proxy-Connection: Keep-Alive\r\n")
                }
                append("\r\n")
            }
            variant(
                (if (isZh) "① 当前实现 path=[" else "① current impl path=[") + "$reqPath] delHost=$isDelHost" +
                    (if (!customHeaders.isNullOrEmpty()) " headers=${customHeaders.size}" else ""),
                currentReq
            )
            variant(
                "② path + Host",
                "CONNECT $target$reqPath HTTP/1.1\r\nHost: $target\r\nUser-Agent: Go-http-client/1.1\r\nProxy-Connection: Keep-Alive\r\n\r\n"
            )
            variant(
                if (isZh) "③ 无path + Host" else "③ no path + Host",
                "CONNECT $target HTTP/1.1\r\nHost: $target\r\nUser-Agent: Go-http-client/1.1\r\nProxy-Connection: Keep-Alive\r\n\r\n"
            )
            variant(
                if (isZh) "④ 无path + 无Host" else "④ no path + no Host",
                "CONNECT $target HTTP/1.1\r\nUser-Agent: Go-http-client/1.1\r\nProxy-Connection: Keep-Alive\r\n\r\n"
            )
            variant(
                "⑤ Host=path",
                "CONNECT $target HTTP/1.1\r\nHost: $reqPath\r\nUser-Agent: Go-http-client/1.1\r\nProxy-Connection: Keep-Alive\r\n\r\n"
            )
            val pathHost = reqPath.removePrefix("@").substringBefore("/")
            if (pathHost.isNotBlank()) {
                variant(
                    (if (isZh) "⑥ 目标=" else "⑥ target=") + pathHost,
                    "CONNECT $pathHost:443 HTTP/1.1\r\nUser-Agent: Go-http-client/1.1\r\nProxy-Connection: Keep-Alive\r\n\r\n"
                )
            }

            Logs.d("HTTP handshake diag: $server:$port\n" + lines.joinToString("\n"))
            onMainDispatcher {
                AlertDialog.Builder(this@StandardV2RaySettingsActivity)
                    .setTitle((if (isZh) "HTTP 握手诊断 " else "HTTP handshake diag ") + "$server:$port")
                    .setMessage(lines.joinToString("\n"))
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        }
    }

    private fun updateView(network: String) {
        host.preference.isVisible = false
        path.preference.isVisible = false
        wsCategory.isVisible = false

        when (network) {
            "tcp" -> {
                host.preference.setTitle(R.string.http_host)
                path.preference.setTitle(R.string.http_path)
            }

            "http" -> {
                host.preference.setTitle(R.string.http_host)
                path.preference.setTitle(R.string.http_path)
                host.preference.isVisible = true
                path.preference.isVisible = true
            }

            "ws" -> {
                host.preference.setTitle(R.string.ws_host)
                path.preference.setTitle(R.string.ws_path)
                host.preference.isVisible = true
                path.preference.isVisible = true
                wsCategory.isVisible = true
            }

            "grpc" -> {
                path.preference.setTitle(R.string.grpc_service_name)
                path.preference.isVisible = true
            }

            "httpupgrade" -> {
                host.preference.setTitle(R.string.http_upgrade_host)
                path.preference.setTitle(R.string.http_upgrade_path)
                host.preference.isVisible = true
                path.preference.isVisible = true
            }
        }
    }

    private fun updateTls(tls: String) {
        val isTLS = "tls" in tls
        securityCategory.isVisible = isTLS
        tlsCamouflageCategory.isVisible = isTLS
        echCategory.isVisible = isTLS
    }

}
