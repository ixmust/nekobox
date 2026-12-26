package moe.matsuri.nb4a.proxy.snell

import io.nekohasekai.sagernet.ktx.blankAsNull
import io.nekohasekai.sagernet.ktx.linkBuilder
import io.nekohasekai.sagernet.ktx.toLink
import io.nekohasekai.sagernet.ktx.urlSafe
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.JavaUtil
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

fun parseSnell(link: String): SnellBean {
    val url = link.replace("snell://", "https://").toHttpUrlOrNull()
        ?: error("invalid snell link $link")
    return SnellBean().apply {
        serverAddress = url.host
        serverPort = url.port
        name = url.fragment
        psk = url.username
        val ver = url.queryParameter("version")?.toIntOrNull() ?: 4
        version = ver
        if (ver == 4) {
            obfsMode = url.queryParameter("obfs") ?: "none"
            obfsHost = url.queryParameter("obfs-host") ?: ""
        } else {
            mode = url.queryParameter("mode") ?: "default"
            userKey = url.queryParameter("userkey") ?: ""
            reuse = url.queryParameter("reuse") == "true" || url.queryParameter("reuse") == "1"
        }
    }
}

fun SnellBean.toUri(): String {
    val builder = linkBuilder()
        .host(serverAddress)
        .port(serverPort)
        .username(psk ?: "")
    if (!name.isNullOrBlank()) {
        builder.encodedFragment(name.urlSafe())
    }
    val ver = version ?: 4
    builder.addQueryParameter("version", ver.toString())
    if (ver == 4) {
        obfsMode?.blankAsNull()?.let { builder.addQueryParameter("obfs", it) }
        obfsHost?.blankAsNull()?.let { builder.addQueryParameter("obfs-host", it) }
    } else {
        mode?.blankAsNull()?.let { builder.addQueryParameter("mode", it) }
        userKey?.blankAsNull()?.let { builder.addQueryParameter("userkey", it) }
        if (reuse == true) {
            builder.addQueryParameter("reuse", "true")
        }
    }
    return builder.toLink("snell")
}

fun buildSingBoxOutboundSnellBean(bean: SnellBean): SingBoxOptions.CustomSingBoxOption {
    val map = LinkedHashMap<String, Any?>()
    map["type"] = "snell"
    map["server"] = bean.serverAddress
    map["server_port"] = bean.serverPort
    val ver = bean.version ?: 4
    map["version"] = ver
    map["psk"] = bean.psk ?: ""
    if (ver == 4) {
        bean.obfsMode?.blankAsNull()?.let { map["obfs_mode"] = it }
        bean.obfsHost?.blankAsNull()?.let { map["obfs_host"] = it }
    } else {
        bean.mode?.blankAsNull()?.let { map["mode"] = it }
        bean.userKey?.blankAsNull()?.let { map["userkey"] = it }
        if (bean.reuse == true) {
            map["reuse"] = true
        }
    }
    return SingBoxOptions.CustomSingBoxOption(JavaUtil.gson.toJson(map))
}
