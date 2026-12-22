package elemsocial.com.feature.main.presentation

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import elemsocial.com.core.ws.ElementSocketClient
import elemsocial.com.ui.pack.theme.ElementUiPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.net.URL
import java.io.IOException
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

private data class NativeChat(
    val id: Int,
    val type: Int,
    val name: String,
    val avatar: String? = null,
    val lastMessage: String = "",
    val notifications: Int = 0,
    val online: Boolean = false
)

private data class NativeMessage(
    val mid: Long? = null,
    val tempMid: Long? = null,
    val uid: Int? = null,
    val author: String = "",
    val text: String = "",
    val type: String = "text",
    val fileName: String? = null,
    val previewBase64: String? = null,
    val fileBase64: String? = null,
    val mediaUrl: String? = null,
    val duration: Int = 0,
    val date: String = "",
    val edited: Boolean = false,
    val reactions: Map<String, Int> = emptyMap()
)

private val MessengerAccent = Color(0xFFFFB51B)
private val MessengerBackground = Color(0xFF101010)
private val MessengerSurface = Color(0xFF202020)
private val MessengerIncoming = Color(0xFF171717)

@Composable
fun MessengerScreen(
    socketClient: ElementSocketClient,
    accountId: Int?,
    modifier: Modifier = Modifier,
    onConversationVisibilityChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("messenger_native", Context.MODE_PRIVATE)
    }
    var keyword by remember { mutableStateOf(prefs.getString("keyword", "").orEmpty()) }
    var keyInput by remember { mutableStateOf("") }
    var chats by remember { mutableStateOf<List<NativeChat>>(emptyList()) }
    var selected by remember { mutableStateOf<NativeChat?>(null) }
    var messages by remember { mutableStateOf<List<NativeMessage>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var loadingChat by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var hasOlder by remember { mutableStateOf(true) }
    var messageText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<NativeMessage?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showKeyDialog by remember { mutableStateOf(keyword.isBlank()) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showChatMenu by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var pendingSaveMessage by remember { mutableStateOf<NativeMessage?>(null) }
    val listState = rememberLazyListState()
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val scope = rememberCoroutineScope()

    LaunchedEffect(selected?.id, selected?.type) {
        onConversationVisibilityChanged(selected != null)
    }

    val saveAttachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val message = pendingSaveMessage
        val attachmentBase64 = message?.fileBase64 ?: message?.previewBase64
        if (uri != null && message != null && !attachmentBase64.isNullOrBlank()) {
            scope.launch {
                runCatching {
                    val raw = attachmentBase64.substringAfter("base64,", attachmentBase64)
                    val bytes = Base64.decode(raw, Base64.DEFAULT)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                            ?: throw IOException("Не удалось сохранить файл")
                    }
                }.onFailure { error = it.message ?: "Не удалось сохранить файл" }
            }
        }
        pendingSaveMessage = null
    }

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val resolver = context.contentResolver
                    val mime = resolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
                    val fileName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
                        } ?: "attachment"
                    val data = withContext(Dispatchers.IO) {
                        resolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IOException("Не удалось прочитать файл")
                    }
                    if (data.isEmpty()) throw IOException("Файл пустой")
                    if (data.size > 12 * 1024 * 1024) throw IOException("Файл больше 12 МБ — выберите файл поменьше")
                    val chat = selected ?: throw IOException("Сначала откройте чат")
                    val type = when {
                        mime.startsWith("image/") -> "image"
                        mime.startsWith("video/") -> "video"
                        mime.startsWith("audio/") -> "voice"
                        else -> "file"
                    }
                    val encoded = Base64.encodeToString(data, Base64.NO_WRAP)
                    val payload = JSONObject()
                        .put("type", type)
                        .put("text", "")
                        .put("file", JSONObject()
                            .put("name", fileName)
                            .put("mime_type", mime)
                            .put("base64", encoded))
                        .toString()
                    val temp = (System.currentTimeMillis() % 1_000_000_000).toLong()
                    val response = socketClient.sendRequest(
                        mapOf(
                            "type" to "messenger",
                            "action" to "send_message",
                            "temp_mid" to temp,
                            "target" to mapOf("id" to chat.id, "type" to chat.type),
                            "message" to payload
                        )
                    )
                    val status = response["status"]?.toString()?.lowercase(Locale.ROOT)
                    if (status != null && status !in setOf("ok", "success")) {
                        throw IOException(response["text"]?.toString() ?: response["message"]?.toString() ?: "Не удалось отправить файл")
                    }
                    val mid = (response["mid"] as? Number)?.toLong()
                    messages = messages + NativeMessage(
                        mid = mid,
                        tempMid = if (mid == null) temp else null,
                        uid = accountId,
                        text = when (type) {
                            "image" -> "Фото"
                            "video" -> "Видео"
                            "voice" -> "Аудио"
                            else -> fileName
                        },
                        type = type,
                        fileName = fileName,
                        previewBase64 = encoded,
                        fileBase64 = encoded,
                        date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US).format(Date())
                    )
                }.onFailure { error = it.message ?: "Не удалось отправить вложение" }
            }
        }
    }

    fun map(value: Any?): Map<String, Any?>? = when (value) {
        is Map<*, *> -> value.entries.associate { it.key.toString() to it.value }
        else -> null
    }

    fun int(value: Any?): Int? = when (value) {
        is Number -> value.toInt()
        is String -> value.toIntOrNull()
        else -> null
    }

    fun long(value: Any?): Long? = when (value) {
        is Number -> value.toLong()
        is String -> value.toLongOrNull()
        else -> null
    }

    fun string(value: Any?): String = value?.toString().orEmpty()

    fun bytes(value: Any?): ByteArray? = when (value) {
        is ByteArray -> value
        is UByteArray -> value.toByteArray()
        is List<*> -> value.mapNotNull { int(it)?.toByte() }.toByteArray()
        is Map<*, *> -> value.entries
            .sortedWith(compareBy({ it.key?.toString()?.toIntOrNull() ?: Int.MAX_VALUE }, { it.key?.toString().orEmpty() }))
            .mapNotNull { int(it.value)?.toByte() }
            .toByteArray()
        else -> null
    }

    suspend fun decrypt(value: Any?): String? = withContext(Dispatchers.Default) {
        if (value == null) return@withContext null
        if (value is String) {
            val trimmed = value.trim()
            if (trimmed.startsWith("{") || trimmed.startsWith("[")) return@withContext trimmed
            if (keyword.length == 32) {
                val decoded = runCatching { Base64.decode(trimmed, Base64.DEFAULT) }.getOrNull()
                if (decoded != null && decoded.size > 16) {
                    runCatching {
                        val key = SecretKeySpec(keyword.toByteArray(StandardCharsets.UTF_8), "AES")
                        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                        cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(decoded.copyOfRange(0, 16)))
                        return@withContext String(cipher.doFinal(decoded.copyOfRange(16, decoded.size)), StandardCharsets.UTF_8)
                    }
                }
            }
            return@withContext trimmed
        }

        val encrypted = bytes(value) ?: return@withContext null
        if (keyword.length != 32 || encrypted.size <= 16) return@withContext null
        runCatching {
            val key = SecretKeySpec(keyword.toByteArray(StandardCharsets.UTF_8), "AES")
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(encrypted.copyOfRange(0, 16)))
            String(cipher.doFinal(encrypted.copyOfRange(16, encrypted.size)), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    fun jsonMap(text: String): Map<String, Any?>? {
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
        fun convert(value: Any?): Any? = when (value) {
            is JSONObject -> value.keys().asSequence().associateWith { key -> convert(value.opt(key)) }
            is JSONArray -> (0 until value.length()).map { convert(value.opt(it)) }
            JSONObject.NULL -> null
            else -> value
        }
        return convert(obj) as? Map<String, Any?>
    }

    fun parseMessage(raw: Map<String, Any?>): NativeMessage? {
        val decrypted = map(raw["decrypted"])
        val file = map(decrypted?.get("file"))
        val preview = map(decrypted?.get("preview"))
        val type = string(decrypted?.get("type")).ifBlank { "text" }
        val text = string(decrypted?.get("text")).ifBlank {
            when (type) {
                "image" -> "Фото"
                "voice" -> "Голосовое сообщение"
                "video" -> "Видеосообщение"
                "file" -> string(file?.get("name")).ifBlank { "Файл" }
                "call" -> "Звонок"
                else -> string(raw["message"])
            }
        }
        val reactions = map(raw["reactions"])?.mapNotNull { (emoji, value) ->
            int(value)?.let { emoji to it }
        }?.toMap().orEmpty()
        return NativeMessage(
            mid = long(raw["mid"]),
            tempMid = long(raw["temp_mid"]),
            uid = int(raw["uid"]),
            author = string(map(raw["author"])?.get("name")),
            text = text,
            type = type,
            fileName = string(file?.get("name")).ifBlank { null },
            previewBase64 = string(preview?.get("base64")).ifBlank {
                string(file?.get("base64")).ifBlank { null }
            },
            fileBase64 = string(file?.get("base64")).ifBlank { null },
            mediaUrl = string(file?.get("url")).ifBlank { string(file?.get("download_url")).ifBlank { null } },
            duration = int(file?.get("duration")) ?: 0,
            date = string(raw["date"]),
            edited = decrypted?.get("is_edited") == true,
            reactions = reactions
        )
    }

    fun parseChats(raw: Any?): List<NativeChat> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            val c = map(item) ?: return@mapNotNull null
            val target = map(c["target"]) ?: c
            val id = int(target["id"]) ?: return@mapNotNull null
            val user = map(c["user_data"])
            NativeChat(
                id = id,
                type = int(target["type"]) ?: int(c["type"]) ?: 0,
                name = string(c["name"]).ifBlank { string(user?.get("name")) }.ifBlank { "Чат $id" },
                avatar = string(c["avatar"]).ifBlank { string(user?.get("avatar")).ifBlank { null } },
                lastMessage = string(c["last_message"]),
                notifications = int(c["notifications"]) ?: 0,
                online = c["online"] == true || user?.get("online") == true
            )
        }
    }

    suspend fun loadChats() {
        runCatching {
            val response = socketClient.sendRequest(mapOf("type" to "messenger", "action" to "load_chats"))
            chats = parseChats(response["chats"])
            loaded = true
        }.onFailure { error = it.message ?: "Не удалось загрузить чаты" }
    }

    suspend fun decodeMessages(rawMessages: List<*>): List<NativeMessage> {
        val parsed = ArrayList<NativeMessage>(rawMessages.size)
        for (item in rawMessages) {
            val source = map(item) ?: continue
            val raw = source.toMutableMap()
            if (raw["encrypted"] != null) {
                val decrypted = decrypt(raw["encrypted"])
                if (decrypted != null) raw["decrypted"] = jsonMap(decrypted)
            }
            parseMessage(raw)?.let(parsed::add)
        }
        return parsed.sortedBy { it.date }
    }

    suspend fun loadMessages(chat: NativeChat, older: Boolean = false) {
        if (older) {
            if (loadingOlder || !hasOlder) return
            loadingOlder = true
        } else {
            loadingChat = true
        }
        error = null
        runCatching {
            val startIndex = if (older) messages.size else 0
            val response = socketClient.sendRequest(
                mapOf(
                    "type" to "messenger",
                    "action" to "load_messages",
                    "target" to mapOf("id" to chat.id, "type" to chat.type),
                    "startIndex" to startIndex
                )
            )
            val rawMessages = response["messages"] as? List<*> ?: emptyList<Any?>()
            val parsed = decodeMessages(rawMessages)
            if (older) {
                val merged = (parsed + messages).distinctBy { it.mid ?: it.tempMid }
                hasOlder = parsed.isNotEmpty() && parsed.size >= 25
                messages = merged.sortedBy { it.date }
            } else {
                messages = parsed
                hasOlder = parsed.size >= 25
                selected = chat
            }
        }.onFailure { error = it.message ?: "Не удалось загрузить сообщения" }
        loadingChat = false
        loadingOlder = false
    }

    LaunchedEffect(socketClient, keyword) {
        if (keyword.isNotBlank()) loadChats()
    }

    LaunchedEffect(selected?.id, selected?.type, keyword) {
        val chat = selected ?: return@LaunchedEffect
        if (keyword.isBlank()) return@LaunchedEffect
        loadMessages(chat)
    }

    LaunchedEffect(selected?.id, selected?.type) {
        socketClient.events.collect { event ->
            if (event["type"]?.toString() != "messenger") return@collect
            val action = event["action"]?.toString().orEmpty()
            val chat = selected ?: return@collect
            val target = map(event["target"])
            val targetId = int(target?.get("id"))
            val targetType = int(target?.get("type"))
            if (targetId != null && (targetId != chat.id || targetType != chat.type)) return@collect

            when (action) {
                "new_message" -> {
                    val raw = when (val value = event["message"]) {
                        is Map<*, *> -> value.entries.associate { it.key.toString() to it.value }
                        is String -> runCatching { jsonMap(value) }.getOrNull()
                        else -> null
                    }?.toMutableMap() ?: return@collect
                    raw["uid"] = raw["uid"] ?: event["uid"]
                    raw["author"] = raw["author"] ?: event["author"]
                    raw["date"] = raw["date"] ?: event["date"]
                    if (raw["decrypted"] == null && (raw["text"] != null || raw["type"] != null)) {
                        raw["decrypted"] = raw.toMap()
                    }
                    parseMessage(raw)?.let { incoming ->
                        messages = (messages + incoming).distinctBy { it.mid ?: it.tempMid }.sortedBy { it.date }
                    }
                }
                "message_deleted" -> {
                    val mid = long(event["mid"])
                    messages = messages.filterNot { it.mid == mid }
                }
                "message_edited" -> {
                    val mid = long(event["mid"])
                    val decrypted = map(event["decrypted"])
                    val text = string(decrypted?.get("text"))
                    if (text.isNotBlank()) messages = messages.map { if (it.mid == mid) it.copy(text = text, edited = true) else it }
                }
                "message_reaction" -> {
                    val mid = long(event["mid"]) ?: return@collect
                    val emoji = string(event["emoji"]).ifBlank { "❤️" }
                    val count = int(event["count"]) ?: 1
                    messages = messages.map { msg ->
                        if (msg.mid != mid) msg else msg.copy(reactions = msg.reactions + (emoji to count))
                    }
                }
            }
        }
    }

    LaunchedEffect(listState, selected?.id) {
        androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index ->
                if (index <= 1 && selected != null && !loadingChat && !loadingOlder && messages.isNotEmpty()) {
                    loadMessages(selected!!, older = true)
                }
            }
    }

    suspend fun setKey() {
        val source = keyInput.trim()
        if (source.isBlank()) return
        val digest = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(StandardCharsets.UTF_8))
        val derived = digest.joinToString("") { "%02x".format(it) }.take(32)
        runCatching {
            val response = socketClient.sendRequest(
                mapOf("type" to "messenger", "action" to "aes_messages_key", "key" to derived)
            )
            if (string(response["status"]).lowercase() != "success") {
                error = string(response["content"]).ifBlank { string(response["message"]).ifBlank { "Неверный секретный ключ" } }
                return@runCatching
            }
            keyword = string(response["keyword"]).ifBlank { derived }
            prefs.edit().putString("keyword", keyword).apply()
            showKeyDialog = false
            loadChats()
        }.onFailure { error = it.message ?: "Не удалось подключить мессенджер" }
    }

    suspend fun sendMessage() {
        val chat = selected ?: return
        val text = messageText.trim()
        if (text.isBlank()) return
        val currentEdit = editing
        if (currentEdit?.mid != null) {
            val response = socketClient.sendRequest(
                mapOf(
                    "type" to "messenger", "action" to "edit_message", "mid" to currentEdit.mid,
                    "target" to mapOf("id" to chat.id, "type" to chat.type), "message" to text
                )
            )
            if (string(response["status"]).lowercase() in setOf("ok", "success")) {
                messages = messages.map { if (it.mid == currentEdit.mid) it.copy(text = text, edited = true) else it }
                editing = null
                messageText = ""
            } else error = string(response["text"]).ifBlank { string(response["message"]).ifBlank { "Не удалось изменить сообщение" } }
            return
        }
        val temp = (System.currentTimeMillis() % 1_000_000_000).toLong()
        val response = socketClient.sendRequest(
            mapOf(
                "type" to "messenger", "action" to "send_message", "temp_mid" to temp,
                "target" to mapOf("id" to chat.id, "type" to chat.type), "message" to text
            )
        )
        val sentMid = long(response["mid"])
        messages = messages + NativeMessage(
            mid = sentMid,
            tempMid = if (sentMid == null) temp else null,
            uid = accountId,
            text = text,
            date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US).format(Date())
        )
        messageText = ""
    }

    val visibleMessages = if (searchText.isBlank()) messages else messages.filter {
        it.text.contains(searchText, ignoreCase = true) || it.fileName?.contains(searchText, ignoreCase = true) == true
    }

    Column(modifier.fillMaxSize().background(MessengerBackground)) {
        if (selected == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Мессенджер", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showKeyDialog = true }) { Icon(Icons.Default.Settings, "Ключ", tint = Color.White) }
            }
            if (!loaded) Text("Загрузка чатов…", Modifier.padding(20.dp), color = Color.Gray)
            else if (chats.isEmpty()) Text("Чатов пока нет", Modifier.padding(20.dp), color = Color.Gray)
            LazyColumn(Modifier.fillMaxSize()) {
                items(chats, key = { "${it.type}:${it.id}" }) { chat ->
                    Row(
                        Modifier.fillMaxWidth().clickable { selected = chat }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(name = chat.name, avatar = chat.avatar, size = 54.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(chat.name, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (chat.lastMessage.isNotBlank()) {
                                Text(chat.lastMessage, color = Color(0xFF9D9D9D), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (chat.notifications > 0) {
                            Box(Modifier.size(22.dp).background(MessengerAccent, CircleShape), contentAlignment = Alignment.Center) {
                                Text(chat.notifications.toString(), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            val chat = selected!!
            Row(
                Modifier.fillMaxWidth().background(MessengerSurface).padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selected = null; messages = emptyList(); searchText = "" }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White)
                }
                Avatar(name = chat.name, avatar = chat.avatar, size = 44.dp)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(chat.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (chat.online) "в сети" else "не в сети", color = if (chat.online) MessengerAccent else Color(0xFF9D9D9D), fontSize = 12.sp)
                }
                if (searchOpen) {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        modifier = Modifier.width(150.dp),
                        singleLine = true,
                        placeholder = { Text("Поиск", color = Color.Gray) }
                    )
                    IconButton(onClick = { searchOpen = false; searchText = "" }) { Icon(Icons.Default.Close, "Закрыть", tint = Color.White) }
                } else {
                    IconButton(onClick = { searchOpen = true }) { Icon(Icons.Default.Search, "Поиск", tint = Color.White) }
                    IconButton(onClick = { error = "Голосовые звонки пока не подключены на стороне протокола сервера." }) { Icon(Icons.Default.Call, "Позвонить", tint = Color.White) }
                    IconButton(onClick = { error = "Видеозвонки пока не подключены на стороне протокола сервера." }) { Icon(Icons.Default.Videocam, "Видео", tint = Color.White) }
                }
                IconButton(onClick = { showChatMenu = true }) { Icon(Icons.Default.MoreVert, "Меню", tint = Color.White) }
            }

            if (editing != null) {
                Row(Modifier.fillMaxWidth().background(Color(0xFF28231A)).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Edit, null, tint = MessengerAccent, modifier = Modifier.size(18.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text("Редактирование", color = MessengerAccent, fontSize = 12.sp)
                        Text(editing?.text.orEmpty(), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                    }
                    IconButton(onClick = { editing = null; messageText = "" }) { Icon(Icons.Default.Close, "Отмена", tint = Color.White) }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 14.dp, end = 14.dp, top = 12.dp, bottom = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                reverseLayout = false
            ) {
                if (loadingOlder) item { Text("Загружаем более ранние сообщения…", Modifier.fillMaxWidth().padding(8.dp), color = Color.Gray, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                if (loadingChat && visibleMessages.isEmpty()) {
                    items(5) { index ->
                        Box(Modifier.fillMaxWidth(), contentAlignment = if (index % 2 == 0) Alignment.CenterEnd else Alignment.CenterStart) {
                            Box(Modifier.width((112 + index * 19).dp).height(48.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF1B1B1B)))
                        }
                    }
                } else if (visibleMessages.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (searchText.isBlank()) "Пока нет сообщений" else "Ничего не найдено", color = Color(0xFFB8B8B8), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(if (searchText.isBlank()) "Напишите первым — переписка появится здесь" else "Попробуйте изменить запрос", color = Color(0xFF777777), fontSize = 13.sp)
                        }
                    }
                } else itemsIndexed(visibleMessages, key = { _, msg -> msg.mid ?: msg.tempMid ?: msg.hashCode().toLong() }) { index, msg ->
                    val dateLabel = formatDayLabel(msg.date)
                    val previousDate = visibleMessages.getOrNull(index - 1)?.date?.let(::formatDayLabel)
                    if (dateLabel.isNotBlank() && dateLabel != previousDate) {
                        Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                            Text(dateLabel, Modifier.background(Color(0xFF242424), RoundedCornerShape(18.dp)).padding(horizontal = 13.dp, vertical = 5.dp), color = Color(0xFFB8B8B8), fontSize = 12.sp)
                        }
                    }
                    MessageBubble(
                        message = msg,
                        mine = msg.uid != null && accountId != null && msg.uid == accountId,
                        onReact = {
                            val mid = msg.mid
                            if (mid != null) {
                                scope.launch {
                                    socketClient.sendRequest(mapOf("type" to "messenger", "action" to "react_message", "mid" to mid, "emoji" to "❤️", "target" to mapOf("id" to chat.id, "type" to chat.type)))
                                }
                            }
                        },
                        onEdit = { editing = msg; messageText = msg.text },
                        onDelete = {
                            val mid = msg.mid
                            if (mid != null) scope.launch {
                                runCatching {
                                    val response = socketClient.sendRequest(mapOf("type" to "messenger", "action" to "delete_message", "mid" to mid, "target" to mapOf("id" to chat.id, "type" to chat.type)))
                                    if (string(response["status"]).lowercase() in setOf("ok", "success")) messages = messages.filterNot { it.mid == mid }
                                    else error = string(response["text"]).ifBlank { "Не удалось удалить сообщение" }
                                }.onFailure { error = it.message ?: "Не удалось удалить сообщение" }
                            }
                        },
                        onMediaClick = {
                            when {
                                msg.type == "image" && !msg.previewBase64.isNullOrBlank() -> previewImage = msg.previewBase64
                                !msg.previewBase64.isNullOrBlank() -> {
                                    pendingSaveMessage = msg
                                    saveAttachmentPicker.launch(msg.fileName ?: "element-attachment")
                                }
                                !msg.mediaUrl.isNullOrBlank() -> runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(msg.mediaUrl)))
                                }.onFailure { error = "Не удалось открыть вложение" }
                                else -> error = "У сервера нет доступного файла для этого вложения."
                            }
                        }
                    )
                }
            }

            if (showEmojiPicker) {
                Row(
                    Modifier.fillMaxWidth().background(MessengerSurface).padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("😀", "😂", "❤️", "🔥", "👍", "🥹", "🎉", "🙏").forEach { emoji ->
                        Text(emoji, modifier = Modifier.clickable { messageText += emoji }.padding(5.dp), fontSize = 24.sp)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth()
                    .background(MessengerBackground)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                RoundAction(Icons.Default.Add, "Вложение", onClick = { attachmentPicker.launch(arrayOf("*/*")) })
                Box(
                    Modifier.weight(1f)
                        .padding(horizontal = 7.dp)
                        .border(1.dp, Color(0xFF343434), RoundedCornerShape(26.dp))
                        .background(MessengerSurface, RoundedCornerShape(26.dp))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp, max = 120.dp),
                            placeholder = { Text("Сообщение", color = Color(0xFF9D9D9D)) },
                            singleLine = false,
                            maxLines = 4,
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = MessengerAccent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            )
                        )
                        IconButton(onClick = { showEmojiPicker = !showEmojiPicker }) { Icon(Icons.Default.EmojiEmotions, "Эмодзи", tint = if (showEmojiPicker) MessengerAccent else Color(0xFFD0D0D0)) }
                    }
                }
                if (messageText.isBlank()) {
                    RoundAction(Icons.Default.Mic, "Выбрать аудио", accent = true, onClick = { attachmentPicker.launch(arrayOf("audio/*")) })
                } else {
                    RoundAction(Icons.Default.Send, "Отправить", accent = true, onClick = { scope.launch { sendMessage() } })
                }
            }
        }
    }

    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { if (keyword.isNotBlank()) showKeyDialog = false },
            title = { Text("Секретный ключ мессенджера") },
            text = { OutlinedTextField(keyInput, { keyInput = it }, visualTransformation = PasswordVisualTransformation(), label = { Text("Ключ") }) },
            confirmButton = { Button(onClick = { scope.launch { setKey() } }) { Text("Подключить") } },
            dismissButton = { if (keyword.isNotBlank()) TextButton(onClick = { showKeyDialog = false }) { Text("Отмена") } }
        )
    }
    if (showChatMenu) {
        AlertDialog(
            onDismissRequest = { showChatMenu = false },
            title = { Text("Настройки чата") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("История сообщений: ${messages.size}")
                    Text("Тип чата: ${selected?.type ?: 0}")
                    TextButton(onClick = {
                        val chat = selected
                        showChatMenu = false
                        if (chat != null) scope.launch { loadMessages(chat) }
                    }) { Text("Обновить сообщения") }
                    TextButton(onClick = {
                        showChatMenu = false
                        showKeyDialog = true
                    }) { Text("Настроить секретный ключ") }
                }
            },
            confirmButton = { TextButton(onClick = { showChatMenu = false }) { Text("Закрыть") } }
        )
    }
    previewImage?.let { base64 ->
        Dialog(onDismissRequest = { previewImage = null }) {
            Box(
                Modifier.fillMaxSize().background(Color.Black).clickable { previewImage = null },
                contentAlignment = Alignment.Center
            ) {
                val bitmap by rememberBase64Bitmap(base64)
                if (bitmap != null) {
                    Image(bitmap = bitmap!!, contentDescription = "Просмотр изображения", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
                } else {
                    Text("Не удалось открыть изображение", color = Color.White)
                }
            }
        }
    }
    error?.let { message ->
        AlertDialog(onDismissRequest = { error = null }, title = { Text("Мессенджер") }, text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } })
    }
}

