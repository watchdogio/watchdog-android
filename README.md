# Watchdog for Android and Kotlin

Send a screen view or a custom action to your [Watchdog](https://watchdog.io) site. Each call submits one event and returns the HTTP status. Run the example only after consent and replace the sample values with your public site ID and your own HTTPS endpoint.

## Set up

Copy `Tracker.kt` into your app source set. Add `implementation("com.squareup.okhttp3:okhttp:4.12.0")` in the module dependencies and `<uses-permission android:name="android.permission.INTERNET" />` in the manifest. On the JVM add `org.json:json:20250517` as well. Android supplies org.json.

Configure [POST /insights](https://watchdog.io/docs/first-party#wire-contract-for-any-server) on your server. Keep the proxy key there. Use a fixed URL from trusted configuration. A native client typically sends no Origin header. For strict websites use a separate app site with relaxed origins. Never invent an Origin.

## Record an event

```kotlin
import io.watchdog.Tracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val tracker = Tracker("https://example.org/insights", "wd_YOUR_SITE_ID", "Store/1 (Android; Mobile)")

suspend fun onSort(): Int = withContext(Dispatchers.IO) {
    tracker.send("SortChanged", "/android/catalog", mapOf("sort" to "price"))
}
```

Calls block. Use a worker thread and catch IOException. For a screen view call `tracker.send("pageview", "/android/catalog")` from the same worker context. Avoid sending during every Compose recomposition.

Use `pageview` once per visible screen change. An action like `SortChanged` counts separately and does not extend the five-minute online window. Use stable paths without queries, fragments, user IDs or search terms. Keep labels and properties free of personal data. Watchdog stores them in your archive.

## Check delivery

| Result | Meaning |
| --- | --- |
| 202 | Accepted. Look for the path or action in Real-time. |
| 204 | Discarded. Do not retry. |
| 400 or 413 | Check JSON, UTF-8 byte limits and field names. |
| 403 or 404 | Check site, route, server key and origin settings. |
| Other status or network failure | Delivery is unconfirmed. Avoid automatic retries to prevent duplicates. |

The [collection guide](https://watchdog.io/docs/native-apps) covers the wire format. These calls represent the device sending them. A backend sending requests on behalf of visitors must follow the [proxy rules](https://watchdog.io/docs/first-party) to preserve visitor attribution.

## Test locally

With Kotlin, JDK 17+ and a classpath containing OkHttp, Okio and org.json, run

```sh
kotlinc Tracker.kt Test.kt -classpath "$CP" -d tests.jar
kotlin -classpath "tests.jar:$CP" TestKt
```
