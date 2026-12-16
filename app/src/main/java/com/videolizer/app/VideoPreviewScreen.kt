package com.videolizer.app

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class PreviewMediaPair(val audio: Uri, val visual: Uri, val audioName: String, val visualName: String)

@Composable
fun VideoPreviewScreen(pairs: List<PreviewMediaPair>, onClose: () -> Unit) {
    val context = LocalContext.current
    var selectedIndex by remember { mutableStateOf(0) }
    val selected = pairs.getOrNull(selectedIndex)
    val editorSettings = remember(selectedIndex) {
        val project = EditorSettingsStore.load(context)
        if (project.gunakanGlobal) project.global
        else project.perKlip[selected?.audio?.toString()] ?: project.global
    }
    val visualizerSettings = remember {
        val saved = runCatching {
            JSONObject(context.getSharedPreferences("videolizer_visualizer", android.content.Context.MODE_PRIVATE)
                .getString("settings", "{}") ?: "{}")
        }.getOrDefault(JSONObject())
        if (saved.optBoolean("aktif", false)) PengaturanVisualizer(
            gaya = runCatching { GayaVisualizer.valueOf(saved.optString("gaya", "BATANG")) }.getOrDefault(GayaVisualizer.BATANG),
            warna = Color(saved.optLong("warna", 0xFFD6B15E)),
            transparansi = saved.optDouble("transparansi", 0.9).toFloat().coerceIn(0f, 1f),
            sensitivitas = saved.optDouble("sensitivitas", 1.0).toFloat().coerceIn(0.1f, 3f),
            global = true
        ) else null
    }
    val isVideo = remember(selected?.visual) {
        selected?.visual?.let { context.contentResolver.getType(it)?.startsWith("video/") } == true
    }
    val videoPlayer = remember(selected?.visual, isVideo) {
        if (isVideo && selected != null) ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(selected.visual))
            volume = 0f
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
        } else null
    }
    val audioPlayer = remember(selected?.audio) {
        selected?.let { ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(it.audio))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
        } }
    }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var menuOpen by remember { mutableStateOf(false) }
    var audioLevels by remember(selected?.audio) { mutableStateOf(FloatArray(0)) }

    fun stopPreview() {
        videoPlayer?.pause()
        videoPlayer?.seekTo(0)
        audioPlayer?.pause()
        audioPlayer?.seekTo(0)
        positionMs = 0L
        playing = false
    }

    LaunchedEffect(selected?.audio, selected?.visual) {
        stopPreview()
        durationMs = 0L
        audioLevels = FloatArray(0)
        val current = selected ?: return@LaunchedEffect
        durationMs = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, current.audio)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } catch (_: Exception) { 0L }
            finally { runCatching { retriever.release() } }
        }
        if (visualizerSettings != null) {
            audioLevels = withContext(Dispatchers.IO) {
                runCatching { AudioAmplitudeSampler.sample(context, current.audio) }.getOrDefault(FloatArray(0))
            }
        }
        audioPlayer?.seekTo(0)
        videoPlayer?.seekTo(0)
    }

    DisposableEffect(videoPlayer, audioPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    videoPlayer?.pause()
                    audioPlayer?.pause()
                    playing = false
                }
            }
        }
        audioPlayer?.addListener(listener)
        onDispose {
            audioPlayer?.removeListener(listener)
            videoPlayer?.release()
            audioPlayer?.release()
        }
    }

    LaunchedEffect(playing, audioPlayer) {
        while (playing && audioPlayer != null) {
            positionMs = audioPlayer.currentPosition.coerceAtLeast(0L)
            val total = audioPlayer.duration
            if (total > 0L) durationMs = total
            if (durationMs > 0L && positionMs >= durationMs) {
                stopPreview()
            } else {
                val target = positionMs
                if (videoPlayer != null && kotlin.math.abs(videoPlayer.currentPosition - target) > 650L) {
                    videoPlayer.seekTo(target)
                }
                delay(150)
            }
        }
    }

    val level = audioLevels.getOrNull((positionMs / 100L).toInt()) ?: 0f
    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101114)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("PRATINJAU KOMPOSISI", color = Color(0xFFD6B15E), fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Box {
            Button(onClick = { menuOpen = true }, enabled = pairs.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343840)),
                modifier = Modifier.fillMaxWidth()) {
                Text(selected?.let { "Klip ${selectedIndex + 1} • ${it.audioName}" } ?: "Belum ada pasangan media")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                pairs.forEachIndexed { index, pair ->
                    DropdownMenuItem(text = { Text("${index + 1}. ${pair.audioName}") }, onClick = {
                        stopPreview()
                        selectedIndex = index
                        menuOpen = false
                    })
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black).clipToBounds(),
            contentAlignment = Alignment.Center) {
            when {
                selected == null -> Text("Tambahkan pasangan lagu dan foto/video.", color = Color.White)
                isVideo && videoPlayer != null -> AndroidView(
                    factory = { viewContext -> PlayerView(viewContext).apply {
                        player = videoPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    } },
                    update = { it.player = videoPlayer },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = editorSettings.skalaVisual
                        scaleY = editorSettings.skalaVisual
                        rotationZ = editorSettings.rotasiVisual
                        translationX = (editorSettings.posisiVisualX - 0.5f) * size.width * 0.8f
                        translationY = (editorSettings.posisiVisualY - 0.5f) * size.height * 0.8f
                    }
                )
                else -> AndroidView(
                    factory = { viewContext -> ImageView(viewContext).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageURI(selected.visual)
                    } },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = editorSettings.skalaVisual
                        scaleY = editorSettings.skalaVisual
                        rotationZ = editorSettings.rotasiVisual
                        translationX = (editorSettings.posisiVisualX - 0.5f) * size.width * 0.8f
                        translationY = (editorSettings.posisiVisualY - 0.5f) * size.height * 0.8f
                    }
                )
            }
            if (selected != null && editorSettings.teks.isNotBlank()) {
                Text(
                    editorSettings.teks,
                    color = Color(editorSettings.warnaTeks),
                    fontSize = (editorSettings.ukuranTeks * 0.45f).coerceIn(8f, 36f).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(
                        when {
                            editorSettings.posisiTeksY < 0.34f -> Alignment.TopCenter
                            editorSettings.posisiTeksY > 0.66f -> Alignment.BottomCenter
                            else -> Alignment.Center
                        }
                    ).padding(horizontal = 12.dp, vertical = 8.dp).graphicsLayer {
                        translationX = (editorSettings.posisiTeksX - 0.5f) * size.width
                    }
                )
            }
            if (selected != null && visualizerSettings != null && audioLevels.isNotEmpty()) {
                VisualizerOverlay(
                    amplitudo = level,
                    pengaturan = visualizerSettings,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    dapatDigeser = false
                )
            }
        }
        Text(selected?.visualName ?: "Tidak ada visual", color = Color(0xFFAAAEB8), fontSize = 11.sp, maxLines = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatPreviewTime(positionMs), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(formatPreviewTime(durationMs), color = Color(0xFFD6B15E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs).toFloat() else 0f,
            onValueChange = { positionMs = it.toLong() },
            onValueChangeFinished = {
                val target = positionMs.coerceIn(0L, durationMs)
                audioPlayer?.seekTo(target)
                videoPlayer?.seekTo(target)
            },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            enabled = durationMs > 0L
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = {
                if (playing) {
                    videoPlayer?.pause()
                    audioPlayer?.pause()
                    playing = false
                } else if (selected != null) {
                    if (durationMs > 0L && positionMs >= durationMs) {
                        audioPlayer?.seekTo(0)
                        videoPlayer?.seekTo(0)
                        positionMs = 0L
                    }
                    videoPlayer?.play()
                    audioPlayer?.play()
                    playing = true
                }
            }, enabled = selected != null, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
            ) { Text(if (playing) "Jeda" else "Putar") }
            Button(onClick = { stopPreview() }, enabled = selected != null, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343840), contentColor = Color.White)
            ) { Text("Stop") }
        }
        Text("Komposisi: visual + teks + visualizer + audio. Pratinjau per klip; hasil ekspor tetap menjadi acuan akhir.",
            color = Color(0xFFAAAEB8), fontSize = 10.sp)
        Button(onClick = { stopPreview(); onClose() }, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
        ) { Text("Tutup Pratinjau") }
    }
}

private fun formatPreviewTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, remainder)
    else "%02d:%02d".format(minutes, remainder)
}
