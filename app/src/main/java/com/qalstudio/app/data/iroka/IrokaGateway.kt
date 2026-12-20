package com.qalstudio.app.data.iroka

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Versioned IROKA v1 gateway. Remote inference is opt-in; offline study remains the default. */
data class IrokaConsent(
    val providerId: String,
    val capability: String,
    val consentRecordId: String,
    val expiresAtEpochSeconds: Long
)

data class IrokaAssistRequest(
    val capability: String,
    val resource: String,
    val risk: String = "low",
    val classification: String = "internal",
    val prompt: String,
    val providerPreference: String = "local_only",
    val consent: IrokaConsent? = null
)

data class IrokaCitation(
    val sourceId: String,
    val locator: String,
    val excerpt: String?,
    val verification: String
)

data class IrokaDraft(
    val requestId: String,
    val correlationId: String,
    val providerId: String,
    val modelId: String,
    val content: String,
    val citations: List<IrokaCitation>,
    val origin: String,
    val requiresHumanReview: Boolean
)

sealed interface IrokaGatewayResult {
    data class Success(val draft: IrokaDraft) : IrokaGatewayResult
    data class Unavailable(val reason: String) : IrokaGatewayResult
    data object ConsentRequired : IrokaGatewayResult
}

/**
 * endpoint must be supplied by deployment configuration, never hard-coded to a guessed host.
 * The credential provider supplies a short-lived G01 bearer credential.
 */
class IrokaGateway(
    private val context: Context,
    private val endpoint: String,
    private val credentialProvider: suspend () -> String?
) {
    suspend fun assist(request: IrokaAssistRequest): IrokaGatewayResult {
        if (request.prompt.isBlank() || request.prompt.length > 32_768) {
            return IrokaGatewayResult.Unavailable("Request is empty or exceeds the 32 KiB limit.")
        }
        if (request.providerPreference == "consented_external") {
            val consent = request.consent ?: return IrokaGatewayResult.ConsentRequired
            if (consent.capability != request.capability ||
                consent.expiresAtEpochSeconds <= System.currentTimeMillis() / 1000L ||
                request.classification == "confidential" ||
                request.classification == "restricted"
            ) return IrokaGatewayResult.ConsentRequired
        }
        val token = credentialProvider()?.takeIf { it.isNotBlank() }
            ?: return IrokaGatewayResult.Unavailable("A valid IROKA credential is not available.")
        return withContext(Dispatchers.IO) {
            runCatching {
                val requestId = UUID.randomUUID().toString()
                val correlationId = UUID.randomUUID().toString()
                val url = URL(endpoint.trimEnd('/') + "/v1/assist")
                require(url.protocol == "https" || url.host == "10.0.2.2" || url.host == "localhost") {
                    "IROKA endpoint must use HTTPS outside local development."
                }
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8_000
                    readTimeout = 45_000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("X-Request-Id", requestId)
                    setRequestProperty("X-Correlation-Id", correlationId)
                }
                try {
                    val body = JSONObject().apply {
                        put("api_version", "v1")
                        put("capability", request.capability)
                        put("resource", request.resource)
                        put("risk", request.risk)
                        put("classification", request.classification)
                        put("prompt", request.prompt)
                        put("provider_preference", request.providerPreference)
                        request.consent?.let { c ->
                            put("consent", JSONObject().apply {
                                put("provider_id", c.providerId)
                                put("capability", c.capability)
                                put("consent_record_id", c.consentRecordId)
                                put("expires_at", c.expiresAtEpochSeconds)
                            })
                        }
                    }
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) {
                        return@runCatching IrokaGatewayResult.Unavailable("IROKA returned HTTP $code.")
                    }
                    val json = JSONObject(raw)
                    require(json.optString("api_version") == "v1")
                    require(json.optString("origin") == "IROKA_MODEL_DRAFT")
                    require(json.optBoolean("requires_human_review"))
                    val citationsJson = json.optJSONArray("citations") ?: JSONArray()
                    val citations = (0 until citationsJson.length()).map { i ->
                        val c = citationsJson.getJSONObject(i)
                        IrokaCitation(c.getString("source_id"), c.getString("locator"),
                            c.optString("excerpt").takeUnless { it == "null" }, c.getString("verification"))
                    }
                    IrokaGatewayResult.Success(
                        IrokaDraft(json.getString("request_id"), json.getString("correlation_id"),
                            json.getString("provider_id"), json.getString("model_id"),
                            json.getString("content"), citations, json.getString("origin"),
                            json.getBoolean("requires_human_review"))
                    )
                } finally {
                    connection.disconnect()
                }
            }.getOrElse { IrokaGatewayResult.Unavailable(it.message ?: "IROKA request failed.") }
        }
    }
}
