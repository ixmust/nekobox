package io.nekohasekai.sagernet.fmt.http

import io.nekohasekai.sagernet.fmt.v2ray.isTLS
import io.nekohasekai.sagernet.fmt.v2ray.setTLS
import io.nekohasekai.sagernet.ktx.urlSafe
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

fun parseHttp(link: String): HttpBean {
    val httpUrl = link.toHttpUrlOrNull() ?: error("Invalid http(s) link: $link")

    if (httpUrl.encodedPath != "/") error("Not http proxy")

    return HttpBean().apply {
        serverAddress = httpUrl.host
        serverPort = httpUrl.port
        username = httpUrl.username
        password = httpUrl.password
        sni = httpUrl.queryParameter("sni")
        name = httpUrl.fragment
        setTLS(httpUrl.scheme == "https")
        path = httpUrl.queryParameter("path") ?: ""
        headers = httpUrl.queryParameter("headers") ?: ""
        delHost = httpUrl.queryParameter("del_host")?.let {
            it != "0" && !it.equals("false", ignoreCase = true)
        } ?: false
    }
}

fun HttpBean.toUri(): String {
    val builder = HttpUrl.Builder().scheme(if (isTLS()) "https" else "http").host(serverAddress)

    val port = serverPort
    if (port != null && port in 1..65535) {
        builder.port(port)
    }

    if (!username.isNullOrBlank()) {
        builder.username(username)
    }
    if (!password.isNullOrBlank()) {
        builder.password(password)
    }
    if (!sni.isNullOrBlank()) {
        builder.addQueryParameter("sni", sni)
    }
    if (!path.isNullOrBlank()) {
        builder.addQueryParameter("path", path)
    }
    if (!headers.isNullOrBlank()) {
        builder.addQueryParameter("headers", headers)
    }
    if (delHost == true) {
        builder.addQueryParameter("del_host", "1")
    }
    if (!name.isNullOrBlank()) {
        builder.encodedFragment(name.urlSafe())
    }

    return builder.toString()
}
