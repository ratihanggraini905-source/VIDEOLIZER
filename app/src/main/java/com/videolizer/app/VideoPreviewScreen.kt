package com.videolizer.app

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import kotlin.math.abs

data class PreviewMediaPair(val audio: Uri, val visual: Uri, val audioName: String, val visualName: String)
private data class PreviewClipTiming(val sourceDurationMs: Long, val startMs: Long, val endMs: Long) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

@Composable
fun VideoPreviewScreen(pairs: List<PreviewMediaPair>, onImportAudio: () -> Unit, onImportVisual: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier, showTransportControls: Boolean = true) {
    val context = LocalContext.current
    val audioPlayer = remember { ExoPlayer.Builder(context).build() }
    val videoPlayer = remember { ExoPlayer.Builder(context).build().apply { volume = 0f; repeatMode = Player.REPEAT_MODE_ONE } }
    var timings by remember { mutableStateOf<List<PreviewClipTiming>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoDurationMs by remember { mutableLongStateOf(0L) }
    var audioLevels by remember { mutableStateOf(FloatArray(0)) }
    var ready by remember { mutableStateOf(false) }
    val selected = pairs.getOrNull(selectedIndex)
    val selectedTiming = timings.getOrNull(selectedIndex)
    val editorProject = remember { EditorSettingsStore.load(context) }
    val editorSettings = if (editorProject.gunakanGlobal) editorProject.global else editorProject.perKlip[selected?.audio?.toString()] ?: editorProject.global
    val visualizerSettings = remember {
        val saved = runCatching { JSONObject(context.getSharedPreferences("videolizer_visualizer", android.content.Context.MODE_PRIVATE).getString("settings", "{}") ?: "{}") }.getOrDefault(JSONObject())
        if (saved.optBoolean("aktif", false) && saved.optBoolean("global", true)) PengaturanVisualizer(
            gaya = runCatching { GayaVisualizer.valueOf(saved.optString("gaya", "BATANG")) }.getOrDefault(GayaVisualizer.BATANG),
            warna = Color(saved.optLong("warna", 0xFFD6B15E)),
            transparansi = saved.optDouble("transparansi", 0.9).toFloat().coerceIn(0f, 1f),
            sensitivitas = saved.optDouble("sensitivitas", 1.0).toFloat().coerceIn(0.1f, 3f), global = true
        ) else null
    }
    val isVideo = remember(selected?.visual) { selected?.visual?.let { context.contentResolver.getType(it)?.startsWith("video/") } == true }

    fun globalPosition(): Long {
        val before = timings.take(selectedIndex).sumOf { it.durationMs }
        val local = audioPlayer.currentPosition.coerceAtLeast(0L)
        return (before + local).coerceIn(0L, durationMs)
    }
    fun seekGlobal(targetMs: Long) {
        if (timings.isEmpty()) return
        var remaining = targetMs.coerceIn(0L, durationMs)
        var targetIndex = timings.lastIndex
        for (i in timings.indices) {
            if (remaining < timings[i].durationMs || i == timings.lastIndex) { targetIndex = i; break }
            remaining -= timings[i].durationMs
        }
        val target = timings[targetIndex]
        audioPlayer.seekTo(targetIndex, remaining.coerceIn(0L, target.durationMs))
        selectedIndex = targetIndex
        positionMs = targetMs.coerceIn(0L, durationMs)
    }
    fun stopPreview() {
        audioPlayer.pause()
        if (timings.isNotEmpty()) audioPlayer.seekTo(0, 0L)
        videoPlayer.pause()
        videoPlayer.seekTo(0)
        selectedIndex = 0
        positionMs = 0L
        playing = false
    }

    LaunchedEffect(pairs) {
        ready = false; playing = false
        audioPlayer.pause(); videoPlayer.pause()
        timings = emptyList(); durationMs = 0L; positionMs = 0L; selectedIndex = 0
        if (pairs.isEmpty()) return@LaunchedEffect
        val ranges = withContext(Dispatchers.IO) {
            val timeline = TimelineSettingsStore.load(context)
            pairs.map { pair ->
                val retriever = MediaMetadataRetriever()
                val total = try {
                    retriever.setDataSource(context, pair.audio)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } catch (_: Exception) { 0L } finally { runCatching { retriever.release() } }
                if (total <= 1000L) {
                    // Keep invalid/very short media representable; the validation below
                    // will stop preview cleanly instead of throwing from an invalid coerceIn range.
                    PreviewClipTiming(total, 0L, total.coerceAtLeast(0L))
                } else {
                    val start = (timeline[pair.audio.toString()]?.mulaiMs ?: 0L)
                        .coerceIn(0L, total - 1000L)
                    val rawEnd = timeline[pair.audio.toString()]?.akhirMs?.takeIf { it > 0L } ?: total
                    val end = rawEnd.coerceIn(start + 1000L, total)
                    PreviewClipTiming(total, start, end)
                }
            }
        }
        timings = ranges
        if (ranges.any { it.durationMs < 1000L }) { ready = false; return@LaunchedEffect }
        durationMs = ranges.sumOf { it.durationMs }
        val items = pairs.mapIndexed { index, pair ->
            val range = ranges[index]
            MediaItem.Builder().setUri(pair.audio).setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setStartPositionMs(range.startMs).setEndPositionMs(range.endMs).build()
            ).build()
        }
        audioPlayer.setMediaItems(items, true)
        audioPlayer.prepare()
        audioPlayer.seekTo(0, 0L)
        ready = true
    }

    DisposableEffect(audioPlayer, videoPlayer) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                selectedIndex = audioPlayer.currentMediaItemIndex.coerceIn(0, (pairs.size - 1).coerceAtLeast(0))
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) { playing = false; positionMs = durationMs; videoPlayer.pause() }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        }
        audioPlayer.addListener(listener)
        onDispose { audioPlayer.removeListener(listener); audioPlayer.release(); videoPlayer.release() }
    }

    LaunchedEffect(selected?.visual, selectedTiming, isVideo) {
        audioLevels = FloatArray(0); videoDurationMs = 0L
        val clip = selected ?: return@LaunchedEffect
        val timing = selectedTiming ?: return@LaunchedEffect
        if (isVideo) {
            val total = withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try { retriever.setDataSource(context, clip.visual); retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
                catch (_: Exception) { 0L } finally { runCatching { retriever.release() } }
            }
            videoDurationMs = total
            videoPlayer.setMediaItem(MediaItem.fromUri(clip.visual)); videoPlayer.prepare()
            videoPlayer.seekTo(if (total > 0L) timing.startMs % total else 0L)
            if (playing) videoPlayer.play()
        } else videoPlayer.pause()
        if (visualizerSettings != null) audioLevels = withContext(Dispatchers.IO) {
            runCatching { AudioAmplitudeSampler.sample(context, clip.audio) }.getOrDefault(FloatArray(0))
        }
    }

    LaunchedEffect(playing, selectedIndex, ready) {
        while (playing && ready) {
            val index = audioPlayer.currentMediaItemIndex.coerceIn(0, (timings.size - 1).coerceAtLeast(0))
            if (index != selectedIndex) selectedIndex = index
            positionMs = globalPosition()
            if (isVideo && videoDurationMs > 0L && selectedTiming != null) {
                val local = audioPlayer.currentPosition.coerceAtLeast(0L)
                val target = (selectedTiming.startMs + local) % videoDurationMs
                if (abs(videoPlayer.currentPosition - target) > 500L) videoPlayer.seekTo(target)
                if (!videoPlayer.isPlaying) videoPlayer.play()
            } else if (videoPlayer.isPlaying) videoPlayer.pause()
            delay(120L)
        }
    }

    val samplePositionMs = ((selectedTiming?.startMs ?: 0L) + audioPlayer.currentPosition.coerceAtLeast(0L))
    val level = audioLevels.getOrNull((samplePositionMs / 100L).coerceAtMost((audioLevels.size - 1).coerceAtLeast(0).toLong()).toInt()) ?: 0f
    Column(modifier.fillMaxWidth().background(Color(0xFF101114)).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("VIDEOLIZER STUDIO", color = Color(0xFFD6B15E), fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onImportAudio, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)) { Text("＋ Audio") }
            Button(onClick = onImportVisual, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343840), contentColor = Color.White)) { Text("＋ Foto / Video") }
        }
        Text("PRATINJAU KOMPOSISI", color = Color(0xFFD6B15E), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(if (pairs.isEmpty()) "Belum ada pasangan media" else "Memutar seluruh \${pairs.size} klip sesuai urutan proyek", color = Color(0xFFAAAEB8), fontSize = 12.sp)
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black).clipToBounds(), contentAlignment = Alignment.Center) {
            when {
                selected == null -> Text("Tambahkan pasangan lagu dan foto/video.", color = Color.White)
                isVideo -> AndroidView(factory = { c -> PlayerView(c).apply { player = videoPlayer; useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM } },
                    update = { it.player = videoPlayer }, modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = (editorSettings.skalaVisual * when (editorSettings.visualMode) { "POTONG" -> 1.15f; "SESUAI" -> 0.9f; else -> 1f }).coerceIn(0.35f, 2.5f); scaleY = (editorSettings.skalaVisual * when (editorSettings.visualMode) { "POTONG" -> 1.15f; "SESUAI" -> 0.9f; else -> 1f }).coerceIn(0.35f, 2.5f); rotationZ = editorSettings.rotasiVisual
                        translationX = (editorSettings.posisiVisualX - 0.5f) * size.width * 0.8f
                        translationY = (editorSettings.posisiVisualY - 0.5f) * size.height * 0.8f
                    })
                else -> AndroidView(factory = { c -> ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageURI(selected.visual); tag = selected.visual.toString() } },
                    update = { view -> if (view.tag != selected.visual.toString()) { view.setImageURI(selected.visual); view.tag = selected.visual.toString() } }, modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = editorSettings.skalaVisual; scaleY = editorSettings.skalaVisual; rotationZ = editorSettings.rotasiVisual
                        translationX = (editorSettings.posisiVisualX - 0.5f) * size.width * 0.8f
                        translationY = (editorSettings.posisiVisualY - 0.5f) * size.height * 0.8f
                    })
            }
            if (selected != null && editorSettings.teks.isNotBlank()) Text(editorSettings.teks, color = Color(editorSettings.warnaTeks),
                fontSize = (editorSettings.ukuranTeks * 0.45f).coerceIn(8f, 36f).sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(when { editorSettings.posisiTeksY < 0.34f -> Alignment.TopCenter; editorSettings.posisiTeksY > 0.66f -> Alignment.BottomCenter; else -> Alignment.Center })
                    .padding(horizontal = 12.dp, vertical = 8.dp).graphicsLayer { translationX = (editorSettings.posisiTeksX - 0.5f) * size.width })
            if (selected != null && visualizerSettings != null && audioLevels.isNotEmpty()) VisualizerOverlay(
                amplitudo = level, pengaturan = visualizerSettings, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), dapatDigeser = false
            )
        }
        Text(selected?.let { "Klip \${selectedIndex + 1}/\${pairs.size} • \${it.audioName}" } ?: "Tidak ada klip", color = Color.White, fontSize = 13.sp, maxLines = 1)
        Text(selected?.visualName ?: "Tidak ada visual", color = Color(0xFFAAAEB8), fontSize = 11.sp, maxLines = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatPreviewTime(positionMs), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(formatPreviewTime(durationMs), color = Color(0xFFD6B15E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs).toFloat() else 0f,
            onValueChange = { positionMs = it.toLong() }, onValueChangeFinished = { seekGlobal(positionMs) },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(), enabled = ready && durationMs > 0L)
        if (showTransportControls) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = {
                if (playing) { audioPlayer.pause(); videoPlayer.pause() }
                else if (ready) { if (positionMs >= durationMs) seekGlobal(0L); audioPlayer.play(); if (isVideo) videoPlayer.play() }
            }, enabled = ready && pairs.isNotEmpty(), modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)) { Text(if (playing) "Jeda" else "Putar") }
            Button(onClick = { stopPreview() }, enabled = ready && pairs.isNotEmpty(), modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343840), contentColor = Color.White)) { Text("Stop") }
        }
        }
        if (!ready && pairs.isNotEmpty()) Text("Memeriksa durasi dan rentang timeline setiap lagu...", color = Color(0xFFD6B15E), fontSize = 11.sp)
        // Workspace timeline: hasil import visual dan audio selalu terlihat bersama monitor preview.
        Text("TIMELINE PROYEK", color = Color(0xFFD6B15E), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text("VIDEO / FOTO", color = Color(0xFFAAAEB8), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(Color(0xFF1B1D22)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            pairs.forEachIndexed { index, pair ->
                androidx.compose.material3.Surface(
                    modifier = Modifier.width(112.dp)
                        .clickable { if (timings.getOrNull(index) != null) { audioPlayer.seekTo(index, 0L); selectedIndex = index; positionMs = timings.take(index).sumOf { it.durationMs } } },
                    color = if (index == selectedIndex) Color(0xFFD6B15E) else Color(0xFF414650),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                ) {
                    Column(Modifier.padding(6.dp)) {
                        Text("${index + 1}", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(pair.visualName, color = Color.Black, fontSize = 9.sp, maxLines = 2)
                    }
                }
            }
            if (pairs.isEmpty()) Text("Belum ada foto/video diimpor", color = Color.White, fontSize = 11.sp)
        }
        Text("AUDIO", color = Color(0xFFAAAEB8), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(Color(0xFF1B1D22)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            pairs.forEachIndexed { index, pair ->
                androidx.compose.material3.Surface(
                    modifier = Modifier.width(112.dp)
                        .clickable { if (timings.getOrNull(index) != null) { audioPlayer.seekTo(index, 0L); selectedIndex = index; positionMs = timings.take(index).sumOf { it.durationMs } } },
                    color = if (index == selectedIndex) Color(0xFF806326) else Color(0xFF343840),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                ) {
                    Column(Modifier.padding(6.dp)) {
                        Text("${index + 1}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(pair.audioName, color = Color.White, fontSize = 9.sp, maxLines = 2)
                        Text(formatPreviewTime(timings.getOrNull(index)?.durationMs ?: 0L), color = Color(0xFFD6B15E), fontSize = 8.sp)
                    }
                }
            }
            if (pairs.isEmpty()) Text("Belum ada audio diimpor", color = Color.White, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Playhead", color = Color(0xFFD6B15E), fontSize = 10.sp)
            Text("${formatPreviewTime(positionMs)} / ${formatPreviewTime(durationMs)}", color = Color.White, fontSize = 10.sp)
        }
        Text("Overlay visualizer tampil di monitor saat efek Visualizer diaktifkan pada Studio Visualizer.", color = Color(0xFFAAAEB8), fontSize = 10.sp)
        Text("Preview mengikuti urutan proyek dan rentang potong timeline. Audio menjadi acuan waktu; visual video diselaraskan ke klip aktif.", color = Color(0xFFAAAEB8), fontSize = 10.sp)
        Button(onClick = { stopPreview(); onClose() }, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)) { Text("Kembali ke Beranda") }
    }
}

private fun formatPreviewTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, remainder) else "%02d:%02d".format(minutes, remainder)
}
