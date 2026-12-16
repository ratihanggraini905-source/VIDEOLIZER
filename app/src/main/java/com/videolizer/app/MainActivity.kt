package com.videolizer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Latar = Color(0xFF101114)
private val Kartu = Color(0xFF1B1D22)
private val Emas = Color(0xFFD6B15E)
private val Putih = Color(0xFFF5F5F5)
private val Abu = Color(0xFFAAAEB8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Latar) {
                    BerandaVideolizer()
                }
            }
        }
    }
}

private data class Alat(
    val judul: String,
    val keterangan: String,
    val ikon: ImageVector
)

@Composable
private fun BerandaVideolizer() {
    val alat = listOf(
        Alat("Tambahkan Lagu", "Pilih banyak berkas MP3", Icons.Default.LibraryMusic),
        Alat("Tambahkan Foto/Video", "Pilih visual untuk setiap lagu", Icons.Default.Image),
        Alat("Visualizer Overlay", "Pilih dan atur 10 gaya visualizer", Icons.Default.GraphicEq),
        Alat("Editor Teks", "Atur teks global dan per lagu", Icons.Default.TextFields),
        Alat("Pengaturan Visual", "Atur tampilan global dan per lagu", Icons.Default.Movie),
        Alat("Pratinjau & Ekspor", "Gabungkan menjadi satu video MP4", Icons.Default.Movie)
    )

    Column(
        modifier = Modifier.fillMaxSize().background(Latar).padding(20.dp)
    ) {
        Text("VIDEOLIZER", color = Emas, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text("Studio pembuat video musik", color = Abu, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Kartu),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("Buat video baru", color = Putih, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pasangkan satu lagu dengan satu foto atau video, tambahkan teks dan visualizer overlay, lalu ekspor sebagai satu video panjang.",
                    color = Abu,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("Peralatan", color = Putih, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(alat) { item ->
                KartuAlat(item)
            }
        }
    }
}

@Composable
private fun KartuAlat(item: Alat) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Kartu),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(Emas.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(item.ikon, contentDescription = null, tint = Emas)
            }
            Text(item.judul, color = Putih, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(item.keterangan, color = Abu, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}
