package com.dalzz.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MoreScreen(onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Menu lainnya", color = Color(0xFFF6F4FF), fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("Akses fitur akun dan layanan DALZZ AI.", color = Color(0xFF9A9CB2), fontSize = 12.sp)
        listOf(
            "Riwayat" to "Lihat percakapan AI sebelumnya",
            "Paket" to "Paket dan pembayaran",
            "Nokos" to "Informasi layanan nomor virtual",
            "Profil" to "Akun, penggunaan, dan pengaturan sesi"
        ).forEach { (label, description) ->
            Column(
                Modifier.fillMaxWidth().background(Color(0xCC171A2B), RoundedCornerShape(20.dp))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                    .clickable { onSelect(label) }.padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label, color = Color(0xFFF6F4FF), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(description, color = Color(0xFF9A9CB2), fontSize = 11.sp)
                    }
                    Text("Buka", color = Color(0xFF62D9F5), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}