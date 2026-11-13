package com.bachtiyar.tunertone

import org.json.JSONArray
import org.json.JSONObject

const val LIKED_PLAYLIST_ID = "liked"

data class Playlist(val id: String, val name: String, val trackIds: List<Long>)

fun List<Playlist>.toJson(): String = JSONArray().also { array ->
    forEach { playlist ->
        array.put(
            JSONObject()
                .put("id", playlist.id)
                .put("name", playlist.name)
                .put("tracks", JSONArray(playlist.trackIds))
        )
    }
}.toString()

fun parsePlaylists(json: String?): List<Playlist> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(json)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val tracks = item.getJSONArray("tracks")
            Playlist(
                id = item.getString("id"),
                name = item.getString("name"),
                trackIds = (0 until tracks.length()).map { tracks.getLong(it) }
            )
        }
    }.getOrDefault(emptyList())
}
