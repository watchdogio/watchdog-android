package io.watchdog

import java.io.IOException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Reusable Android tracker. Use [track] or [pageview] from a coroutine. */
class Tracker(
    endpoint: String,
    private val site: String,
    private val userAgent: String = "WatchdogAndroid/1"
) {
    private val url = endpoint.toHttpUrl()

    init {
        require(endpoint.none { it.isWhitespace() || it.isISOControl() || it == '\\' })
        require(url.isHttps && url.username.isEmpty() && url.password.isEmpty())
        require(url.query == null && url.fragment == null && site.isNotBlank() && site.none { it.isISOControl() })
        require(userAgent.isNotBlank() && userAgent.all { it.code in 32..126 })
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

    /** Blocking variant for worker threads. Returns the HTTP status. */
    fun send(name: String, path: String, props: Map<String, String> = emptyMap()): Int =
        http.newCall(request(name, path, props)).execute().use { it.code }

    /** Record a visible screen change. */
    suspend fun pageview(path: String): Int = track("pageview", path)

    /** Send an action asynchronously. Coroutine cancellation also cancels the OkHttp call. */
    suspend fun track(name: String, path: String, props: Map<String, String> = emptyMap()): Int {
        val call = http.newCall(request(name, path, props))
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWith(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    val status = response.use { it.code }
                    continuation.resumeWith(Result.success(status))
                }
            })
        }
    }
}
