package com.videolizer.app

import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

data class PreviewMediaPair(val audio: Uri, val visual: Uri, val audioName: String, val visualName: String)

@Composable
fun VideoPreviewScreen(
    pairs: List<PreviewMediaPair>,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var selectedIndex by remember { mutableStateOf(0) }
    val selected = pairs.getOrNull(selectedIndex)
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
        selected?.let {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(it.audio))
                repeatMode = Player.REPEAT_MODE_OFF
                prepare()
            }
        }
    }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var menuOpen by remember { mutableStateOf(false) }

    fun stopPreview() {
        videoPlayer?.pause()
        videoPlayer?.seekTo(0)
        audioPlayer?.pause()
        audioPlayer?.seekTo(0)
        positionMs = 0L
        playing = false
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

    LaunchedEffect(selectedIndex, audioPlayer) {
        stopPreview()
        positionMs = 0L
        durationMs = audioPlayer?.duration?.takeIf { it > 0 } ?: 0L
    }
    LaunchedEffect(playing, audioPlayer) {
        while (playing && audioPlayer != null) {
            positionMs = audioPlayer.currentPosition.coerceAtLeast(0L)
            val duration = audioPlayer.duration
            if (duration > 0L) durationMs = duration
            delay(200)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101114)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("PRATINJAU VIDEO", color = Color(0xFFD6B15E), fontSize = 22.sp)
        Text("Pilih klip untuk memeriksa visual dan audionya.", color = Color(0xFFAAAEB8), fontSize = 12.sp)

        Box {
            Button(
                onClick = { menuOpen = true },
                enabled = pairs.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343840)),
                modifier = Modifier.fillMaxWidth()
            ) { Text(selected?.let { "Klip ${selectedIndex + 1} • ${it.audioName}" } ?: "Belum ada pasangan media") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                pairs.forEachIndexed { index, pair ->
                    DropdownMenuItem(
                        text = { Text("${index + 1}. ${pair.audioName}") },
                        onClick = {
                            stopPreview()
                            selectedIndex = index
                            menuOpen = false
                        }
                    )
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            when {
                selected == null -> Text("Tambahkan pasangan lagu dan foto/video terlebih dahulu.", color = Color.White)
                isVideo && videoPlayer != null -> AndroidView(
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            player = videoPlayer
                            useController = false
                            resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    update = { it.player = videoPlayer },
                    modifier = Modifier.fillMaxSize()
                )
                else -> AndroidView(
                    factory = { viewContext ->
                        ImageView(viewContext).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageURI(selected.visual)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Text(selected?.visualName ?: "Tidak ada visual", color = Color(0xFFAAAEB8), fontSize = 12.sp, maxLines = 1)
        Text("${formatPreviewTime(positionMs)} / ${formatPreviewTime(durationMs)}", color = Color.White, fontSize = 12.sp)
        Slider(
            value = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs).toFloat() else 0f,
            onValueChange = { positionMs = it.toLong() },
            onValueChangeFinished = {
                val target = positionMs.coerceIn(0L, durationMs)
                audioPlayer?.seekTo(target)
                videoPlayer?.seekTo(target)
            },
            valueRange = 0f..(durationMs.coerceAtLeast(1L).toFloat()),
            enabled = durationMs > 0L
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (playing) {
                        videoPlayer?.pause()
                        audioPlayer?.pause()
                        playing = false
                    } else {
                        videoPlayer?.play()
                        audioPlayer?.play()
                        playing = true
                    }
                },
                enabled = selected != null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
            ) { Text(if (playing) "Jeda" else "Putar") }
            Button(
                onClick = { stopPreview() },
                enabled = selected != null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343840), contentColor = Color.White)
            ) { Text("Stop") }
        }
        Text(
            if (isVideo) "Audio visual dimatikan; lagu diputar bersama video. Posisi dipantau dari audio." else "Foto ditampilkan selama lagu diputar.",
            color = Color(0xFFAAAEB8), fontSize = 11.sp
        )
        Button(
            onClick = { stopPreview(); onClose() },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
        ) { Text("Tutup Pratinjau") }
    }
}

private fun formatPreviewTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
