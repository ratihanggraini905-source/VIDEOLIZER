package com.videolizer.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private const val EDITOR_PREFS = "videolizer_editor_settings"

data class PengaturanEditorKlip(
    val teks: String = "",
    val ukuranTeks: Float = 28f,
    val posisiTeksX: Float = 0.5f,
    val posisiTeksY: Float = 0.82f,
    val warnaTeks: Long = 0xFFFFFFFF,
    val visualMode: String = "PENUH",
    val skalaVisual: Float = 1f,
    val posisiVisualX: Float = 0.5f,
    val posisiVisualY: Float = 0.5f,
    val rotasiVisual: Float = 0f
)

data class PengaturanEditorProyek(
    val global: PengaturanEditorKlip = PengaturanEditorKlip(),
    val perKlip: Map<String, PengaturanEditorKlip> = emptyMap(),
    val gunakanGlobal: Boolean = true
)

object EditorSettingsStore {
    fun load(context: Context): PengaturanEditorProyek {
        val prefs = context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("project", null) ?: return PengaturanEditorProyek()
        return runCatching {
            val root = JSONObject(raw)
            val global = parse(root.optJSONObject("global") ?: JSONObject())
            val clips = root.optJSONArray("clips") ?: JSONArray()
            val map = buildMap {
                for (i in 0 until clips.length()) {
                    val item = clips.getJSONObject(i)
                    put(item.getString("key"), parse(item.getJSONObject("settings")))
                }
            }
            PengaturanEditorProyek(global, map, root.optBoolean("useGlobal", true))
        }.getOrDefault(PengaturanEditorProyek())
    }

    fun save(context: Context, settings: PengaturanEditorProyek) {
        val clips = JSONArray()
        settings.perKlip.forEach { (index, value) ->
            clips.put(JSONObject().put("key", index).put("settings", encode(value)))
        }
        val root = JSONObject().put("global", encode(settings.global)).put("clips", clips).put("useGlobal", settings.gunakanGlobal)
        context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE)
            .edit().putString("project", root.toString()).apply()
    }

    private fun encode(s: PengaturanEditorKlip) = JSONObject()
        .put("text", s.teks).put("textSize", s.ukuranTeks)
        .put("textX", s.posisiTeksX).put("textY", s.posisiTeksY)
        .put("textColor", s.warnaTeks).put("visualMode", s.visualMode)
        .put("visualScale", s.skalaVisual).put("visualX", s.posisiVisualX)
        .put("visualY", s.posisiVisualY).put("visualRotation", s.rotasiVisual)

    private fun parse(o: JSONObject) = PengaturanEditorKlip(
        teks = o.optString("text", ""),
        ukuranTeks = o.optDouble("textSize", 28.0).toFloat(),
        posisiTeksX = o.optDouble("textX", 0.5).toFloat(),
        posisiTeksY = o.optDouble("textY", 0.82).toFloat(),
        warnaTeks = o.optLong("textColor", 0xFFFFFFFF),
        visualMode = o.optString("visualMode", "PENUH"),
        skalaVisual = o.optDouble("visualScale", 1.0).toFloat(),
        posisiVisualX = o.optDouble("visualX", 0.5).toFloat(),
        posisiVisualY = o.optDouble("visualY", 0.5).toFloat(),
        rotasiVisual = o.optDouble("visualRotation", 0.0).toFloat()
    )
}

