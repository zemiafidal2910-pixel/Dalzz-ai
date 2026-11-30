
package com.dalzz.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Msg(val text: String, val user: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                App()
            }
        }
    }
}

@Composable
fun App() {
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    var base by remember {
        mutableStateOf("https://dalzz-assistant-api.ridancok.workers.dev")
    }

    var endpoint by remember { mutableStateOf("/chat") }
    var settings by remember { mutableStateOf(false) }

    val msgs = remember { mutableStateListOf<Msg>() }
    val scope = rememberCoroutineScope()

    val bg = Color(0xFF080910)
    val glass = Color(0xFF171927)
    val purple = Color(0xFF9670FF)
    val white = Color(0xFFF5F4FF)
    val muted = Color(0xFF9293A8)

    fun send(t: String) {
        if (t.isBlank() || busy) return

        msgs.add(Msg(t.trim(), true))
        input = ""
        busy = true

        val snapshot = msgs.toList()

        scope.launch {
            try {
                val reply = withContext(Dispatchers.IO) {
                    val cleanBase = base.trim().removeSuffix("/")
                    val cleanEndpoint = endpoint.trim().removePrefix("/")

                    val urlString = if (endpoint.trim().startsWith("http")) {
                        endpoint.trim()
                    } else {
                        "$cleanBase/$cleanEndpoint"
                    }

                    val c = URL(urlString).openConnection() as HttpURLConnection
                    c.requestMethod = "POST"
                    c.connectTimeout = 20000
                    c.readTimeout = 60000
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")

                    val a = org.json.JSONArray()

                    snapshot.forEach {
                        a.put(
                            JSONObject()
                                .put("role", if (it.user) "user" else "assistant")
                                .put("content", it.text)
                        )
                    }

                    val payload = JSONObject()
                        .put("message", t)
                        .put("messages", a)

                    c.outputStream.use {
                        it.write(payload.toString().toByteArray(Charsets.UTF_8))
                    }

                    val responseCode = c.responseCode

                    val stream = if (responseCode in 200..299) {
                        c.inputStream
                    } else {
                        c.errorStream
                    }

                    val body = stream.bufferedReader().use { it.readText() }

                    if (responseCode !in 200..299) {
                        throw Exception(body)
                    }

                    val j = JSONObject(body)

                    j.optString("reply")
                        .ifBlank {
                            j.optString("response")
                                .ifBlank {
                                    j.optString("answer")
                                        .ifBlank {
                                            j.optString("text")
                                        }
                                }
                        }
                        .ifBlank { body }
                }

                msgs.add(Msg(reply, false))

            } catch (e: Exception) {
                msgs.add(
                    Msg(
                        "Koneksi gagal: ${e.message ?: "error"}",
                        false
                    )
                )
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(bg)
            .padding(14.dp)
    ) {

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "✦ Dalzz AI",
                Modifier.weight(1f),
                color = white,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "⚙",
                color = white,
                modifier = Modifier.clickable {
                    settings = true
                }
            )
        }

        if (msgs.isEmpty()) {

            Column(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    "Halo, saya Dalzz AI",
                    color = white,
                    fontSize = 26.sp
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    "Asisten cerdas untuk ide dan kreativitas",
                    color = muted
                )

                Spacer(Modifier.height(20.dp))

                listOf(
                    "Buatkan kode aplikasi",
                    "Jelaskan sesuatu",
                    "Bantu menulis",
                    "Cari ide kreatif"
                ).forEach {
                    Text(
                        it,
                        Modifier
                            .fillMaxWidth()
                            .padding(6.dp)
                            .background(glass, RoundedCornerShape(15.dp))
                            .clickable { input = it }
                            .padding(16.dp),
                        color = white
                    )
                }
            }

        } else {

            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(msgs) { m ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (m.user) {
                            Arrangement.End
                        } else {
                            Arrangement.Start
                        }
                    ) {
                        Text(
                            m.text,
                            Modifier
                                .widthIn(max = 320.dp)
                                .background(
                                    if (m.user) purple else glass,
                                    RoundedCornerShape(18.dp)
                                )
                                .padding(15.dp),
                            color = white
                        )
                    }
                }
            }
        }

        if (busy) {
            Text(
                "Dalzz AI sedang berpikir...",
                color = muted
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(glass, RoundedCornerShape(24.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            BasicTextField(
                input,
                { input = it },
                Modifier.weight(1f),
                textStyle = TextStyle(
                    color = white,
                    fontSize = 16.sp
                ),
                decorationBox = { inner ->
                    Box {
                        if (input.isEmpty()) {
                            Text(
                                "Tanyakan sesuatu...",
                                color = muted
                            )
                        }
                        inner()
                    }
                }
            )

            Text(
                " ↑ ",
                Modifier.clickable {
                    send(input)
                },
                color = white,
                fontSize = 22.sp
            )
        }
    }

    if (settings) {
        AlertDialog(
            onDismissRequest = { settings = false },
            containerColor = glass,
            title = {
                Text("API settings", color = white)
            },
            text = {
                Column {
                    Text("Base URL", color = muted)

                    BasicTextField(
                        base,
                        { base = it },
                        textStyle = TextStyle(color = white),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    )

                    Text("Endpoint", color = muted)

                    BasicTextField(
                        endpoint,
                        { endpoint = it },
                        textStyle = TextStyle(color = white),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { settings = false }
                ) {
                    Text("Done")
                }
            }
        )
    }
}
