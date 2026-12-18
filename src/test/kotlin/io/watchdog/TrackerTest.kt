package io.watchdog

import org.junit.jupiter.api.Test
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.json.JSONObject

class TrackerTest {
    @Test
    fun wireFormat() {
        val tracker = Tracker("https://example.org/insights", "wd_demo", "Shop/1")
        val request = tracker.request("SortChanged", "/shop", mapOf("sort" to "price"))
        check(request.method == "POST" && request.header("Watchdog-Proxy-Key") == null)
        val buffer = Buffer()
        request.body!!.writeTo(buffer)
        val batch = JSONObject(buffer.readUtf8())
        check(batch.getString("site") == "wd_demo")
        val event = batch.getJSONArray("events").getJSONObject(0)
        check(event.getString("name") == "SortChanged")
        check(event.getJSONObject("props").getString("sort") == "price")
        check(runCatching { tracker.request("é".repeat(41), "/") }.isFailure)
        check(runCatching { tracker.request("pageview", "/?x") }.isFailure)
        check(runCatching { Tracker("http://example.org", "wd_demo", "Shop/1") }.isFailure)
    }

    @Test
    fun invalidCoroutineInput() {
        val tracker = Tracker("https://example.org/in", "wd_demo")
        runBlocking {
            check(runCatching { tracker.pageview("/#secret") }.exceptionOrNull() is IllegalArgumentException)
        }
    }
}
