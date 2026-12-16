package com.videolizer.app

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

data class RentangKlip(val mulaiMs: Long = 0L, val akhirMs: Long = 0L)

object TimelineSettingsStore {
    private const val PREFS = "videolizer_timeline"
    fun load(context: Context): Map<String, RentangKlip> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("clips", "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildMap {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    put(item.getString("uri"), RentangKlip(item.optLong("start", 0L), item.optLong("end", 0L)))
                }
            }
        }.getOrDefault(emptyMap())
    }
    fun save(context: Context, values: Map<String, RentangKlip>) {
        val array = JSONArray()
        values.forEach { (uri, range) ->
            array.put(JSONObject().put("uri", uri).put("start", range.mulaiMs).put("end", range.akhirMs))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("clips", array.toString()).apply()
    }
    fun durationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}

@Composable
fun TimelineEditorScreen(songs: List<Pair<Uri, String>>, onClose: () -> Unit) {
    val context = LocalContext.current
    val ranges = remember { mutableStateMapOf<String, RentangKlip>().apply { putAll(TimelineSettingsStore.load(context)) } }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var waveform by remember { mutableStateOf(FloatArray(0)) }
    var waveformLoading by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    val player = remember { ExoPlayer.Builder(context).build() }
    val selectedSong = songs.getOrNull(selectedIndex)
    val selectedDuration = remember(selectedSong?.first) {
        selectedSong?.let { TimelineSettingsStore.durationMs(context, it.first) } ?: 0L
    }
    val selectedRange = selectedSong?.let { ranges[it.first.toString()] ?: RentangKlip(0L, selectedDuration) }
    val selectedStart = selectedRange?.mulaiMs?.coerceIn(0L, (selectedDuration - 1000L).coerceAtLeast(0L)) ?: 0L
    val selectedEnd = (selectedRange?.akhirMs?.takeIf { it > 0L } ?: selectedDuration)
        .coerceIn((selectedStart + 1000L).coerceAtMost(selectedDuration), selectedDuration.coerceAtLeast(1000L))

    val playerListener = remember {
        object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
    }
    DisposableEffect(player, playerListener) {
        player.addListener(playerListener)
        onDispose {
            player.removeListener(playerListener)
            player.release()
        }
    }

    LaunchedEffect(selectedSong?.first) {
        player.pause()
        isPlaying = false
        waveform = FloatArray(0)
        currentPosition = 0L
        val song = selectedSong
        if (song != null) {
            player.setMediaItem(MediaItem.fromUri(song.first))
            player.prepare()
            waveformLoading = true
            waveform = withContext(Dispatchers.IO) {
                runCatching { AudioAmplitudeSampler.sample(context, song.first) }.getOrDefault(FloatArray(0))
            }
            waveformLoading = false
            val range = ranges[song.first.toString()] ?: RentangKlip(0L, selectedDuration)
            val start = range.mulaiMs.coerceIn(0L, (selectedDuration - 1000L).coerceAtLeast(0L))
            player.seekTo(start)
            currentPosition = start
        }
    }

    LaunchedEffect(isPlaying, selectedIndex, selectedStart, selectedEnd) {
        while (isPlaying) {
            val position = player.currentPosition.coerceAtLeast(0L)
            if (position >= selectedEnd && selectedEnd > selectedStart) {
                player.pause()
                player.seekTo(selectedStart)
                currentPosition = selectedStart
                isPlaying = false
                break
            }
            currentPosition = position
            delay(120L)
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Color(0xFF1B1D22),
        title = { Text("Timeline & Potong Klip", color = Color(0xFFD6B15E)) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1B1D22)),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (selectedSong != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PRATINJAU AUDIO", color = Color(0xFFD6B15E), fontSize = 11.sp)
                            Text(selectedSong.second, color = Color.White, fontSize = 13.sp)
                            if (waveformLoading) {
                                Text("Membaca bentuk gelombang audio...", color = Color(0xFFAAAEB8), fontSize = 11.sp)
                            } else if (waveform.isEmpty()) {
                                Text("Bentuk gelombang tidak tersedia untuk berkas ini.", color = Color(0xFFFFB4AB), fontSize = 11.sp)
                            } else {
                                Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                                    val count = min(160, waveform.size).coerceAtLeast(1)
                                    val step = max(1, waveform.size / count)
                                    val slot = size.width / count
                                    val trimStartX = (selectedStart.toFloat() / selectedDuration.coerceAtLeast(1L)) * size.width
                                    val trimEndX = (selectedEnd.toFloat() / selectedDuration.coerceAtLeast(1L)) * size.width
                                    for (i in 0 until count) {
                                        val sample = waveform[min(i * step, waveform.lastIndex)].coerceIn(0f, 1f)
                                        val barHeight = (size.height * (0.08f + sample * 0.88f)).coerceAtLeast(2f)
                                        val x = (i + 0.5f) * slot
                                        val active = x >= trimStartX && x <= trimEndX
                                        drawLine(
                                            color = if (active) Color(0xFFD6B15E) else Color(0xFF555963),
                                            start = Offset(x, (size.height - barHeight) / 2f),
                                            end = Offset(x, (size.height + barHeight) / 2f),
                                            strokeWidth = (slot * 0.58f).coerceAtLeast(1f)
                                        )
                                    }
                                    val playX = (currentPosition.toFloat() / selectedDuration.coerceAtLeast(1L)) * size.width
                                    drawLine(Color.White, Offset(playX, 0f), Offset(playX, size.height), 2f)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (player.isPlaying) {
                                            player.pause()
                                        } else {
                                            if (player.currentPosition < selectedStart || player.currentPosition >= selectedEnd) {
                                                player.seekTo(selectedStart)
                                            }
                                            player.play()
                                        }
                                    },
                                    enabled = selectedDuration > 1000L,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
                                ) { Text(if (isPlaying) "Jeda" else "Putar") }
                                Text(
                                    "${formatDuration(currentPosition)} / ${formatDuration(selectedDuration)}",
                                    color = Color(0xFFAAAEB8),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                            Slider(
                                value = currentPosition.coerceIn(0L, selectedDuration.coerceAtLeast(1L)).toFloat(),
                                onValueChange = { value ->
                                    currentPosition = value.toLong()
                                    player.seekTo(currentPosition)
                                },
                                valueRange = 0f..selectedDuration.coerceAtLeast(1L).toFloat(),
                                enabled = selectedDuration > 0L
                            )
                            Text("Pilih lagu di bawah untuk melihat waveform dan mendengarkan pratinjau.", color = Color(0xFFAAAEB8), fontSize = 11.sp)
                        }
                    }
                }
                itemsIndexed(songs, key = { _, item -> item.first.toString() }) { index, song ->
                    val duration = remember(song.first) { TimelineSettingsStore.durationMs(context, song.first) }
                    val current = ranges[song.first.toString()] ?: RentangKlip(0L, duration)
                    val validDuration = duration > 1000L
                    val start = current.mulaiMs.coerceIn(0L, (duration - 1000L).coerceAtLeast(0L))
                    val end = (if (current.akhirMs <= 0L) duration else current.akhirMs)
                        .coerceIn((start + 1000L).coerceAtMost(duration), duration.coerceAtLeast(1000L))
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .background(if (selectedIndex == index) Color(0xFF2A2D34) else Color.Transparent)
                            .clickable { selectedIndex = index }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("${index + 1}. ${song.second}", color = if (selectedIndex == index) Color(0xFFD6B15E) else Color.White, fontSize = 13.sp)
                        Text("Durasi sumber: ${formatDuration(duration)}", color = Color(0xFFAAAEB8), fontSize = 11.sp)
                        if (!validDuration) {
                            Text("Durasi audio tidak terbaca atau kurang dari 1 detik. Periksa berkas sebelum ekspor.", color = Color(0xFFFF8A80), fontSize = 11.sp)
                        } else {
                            Text("Mulai: ${formatDuration(start)}", color = Color(0xFFD6B15E), fontSize = 11.sp)
                            Slider(
                                value = start.toFloat(),
                                onValueChange = { v ->
                                    ranges[song.first.toString()] = RentangKlip(
                                        v.toLong().coerceIn(0L, (end - 1000L).coerceAtLeast(0L)), end
                                    )
                                    if (selectedIndex == index) {
                                        player.seekTo(v.toLong())
                                        currentPosition = v.toLong()
                                    }
                                },
                                valueRange = 0f..(duration - 1000L).coerceAtLeast(1L).toFloat()
                            )
                            Text("Akhir: ${formatDuration(end)}", color = Color(0xFFD6B15E), fontSize = 11.sp)
                            Slider(
                                value = end.toFloat(),
                                onValueChange = { v ->
                                    ranges[song.first.toString()] = RentangKlip(
                                        start, v.toLong().coerceIn((start + 1000L).coerceAtMost(duration), duration)
                                    )
                                },
                                valueRange = 1000f..duration.toFloat()
                            )
                            Text("Durasi hasil: ${formatDuration(end - start)}", color = Color(0xFFAAAEB8), fontSize = 11.sp)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    ranges[song.first.toString()] = RentangKlip(0L, duration)
                                    if (selectedIndex == index) {
                                        player.seekTo(0L)
                                        currentPosition = 0L
                                    }
                                }) { Text("Reset", color = Color(0xFFD6B15E)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { player.pause(); TimelineSettingsStore.save(context, ranges.toMap()); onClose() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)
            ) { Text("Simpan Timeline") }
        },
        dismissButton = { TextButton(onClick = { player.pause(); onClose() }) { Text("Batal", color = Color.White) } }
    )
}

private fun formatDuration(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0L) "%02d:%02d:%02d".format(hours, minutes, remainder)
    else "%02d:%02d".format(seconds / 60L, remainder)
}
