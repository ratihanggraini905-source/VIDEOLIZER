package com.videolizer.app

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

data class RentangKlip(val mulaiMs: Long = 0L, val akhirMs: Long = 0L)

object TimelineSettingsStore {
    private const val PREFS = "videolizer_timeline"
    fun load(context: Context): Map<String, RentangKlip> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("clips", "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildMap { for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                put(item.getString("uri"), RentangKlip(item.optLong("start", 0L), item.optLong("end", 0L)))
            } }
        }.getOrDefault(emptyMap())
    }
    fun save(context: Context, values: Map<String, RentangKlip>) {
        val array = JSONArray()
        values.forEach { (uri, range) -> array.put(JSONObject().put("uri", uri).put("start", range.mulaiMs).put("end", range.akhirMs)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("clips", array.toString()).apply()
    }
    fun durationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try { retriever.setDataSource(context, uri); retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
        catch (_: Exception) { 0L } finally { runCatching { retriever.release() } }
    }
}

@Composable
fun TimelineEditorScreen(songs: List<Pair<Uri, String>>, onClose: () -> Unit) {
    val context = LocalContext.current
    val ranges = remember { mutableStateMapOf<String, RentangKlip>().apply { putAll(TimelineSettingsStore.load(context)) } }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Color(0xFF1B1D22),
        title = { Text("Timeline & Potong Klip", color = Color(0xFFD6B15E)) },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().background(Color(0xFF1B1D22)), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                itemsIndexed(songs, key = { _, item -> item.first.toString() }) { index, song ->
                    val duration = remember(song.first) { TimelineSettingsStore.durationMs(context, song.first) }
                    val current = ranges[song.first.toString()] ?: RentangKlip(0L, duration)
                    val validDuration = duration >= 1000L
                    val start = current.mulaiMs.coerceIn(0L, (duration - 1000L).coerceAtLeast(0L))
                    val end = (if (current.akhirMs <= 0L) duration else current.akhirMs)
                        .coerceIn((start + 1000L).coerceAtMost(duration), duration.coerceAtLeast(1000L))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${index + 1}. ${song.second}", color = Color.White, fontSize = 13.sp)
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
                                },
                                valueRange = 0f..(duration - 1000L).coerceAtLeast(0L).toFloat()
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
                                TextButton(onClick = { ranges[song.first.toString()] = RentangKlip(0L, duration) }) {
                                    Text("Reset", color = Color(0xFFD6B15E))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { TimelineSettingsStore.save(context, ranges.toMap()); onClose() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black)) { Text("Simpan Timeline") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Batal", color = Color.White) } }
    )
}

private fun formatDuration(ms: Long): String { val s = (ms / 1000L).coerceAtLeast(0L); return "%02d:%02d".format(s / 60L, s % 60L) }