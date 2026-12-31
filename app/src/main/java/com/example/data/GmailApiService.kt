package com.example.data

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "GmailApiService"
private const val GMAIL_BASE = "https://gmail.googleapis.com/gmail/v1/users/me"
const val AI_LABEL_ROOT = "AI ORGANISATION"

enum class GmailErrorKind {
    UNAUTHORIZED,
    FORBIDDEN,
    HISTORY_EXPIRED,
    RATE_LIMITED,
    NETWORK,
    OTHER,
}

class GmailApiException(
    val kind: GmailErrorKind,
    val httpCode: Int = 0,
    message: String,
) : Exception(message)

data class GmailUserProfile(
    val emailAddress: String,
    val messagesTotal: Int,
    val threadsTotal: Int,
    val historyId: String,
)

data class GmailListPage(
    val messageIds: List<String>,
    val nextPageToken: String?,
    val resultSizeEstimate: Int,
)

data class GmailHistoryResult(
    val addedMessageIds: List<String>,
    val latestHistoryId: String?,
)

data class RawGmailMessage(
    val id: String,
    val threadId: String,
    val sender: String,
    val recipients: String,
    val cc: String,
    val subject: String,
    val snippet: String,
    val body: String,
    val dateHeader: String,
    val labelIds: List<String>,
    val attachmentNames: List<String>,
    val isUnread: Boolean,
    val isImportant: Boolean,
) {
    val gmailUrl: String get() = "https://mail.google.com/mail/u/0/#all/$threadId"
}

/**
 * Full official Gmail REST API v1 client.
 * - Supports full-mailbox pagination (in:anywhere -in:trash)
 * - Supports incremental History API sync (history.list)
 * - Creates & applies nested "AI ORGANISATION/<Label>" labels via batchModify
 * - Never permanently deletes messages and never logs tokens or email bodies
 * - Retries HTTP 429 / 503 with exponential backoff honoring Retry-After
 */
class GmailApiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private suspend fun executeWithRetry(buildRequest: () -> Request): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            var attempt = 0
            var lastError: Exception? = null
            while (attempt < 3) {
                try {
                    client.newCall(buildRequest()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) return@withContext resp.code to body
                        if (resp.code == 429 || resp.code == 503 || resp.code == 500) {
                            val retryAfterSec = resp.header("Retry-After")?.toLongOrNull() ?: (1L shl attempt)
                            if (attempt < 2) {
                                delay((retryAfterSec.coerceIn(1L, 8L)) * 1000L)
                                attempt++
                                continue
                            }
                        }
                        throw classifyHttpError(resp, body)
                    }
                } catch (e: GmailApiException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < 2) {
                        delay(600L * (attempt + 1))
                        attempt++
                    } else {
                        throw GmailApiException(GmailErrorKind.NETWORK, 0, e.localizedMessage ?: "Network unavailable")
                    }
                }
            }
            throw GmailApiException(GmailErrorKind.NETWORK, 0, lastError?.localizedMessage ?: "Request failed")
        }

    private fun classifyHttpError(resp: Response, rawBody: String): GmailApiException {
        val msg = extractErrorMessage(rawBody)
        val kind = when (resp.code) {
            401 -> GmailErrorKind.UNAUTHORIZED
            403 -> if (msg.contains("rate", ignoreCase = true) || msg.contains("quota", ignoreCase = true)) {
                GmailErrorKind.RATE_LIMITED
            } else GmailErrorKind.FORBIDDEN
            404 -> GmailErrorKind.HISTORY_EXPIRED
            429 -> GmailErrorKind.RATE_LIMITED
            else -> GmailErrorKind.OTHER
        }
        return GmailApiException(kind, resp.code, "Gmail API ${resp.code}: $msg")
    }

    suspend fun getProfile(accessToken: String): Result<GmailUserProfile> = runCatching {
        val (_, raw) = executeWithRetry {
            Request.Builder()
                .url("$GMAIL_BASE/profile")
                .header("Authorization", "Bearer $accessToken")
                .build()
        }
        val obj = JSONObject(raw)
        GmailUserProfile(
            emailAddress = obj.optString("emailAddress").trim().lowercase(),
            messagesTotal = obj.optInt("messagesTotal", 0),
            threadsTotal = obj.optInt("threadsTotal", 0),
            historyId = obj.optString("historyId"),
        )
    }

    /**
     * Paginates across ALL accessible mailbox messages (inbox, sent, archived, important, starred,
     * promotions, social, updates, custom labels) excluding Trash.
     */
    suspend fun listMessagesPage(
        accessToken: String,
        pageToken: String? = null,
        maxResults: Int = 50,
        query: String = "in:anywhere -in:trash",
    ): Result<GmailListPage> = runCatching {
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val tokenParam = if (!pageToken.isNullOrBlank()) "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else ""
        val url = "$GMAIL_BASE/messages?maxResults=${maxResults.coerceIn(1, 100)}&q=$encodedQuery$tokenParam"
        val (_, raw) = executeWithRetry {
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .build()
        }
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("messages")
        val ids = if (arr != null) {
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("id")?.takeIf(String::isNotBlank) }
        } else emptyList()
        GmailListPage(
            messageIds = ids,
            nextPageToken = obj.optString("nextPageToken").ifBlank { null },
            resultSizeEstimate = obj.optInt("resultSizeEstimate", ids.size),
        )
    }

    suspend fun searchMessageIds(
        accessToken: String,
        gmailQuery: String,
        maxResults: Int = 25,
    ): Result<List<String>> = listMessagesPage(
        accessToken = accessToken,
        pageToken = null,
        maxResults = maxResults,
        query = gmailQuery.ifBlank { "in:anywhere -in:trash" },
    ).map { it.messageIds }

    /**
     * Incremental sync via Gmail History API to detect only newly arrived/changed messages
     * without re-scanning historical mail.
     */
    suspend fun listHistorySince(
        accessToken: String,
        startHistoryId: String,
    ): Result<GmailHistoryResult> = runCatching {
        val added = linkedSetOf<String>()
        var pageToken: String? = null
        var latestHistoryId: String? = startHistoryId
        var pages = 0
        do {
            val tokenParam = if (!pageToken.isNullOrBlank()) "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else ""
            val url = "$GMAIL_BASE/history?startHistoryId=${URLEncoder.encode(startHistoryId, "UTF-8")}&historyTypes=messageAdded$tokenParam"
            val (_, raw) = executeWithRetry {
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .build()
            }
            val obj = JSONObject(raw)
            obj.optString("historyId").takeIf { it.isNotBlank() }?.let { latestHistoryId = it }
            val historyArr = obj.optJSONArray("history")
            if (historyArr != null) {
                for (i in 0 until historyArr.length()) {
                    val rec = historyArr.optJSONObject(i) ?: continue
                    val addedArr = rec.optJSONArray("messagesAdded") ?: continue
                    for (j in 0 until addedArr.length()) {
                        val msgId = addedArr.optJSONObject(j)?.optJSONObject("message")?.optString("id")
                        if (!msgId.isNullOrBlank()) added.add(msgId)
                    }
                }
            }
            pageToken = obj.optString("nextPageToken").ifBlank { null }
            pages++
        } while (pageToken != null && pages < 5)
        GmailHistoryResult(added.toList(), latestHistoryId)
    }

    suspend fun getMessage(accessToken: String, messageId: String): Result<RawGmailMessage> = runCatching {
        val (_, raw) = executeWithRetry {
            Request.Builder()
                .url("$GMAIL_BASE/messages/$messageId?format=full")
                .header("Authorization", "Bearer $accessToken")
                .build()
        }
        parseRawMessage(JSONObject(raw), messageId)
    }

    suspend fun getThread(accessToken: String, threadId: String): Result<List<RawGmailMessage>> = runCatching {
        val (_, raw) = executeWithRetry {
            Request.Builder()
                .url("$GMAIL_BASE/threads/$threadId?format=full")
                .header("Authorization", "Bearer $accessToken")
                .build()
        }
        val arr = JSONObject(raw).optJSONArray("messages") ?: return@runCatching emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val m = arr.optJSONObject(i) ?: return@mapNotNull null
            parseRawMessage(m, m.optString("id"))
        }
    }

    private fun parseRawMessage(obj: JSONObject, fallbackId: String): RawGmailMessage {
        val id = obj.optString("id").ifBlank { fallbackId }
        val threadId = obj.optString("threadId").ifBlank { id }
        val payload = obj.optJSONObject("payload")
        val headers = payload?.optJSONArray("headers") ?: JSONArray()
        var sender = ""
        var recipients = ""
        var cc = ""
        var subject = ""
        var date = ""
        for (i in 0 until headers.length()) {
            val h = headers.optJSONObject(i) ?: continue
            when (h.optString("name").lowercase()) {
                "from" -> sender = h.optString("value")
                "to" -> recipients = h.optString("value")
                "cc" -> cc = h.optString("value")
                "subject" -> subject = h.optString("value")
                "date" -> date = h.optString("value")
            }
        }
        val labelsArr = obj.optJSONArray("labelIds")
        val labels = if (labelsArr != null) {
            (0 until labelsArr.length()).mapNotNull { labelsArr.optString(it).takeIf(String::isNotBlank) }
        } else emptyList()
        val attachments = mutableListOf<String>()
        collectAttachmentNames(payload, attachments)

        val snippet = obj.optString("snippet", "")
        val body = extractPlainText(payload).ifBlank { snippet }
        return RawGmailMessage(
            id = id,
            threadId = threadId,
            sender = sender.ifBlank { "unknown@sender" },
            recipients = recipients,
            cc = cc,
            subject = subject.ifBlank { "(No Subject)" },
            snippet = snippet,
            body = body.take(8000),
            dateHeader = date.ifBlank { "Recent" },
            labelIds = labels,
            attachmentNames = attachments.distinct().take(20),
            isUnread = "UNREAD" in labels,
            isImportant = "IMPORTANT" in labels || "STARRED" in labels,
        )
    }

    suspend fun loadLabelsMap(accessToken: String): Result<MutableMap<String, String>> = runCatching {
        val (_, raw) = executeWithRetry {
            Request.Builder()
                .url("$GMAIL_BASE/labels")
                .header("Authorization", "Bearer $accessToken")
                .build()
        }
        val map = mutableMapOf<String, String>()
        val arr = JSONObject(raw).optJSONArray("labels")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val l = arr.optJSONObject(i) ?: continue
                val name = l.optString("name")
                val id = l.optString("id")
                if (name.isNotBlank() && id.isNotBlank()) map[name] = id
            }
        }
        map
    }

    suspend fun ensureLabel(
        accessToken: String,
        categoryLabel: String,
        cachedLabels: MutableMap<String, String>,
    ): Result<String> = runCatching {
        if (cachedLabels.isEmpty()) {
            cachedLabels.putAll(loadLabelsMap(accessToken).getOrThrow())
        }
        // Ensure root parent label "AI ORGANISATION" exists cleanly
        if (AI_LABEL_ROOT !in cachedLabels) {
            createRawLabel(accessToken, AI_LABEL_ROOT)?.let { cachedLabels[AI_LABEL_ROOT] = it }
        }
        val fullName = "$AI_LABEL_ROOT/$categoryLabel"
        cachedLabels[fullName]?.let { return@runCatching it }
        val existingCaseInsensitive = cachedLabels.entries.firstOrNull { it.key.equals(fullName, ignoreCase = true) }
        if (existingCaseInsensitive != null) return@runCatching existingCaseInsensitive.value

        val id = createRawLabel(accessToken, fullName)
            ?: throw GmailApiException(GmailErrorKind.OTHER, 0, "Failed to create Gmail label $fullName")
        cachedLabels[fullName] = id
        id
    }

    private suspend fun createRawLabel(accessToken: String, name: String): String? {
        val bodyJson = JSONObject()
            .put("name", name)
            .put("labelListVisibility", "labelShow")
            .put("messageListVisibility", "show")
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        return runCatching {
            val (_, raw) = executeWithRetry {
                Request.Builder()
                    .url("$GMAIL_BASE/labels")
                    .header("Authorization", "Bearer $accessToken")
                    .post(bodyJson)
                    .build()
            }
            JSONObject(raw).optString("id").ifBlank { null }
        }.getOrNull()
    }

    /**
     * Applies labels in batches (up to 1000 IDs per Gmail API call) without deleting, archiving,
     * or altering existing user labels unless explicitly requested.
     */
    suspend fun batchModifyLabels(
        accessToken: String,
        messageIds: List<String>,
        addLabelIds: List<String> = emptyList(),
        removeLabelIds: List<String> = emptyList(),
    ): Result<Unit> = runCatching {
        if (messageIds.isEmpty() || (addLabelIds.isEmpty() && removeLabelIds.isEmpty())) return@runCatching
        messageIds.chunked(500).forEach { chunk ->
            val payload = JSONObject()
                .put("ids", JSONArray(chunk))
                .put("addLabelIds", JSONArray(addLabelIds))
                .put("removeLabelIds", JSONArray(removeLabelIds))
                .toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            executeWithRetry {
                Request.Builder()
                    .url("$GMAIL_BASE/messages/batchModify")
                    .header("Authorization", "Bearer $accessToken")
                    .post(payload)
                    .build()
            }
        }
    }

    suspend fun applyLabelToMessage(accessToken: String, messageId: String, labelId: String): Result<Unit> =
        batchModifyLabels(accessToken, listOf(messageId), addLabelIds = listOf(labelId))

    suspend fun setMessageReadState(accessToken: String, messageId: String, isRead: Boolean): Result<Unit> =
        if (isRead) batchModifyLabels(accessToken, listOf(messageId), removeLabelIds = listOf("UNREAD"))
        else batchModifyLabels(accessToken, listOf(messageId), addLabelIds = listOf("UNREAD"))

    suspend fun setMessageImportantState(accessToken: String, messageId: String, important: Boolean): Result<Unit> =
        if (important) batchModifyLabels(accessToken, listOf(messageId), addLabelIds = listOf("IMPORTANT"))
        else batchModifyLabels(accessToken, listOf(messageId), removeLabelIds = listOf("IMPORTANT"))

    /**
     * Sends a reply ONLY after explicit user review & approval in the UI.
     */
    suspend fun sendApprovedReply(
        accessToken: String,
        toEmail: String,
        subject: String,
        bodyText: String,
        threadId: String?,
    ): Result<String> = runCatching {
        val safeSubject = if (subject.startsWith("Re:", ignoreCase = true)) subject else "Re: $subject"
        val rfc822 = buildString {
            append("To: ${toEmail.trim()}\r\n")
            append("Subject: $safeSubject\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n\r\n")
            append(bodyText.trim())
        }
        val encoded = Base64.encodeToString(rfc822.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val payloadObj = JSONObject().put("raw", encoded)
        if (!threadId.isNullOrBlank()) payloadObj.put("threadId", threadId)
        val reqBody = payloadObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val (_, raw) = executeWithRetry {
            Request.Builder()
                .url("$GMAIL_BASE/messages/send")
                .header("Authorization", "Bearer $accessToken")
                .post(reqBody)
                .build()
        }
        JSONObject(raw).optString("id")
    }

    suspend fun revokeAccessToken(accessToken: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://oauth2.googleapis.com/revoke?token=${URLEncoder.encode(accessToken, "UTF-8")}")
                .post("".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            Log.w(TAG, "Token revoke request failed cleanly")
            false
        }
    }

    private fun collectAttachmentNames(payload: JSONObject?, out: MutableList<String>) {
        if (payload == null) return
        val filename = payload.optString("filename")
        if (filename.isNotBlank()) out.add(filename.take(120))
        val parts = payload.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            collectAttachmentNames(parts.optJSONObject(i), out)
        }
    }

    private fun extractPlainText(payload: JSONObject?): String {
        if (payload == null) return ""
        val mime = payload.optString("mimeType")
        val data = payload.optJSONObject("body")?.optString("data").orEmpty()
        if (mime == "text/plain" && data.isNotBlank()) {
            return decodeBase64Url(data)
        }
        val parts = payload.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val p = parts.optJSONObject(i) ?: continue
                val found = extractPlainText(p)
                if (found.isNotBlank()) return found
            }
        }
        if (data.isNotBlank()) {
            return stripHtml(decodeBase64Url(data))
        }
        return ""
    }

    private fun decodeBase64Url(encoded: String): String = try {
        val bytes = Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        String(bytes, Charsets.UTF_8)
    } catch (_: Exception) {
        ""
    }

    private fun stripHtml(html: String): String =
        html.replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun extractErrorMessage(raw: String): String = try {
        JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty().ifBlank { raw.take(140) }
    } catch (_: Exception) {
        raw.take(140)
    }
}
