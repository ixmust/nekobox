package moe.matsuri.nb4a.proxy.cns

import io.nekohasekai.sagernet.ktx.blankAsNull
import io.nekohasekai.sagernet.ktx.linkBuilder
import io.nekohasekai.sagernet.ktx.toLink
import io.nekohasekai.sagernet.ktx.urlSafe
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.JavaUtil
import nbhttp.HttpPatch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val DEFAULT_CNS_KEY = "Meng"
private const val DEFAULT_CNS_FLAG = "httpUDP"

fun parseCns(link: String): CnsBean {
    val trimmed = link.trim()
    val url = trimmed.replaceFirst("cns://", "https://").toHttpUrlOrNull()
        ?: error("invalid cns link $link")
    return CnsBean().apply {
        serverAddress = url.host
        fallbackIPv4 = url.queryParameter("fallback_ipv4")?.trim().orEmpty()
        serverPort = url.port
        name = url.fragment ?: ""
        password = when {
            url.password.isNotEmpty() -> url.password
            url.username.isNotEmpty() -> url.username
            else -> url.queryParameter("password") ?: ""
        }
        key = url.queryParameter("key")?.blankAsNull() ?: DEFAULT_CNS_KEY
        flag = url.queryParameter("flag")?.blankAsNull() ?: DEFAULT_CNS_FLAG
        udp = url.queryParameter("udp")?.let {
            it.equals("true", ignoreCase = true) || it == "1"
        } ?: false
        val rawHeaders = url.queryParameter("headers") ?: ""
        val hostParam = url.queryParameter("host")?.trim().orEmpty()
        headers = if (hostParam.isNotEmpty()) {
            val parsed = HttpPatch.parseHeaders(rawHeaders)
            val hasHost = parsed?.keys?.any { it.equals("Host", ignoreCase = true) } == true
            if (hasHost) rawHeaders
            else if (rawHeaders.isBlank()) "Host: $hostParam"
            else "Host: $hostParam\n$rawHeaders"
        } else {
            rawHeaders
        }
        initializeDefaultValues()
    }
}

fun CnsBean.toUri(): String {
    val builder = linkBuilder()
        .host(serverAddress)
        .port(serverPort ?: 23333)
    if (!password.isNullOrEmpty()) {
        builder.username(password)
    }
    val k = key?.blankAsNull()
    if (k != null && k != DEFAULT_CNS_KEY) {
        builder.addQueryParameter("key", k)
    }
    val f = flag?.blankAsNull()
    if (f != null && f != DEFAULT_CNS_FLAG) {
        builder.addQueryParameter("flag", f)
    }
    if (udp == true) {
        builder.addQueryParameter("udp", "1")
    }
    fallbackIPv4?.trim()?.blankAsNull()?.let {
        builder.addQueryParameter("fallback_ipv4", it)
    }
    headers?.blankAsNull()?.let {
        builder.addQueryParameter("headers", it)
    }
    if (!name.isNullOrBlank()) {
        builder.encodedFragment(name.urlSafe())
    }
    return builder.toLink("cns")
}

fun buildSingBoxOutboundCnsBean(bean: CnsBean): SingBoxOptions.CustomSingBoxOption {
    val map = LinkedHashMap<String, Any?>()
    map["type"] = "cns"
    map["server"] = bean.serverAddress
    bean.fallbackIPv4?.trim()?.blankAsNull()?.let { map["fallback_ipv4"] = it }
    map["server_port"] = bean.serverPort ?: 23333
    val k = bean.key?.blankAsNull() ?: DEFAULT_CNS_KEY
    map["key"] = k
    if (!bean.password.isNullOrEmpty()) {
        map["password"] = bean.password
    }
    val f = bean.flag?.blankAsNull() ?: DEFAULT_CNS_FLAG
    map["flag"] = f
    if (bean.udp == true) {
        map["udp"] = true
    }
    HttpPatch.parseHeaders(bean.headers)?.takeIf { it.isNotEmpty() }?.let {
        map["headers"] = it
    }
    return SingBoxOptions.CustomSingBoxOption(JavaUtil.gson.toJson(map))
}
