package com.dalzz.ai

import android.os.Bundle
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val API_BASE = "https://dalzz-ai-api.g74817014.workers.dev"
private const val DALZZ_NOTIFICATION_CHANNEL = "dalzz_updates"
private const val DALZZ_NOTIFICATION_PERMISSION_REQUEST = 4102

private fun showDalzzNotification(context: android.content.Context, item: AppNotification) {
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as NotificationManager
    val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Notification.Builder(context, DALZZ_NOTIFICATION_CHANNEL)
    } else {
        @Suppress("DEPRECATION")
        Notification.Builder(context)
    }
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(item.title.ifBlank { "DALZZ AI" })
        .setContentText(item.body)
        .setStyle(Notification.BigTextStyle().bigText(item.body))
        .setAutoCancel(true)
        .setCategory(Notification.CATEGORY_MESSAGE)
        .build()
    manager.notify(item.id.hashCode(), notification)
}

private val Night = Color(0xFF070811)
internal val Panel = Color(0xCC171A2B)
internal val PanelStrong = Color(0xFF191C2D)
internal val Violet = Color(0xFF9B7BFF)
internal val Cyan = Color(0xFF62D9F5)
internal val Ink = Color(0xFFF6F4FF)
internal val Muted = Color(0xFF9A9CB2)
internal val Line = Color(0x33FFFFFF)

private object SessionStore {
    private const val ALIAS = "dalzz_ai_session_key"
    private const val PREFS = "dalzz_secure_session"

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun read(context: android.content.Context): String? = runCatching {
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val iv = prefs.getString("iv", null) ?: return null
        val data = prefs.getString("data", null) ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
    }.getOrNull()

    fun save(context: android.content.Context, token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    fun clear(context: android.content.Context) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().clear().apply()
    }
}

private suspend fun api(
    path: String,
    method: String = "GET",
    token: String? = null,
    payload: JSONObject? = null
): JSONObject = withContext(Dispatchers.IO) {
    val connection = (URL(API_BASE + path).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20000
        readTimeout = 60000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
        if (payload != null) doOutput = true
    }

    try {
        if (payload != null) {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val result = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
        if (status !in 200..299 || !result.optBoolean("success", false)) {
            val message = result.optString("message")
                .ifBlank { result.optJSONObject("error")?.optString("message").orEmpty() }
                .ifBlank { "Permintaan gagal (HTTP $status)." }
            throw IllegalStateException(message)
        }
        result
    } finally {
        connection.disconnect()
    }
}

private data class ChatItem(val id: String, val title: String, val updated: String)
private data class ChatMessage(val content: String, val role: String)
private data class PackageItem(val id: String, val name: String, val amount: Int, val limit: Int, val tier: String)

class MainActivity : ComponentActivity() {
    private fun createDalzzNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                DALZZ_NOTIFICATION_CHANNEL,
                "Notifikasi DALZZ AI",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Pesan baru dan pembaruan akun DALZZ AI" }
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7, 8, 17)
        window.navigationBarColor = android.graphics.Color.rgb(7, 8, 17)
        createDalzzNotificationChannel()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), DALZZ_NOTIFICATION_PERMISSION_REQUEST)
        }
        setContent { DalzzTheme { DalzzApp() } }
    }
}

@Composable
private fun DalzzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet,
            secondary = Cyan,
            background = Night,
            surface = PanelStrong,
            onPrimary = Color.White,
            onBackground = Ink,
            onSurface = Ink
        ),
        content = content
    )
}