@Composable
private fun Avatar(name: String, avatar: String?, size: androidx.compose.ui.unit.Dp) {
    val bitmap by rememberAvatarBitmap(avatar)
    Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF9D89C7)), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap = bitmap!!, contentDescription = name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(name.firstOrNull()?.uppercase() ?: "?", color = Color.White, fontSize = (size.value * .42f).sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun rememberAvatarBitmap(source: String?) = produceState<ImageBitmap?>(initialValue = null, key1 = source) {
    if (source.isNullOrBlank()) return@produceState
    value = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = if (source.startsWith("http://") || source.startsWith("https://")) {
                URL(source).openStream().use { it.readBytes() }
            } else {
                val raw = source.substringAfter("base64,", source)
                Base64.decode(raw, Base64.DEFAULT)
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, accent: Boolean = false, onClick: () -> Unit = {}) {
    IconButton(onClick = onClick, modifier = Modifier.size(52.dp).background(if (accent) MessengerAccent else MessengerSurface, CircleShape)) {
        Icon(icon, description, tint = if (accent) Color.Black else Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun MessageBubble(
    message: NativeMessage,
    mine: Boolean,
    onReact: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMediaClick: () -> Unit
) {
    var menuOpen by remember(message.mid, message.tempMid) { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleMaxWidth = (maxWidth * 0.78f).coerceAtMost(420.dp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
        ) {
        Column(
            modifier = Modifier.widthIn(max = bubbleMaxWidth),
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start
        ) {
            if (!mine && message.author.isNotBlank()) {
                Text(message.author, color = MessengerAccent, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp))
            }
            Box(
                Modifier
                    .widthIn(max = bubbleMaxWidth)
                    .wrapContentWidth()
                    .clip(RoundedCornerShape(20.dp, 20.dp, if (mine) 7.dp else 20.dp, if (mine) 20.dp else 7.dp))
                    .background(if (mine) MessengerAccent else MessengerIncoming)
                    .combinedClickable(
                        onClick = {
                            if (message.type in setOf("image", "video", "voice", "file")) onMediaClick()
                            else if (message.mid != null) onReact()
                        },
                        onLongClick = { if (mine && message.mid != null) menuOpen = true }
                    )
                    .padding(
                        horizontal = if (message.type == "image" && message.previewBase64 != null) 0.dp else 13.dp,
                        vertical = if (message.type == "image" && message.previewBase64 != null) 0.dp else 9.dp
                    )
            ) {
                Column {
                    MediaContent(message)
                    val displayText = message.text.ifBlank {
                        when (message.type) {
                            "image" -> "Фото"
                            "video" -> "Видео"
                            "voice" -> "Голосовое сообщение"
                            "file" -> message.fileName ?: "Файл"
                            else -> "Сообщение"
                        }
                    }
                    if (message.type == "text") {
                        Text(
                            displayText,
                            color = if (mine) Color(0xFF17130A) else Color.White,
                            fontSize = 16.sp,
                            lineHeight = 22.sp
                        )
                    } else if (message.type != "image" && message.text.isNotBlank()) {
                        Text(
                            message.text,
                            color = if (mine) Color(0xFF17130A) else Color.White,
                            fontSize = 15.sp,
                            lineHeight = 21.sp
                        )
                    }
                    Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatMessageTime(message.date),
                            color = if (mine) Color(0xFF4E3C19).copy(alpha = .78f) else Color(0xFF9A9A9A),
                            fontSize = 10.sp
                        )
                        if (mine) Icon(
                            Icons.Default.DoneAll,
                            null,
                            tint = Color(0xFF4E3C19).copy(alpha = .68f),
                            modifier = Modifier.size(15.dp).padding(start = 2.dp)
                        )
                    }
                }
            }
            if (message.reactions.isNotEmpty()) {
                Row(Modifier.padding(top = 2.dp, start = 8.dp, end = 8.dp).background(Color(0xFF29251A), RoundedCornerShape(13.dp)).padding(horizontal = 7.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    message.reactions.forEach { (emoji, count) ->
                        Text("$emoji $count", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Изменить") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menuOpen = false; onEdit() })
                DropdownMenuItem(text = { Text("Удалить") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menuOpen = false; onDelete() })
            }
        }
        }
    }
}

@Composable
private fun MediaContent(message: NativeMessage) {
    when (message.type) {
        "image" -> {
            val bitmap by rememberBase64Bitmap(message.previewBase64)
            if (bitmap != null) {
                Image(bitmap = bitmap!!, contentDescription = "Изображение", modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(17.dp)), contentScale = ContentScale.Crop)
            } else {
                Text("Фото", color = Color.White, fontSize = 16.sp)
            }
        }
        "voice" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.Mic, null, tint = if (message.uid != null) Color.Black else Color.White, modifier = Modifier.size(24.dp))
            Text(if (message.duration > 0) "Голосовое · ${formatDuration(message.duration)}" else "Голосовое сообщение", color = if (message.uid != null) Color.Black else Color.White, fontSize = 15.sp)
        }
        "video" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.Videocam, null, tint = Color.White, modifier = Modifier.size(24.dp))
            Text(if (message.duration > 0) "Видеосообщение · ${formatDuration(message.duration)}" else "Видеосообщение", color = Color.White, fontSize = 15.sp)
        }
        "file" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.AttachFile, null, tint = Color.White, modifier = Modifier.size(24.dp))
            Text(message.fileName ?: "Файл", color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun rememberBase64Bitmap(base64: String?) = produceState<ImageBitmap?>(initialValue = null, key1 = base64) {
    if (base64.isNullOrBlank()) return@produceState
    value = withContext(Dispatchers.Default) {
        runCatching {
            val raw = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(raw, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

private fun formatMessageTime(value: String): String {
    val date = parseDate(value) ?: return value.takeLast(5)
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
}

private fun formatDayLabel(value: String): String {
    val date = parseDate(value) ?: return ""
    return SimpleDateFormat("d MMMM", Locale("ru")).format(date)
}

private fun parseDate(value: String): Date? {
    if (value.isBlank()) return null
    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd HH:mm:ss")
    for (pattern in patterns) {
        runCatching { return SimpleDateFormat(pattern, Locale.US).parse(value) }.getOrNull()
    }
    return null
}

private fun formatDuration(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
