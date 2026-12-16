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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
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

@Composable
fun VideoPreviewScreen(
    audioUri: Uri?,
    visualUri: Uri?,
    visualName: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isVideo = remember(visualUri) {
        visualUri?.let { context.contentResolver.getType(it)?.startsWith("video/") } == true
    }
    val videoPlayer = remember(visualUri) {
        if (isVideo && visualUri != null) ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(visualUri))
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        } else null
    }
    val audioPlayer = remember(audioUri) {
        audioUri?.let {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(it))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
            }
        }
    }
    var playing by remember { mutableStateOf(false) }

    fun stopPreview() {
        videoPlayer?.pause()
        videoPlayer?.seekTo(0)
        audioPlayer?.pause()
        audioPlayer?.seekTo(0)
        playing = false
    }

    DisposableEffect(videoPlayer, audioPlayer) {
        onDispose {
            videoPlayer?.release()
            audioPlayer?.release()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101114)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("PRATINJAU VIDEO", color = Color(0xFFD6B15E), fontSize = 22.sp)
        Text("Periksa visual dan audio sebelum ekspor.", color = Color(0xFFAAAEB8), fontSize = 12.sp)
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            when {
                visualUri == null -> Text("Tambahkan foto atau video terlebih dahulu.", color = Color.White)
                isVideo && videoPlayer != null -> AndroidView(
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            player = videoPlayer
                            useController = false
                        }
                    },
                    update = { it.player = videoPlayer },
                    modifier = Modifier.fillMaxSize()
                )
                else -> AndroidView(
                    factory = { viewContext ->
                        ImageView(viewContext).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageURI(visualUri)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(visualName, color = Color(0xFFAAAEB8), fontSize = 12.sp, maxLines = 1)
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
                enabled = visualUri != null || audioUri != null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
            ) { Text(if (playing) "Jeda" else "Putar") }
            Button(
                onClick = { stopPreview() },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343840), contentColor = Color.White)
            ) { Text("Stop") }
        }
        Text(
            if (isVideo) "Video diputar tanpa suara; audio lagu diputar terpisah untuk pratinjau." else "Foto ditampilkan sebagai visual diam sambil audio lagu diputar.",
            color = Color(0xFFAAAEB8), fontSize = 11.sp
        )
        Button(
            onClick = { stopPreview(); onClose() },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
        ) { Text("Tutup Pratinjau") }
    }
}
