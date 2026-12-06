package com.dalzz.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun NokosScreen() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Nomor Virtual", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(
            "Katalog layanan nomor virtual DALZZ AI.",
            color = Muted,
            fontSize = 13.sp
        )
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xDD292B45), Color(0xBB171B30), Color(0xAA101525))
                    ),
                    RoundedCornerShape(24.dp)
                )
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x3362D9F5))),
                    RoundedCornerShape(24.dp)
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Belum tersedia", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                "Layanan belum diaktifkan. Katalog, negara, harga, dan pemesanan akan muncul setelah penyedia resmi terhubung dan ketersediaan nomor dapat diverifikasi.",
                color = Ink,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
        Column(
            Modifier.fillMaxWidth()
                .background(Color(0x6617192A), RoundedCornerShape(20.dp))
                .border(1.dp, Line, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text("Yang akan tersedia", color = Ink, fontWeight = FontWeight.SemiBold)
            Text("• Katalog negara dan layanan", color = Muted, fontSize = 13.sp)
            Text("• Harga dan ketersediaan yang terverifikasi", color = Muted, fontSize = 13.sp)
            Text("• Riwayat pesanan dan status transaksi", color = Muted, fontSize = 13.sp)
            Text("• Notifikasi perubahan status", color = Muted, fontSize = 13.sp)
        }
    }
}
