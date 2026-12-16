package com.videolizer.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi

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

private data class MediaDipilih(val uri: Uri, val nama: String)

@OptIn(UnstableApi::class)
@Composable
private fun BerandaVideolizer() {
    val context = LocalContext.current
    var bukaStudioVisualizer by remember { mutableStateOf(false) }
    var timelineEditorAktif by remember { mutableStateOf(false) }
    var previewAktif by remember { mutableStateOf(false) }
    var editorAktif by remember { mutableStateOf<String?>(null) }
    var eksporBerjalan by remember { mutableStateOf(false) }
    var progresEkspor by remember { mutableStateOf(0) }
    var statusEkspor by remember { mutableStateOf("") }
    var dialogProyekTerbuka by remember { mutableStateOf(false) }
    val daftarProyek = remember { mutableStateListOf<String>().apply { addAll(ProjectStore.listNamedProjects(context)) } }
    var judulProyek by remember { mutableStateOf(context.getSharedPreferences("videolizer_project", android.content.Context.MODE_PRIVATE).getString("judul", "Proyek VIDEOLIZER") ?: "Proyek VIDEOLIZER") }
    val lagu = remember { mutableStateListOf<MediaDipilih>().apply { ProjectStore.loadSongs(context).forEach { add(MediaDipilih(it.first, it.second)) } } }
    val visual = remember { mutableStateListOf<MediaDipilih>().apply { ProjectStore.loadVisuals(context).forEach { add(MediaDipilih(it.first, it.second)) } } }

    LaunchedEffect(lagu.toList()) {
        ProjectStore.saveSongs(context, lagu.map { it.uri to it.nama })
    }
    LaunchedEffect(visual.toList()) {
        ProjectStore.saveVisuals(context, visual.map { it.uri to it.nama })
    }

    val pemilihLagu = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { hasil ->
        hasil.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val nama = namaBerkas(context, uri)
            if (lagu.none { it.uri == uri }) lagu.add(MediaDipilih(uri, nama))
        }
    }

    val pemilihVisual = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { hasil ->
        hasil.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val nama = namaBerkas(context, uri)
            if (visual.none { it.uri == uri }) visual.add(MediaDipilih(uri, nama))
        }
    }

    val jumlahPasangan = minOf(lagu.size, visual.size)

    Column(
        modifier = Modifier.fillMaxSize().background(Latar).padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        Text("VIDEOLIZER", color = Emas, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text("Studio pembuat video musik", color = Abu, fontSize = 14.sp)
        VideoPreviewScreen(
            pairs = (0 until jumlahPasangan).map { index ->
                PreviewMediaPair(lagu[index].uri, visual[index].uri, lagu[index].nama, visual[index].nama)
            },
            onImportAudio = { pemilihLagu.launch(arrayOf("audio/mpeg", "audio/*")) },
            onImportVisual = { pemilihVisual.launch(arrayOf("image/*", "video/*")) },
            onClose = { },
            modifier = Modifier.fillMaxWidth().height(560.dp),
            showTransportControls = true
        )

        OutlinedTextField(
            value = judulProyek,
            onValueChange = {
                judulProyek = it
                context.getSharedPreferences("videolizer_project", android.content.Context.MODE_PRIVATE)
                    .edit().putString("judul", it).apply()
            },
            label = { Text("Nama proyek") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    ProjectStore.saveNamedProject(context, judulProyek, lagu.map { it.uri to it.nama }, visual.map { it.uri to it.nama })
                    daftarProyek.clear()
                    daftarProyek.addAll(ProjectStore.listNamedProjects(context))
                    statusEkspor = "Proyek '$judulProyek' berhasil disimpan di perangkat."
                },
                modifier = Modifier.weight(1f)
            ) { Text("Simpan Proyek", fontSize = 11.sp, color = Putih) }
            OutlinedButton(
                onClick = {
                    daftarProyek.clear()
                    daftarProyek.addAll(ProjectStore.listNamedProjects(context))
                    dialogProyekTerbuka = true
                },
                modifier = Modifier.weight(1f)
            ) { Text("Buka Proyek", fontSize = 11.sp, color = Putih) }
        }
        Spacer(Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Kartu),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Buat video panjang", color = Putih, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pilih beberapa lagu dan foto/video. Aplikasi memasangkan berdasarkan urutan: lagu 1 dengan visual 1, lagu 2 dengan visual 2, dan seterusnya.",
                    color = Abu, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { pemilihLagu.launch(arrayOf("audio/mpeg", "audio/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = Emas, contentColor = Color.Black),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.LibraryMusic, contentDescription = null)
                Text(" Tambahkan Lagu", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { pemilihVisual.launch(arrayOf("image/*", "video/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Image, contentDescription = null, tint = Emas)
                Text(" Foto/Video", fontSize = 12.sp, color = Putih)
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Ringkasan proyek", color = Putih, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(
            "Lagu: ${lagu.size}  •  Visual: ${visual.size}  •  Pasangan siap: $jumlahPasangan",
            color = Abu, fontSize = 13.sp
        )
        if (lagu.size != visual.size) {
            Text(
                if (lagu.size > visual.size) "Tambahkan ${lagu.size - visual.size} visual lagi agar semua lagu memiliki pasangan."
                else "Ada ${visual.size - lagu.size} visual yang belum memiliki lagu.",
                color = Emas, fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(10.dp))
        Text("Pasangan media berdasarkan urutan", color = Putih, fontWeight = FontWeight.SemiBold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items((0 until jumlahPasangan).toList()) { index ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Kartu),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Pasangan ${index + 1}", color = Emas, fontWeight = FontWeight.Bold)
                        Text("♫  ${lagu[index].nama}", color = Putih, fontSize = 13.sp)
                        Text("▧  ${visual[index].nama}", color = Abu, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (index > 0) {
                                        val song = lagu.removeAt(index)
                                        lagu.add(index - 1, song)
                                        val image = visual.removeAt(index)
                                        visual.add(index - 1, image)
                                    }
                                },
                                enabled = index > 0
                            ) { Text("Naik", fontSize = 10.sp) }
                            OutlinedButton(
                                onClick = {
                                    if (index < jumlahPasangan - 1) {
                                        val song = lagu.removeAt(index)
                                        lagu.add(index + 1, song)
                                        val image = visual.removeAt(index)
                                        visual.add(index + 1, image)
                                    }
                                },
                                enabled = index < jumlahPasangan - 1
                            ) { Text("Turun", fontSize = 10.sp) }
                            OutlinedButton(onClick = {
                                lagu.removeAt(index)
                                visual.removeAt(index)
                            }) { Text("Hapus", fontSize = 10.sp) }
                        }
                    }
                }
            }
            if (jumlahPasangan == 0) {
                item {
                    Text(
                        "Belum ada media. Tambahkan lagu dan foto/video untuk mulai.",
                        color = Abu, fontSize = 13.sp, modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Editor dan efek", color = Putih, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        OutlinedButton(
            onClick = { previewAktif = true },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Buka Layar Pratinjau", color = Putih) }

        Button(
            onClick = { bukaStudioVisualizer = true },
            colors = ButtonDefaults.buttonColors(containerColor = Emas, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Buka Studio Visualizer") }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            OutlinedButton(onClick = { timelineEditorAktif = true }, modifier = Modifier.weight(1f)) {
                Text("Timeline", color = Putih, fontSize = 11.sp)
            }
            OutlinedButton(onClick = { editorAktif = "teks" }, modifier = Modifier.weight(1f)) {
                Text("Editor Teks", color = Putih, fontSize = 11.sp)
            }
            OutlinedButton(onClick = { editorAktif = "visual" }, modifier = Modifier.weight(1f)) {
                Text("Editor Visual", color = Putih, fontSize = 11.sp)
            }
        }

        Button(
            onClick = {
                if (lagu.isEmpty() || lagu.size != visual.size) {
                    statusEkspor = "Jumlah lagu dan visual harus sama sebelum ekspor."
                } else if (!eksporBerjalan) {
                    val editorSettings = EditorSettingsStore.load(context)
                    val pasangan = (0 until jumlahPasangan).map { index ->
                        VideoExportEngine.PasanganMedia(
                            audio = lagu[index].uri,
                            visual = visual[index].uri,
                            nama = lagu[index].nama,
                            pengaturan = if (editorSettings.gunakanGlobal) editorSettings.global else (editorSettings.perKlip[lagu[index].uri.toString()] ?: editorSettings.global),
                            trimStartMs = TimelineSettingsStore.load(context)[lagu[index].uri.toString()]?.mulaiMs ?: 0L,
                            trimEndMs = TimelineSettingsStore.load(context)[lagu[index].uri.toString()]?.akhirMs ?: 0L
                        )
                    }
                    VideoExportEngine.export(
                        context = context,
                        pasangan = pasangan,
                        onStarted = {
                            eksporBerjalan = true
                            progresEkspor = 0
                            statusEkspor = "Menyiapkan proses render..."
                        },
                        onSuccess = {
                            eksporBerjalan = false
                            statusEkspor = "Berhasil! Video MP4 tersimpan di Galeri > Movies/VIDEOLIZER."
                        },
                        onError = { pesan ->
                            eksporBerjalan = false
                            statusEkspor = pesan
                        },
                        onProgress = { persen ->
                            progresEkspor = persen
                            statusEkspor = "Sedang merender video: $persen%. Jangan tutup aplikasi sampai selesai."
                        }
                    )
                }
            },
            enabled = !eksporBerjalan,
            colors = ButtonDefaults.buttonColors(containerColor = if (eksporBerjalan) Abu else Emas, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) {
            Text(if (eksporBerjalan) "Sedang Mengekspor..." else "Ekspor Video MP4")
        }
        if (statusEkspor.isNotBlank()) {
            Text(statusEkspor, color = if (statusEkspor.startsWith("Berhasil")) Emas else Abu, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Text(
            "Proyek disimpan di perangkat. Atur rentang lagu, teks, visual, dan visualizer sebelum mengekspor MP4.",
            color = Abu, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp)
        )
        if (dialogProyekTerbuka) {
            AlertDialog(
                onDismissRequest = { dialogProyekTerbuka = false },
                title = { Text("Buka proyek tersimpan") },
                text = {
                    if (daftarProyek.isEmpty()) {
                        Text("Belum ada proyek tersimpan.")
                    } else {
                        Column {
                            daftarProyek.forEach { nama ->
                                TextButton(
                                    onClick = {
                                        val project = ProjectStore.loadNamedProject(context, nama)
                                        if (project != null) {
                                            judulProyek = project.judul
                                            context.getSharedPreferences("videolizer_project", android.content.Context.MODE_PRIVATE)
                                                .edit().putString("judul", project.judul).apply()
                                            lagu.clear()
                                            lagu.addAll(project.lagu.map { MediaDipilih(it.first, it.second) })
                                            visual.clear()
                                            visual.addAll(project.visual.map { MediaDipilih(it.first, it.second) })
                                            ProjectStore.applyProjectSettings(context, project)
                                            statusEkspor = "Proyek '${project.judul}' berhasil dibuka."
                                        } else {
                                            statusEkspor = "Proyek tidak dapat dibuka."
                                        }
                                        dialogProyekTerbuka = false
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(nama) }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { dialogProyekTerbuka = false }) { Text("Tutup") }
                }
            )
        }

        if (previewAktif) {
            Dialog(onDismissRequest = { previewAktif = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                VideoPreviewScreen(
                    pairs = (0 until jumlahPasangan).map { index -> PreviewMediaPair(lagu[index].uri, visual[index].uri, lagu[index].nama, visual[index].nama) },
                    onImportAudio = { pemilihLagu.launch(arrayOf("audio/mpeg", "audio/*")) },
                    onImportVisual = { pemilihVisual.launch(arrayOf("image/*", "video/*")) },
                    onClose = { previewAktif = false },
                    showTransportControls = false
                )
            }
        }
        if (timelineEditorAktif) {
            Dialog(
                onDismissRequest = { timelineEditorAktif = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                TimelineEditorScreen(
                    songs = lagu.map { it.uri to it.nama },
                    onClose = { timelineEditorAktif = false }
                )
            }
        }
        if (bukaStudioVisualizer) {
            Dialog(
                onDismissRequest = { bukaStudioVisualizer = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                VisualizerStudioScreen(onKembali = { bukaStudioVisualizer = false }, audioUri = lagu.firstOrNull()?.uri)
            }
        }
        if (editorAktif != null) {
            Dialog(
                onDismissRequest = { editorAktif = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                EditorToolsScreen(
                    jenis = editorAktif ?: "teks",
                    jumlahKlip = lagu.size,
                    namaKlip = lagu.map { it.nama },
                    clipKeys = lagu.map { it.uri.toString() },
                    onKembali = { editorAktif = null }
                )
            }
        }
    }
    }
}

private fun namaBerkas(context: android.content.Context, uri: Uri): String {
    var nama = uri.lastPathSegment ?: "Media"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) nama = cursor.getString(index) ?: nama
        }
    }
    return nama
}
