package com.videolizer.app

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

private val WarnaLatarStudio = Color(0xFF101114)
private val WarnaKartuStudio = Color(0xFF1B1D22)
private val WarnaEmasStudio = Color(0xFFD6B15E)
private val WarnaTeksStudio = Color(0xFFF5F5F5)
private val WarnaRedupStudio = Color(0xFFAAAEB8)

@Composable
fun VisualizerStudioScreen(onKembali: () -> Unit, audioUri: Uri? = null) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("videolizer_visualizer", android.content.Context.MODE_PRIVATE) }
    val saved = remember { runCatching { JSONObject(prefs.getString("settings", "{}") ?: "{}") }.getOrDefault(JSONObject()) }
    var gaya by remember { mutableStateOf(runCatching { GayaVisualizer.valueOf(saved.optString("gaya", "BATANG")) }.getOrDefault(GayaVisualizer.BATANG)) }
    var warna by remember { mutableStateOf(Color(saved.optLong("warna", 0xFFD6B15E))) }
    var transparansi by remember { mutableFloatStateOf(saved.optDouble("transparansi", 0.9).toFloat()) }
    var sensitivitas by remember { mutableFloatStateOf(saved.optDouble("sensitivitas", 1.0).toFloat()) }
    var global by remember { mutableStateOf(saved.optBoolean("global", true)) }
    var aktif by remember { mutableStateOf(saved.optBoolean("aktif", true)) }
    val player = remember { ExoPlayer.Builder(context).build() }
    var amplitudo by remember { mutableFloatStateOf(0f) }
    var analyzer by remember { mutableStateOf<AudioSpectrumAnalyzer?>(null) }
    var sedangDiputar by remember { mutableStateOf(false) }

    fun pasangAnalyzer(sessionId: Int) {
        if (sessionId <= 0 || !sedangDiputar) return
        analyzer?.close()
        analyzer = runCatching {
            AudioSpectrumAnalyzer(sessionId) { level -> amplitudo = level }
        }.getOrNull()
    }

    val playerListener = remember {
        object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                pasangAnalyzer(audioSessionId)
            }
        }
    }

    fun mulaiPutar() {
        if (audioUri == null) return
        sedangDiputar = true
        player.play()
        pasangAnalyzer(player.audioSessionId)
    }

    val izinAudio = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) mulaiPutar()
    }
    LaunchedEffect(audioUri) {
        if (audioUri != null) {
            player.setMediaItem(MediaItem.fromUri(audioUri))
            player.prepare()
        }
    }
    DisposableEffect(player, playerListener) {
        player.addListener(playerListener)
        onDispose {
            player.removeListener(playerListener)
            analyzer?.close()
            player.release()
        }
    }

    LaunchedEffect(gaya, warna, transparansi, sensitivitas, global, aktif) {
        val data = JSONObject()
            .put("gaya", gaya.name)
            .put("warna", warna.value.toLong())
            .put("transparansi", transparansi)
            .put("sensitivitas", sensitivitas)
            .put("global", global)
            .put("aktif", aktif)
        prefs.edit().putString("settings", data.toString()).apply()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(WarnaLatarStudio).padding(18.dp)
    ) {
        Text("Studio Visualizer", color = WarnaEmasStudio, fontSize = 24.sp)
        Text("Pilih gaya, lalu geser overlay pada area pratinjau.", color = WarnaRedupStudio, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF252932)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(180.dp)
        ) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                Text("AREA PRATINJAU VISUAL", color = WarnaRedupStudio, modifier = Modifier.padding(12.dp), fontSize = 11.sp)
                if (aktif) {
                    VisualizerOverlay(
                        amplitudo = amplitudo,
                        pengaturan = PengaturanVisualizer(
                            gaya = gaya,
                            warna = warna,
                            transparansi = transparansi,
                            sensitivitas = sensitivitas,
                            global = global
                        ),
                        modifier = Modifier.padding(top = 28.dp, start = 10.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (sedangDiputar) {
                    player.pause()
                    analyzer?.close()
                    analyzer = null
                    amplitudo = 0f
                    sedangDiputar = false
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    mulaiPutar()
                } else {
                    izinAudio.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            enabled = audioUri != null,
            colors = ButtonDefaults.buttonColors(containerColor = WarnaEmasStudio, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (sedangDiputar) "Jeda Audio Pratinjau" else "Putar Audio Pratinjau", fontSize = 12.sp) }
        if (audioUri == null) {
            Text("Tambahkan lagu terlebih dahulu untuk mencoba visualizer dengan audio nyata.", color = WarnaRedupStudio, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Aktifkan visualizer", color = WarnaTeksStudio)
            Switch(checked = aktif, onCheckedChange = { aktif = it })
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Terapkan ke semua lagu", color = WarnaTeksStudio, fontSize = 13.sp)
            Switch(checked = global, onCheckedChange = { global = it })
        }

        Text("10 jenis visualizer", color = WarnaTeksStudio, fontSize = 17.sp)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GayaVisualizer.entries.toList()) { item ->
                Button(
                    onClick = { gaya = item },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (gaya == item) WarnaEmasStudio else WarnaKartuStudio,
                        contentColor = if (gaya == item) Color.Black else WarnaTeksStudio
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(item.judul, fontSize = 11.sp)
                }
            }
        }

        Text("Warna", color = WarnaTeksStudio, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(Color(0xFFD6B15E), Color.White, Color(0xFF5BC0EB), Color(0xFFE66B9A), Color(0xFF8BD17C)).forEach { pilihan ->
                Button(
                    onClick = { warna = pilihan },
                    colors = ButtonDefaults.buttonColors(containerColor = pilihan),
                    modifier = Modifier.weight(1f).height(36.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) { }
            }
        }
        Text("Transparansi: ${(transparansi * 100).toInt()}%", color = WarnaTeksStudio, fontSize = 13.sp)
        Slider(value = transparansi, onValueChange = { transparansi = it }, valueRange = 0.1f..1f)
        Text("Sensitivitas: ${(sensitivitas * 100).toInt()}%", color = WarnaTeksStudio, fontSize = 13.sp)
        Slider(value = sensitivitas, onValueChange = { sensitivitas = it }, valueRange = 0.2f..2f)
        Button(
            onClick = onKembali,
            colors = ButtonDefaults.buttonColors(containerColor = WarnaEmasStudio, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Selesai") }
    }
}
