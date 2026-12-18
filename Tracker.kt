package io.watchdog

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class Tracker(endpoint: String, private val site: String, private val userAgent: String) {
    private val url = endpoint.toHttpUrl()

    init {
        require(url.isHttps && url.username.isEmpty() && url.password.isEmpty())
        require(url.query == null && url.fragment == null && site.isNotBlank())
        require(userAgent.isNotBlank() && userAgent.none { it.isISOControl() })
    }

    private companion object {
        val http = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    internal fun request(name: String, path: String, props: Map<String, String> = emptyMap()): Request {
        require(name.isNotBlank() && name.none { it.isISOControl() } && name.toByteArray().size <= 80)
        require(path.startsWith("/") && path.toByteArray().size <= 1024)
        require(path.none { it.isISOControl() || it == '?' || it == '#' })
        val properties = JSONObject(props)
        require(properties.toString().toByteArray().size <= 2048)
        val event = JSONObject().put("name", name).put("path", path).put("props", properties)
        val bytes = JSONObject().put("site", site).put("events", JSONArray().put(event))
            .toString().toByteArray()
        require(bytes.size <= 32768)
        return Request.Builder().url(url).header("User-Agent", userAgent)
            .post(bytes.toRequestBody("text/plain;charset=UTF-8".toMediaType())).build()
    }

    fun send(name: String, path: String, props: Map<String, String> = emptyMap()): Int =
        http.newCall(request(name, path, props)).execute().use { it.code }
}