@Composable
private fun DalzzApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(SessionStore.read(context)) }
    var user by remember { mutableStateOf(JSONObject()) }
    var authMode by remember { mutableStateOf("login") }
    var pendingOtpEmail by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Chat") }
    var loading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var chats by remember { mutableStateOf(listOf<ChatItem>()) }
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var activeChatId by remember { mutableStateOf<String?>(null) }
    var activeChatTitle by remember { mutableStateOf("Chat Baru") }
    var packages by remember { mutableStateOf(listOf<PackageItem>()) }
    var paymentInfo by remember { mutableStateOf("") }
    var usage by remember { mutableStateOf(JSONObject()) }
    var globalMessages by remember { mutableStateOf(listOf<SocialMessage>()) }
    var dmConversations by remember { mutableStateOf(listOf<DmConversation>()) }
    var dmUsers by remember { mutableStateOf(listOf<DmUser>()) }
    var dmMessages by remember { mutableStateOf(listOf<SocialMessage>()) }
    var activeDmId by remember { mutableStateOf<String?>(null) }
    var notifications by remember { mutableStateOf(listOf<AppNotification>()) }
    var hasLoadedNotifications by remember { mutableStateOf(false) }
    var unreadNotifications by remember { mutableStateOf(0) }

    suspend fun refreshHome(currentToken: String) {
        val me = api("/me", token = currentToken).optJSONObject("user") ?: JSONObject()
        val chatRows = api("/chats", token = currentToken).optJSONArray("chats") ?: JSONArray()
        val packageRows = api("/packages").optJSONArray("packages") ?: JSONArray()
        val usageData = api("/usage", token = currentToken).optJSONObject("usage") ?: JSONObject()
        user = me
        chats = (0 until chatRows.length()).mapNotNull { index ->
            val row = chatRows.optJSONObject(index) ?: return@mapNotNull null
            ChatItem(row.optString("id"), row.optString("title", "Chat Baru"), row.optString("updated_at"))
        }
        packages = (0 until packageRows.length()).mapNotNull { index ->
            val row = packageRows.optJSONObject(index) ?: return@mapNotNull null
            PackageItem(row.optString("id"), row.optString("name"), row.optInt("amount"), row.optInt("limit"), row.optString("tier", ""))
        }
        usage = usageData
    }

    suspend fun refreshSocial(currentToken: String) {
        val globalRows = api("/global-chat/messages", token = currentToken).optJSONArray("messages") ?: JSONArray()
        globalMessages = (0 until globalRows.length()).mapNotNull { i ->
            val row = globalRows.optJSONObject(i) ?: return@mapNotNull null
            SocialMessage(row.optString("id"), row.optString("sender_id"), row.optString("sender_name"),
                row.optString("sender_role"), row.optString("content"), row.optString("created_at"))
        }
        val dmRows = api("/dm/conversations", token = currentToken).optJSONArray("conversations") ?: JSONArray()
        dmConversations = (0 until dmRows.length()).mapNotNull { i ->
            val row = dmRows.optJSONObject(i) ?: return@mapNotNull null
            DmConversation(row.optString("id"), row.optString("peer_id"), row.optString("peer_name"),
                row.optString("last_message"), row.optInt("unread_count"))
        }
        val noticeResult = api("/notifications", token = currentToken)
        val noticeRows = noticeResult.optJSONArray("notifications") ?: JSONArray()
        val latestNotifications = (0 until noticeRows.length()).mapNotNull { i ->
            val row = noticeRows.optJSONObject(i) ?: return@mapNotNull null
            AppNotification(row.optString("id"), row.optString("type"), row.optString("title"),
                row.optString("body"), row.optString("created_at"), row.optInt("is_read") == 1)
        }
        if (hasLoadedNotifications) {
            val knownIds = notifications.map { it.id }.toSet()
            latestNotifications.filter { it.id !in knownIds }.forEach { showDalzzNotification(context, it) }
        }
        notifications = latestNotifications
        hasLoadedNotifications = true
        unreadNotifications = noticeResult.optInt("unread_count")
    }

    LaunchedEffect(token) {
        val current = token ?: return@LaunchedEffect
        while (true) {
            delay(30_000)
            runCatching { refreshSocial(current) }
        }
    }

    LaunchedEffect(token) {
        val current = token
        if (!current.isNullOrBlank()) {
            loading = true
            try {
                refreshHome(current)
                refreshSocial(current)
                if (activeChatId == null && chats.isNotEmpty()) {
                    val first = chats.first()
                    val chat = api("/chat/${first.id}", token = current).optJSONObject("chat")
                    activeChatId = first.id
                    activeChatTitle = first.title
                    val rows = chat?.optJSONArray("messages") ?: JSONArray()
                    messages = (0 until rows.length()).mapNotNull { i ->
                        val m = rows.optJSONObject(i) ?: return@mapNotNull null
                        ChatMessage(m.optString("content"), m.optString("role"))
                    }
                }
            } catch (e: Exception) {
                notice = e.message ?: "Gagal memuat akun."
                if (notice.contains("Token", true) || notice.contains("Sesi", true) || notice.contains("login", true)) {
                    SessionStore.clear(context)
                    token = null
                }
            } finally { loading = false }
        }
    }

    fun logout() {
        val current = token
        scope.launch {
            runCatching { if (current != null) api("/logout", "POST", current, JSONObject()) }
            SessionStore.clear(context)
            token = null
            user = JSONObject()
            chats = emptyList()
            messages = emptyList()
            activeChatId = null
            activeDmId = null
            globalMessages = emptyList()
            dmConversations = emptyList()
            notifications = emptyList()
            unreadNotifications = 0
            tab = "Chat"
        }
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF090A18), Color(0xFF11102A), Color(0xFF070811)))
        )
    ) {
        AmbientGlow(Modifier.align(Alignment.TopEnd))
        if (token.isNullOrBlank()) {
            if (authMode == "otp") {
                OtpVerifyScreen(
                    email = pendingOtpEmail,
                    busy = loading,
                    notice = notice,
                    onVerify = { code ->
                        scope.launch {
                            loading = true
                            notice = ""
                            try {
                                val result = api(
                                    "/auth/verify-otp",
                                    "POST",
                                    payload = JSONObject()
                                        .put("purpose", "register")
                                        .put("email", pendingOtpEmail)
                                        .put("otp", code)
                                )
                                val newToken = result.optString("token")
                                if (newToken.isBlank()) throw IllegalStateException("Verifikasi berhasil, tetapi server tidak mengirim token login.")
                                SessionStore.save(context, newToken)
                                token = newToken
                                authMode = "login"
                                pendingOtpEmail = ""
                            } catch (e: Exception) {
                                notice = e.message ?: "Verifikasi OTP gagal."
                            } finally { loading = false }
                        }
                    },
                    onResend = {
                        scope.launch {
                            loading = true
                            notice = ""
                            try {
                                api("/auth/request-otp", "POST", payload = JSONObject().put("purpose", "register").put("email", pendingOtpEmail))
                                notice = "Kode OTP baru berhasil diminta. Periksa inbox dan folder spam."
                            } catch (e: Exception) {
                                notice = e.message ?: "Gagal mengirim ulang OTP."
                            } finally { loading = false }
                        }
                    },
                    onBack = { authMode = "register"; notice = "" }
                )
            } else {
                AuthScreen(
                    mode = authMode,
                    busy = loading,
                    notice = notice,
                    onMode = { authMode = it; notice = "" },
                    onSubmit = { name, username, identity, password ->
                        scope.launch {
                            loading = true
                            notice = ""
                            try {
                                if (authMode == "register") {
                                    val email = identity.trim().lowercase()
                                    api(
                                        "/auth/request-otp",
                                        "POST",
                                        payload = JSONObject()
                                            .put("purpose", "register")
                                            .put("nama", name.trim())
                                            .put("username", username.trim().lowercase())
                                            .put("email", email)
                                            .put("password", password)
                                    )
                                    pendingOtpEmail = email
                                    authMode = "otp"
                                    notice = "Kode OTP dikirim. Periksa inbox dan folder spam."
                                } else {
                                    val body = JSONObject().put("identifier", identity.trim()).put("password", password)
                                    val result = api("/login", "POST", payload = body)
                                    val newToken = result.optString("token")
                                    if (newToken.isBlank()) throw IllegalStateException("Server tidak mengirim token login.")
                                    SessionStore.save(context, newToken)
                                    token = newToken
                                }
                            } catch (e: Exception) {
                                notice = e.message ?: "Tidak dapat melanjutkan."
                            } finally { loading = false }
                        }
                    }
                )
            }
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                TopHeader(
                    title = if (tab == "Chat" && activeChatId != null) activeChatTitle else "DALZZ AI",
                    subtitle = "${user.optString("nama", "Pengguna")}  ·  ${user.optString("tier", "Free")}",
                    onNewChat = {
                        val current = token ?: return@TopHeader
                        scope.launch {
                            loading = true
                            try {
                                val result = api("/chats", "POST", current, JSONObject().put("title", "Chat Baru"))
                                val chat = result.optJSONObject("chat") ?: JSONObject()
                                activeChatId = chat.optString("id")
                                activeChatTitle = chat.optString("title", "Chat Baru")
                                messages = emptyList()
                                tab = "Chat"
                                refreshHome(current)
                            } catch (e: Exception) { notice = e.message ?: "Gagal membuat chat." }
                            finally { loading = false }
                        }
                    },
                    onProfile = { tab = "Profil" }
                )
                AnimatedVisibility(visible = notice.isNotBlank()) {
                    Text(notice, color = Color(0xFFFFB4AB), modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    "Chat" -> ChatScreen(
                        messages = messages,
                        busy = loading,
                        onSend = { text ->
                            val current = token ?: return@ChatScreen
                            scope.launch {
                                if (activeChatId == null) {
                                    try {
                                        val created = api("/chats", "POST", current, JSONObject().put("title", text.take(45)))
                                        activeChatId = created.optJSONObject("chat")?.optString("id")
                                    } catch (e: Exception) { notice = e.message ?: "Gagal membuat chat."; return@launch }
                                }
                                val chatId = activeChatId ?: return@launch
                                messages = messages + ChatMessage(text, "user")
                                loading = true
                                notice = ""
                                try {
                                    val response = api("/chat", "POST", current, JSONObject().put("chat_id", chatId).put("message", text))
                                    messages = messages + ChatMessage(response.optString("message", "Tidak ada jawaban."), "assistant")
                                    refreshHome(current)
                                } catch (e: Exception) {
                                    messages = messages + ChatMessage(e.message ?: "Terjadi kesalahan.", "assistant")
                                } finally { loading = false }
                            }
                        },
                        onHistory = { tab = "Riwayat" }
                    )
                    "Global" -> GlobalChatScreen(
                        messages = globalMessages,
                        busy = loading,
                        myId = user.optString("id"),
                        onRefresh = {
                            val current = token ?: return@GlobalChatScreen
                            scope.launch {
                                loading = true
                                try { refreshSocial(current) } catch (e: Exception) { notice = e.message ?: "Gagal memuat Global Chat." }
                                finally { loading = false }
                            }
                        },
                        onSend = { text ->
                            val current = token ?: return@GlobalChatScreen
                            scope.launch {
                                loading = true
                                try {
                                    api("/global-chat/messages", "POST", current, JSONObject().put("content", text))
                                    refreshSocial(current)
                                } catch (e: Exception) { notice = e.message ?: "Pesan gagal dikirim." }
                                finally { loading = false }
                            }
                        }
                    )
                    "Pesan" -> DirectMessagesScreen(
                        conversations = dmConversations,
                        users = dmUsers,
                        messages = dmMessages,
                        activeConversationId = activeDmId,
                        myId = user.optString("id"),
                        busy = loading,
                        onSearch = { query ->
                            val current = token ?: return@DirectMessagesScreen
                            if (query.trim().length >= 2) scope.launch {
                                try {
                                    val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
                                    val rows = api("/users/search?q=$encoded", token = current).optJSONArray("users") ?: JSONArray()
                                    dmUsers = (0 until rows.length()).mapNotNull { i ->
                                        val row = rows.optJSONObject(i) ?: return@mapNotNull null
                                        DmUser(row.optString("id"), row.optString("nama"), row.optString("role"), row.optBoolean("is_admin"))
                                    }
                                } catch (e: Exception) { notice = e.message ?: "Pencarian gagal." }
                            } else dmUsers = emptyList()
                        },
                        onStart = { peerId ->
                            val current = token ?: return@DirectMessagesScreen
                            scope.launch {
                                loading = true
                                try {
                                    val result = api("/dm/conversations", "POST", current, JSONObject().put("user_id", peerId))
                                    activeDmId = result.optString("conversation_id")
                                    dmUsers = emptyList()
                                    val rows = api("/dm/messages?conversation_id=$activeDmId", token = current).optJSONArray("messages") ?: JSONArray()
                                    dmMessages = (0 until rows.length()).mapNotNull { i ->
                                        val row = rows.optJSONObject(i) ?: return@mapNotNull null
                                        SocialMessage(row.optString("id"), row.optString("sender_id"), row.optString("sender_name"),
                                            row.optString("sender_role"), row.optString("content"), row.optString("created_at"))
                                    }
                                    refreshSocial(current)
                                } catch (e: Exception) { notice = e.message ?: "Percakapan gagal dibuka." }
                                finally { loading = false }
                            }
                        },
                        onOpen = { conversationId ->
                            val current = token ?: return@DirectMessagesScreen
                            scope.launch {
                                loading = true
                                try {
                                    activeDmId = conversationId
                                    val rows = api("/dm/messages?conversation_id=$conversationId", token = current).optJSONArray("messages") ?: JSONArray()
                                    dmMessages = (0 until rows.length()).mapNotNull { i ->
                                        val row = rows.optJSONObject(i) ?: return@mapNotNull null
                                        SocialMessage(row.optString("id"), row.optString("sender_id"), row.optString("sender_name"),
                                            row.optString("sender_role"), row.optString("content"), row.optString("created_at"))
                                    }
                                    refreshSocial(current)
                                } catch (e: Exception) { notice = e.message ?: "Pesan gagal dimuat." }
                                finally { loading = false }
                            }
                        },
                        onBack = { activeDmId = null; dmMessages = emptyList() },
                        onSend = { text ->
                            val current = token ?: return@DirectMessagesScreen
                            val conversationId = activeDmId ?: return@DirectMessagesScreen
                            scope.launch {
                                loading = true
                                try {
                                    api("/dm/messages", "POST", current,
                                        JSONObject().put("conversation_id", conversationId).put("content", text))
                                    val rows = api("/dm/messages?conversation_id=$conversationId", token = current).optJSONArray("messages") ?: JSONArray()
                                    dmMessages = (0 until rows.length()).mapNotNull { i ->
                                        val row = rows.optJSONObject(i) ?: return@mapNotNull null
                                        SocialMessage(row.optString("id"), row.optString("sender_id"), row.optString("sender_name"),
                                            row.optString("sender_role"), row.optString("content"), row.optString("created_at"))
                                    }
                                    refreshSocial(current)
                                } catch (e: Exception) { notice = e.message ?: "Pesan gagal dikirim." }
                                finally { loading = false }
                            }
                        }
                    )
                    "Notifikasi" -> NotificationsScreen(
                        notifications = notifications,
                        unreadCount = unreadNotifications,
                        busy = loading,
                        onRefresh = {
                            val current = token ?: return@NotificationsScreen
                            scope.launch {
                                loading = true
                                try { refreshSocial(current) } catch (e: Exception) { notice = e.message ?: "Gagal memuat notifikasi." }
                                finally { loading = false }
                            }
                        },
                        onRead = { id ->
                            val current = token ?: return@NotificationsScreen
                            scope.launch {
                                try {
                                    api("/notifications/$id/read", "PATCH", current, JSONObject())
                                    refreshSocial(current)
                                } catch (e: Exception) { notice = e.message ?: "Gagal memperbarui notifikasi." }
                            }
                        },
                        onReadAll = {
                            val current = token ?: return@NotificationsScreen
                            scope.launch {
                                try {
                                    api("/notifications/read-all", "POST", current, JSONObject())
                                    refreshSocial(current)
                                } catch (e: Exception) { notice = e.message ?: "Gagal memperbarui notifikasi." }
                            }
                        }
                    )
                    "Riwayat" -> HistoryScreen(
                        chats = chats,
                        onOpen = { item ->
                            val current = token ?: return@HistoryScreen
                            scope.launch {
                                loading = true
                                try {
                                    val chat = api("/chat/${item.id}", token = current).optJSONObject("chat") ?: JSONObject()
                                    val rows = chat.optJSONArray("messages") ?: JSONArray()
                                    messages = (0 until rows.length()).mapNotNull { i ->
                                        val m = rows.optJSONObject(i) ?: return@mapNotNull null
                                        ChatMessage(m.optString("content"), m.optString("role"))
                                    }
                                    activeChatId = item.id
                                    activeChatTitle = item.title
                                    tab = "Chat"
                                } catch (e: Exception) { notice = e.message ?: "Gagal membuka chat." }
                                finally { loading = false }
                            }
                        }
                    )
                    "Lainnya" -> MoreScreen(onSelect = { tab = it })
                    "Nokos" -> NokosScreen()
                    "Paket" -> PackagesScreen(
                        packages = packages,
                        paymentInfo = paymentInfo,
                        onBuy = { item ->
                            val current = token ?: return@PackagesScreen
                            scope.launch {
                                loading = true
                                paymentInfo = ""
                                try {
                                    val result = api("/payments/create", "POST", current, JSONObject().put("package_id", item.id))
                                    val payment = result.optJSONObject("payment") ?: JSONObject()
                                    paymentInfo = "Tagihan ${payment.optString("package_name")} berhasil dibuat.\nNominal: Rp${payment.optInt("total_amount")}\nStatus: ${payment.optString("status")}\nQR: ${payment.optString("qr_string").ifBlank { payment.optString("qr_url") }}"
                                } catch (e: Exception) { paymentInfo = e.message ?: "Gagal membuat pembayaran." }
                                finally { loading = false }
                            }
                        }
                    )
                    else -> ProfileScreen(
                        user = user,
                        usage = usage,
                        onLogout = ::logout,
                        onRefresh = {
                            val current = token ?: return@ProfileScreen
                            scope.launch {
                                loading = true
                                try { refreshHome(current) } catch (e: Exception) { notice = e.message ?: "Gagal memperbarui." }
                                finally { loading = false }
                            }
                        }
                    )
                }
                }
                BottomDock(selected = tab, unreadCount = unreadNotifications, onSelect = { tab = it })
            }
        }
        if (loading && token.isNullOrBlank()) {
            CircularProgressIndicator(Modifier.align(Alignment.BottomCenter).padding(24.dp), color = Cyan)
        }
    }
}

