package com.videolizer.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Penyimpanan lokal daftar media proyek agar pilihan tidak hilang saat aplikasi ditutup. */
object ProjectStore {
    private const val PREFS = "videolizer_project"
    private const val SONGS = "daftar_lagu"
    private const val VISUALS = "daftar_visual"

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
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    val uri = Uri.parse(item.getString("uri"))
                    val name = item.optString("nama", "Media")
                    add(uri to name)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSongs(context: Context, media: List<Pair<Uri, String>>) = save(context, SONGS, media)
    fun saveVisuals(context: Context, media: List<Pair<Uri, String>>) = save(context, VISUALS, media)
    fun loadSongs(context: Context) = load(context, SONGS)
    fun loadVisuals(context: Context) = load(context, VISUALS)
}
