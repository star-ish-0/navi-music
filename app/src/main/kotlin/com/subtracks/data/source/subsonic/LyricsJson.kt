package com.subtracks.data.source.subsonic

import com.subtracks.data.model.LyricLine
import com.subtracks.data.model.Lyrics
import org.json.JSONObject

/**
 * Parses an OpenSubsonic `getLyricsBySongId` response (`f=json`), preferring synced lyrics.
 * Returns null when the song has none.
 */
internal fun parseLyrics(json: String): Lyrics? {
    val response = JSONObject(json).getJSONObject("subsonic-response")
    check(response.optString("status") == "ok") { response.optJSONObject("error")?.optString("message").orEmpty() }
    val entries = response.optJSONObject("lyricsList")?.optJSONArray("structuredLyrics") ?: return null
    val all = (0 until entries.length()).map { entries.getJSONObject(it) }
    val chosen = all.firstOrNull { it.optBoolean("synced") } ?: all.firstOrNull() ?: return null
    val synced = chosen.optBoolean("synced")
    val offset = chosen.optLong("offset", 0L)
    val array = chosen.optJSONArray("line") ?: return null
    val lines =
        (0 until array.length()).map {
            val line = array.getJSONObject(it)
            val start = if (synced && line.has("start")) (line.getLong("start") - offset).coerceAtLeast(0L) else null
            LyricLine(start, line.optString("value"))
        }
    return Lyrics(synced, lines).takeIf { lines.any { line -> line.text.isNotBlank() } }
}
