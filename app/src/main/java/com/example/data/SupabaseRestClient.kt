package com.example.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.net.URLEncoder

/**
 * Authenticated PostgREST transport for the EMPYR app schema.
 *
 * Firebase remains the identity provider. Every request uses the current Firebase
 * ID token as the bearer token; the Supabase publishable key is only the project
 * identifier and grants no data access by itself. RLS remains the authorization layer.
 *
 * This transport deliberately does not expose service-role credentials or bypass RLS.
 */
internal class SupabaseRestClient(
    private val auth: FirebaseAuth,
) {
    companion object {
        private const val BASE_URL = "https://zdcwyzkkhkhzsykrkwwy.supabase.co"
        private const val PUBLISHABLE_KEY = "sb_publishable_VoZRNB-cmtqN2IsHwT9ctg_r-l0IQRi"
        private const val SCHEMA = "empyr_app"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
        private val DNS_RETRY_DELAYS_MS = longArrayOf(500L, 1_500L, 3_000L)
    }

    suspend fun select(
        table: String,
        filters: Map<String, String> = emptyMap(),
        select: String = "*",
        order: String? = null,
        limit: Int? = null,
    ): JSONArray = requestJson(
        method = "GET",
        table = table,
        query = buildMap {
            put("select", select)
            filters.forEach { (key, value) -> put(key, value) }
            order?.let { put("order", it) }
            limit?.let { put("limit", it.coerceIn(1, 1000).toString()) }
        },
    ) as? JSONArray ?: throw IOException("Supabase returned an unexpected response type.")

    suspend fun insert(table: String, row: JSONObject, onProgress: ((Int) -> Unit)? = null): JSONArray =
        requestJson("POST", table, body = row, prefer = "return=representation", onProgress = onProgress) as? JSONArray
            ?: throw IOException("Supabase returned an unexpected response type.")

    suspend fun upsert(
        table: String,
        row: JSONObject,
        onConflict: String? = null,
    ): JSONArray {
        val query = buildMap {
            onConflict?.let { put("on_conflict", it) }
        }
        return requestJson(
            method = "POST",
            table = table,
            query = query,
            body = row,
            prefer = "resolution=merge-duplicates,return=representation",
        ) as? JSONArray ?: throw IOException("Supabase returned an unexpected response type.")
    }

    suspend fun update(
        table: String,
        filters: Map<String, String>,
        patch: JSONObject,
    ): JSONArray = requestJson(
        method = "PATCH",
        table = table,
        query = filters,
        body = patch,
        prefer = "return=representation",
    ) as? JSONArray ?: throw IOException("Supabase returned an unexpected response type.")

    suspend fun delete(
        table: String,
        filters: Map<String, String>,
    ): JSONArray = requestJson(
        method = "DELETE",
        table = table,
        query = filters,
        prefer = "return=representation",
    ) as? JSONArray ?: throw IOException("Supabase returned an unexpected response type.")

    suspend fun rpc(functionName: String, args: JSONObject): JSONObject =
        requestJson(
            method = "POST",
            table = functionName,
            body = args,
            rpc = true,
        ) as? JSONObject ?: throw IOException("Supabase returned an unexpected RPC response type.")

    private suspend fun requestJson(
        method: String,
        table: String,
        query: Map<String, String> = emptyMap(),
        body: JSONObject? = null,
        prefer: String? = null,
        rpc: Boolean = false,
        onProgress: ((Int) -> Unit)? = null,
    ): Any = withContext(Dispatchers.IO) {
        require(table.matches(Regex("^[a-z][a-z0-9_]{0,62}$"))) {
            if (rpc) "Invalid EMPYR RPC name." else "Invalid EMPYR table name."
        }
        val resource = if (rpc) "rpc/$table" else table
        val token = auth.currentUser?.getIdToken(false)?.await()?.token
            ?: throw IllegalStateException("Please sign in before accessing EMPYR CONNECT.")
        val queryString = query.entries.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }
        val endpoint = "$BASE_URL/rest/v1/$resource" +
            if (queryString.isBlank()) "" else "?$queryString"
        var attempt = 0
        while (true) {
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("apikey", PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $token")
                val requestSchema = if (rpc) "public" else SCHEMA
                setRequestProperty("Accept-Profile", requestSchema)
                setRequestProperty("Content-Profile", requestSchema)
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                if (prefer != null) setRequestProperty("Prefer", prefer)
            }
            try {
                if (body != null) {
                val bytes = body.toString().toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { output ->
                    val chunkSize = 16 * 1024
                    var offset = 0
                    onProgress?.invoke(1)
                    while (offset < bytes.size) {
                        val count = minOf(chunkSize, bytes.size - offset)
                        output.write(bytes, offset, count)
                        offset += count
                        onProgress?.invoke((offset * 100L / bytes.size.coerceAtLeast(1)).toInt().coerceIn(1, 99))
                    }
                    output.flush()
                }
                onProgress?.invoke(100)
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val error = runCatching { JSONObject(response) }.getOrNull()
                val message = error?.optString("message").orEmpty()
                val details = error?.optString("details").orEmpty()
                val hint = error?.optString("hint").orEmpty()
                val code = error?.optString("code").orEmpty()
                val diagnostic = listOf(message, details, hint)
                    .filter { it.isNotBlank() && it != "null" }
                    .distinct()
                    .joinToString(" ")
                val safeCode = code.takeIf { it.matches(Regex("^[A-Z0-9]{2,12}$")) }
                    ?.let { " [$it]" }.orEmpty()
                val fallback = response.takeIf { it.isNotBlank() && !it.trimStart().startsWith("{") }
                    ?.take(300)
                throw IOException(
                    "Supabase request failed (HTTP $status)$safeCode: " +
                        diagnostic.ifBlank { fallback ?: "No error details were returned." }
                )
            }
                when {
                    response.isBlank() -> return@withContext JSONArray()
                    response.trimStart().startsWith("[") -> return@withContext JSONArray(response)
                    response.trimStart().startsWith("{") -> return@withContext JSONObject(response)
                    else -> return@withContext response
                }
            } catch (error: UnknownHostException) {
                // DNS failures happen before an HTTP request reaches Supabase, so retrying
                // is safe for reads and writes alike. Keep the retry window short.
                if (attempt >= DNS_RETRY_DELAYS_MS.size) throw error
                kotlinx.coroutines.delay(DNS_RETRY_DELAYS_MS[attempt])
                attempt += 1
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
}