@Composable
fun EditorToolsScreen(
    jenis: String,
    jumlahKlip: Int,
    namaKlip: List<String>,
    clipKeys: List<String>,
    onKembali: () -> Unit
) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(EditorSettingsStore.load(context)) }
    var global by remember { mutableStateOf(settings.gunakanGlobal) }
    var selected by remember { mutableIntStateOf(0) }
    val selectedKey = clipKeys.getOrNull(selected) ?: selected.toString()
    val current = if (global) settings.global else settings.perKlip[selectedKey] ?: settings.global

    fun update(value: PengaturanEditorKlip) {
        settings = if (global) settings.copy(global = value)
        else settings.copy(perKlip = settings.perKlip + (selectedKey to value))
        EditorSettingsStore.save(context, settings)
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101114)).verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (jenis == "teks") "Editor Teks" else "Editor Visual", color = Color(0xFFD6B15E), fontSize = 23.sp)
        Text("Pengaturan disimpan otomatis di perangkat.", color = Color(0xFFAAAEB8), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Terapkan ke semua klip", color = Color.White)
            Switch(checked = global, onCheckedChange = { value ->
                global = value
                settings = settings.copy(gunakanGlobal = value)
                EditorSettingsStore.save(context, settings)
            })
        }
        if (!global && jumlahKlip > 0) {
            Text("Pilih klip", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                (0 until jumlahKlip).forEach { index ->
                    Button(onClick = { selected = index }, colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected == index) Color(0xFFD6B15E) else Color(0xFF292C33),
                        contentColor = if (selected == index) Color.Black else Color.White
                    )) { Text("${index + 1}", fontSize = 12.sp) }
                }
            }
            if (selected < namaKlip.size) Text(namaKlip[selected], color = Color(0xFFAAAEB8), fontSize = 12.sp)
        }
        if (jenis == "teks") {
            OutlinedTextField(value = current.teks, onValueChange = { update(current.copy(teks = it)) },
                label = { Text("Teks pada video") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Text("Ukuran teks: ${current.ukuranTeks.toInt()} sp", color = Color.White)
            Slider(value = current.ukuranTeks, onValueChange = { update(current.copy(ukuranTeks = it)) }, valueRange = 12f..72f)
            Text("Posisi horizontal: ${(current.posisiTeksX * 100).toInt()}%", color = Color.White)
            Slider(value = current.posisiTeksX, onValueChange = { update(current.copy(posisiTeksX = it)) })
            Text("Posisi vertikal: ${(current.posisiTeksY * 100).toInt()}%", color = Color.White)
            Slider(value = current.posisiTeksY, onValueChange = { update(current.copy(posisiTeksY = it)) })
            Text("Warna teks", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0xFFFFFFFF, 0xFFD6B15E, 0xFF66CCFF, 0xFFFF7777, 0xFF99DD88).forEach { color ->
                    Button(onClick = { update(current.copy(warnaTeks = color)) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(color)),
                        modifier = Modifier.weight(1f).height(36.dp)) { }
                }
            }
        } else {
            Text("Mode tampilan", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("PENUH", "SESUAI", "POTONG").forEach { mode ->
                    Button(onClick = { update(current.copy(visualMode = mode)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (current.visualMode == mode) Color(0xFFD6B15E) else Color(0xFF292C33),
                            contentColor = if (current.visualMode == mode) Color.Black else Color.White
                        ), modifier = Modifier.weight(1f)) {
                        Text(when(mode) { "PENUH" -> "Penuhi"; "SESUAI" -> "Sesuai"; else -> "Potong" }, fontSize = 11.sp)
                    }
                }
            }
            Text("Skala: ${(current.skalaVisual * 100).toInt()}%", color = Color.White)
            Slider(value = current.skalaVisual, onValueChange = { update(current.copy(skalaVisual = it)) }, valueRange = 0.5f..2f)
            Text("Posisi horizontal: ${(current.posisiVisualX * 100).toInt()}%", color = Color.White)
            Slider(value = current.posisiVisualX, onValueChange = { update(current.copy(posisiVisualX = it)) })
            Text("Posisi vertikal: ${(current.posisiVisualY * 100).toInt()}%", color = Color.White)
            Slider(value = current.posisiVisualY, onValueChange = { update(current.copy(posisiVisualY = it)) })
            Text("Rotasi: ${current.rotasiVisual.toInt()}°", color = Color.White)
            Slider(value = current.rotasiVisual, onValueChange = { update(current.copy(rotasiVisual = it)) }, valueRange = -180f..180f)
        }
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1D22))) {
            Text("Pengaturan teks dan transformasi visual diterapkan saat ekspor MP4. Periksa hasil akhir setelah render untuk memastikan posisi dan ukuran sesuai.",
                color = Color(0xFFAAAEB8), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
        }
        Button(onClick = onKembali, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD6B15E), contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()) { Text("Selesai") }
    }
}
