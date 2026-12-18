# Watchdog for Android and Kotlin

[![GitHub v0.1.1](https://img.shields.io/badge/GitHub-v0.1.1-24292f)](https://github.com/watchdogio/watchdog-android/releases/tag/v0.1.1) [![Maven Central pending](https://img.shields.io/badge/Maven%20Central-pending-966100)](#install)

Track screen views and actions from Android with cancellable Kotlin coroutines and OkHttp.

## Install

Maven Central publication is pending. [Download the v0.1.1 source](https://github.com/watchdogio/watchdog-android/archive/refs/tags/v0.1.1.zip), extract it and run `mvn install` in the extracted directory with Maven 3.9 and JDK 17. Add `mavenLocal()` to the dependency repositories in `settings.gradle.kts` for the local build.

Use Android API 21+ and a Kotlin 2.2 compatible build. With `mavenCentral()` enabled, add the dependency in the app module's `build.gradle.kts`.

```kotlin
dependencies {
    implementation("io.watchdog:watchdog-android:0.1.1")
}
```

Add the permission directly under `<manifest>` in `AndroidManifest.xml`.

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Android provides `org.json`. For a JVM-only test target add `testImplementation("org.json:json:20250517")`.

## Record a view and an action

Use your public site ID and your own [first-party HTTPS endpoint](https://watchdog.io/docs/first-party#wire-contract-for-any-server). Keep the proxy key on the server. Run these calls only after consent.

```kotlin
import io.watchdog.Tracker

class CatalogAnalytics {
    private val tracker = Tracker(
        "https://example.org/insights",
        "wd_YOUR_SITE_ID",
        "Store/1 (Android)"
    )

    suspend fun visible() = tracker.pageview("/android/catalog")

    suspend fun onSort() =
        tracker.track("SortChanged", "/android/catalog", mapOf("sort" to "price"))
}
```

The optional user agent should identify your application without including a device ID. Use string properties. Suspending calls use OkHttp's asynchronous dispatcher. Cancelling the coroutine cancels the network call. The blocking `send` method is for background workers only.

### Jetpack Compose

Call once per visible destination, after consent, using a stable navigation entry ID as the effect key. Never send the entry ID to Watchdog.

```kotlin
@androidx.compose.runtime.Composable
fun CatalogView(entryId: String, analytics: CatalogAnalytics) {
    androidx.compose.runtime.LaunchedEffect(entryId) {
        try {
            val status = analytics.visible()
            if (status != 202) android.util.Log.d("Analytics", "HTTP $status")
        } catch (e: java.io.IOException) {
            android.util.Log.d("Analytics", "Delivery unknown")
        }
    }
}
```

Trigger `onSort()` from the sort handler. Invalid event arguments raise `IllegalArgumentException`. Avoid catching coroutine cancellation as a network error.

## What gets counted

Send one `pageview` per visible screen change. A custom action such as `SortChanged` counts separately and does not extend the five-minute online window. Use stable paths like `/catalog` without queries, fragments or customer IDs. Properties are stored in your archive. Leave personal information out.

Names must be nonblank and fit in 80 UTF-8 bytes. Paths start with `/` and fit in 1,024 bytes. Serialized properties have a 2,048-byte limit. The entire request must fit in 32,768 bytes.

| Result | How to handle it |
| --- | --- |
| 202 | Accepted. Check the screen or action in Real-time. |
| 204 | Dropped. Do not retry. |
| 400 or 413 | Check field names, types and UTF-8 sizes. |
| 403 or 404 | Check your site ID, proxy route, key and origin policy. |
| Other status or transport failure | Delivery is uncertain. Replaying the event can double count it. |

Requests describe the device making the call. Native apps usually omit `Origin`. For strict websites, use a separate app site with relaxed origins. Never fabricate an origin. For server-side forwarding, follow the [proxy rules](https://watchdog.io/docs/first-party) to preserve visitor attribution. See the [collection guide](https://watchdog.io/docs/native-apps) for the wire format.

## Development

Run `mvn clean verify` with Maven 3.9 and JDK 17. The build runs the offline tests and creates binary, sources and API documentation JARs.

## License

[MIT](https://github.com/watchdogio/watchdog-android/blob/v0.1.1/LICENSE) · Copyright 2026 Watchdog.io