@Composable
private fun AmbientGlow(modifier: Modifier = Modifier) {
    Box(modifier.size(300.dp)) {
        Box(Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Color(0x559B7BFF), Color(0x229B7BFF), Color.Transparent)),
            CircleShape
        ))
        Box(Modifier.align(Alignment.TopEnd).padding(34.dp).size(150.dp).background(
            Brush.radialGradient(listOf(Color(0x4462D9F5), Color.Transparent)),
            CircleShape
        ))
    }
}

@Composable
internal fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .then(Modifier)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xDD292B45), Color(0xBB171B30), Color(0xAA101525))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(Color(0x88FFFFFF), Color(0x227C8BFF), Color(0x3362D9F5), Color(0x22FFFFFF))
                ),
                shape = shape
            )
            .padding(1.dp),
        content = content
    )
}

@Composable
private fun AuthScreen(
    mode: String,
    busy: Boolean,
    notice: String,
    onMode: (String) -> Unit,
    onSubmit: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var identity by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val register = mode == "register"

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(76.dp).clip(RoundedCornerShape(25.dp))
                .background(Brush.linearGradient(listOf(Violet, Cyan))),
            contentAlignment = Alignment.Center
        ) { Text("D", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black) }
        Spacer(Modifier.height(22.dp))
        Text("DALZZ AI", color = Ink, fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Your intelligent workspace", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        GlassCard(Modifier.fillMaxWidth().padding(1.dp)) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(if (register) "Buat akun" else "Selamat datang kembali", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(if (register) "Daftar untuk mulai menggunakan DALZZ AI." else "Masuk untuk melanjutkan percakapan.", color = Muted, fontSize = 13.sp)
                if (register) {
                    GlassInput(name, { name = it }, "Nama lengkap")
                    GlassInput(username, { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(20) }, "Username (3–20 karakter)")
                    GlassInput(identity, { identity = it }, "Email", keyboard = KeyboardType.Email)
                } else {
                    GlassInput(identity, { identity = it }, "Email atau username", keyboard = KeyboardType.Email)
                }
                GlassInput(password, { password = it }, "Password", password = !showPassword, trailing = {
                    Text(if (showPassword) "Sembunyikan" else "Lihat", color = Cyan, fontSize = 11.sp, modifier = Modifier.clickable { showPassword = !showPassword })
                })
                if (notice.isNotBlank()) Text(notice, color = Color(0xFFFFB4AB), fontSize = 12.sp)
                GradientButton(if (busy) "Memproses..." else if (register) "Buat akun" else "Masuk", busy) {
                    onSubmit(name, username, identity, password)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (register) "Sudah punya akun? " else "Belum punya akun? ", color = Muted, fontSize = 12.sp)
                    Text(if (register) "Masuk" else "Daftar", color = Cyan, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.clickable { onMode(if (register) "login" else "register") })
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Secure account · DALZZ AI", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun OtpVerifyScreen(
    email: String,
    busy: Boolean,
    notice: String,
    onVerify: (String) -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(76.dp).clip(RoundedCornerShape(25.dp))
                .background(Brush.linearGradient(listOf(Violet, Cyan))),
            contentAlignment = Alignment.Center
        ) { Text("D", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black) }
        Spacer(Modifier.height(22.dp))
        Text("DALZZ AI", color = Ink, fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("EMAIL VERIFICATION", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(28.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Verifikasi email", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Masukkan kode 6 digit yang dikirim ke " + email, color = Muted, fontSize = 13.sp)
                GlassInput(
                    code,
                    { value -> code = value.filter(Char::isDigit).take(6) },
                    "Kode OTP 6 digit",
                    keyboard = KeyboardType.Number
                )
                if (notice.isNotBlank()) Text(notice, color = if (notice.contains("berhasil", true) || notice.contains("dikirim", true)) Cyan else Color(0xFFFFB4AB), fontSize = 12.sp)
                GradientButton("Verifikasi & buat akun", busy || code.length != 6) {
                    onVerify(code)
                }
                Text(
                    "Kirim ulang kode",
                    color = Cyan,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !busy, onClick = onResend)
                        .padding(vertical = 8.dp)
                )
                Text(
                    "Kembali ke pendaftaran",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !busy, onClick = onBack)
                        .padding(vertical = 5.dp)
                )
                Text("Kode berlaku 10 menit. Jangan bagikan kode ini kepada siapa pun.", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun GlassInput(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    keyboard: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, color = Muted, fontSize = 12.sp)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Color(0x66101220)).border(1.dp, Line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValue,
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp)
            )
            trailing?.invoke()
        }
    }
}

