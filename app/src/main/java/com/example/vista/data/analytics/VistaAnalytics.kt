package com.example.vista.data.analytics

import com.example.vista.BuildConfig
import com.example.vista.data.local.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class VistaAnalytics @Inject constructor(
    @Named("shared") private val client: OkHttpClient,
    private val preferencesManager: PreferencesManager
) {
    companion object {
        @Volatile
        var instance: VistaAnalytics? = null

        private const val TAG = "VistaAnalytics"
        private const val MAX_QUEUE = 256
        private const val MAX_BATCH = 16
        private const val BATCH_WINDOW_MS = 400L
        private const val MAX_PROPERTIES = 12
        private const val MAX_PROPERTY_LENGTH = 120
        private const val MAX_LABEL_LENGTH = 1_500
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<AnalyticsEvent>(MAX_QUEUE)

    private val enabled: Boolean = BuildConfig.VISTA_ANALYTICS_KEY.isNotBlank() &&
        BuildConfig.VISTA_ANALYTICS_BASE_URL.isNotBlank()

    @Volatile
    private var consentEnabled = false

    init {
        instance = this
        if (enabled) {
            scope.launch {
                preferencesManager.shareDiagnostics.collect { allowed ->
                    consentEnabled = allowed
                    if (!allowed) {
                        while (queue.tryReceive().getOrNull() != null) {
                        }
                    }
                }
            }
            scope.launch { flushLoop() }
        }
    }

    fun track(
        name: String,
        properties: Map<String, String> = emptyMap(),
        isGuest: Boolean = false
    ) {
        if (!enabled || !consentEnabled) return
        val payload = properties
            .map { (key, value) -> key.take(48) to value.take(MAX_PROPERTY_LENGTH) }
            .filter { (key, value) -> key.isNotBlank() && value.isNotBlank() }
            .take(MAX_PROPERTIES)
            .toMap()
        val event = AnalyticsEvent(
            name = name.take(64),
            properties = payload,
            isGuest = isGuest,
            appVersion = BuildConfig.VERSION_NAME,
            timestamp = System.currentTimeMillis()
        )
        if (queue.trySend(event).isFailure) {
            queue.tryReceive().getOrNull()
            queue.trySend(event)
        }
    }

    private suspend fun flushLoop() {
        while (true) {
            val batch = mutableListOf<AnalyticsEvent>()
            batch += queue.receive()
            val deadline = System.currentTimeMillis() + BATCH_WINDOW_MS
            while (batch.size < MAX_BATCH && System.currentTimeMillis() < deadline) {
                batch += queue.tryReceive().getOrNull() ?: break
            }
            for (event in batch) {
                sendEvent(event)
            }
        }
    }

    private suspend fun sendEvent(event: AnalyticsEvent) = withContext(Dispatchers.IO) {
        if (!consentEnabled) return@withContext
        runCatching {
            val label = event.properties.entries.joinToString(",") { (key, value) -> "$key=$value" }
                .take(MAX_LABEL_LENGTH)
            val body = JSONObject()
                .put("event", event.name)
                .put("label", label)
                .put("v", event.appVersion)
                .put("ts_ms", event.timestamp)
                .put("guest", event.isGuest)
                .put("uuid", preferencesManager.analyticsUuid())
                .toString()
            val request = Request.Builder()
                .url(BuildConfig.VISTA_ANALYTICS_BASE_URL.trimEnd('/') + "/api/collect")
                .addHeader("X-Vista-Analytics-Key", BuildConfig.VISTA_ANALYTICS_KEY)
                .post(body.toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "Collect failed HTTP ${response.code}")
                }
            }
        }.onFailure { error ->
            if (BuildConfig.DEBUG) android.util.Log.d(TAG, "Analytics send skipped", error)
        }
    }
}

data class AnalyticsEvent(
    val name: String,
    val properties: Map<String, String>,
    val isGuest: Boolean,
    val appVersion: String,
    val timestamp: Long
)
