package com.dalzz.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class SocialMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderRole: String,
    val content: String,
    val createdAt: String
)

internal data class DmConversation(
    val id: String,
    val peerId: String,
    val peerName: String,
    val lastMessage: String,
    val unread: Int
)

internal data class DmUser(
    val id: String,
    val name: String,
    val role: String,
    val isAdmin: Boolean
)

internal data class AppNotification(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val createdAt: String,
    val isRead: Boolean
)

@Composable
internal fun GlobalChatScreen(
    messages: List<SocialMessage>,
    busy: Boolean,
    myId: String,
    onRefresh: () -> Unit,
    onSend: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Global Chat", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Pesan otomatis dihapus setelah 24 jam.", color = Muted, fontSize = 11.sp)
            }
            DockAction("Muat ulang", onRefresh)
        }
        Spacer(Modifier.height(12.dp))
        if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Belum ada pesan. Mulai percakapan!", color = Muted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    val mine = message.senderId == myId
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(if (mine) Color(0x553F3674) else Panel)
                            .border(1.dp, Line, RoundedCornerShape(18.dp))
                            .padding(13.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(message.senderName, color = if (message.senderRole == "owner") Cyan else Violet,
                                fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (message.senderRole == "owner") Text("OWNER", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            else if (message.senderRole == "admin") Text("ADMIN", color = Cyan, fontSize = 9.sp)
                        }
                        Text(message.content, color = Ink, fontSize = 14.sp, lineHeight = 20.sp,
                            modifier = Modifier.padding(top = 6.dp))
                        Text(message.createdAt, color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 7.dp))
                    }
                }
            }
        }
        if (busy) Text("Memuat...", color = Cyan, fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(20.dp))
                .background(Panel).border(1.dp, Line, RoundedCornerShape(20.dp)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(input, { input = it }, Modifier.weight(1f).padding(10.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
                decorationBox = { inner -> Box { if (input.isBlank()) Text("Tulis ke semua pengguna...", color = Muted, fontSize = 13.sp); inner() } })
            DockAction("Kirim") {
                val text = input.trim()
                if (text.isNotEmpty() && !busy) { input = ""; onSend(text) }
            }
        }
    }
}

@Composable
internal fun DirectMessagesScreen(
    conversations: List<DmConversation>,
    users: List<DmUser>,
    messages: List<SocialMessage>,
    activeConversationId: String?,
    myId: String,
    busy: Boolean,
    onSearch: (String) -> Unit,
    onStart: (String) -> Unit,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    onSend: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (activeConversationId == null) {
            Text("Pesan pribadi", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Cari pengguna atau lanjutkan percakapan.", color = Muted, fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel)
                .border(1.dp, Line, RoundedCornerShape(16.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(query, { query = it; onSearch(it) }, Modifier.weight(1f),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
                    decorationBox = { inner -> Box { if (query.isBlank()) Text("Cari nama pengguna...", color = Muted); inner() } })
            }
            if (users.isNotEmpty()) {
                Text("Hasil pencarian", color = Cyan, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp, bottom = 5.dp))
                users.forEach { person ->
                    GlassCard(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { onStart(person.id) }) {
                        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(person.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(if (person.role == "owner") "Owner" else if (person.isAdmin) "Admin" else "Pengguna",
                                    color = Muted, fontSize = 10.sp)
                            }
                            Text("Pesan", color = Cyan, fontSize = 12.sp)
                        }
                    }
                }
            }
            Text("Percakapan", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 14.dp, bottom = 7.dp))
            if (conversations.isEmpty()) Text("Belum ada percakapan pribadi.", color = Muted, fontSize = 12.sp)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(conversations, key = { it.id }) { item ->
                    GlassCard(Modifier.fillMaxWidth().clickable { onOpen(item.id) }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.peerName, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(item.lastMessage.ifBlank { "Mulai percakapan" }, color = Muted, fontSize = 11.sp, maxLines = 1)
                            }
                            if (item.unread > 0) Text(item.unread.toString(), color = Color.White,
                                fontSize = 10.sp, modifier = Modifier.clip(RoundedCornerShape(20.dp))
                                    .background(Violet).padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DockAction("Kembali", onBack)
                Text(conversations.firstOrNull { it.id == activeConversationId }?.peerName ?: "Percakapan",
                    color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 12.dp))
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)) {
                items(messages, key = { it.id }) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.senderId == myId) Arrangement.End else Arrangement.Start) {
                        Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(17.dp))
                            .background(if (message.senderId == myId) Color(0xFF51428E) else Panel)
                            .border(1.dp, Line, RoundedCornerShape(17.dp)).padding(12.dp)) {
                            Text(message.content, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
                            Text(message.createdAt, color = Color(0xFFCAC6E0), fontSize = 9.sp,
                                modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(20.dp))
                .background(Panel).border(1.dp, Line, RoundedCornerShape(20.dp)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(input, { input = it }, Modifier.weight(1f).padding(10.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
                    decorationBox = { inner -> Box { if (input.isBlank()) Text("Tulis pesan...", color = Muted); inner() } })
                DockAction(if (busy) "..." else "Kirim") {
                    val text = input.trim()
                    if (text.isNotEmpty() && !busy) { input = ""; onSend(text) }
                }
            }
        }
    }
}

@Composable
internal fun NotificationsScreen(
    notifications: List<AppNotification>,
    unreadCount: Int,
    busy: Boolean,
    onRefresh: () -> Unit,
    onRead: (String) -> Unit,
    onReadAll: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Notifikasi", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("$unreadCount belum dibaca", color = Muted, fontSize = 11.sp)
            }
            DockAction("Muat ulang", onRefresh)
        }
        if (unreadCount > 0) {
            Text("Tandai semua dibaca", color = Cyan, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.End).clickable { onReadAll() }.padding(vertical = 12.dp))
        }
        if (notifications.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (busy) CircularProgressIndicator(color = Cyan) else Text("Belum ada notifikasi.", color = Muted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(notifications, key = { it.id }) { item ->
                    GlassCard(Modifier.fillMaxWidth().clickable { if (!item.isRead) onRead(item.id) }) {
                        Column(Modifier.padding(15.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                    modifier = Modifier.weight(1f))
                                if (!item.isRead) Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(Cyan))
                            }
                            Text(item.body, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                            Text(item.createdAt, color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 7.dp))
                        }
                    }
                }
            }
        }
    }
}