@Composable
private fun GradientButton(text: String, busy: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(Violet, Color(0xFF5B9CEB), Cyan)))
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(21.dp), color = Color.White, strokeWidth = 2.dp)
        else Text(text, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TopHeader(title: String, subtitle: String, onNewChat: () -> Unit, onProfile: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(listOf(Violet, Color(0xFF6B8BFF), Cyan)))
                .border(1.dp, Color(0x88FFFFFF), RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("D", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1)
        }
        DockAction("＋", onNewChat)
        Spacer(Modifier.width(7.dp))
        DockAction("Akun", onProfile)
    }
}

@Composable
internal fun DockAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(15.dp))
            .background(Brush.linearGradient(listOf(Color(0xAA343750), Color(0x66171C30))))
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Text(text, color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ChatScreen(
    messages: List<ChatMessage>,
    busy: Boolean,
    onSend: (String) -> Unit,
    onHistory: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("Apa yang ingin kamu buat?", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Tanyakan ide, belajar, coding, dan lainnya.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(22.dp))
                listOf("Bantu buat aplikasi Android", "Jelaskan konsep yang sulit", "Buat ide proyek kreatif").forEach { prompt ->
                    Text(prompt, color = Ink, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(16.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(16.dp)).clickable { input = prompt }.padding(15.dp))
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(messages) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.role == "user") Arrangement.End else Arrangement.Start) {
                        Text(message.content, color = Ink, fontSize = 14.sp, lineHeight = 21.sp,
                            modifier = Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(19.dp))
                                .background(if (message.role == "user") Color(0xFF6653B5) else Panel)
                                .border(1.dp, Line, RoundedCornerShape(19.dp)).padding(14.dp))
                    }
                }
            }
        }
        if (busy) Text("DALZZ AI sedang berpikir...", color = Cyan, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(22.dp))
                .background(Panel).border(1.dp, Line, RoundedCornerShape(22.dp)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
                decorationBox = { inner -> Box { if (input.isBlank()) Text("Tulis pesan...", color = Muted, fontSize = 14.sp); inner() } }
            )
            Text("Kirim", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(15.dp)).background(Brush.horizontalGradient(listOf(Violet, Cyan))).clickable(enabled = input.isNotBlank() && !busy) { val text = input.trim(); input = ""; onSend(text) }.padding(horizontal = 17.dp, vertical = 13.dp))
        }
    }
}

