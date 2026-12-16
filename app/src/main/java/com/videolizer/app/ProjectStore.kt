package com.videolizer.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Penyimpanan media aktif dan beberapa snapshot proyek lokal. */
object ProjectStore {
    private const val PREFS = "videolizer_project"
    private const val SONGS = "daftar_lagu"
    private const val VISUALS = "daftar_visual"
    private const val PROJECTS = "proyek_tersimpan"
    private const val EDITOR_PREFS = "videolizer_editor_settings"
    private const val VISUALIZER_PREFS = "videolizer_visualizer"
    private const val TIMELINE_PREFS = "videolizer_timeline"

    data class ProyekTersimpan(
        val judul: String,
        val lagu: List<Pair<Uri, String>>,
        val visual: List<Pair<Uri, String>>,
        val pengaturanEditor: String,
        val pengaturanVisualizer: String,
        val pengaturanTimeline: String
    )

    fun save(context: Context, key: String, media: List<Pair<Uri, String>>) {
        val array = JSONArray()
        media.forEach { (uri, name) ->
            array.put(JSONObject().put("uri", uri.toString()).put("nama", name))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(key, array.toString()).apply()
    }

    fun load(context: Context, key: String): List<Pair<Uri, String>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key, null) ?: return emptyList()
        return decodeMedia(raw)
    }

    fun saveSongs(context: Context, media: List<Pair<Uri, String>>) = save(context, SONGS, media)
    fun saveVisuals(context: Context, media: List<Pair<Uri, String>>) = save(context, VISUALS, media)
    fun loadSongs(context: Context) = load(context, SONGS)
    fun loadVisuals(context: Context) = load(context, VISUALS)

    fun saveNamedProject(context: Context, title: String, songs: List<Pair<Uri, String>>, visuals: List<Pair<Uri, String>>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val projects = runCatching { JSONArray(prefs.getString(PROJECTS, "[]") ?: "[]") }.getOrDefault(JSONArray())
        val normalizedTitle = title.trim().ifBlank { "Proyek VIDEOLIZER" }
        val snapshot = JSONObject()
            .put("title", normalizedTitle)
            .put("songs", encodeMedia(songs))
            .put("visuals", encodeMedia(visuals))
            .put("editor", context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).getString("project", "{}") ?: "{}")
            .put("visualizer", context.getSharedPreferences(VISUALIZER_PREFS, Context.MODE_PRIVATE).getString("settings", "{}") ?: "{}")
            .put("timeline", context.getSharedPreferences(TIMELINE_PREFS, Context.MODE_PRIVATE).getString("clips", "[]") ?: "[]")
        val updated = JSONArray()
        for (i in 0 until projects.length()) {
            val item = projects.optJSONObject(i) ?: continue
            if (!item.optString("title").equals(normalizedTitle, ignoreCase = true)) updated.put(item)
        }
        updated.put(snapshot)
        prefs.edit().putString(PROJECTS, updated.toString()).apply()
    }

    fun listNamedProjects(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PROJECTS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    array.optJSONObject(i)?.optString("title")?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }.distinct()
        }.getOrDefault(emptyList())
    }

    fun loadNamedProject(context: Context, title: String): ProyekTersimpan? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PROJECTS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            val item = (0 until array.length()).mapNotNull { array.optJSONObject(it) }
                .lastOrNull { it.optString("title").equals(title, ignoreCase = true) } ?: return null
            ProyekTersimpan(
                judul = item.optString("title", "Proyek VIDEOLIZER"),
                lagu = decodeMedia(item.optString("songs", "[]")),
                visual = decodeMedia(item.optString("visuals", "[]")),
                pengaturanEditor = item.optString("editor", "{}"),
                pengaturanVisualizer = item.optString("visualizer", "{}"),
                pengaturanTimeline = item.optString("timeline", "[]")
            )
        }.getOrNull()
    }

    fun applyProjectSettings(context: Context, project: ProyekTersimpan) {
        context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE)
            .edit().putString("project", project.pengaturanEditor).apply()
        context.getSharedPreferences(VISUALIZER_PREFS, Context.MODE_PRIVATE)
            .edit().putString("settings", project.pengaturanVisualizer).apply()
        context.getSharedPreferences(TIMELINE_PREFS, Context.MODE_PRIVATE)
            .edit().putString("clips", project.pengaturanTimeline).apply()
    }

    private fun encodeMedia(media: List<Pair<Uri, String>>): String {
        val array = JSONArray()
        media.forEach { (uri, name) -> array.put(JSONObject().put("uri", uri.toString()).put("nama", name)) }
        return array.toString()
    }

    private fun decodeMedia(raw: String): List<Pair<Uri, String>> = runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(Uri.parse(item.getString("uri")) to item.optString("nama", "Media"))
            }
        }
    }.getOrDefault(emptyList())
}
