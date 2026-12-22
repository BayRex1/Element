package elemsocial.com.feature.main.presentation

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

internal data class LegacyMessengerChat(
    val id: Int,
    val name: String,
    val username: String,
    val avatar: String?,
    val lastMessage: String
)

internal data class LegacyMessengerMessage(
    val from: Int,
    val to: Int,
    val text: String,
    val time: String
)

internal class MessengerApi(sessionKey: String) {
    private val sessionKey = sessionKey.trim()
    private val client = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun requestUrl(function: String) =
        "${BASE_URL}/System/Scripts/Messager.php?F=$function"

    private suspend fun call(
        function: String,
        fields: Map<String, String> = emptyMap(),
        get: Boolean = false,
        allowEmpty: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        if (sessionKey.isBlank()) throw IOException("Не найдена авторизационная сессия. Перезайдите в аккаунт.")
        val builder = Request.Builder()
            .url(requestUrl(function))
            .header("Accept", "application/json")
            .header("Cookie", "S_KEY=$sessionKey")
        if (get) {
            builder.get()
        } else {
            val form = FormBody.Builder().apply {
                fields.forEach { (key, value) -> add(key, value) }
            }.build()
            builder.post(form)
        }

        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Сервер мессенджера вернул HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            if (body.isBlank() && !allowEmpty) {
                throw IOException("Сервер вернул пустой ответ. Проверьте авторизацию S_KEY и адрес API.")
            }
            body
        }
    }

    suspend fun loadChats(): List<LegacyMessengerChat> {
        val raw = call("LOAD_CHATS", get = true)
        val array = runCatching { JSONArray(raw) }
            .getOrElse { throw IOException("Некорректный ответ LOAD_CHATS: ${it.message}") }

        val chats = ArrayList<LegacyMessengerChat>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val username = item.optString("Username").trim()
            if (username.isBlank()) continue
            val userRaw = call("GET_USER", mapOf("Username" to username))
            val user = runCatching { JSONObject(userRaw) }
                .getOrElse { throw IOException("Не удалось получить профиль $username") }
            if (user.optString("Error") == "Error" || !user.has("ID")) continue

            chats += LegacyMessengerChat(
                id = user.optInt("ID"),
                name = item.optString("Name").ifBlank { user.optString("Name") }.ifBlank { username },
                username = username,
                avatar = item.optString("Avatar").takeIf { it.isNotBlank() && it != "None" }?.let { avatar ->
                    if (avatar.startsWith("http://") || avatar.startsWith("https://")) avatar
                    else "$BASE_URL/Content/Avatars/$avatar"
                },
                lastMessage = item.optString("LastMessage").takeIf { it != "null" }.orEmpty()
            )
        }
        return chats
    }

    suspend fun loadMessages(userId: Int): List<LegacyMessengerMessage> {
        val raw = call("LOAD_CHAT", mapOf("UserID" to userId.toString()))
        val root = runCatching { JSONObject(raw) }
            .getOrElse { throw IOException("Некорректный ответ LOAD_CHAT: ${it.message}") }
        val array = root.optJSONArray("Messages") ?: JSONArray()
        val result = ArrayList<LegacyMessengerMessage>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            result += LegacyMessengerMessage(
                from = item.optInt("From"),
                to = item.optInt("For"),
                text = item.optString("Text"),
                time = item.optString("Time")
            )
        }
        // PHP returns newest-first; the Android timeline is oldest-first.
        return result.asReversed()
    }

    suspend fun checkNewMessages(userId: Int): List<LegacyMessengerMessage> {
        val raw = call(
            "CHECK_NEW_MESSAGES",
            mapOf("UserID" to userId.toString()),
            allowEmpty = true
        )
        if (raw.isBlank()) return emptyList()
        val array = runCatching { JSONArray(raw) }
            .getOrElse { throw IOException("Некорректный ответ CHECK_NEW_MESSAGES: ${it.message}") }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    LegacyMessengerMessage(
                        from = item.optInt("From"),
                        to = item.optInt("For"),
                        text = item.optString("Text"),
                        time = item.optString("Time")
                    )
                )
            }
        }
    }

    suspend fun sendMessage(userId: Int, message: String) {
        // The legacy PHP endpoint intentionally returns an empty body on success.
        call(
            "SEND_MESSAGE",
            mapOf("UserID" to userId.toString(), "Message" to message),
            allowEmpty = true
        )
    }

    companion object {
        // The website and its WebSocket endpoint share the elemsocial.com domain.
        private const val BASE_URL = "https://web.elemsocial.com"
    }
}

internal fun LegacyMessengerMessage.toNativeMessage(accountId: Int?): NativeMessage {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val timestamp = if (time.matches(Regex("\\d{2}:\\d{2}"))) "${today} ${time}:00" else time
    val stableId = "$from:$to:$time:$text".hashCode().toLong()
    return NativeMessage(
        tempMid = stableId,
        uid = from,
        author = "",
        text = Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString(),
        type = "text",
        date = timestamp
    )
}