@Composable
private fun HistoryScreen(chats: List<ChatItem>, onOpen: (ChatItem) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("Riwayat percakapan", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Percakapan tersimpan di akun DALZZ AI.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp, bottom = 16.dp))
        if (chats.isEmpty()) Text("Belum ada percakapan.", color = Muted)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(chats) { chat ->
                GlassCard(Modifier.fillMaxWidth().clickable { onOpen(chat) }) {
                    Column(Modifier.padding(16.dp)) {
                        Text(chat.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(chat.updated, color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PackagesScreen(packages: List<PackageItem>, paymentInfo: String, onBuy: (PackageItem) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("Paket & pembayaran", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Pilih paket untuk menambah akses DALZZ AI.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp, bottom = 15.dp))
        if (paymentInfo.isNotBlank()) GlassCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Text(paymentInfo, color = Cyan, fontSize = 12.sp, modifier = Modifier.padding(15.dp))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
            items(packages) { item ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(item.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Limit: ${item.limit} pesan", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Rp${item.amount}", color = Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            DockAction("Beli", onClick = { onBuy(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileScreen(user: JSONObject, usage: JSONObject, onLogout: () -> Unit, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pengaturan akun", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(user.optString("nama", "Pengguna"), color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(user.optString("email"), color = Muted, fontSize = 12.sp)
                Text("Role: ${if (user.optString("role") == "owner") "owner" else if (user.optInt("akses_admin") == 1) "admin" else "user"}  ·  Paket: ${user.optString("tier", "Free")}", color = Cyan, fontSize = 12.sp)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Penggunaan", color = Ink, fontWeight = FontWeight.Bold)
                Text("Terpakai: ${usage.optInt("used")} / ${if (usage.isNull("limit") || usage.opt("limit") == JSONObject.NULL) "Unlimited" else usage.optInt("limit")}", color = Muted, fontSize = 13.sp)
                Text("Sisa: ${if (usage.isNull("remaining") || usage.opt("remaining") == JSONObject.NULL) "Unlimited" else usage.optInt("remaining")}", color = Cyan, fontSize = 13.sp)
            }
        }
        DockAction("Perbarui data akun", onRefresh)
        Spacer(Modifier.weight(1f))
        GradientButton("Keluar dari akun") { onLogout() }
    }
}


@Composable
private fun BottomDock(selected: String, unreadCount: Int, onSelect: (String) -> Unit) {
    val items = listOf("Chat", "Global", "Pesan", "Notifikasi", "Lainnya")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xEE292C45), Color(0xE6111528))))
            .border(1.dp, Brush.linearGradient(listOf(Color(0x77FFFFFF), Color(0x2262D9F5))), RoundedCornerShape(26.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        items.forEach { item ->
            val active = selected == item
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(19.dp))
                    .background(if (active) Brush.linearGradient(listOf(Color(0x886C5CC5), Color(0x6655B8D8))) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                    .border(if (active) 1.dp else 0.dp, if (active) Color(0x55FFFFFF) else Color.Transparent, RoundedCornerShape(19.dp))
                    .clickable { onSelect(item) }.padding(vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(if (item == "Notifikasi" && unreadCount > 0) "Notifikasi $unreadCount" else item, color = if (active) Color.White else Muted, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                if (active) Spacer(Modifier.padding(top = 4.dp).width(15.dp).height(2.dp).clip(CircleShape).background(Cyan))
            }
        }
    }
}
