package com.subtracks.ui.search

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val RECENT_LIMIT = 40

/** Something opened from the search results, listed again while the field is empty. */
data class RecentSearch(
    val sourceId: Long,
    val kind: SearchFilter,
    val id: String,
    val title: String,
    val subtitle: String?,
    val coverArt: String?,
)

/** Puts [item] on top, dropping its older entry and whatever no longer fits. */
internal fun List<RecentSearch>.remembering(item: RecentSearch): List<RecentSearch> =
    (listOf(item) + filterNot { it.sourceId == item.sourceId && it.kind == item.kind && it.id == item.id }).take(RECENT_LIMIT)

internal fun encodeRecentSearches(items: List<RecentSearch>): String =
    JSONArray(
        items.map { item ->
            JSONObject()
                .put("source", item.sourceId)
                .put("kind", item.kind.name)
                .put("id", item.id)
                .put("title", item.title)
                .putOpt("subtitle", item.subtitle)
                .putOpt("cover", item.coverArt)
        },
    ).toString()

internal fun decodeRecentSearches(stored: String?): List<RecentSearch> {
    if (stored.isNullOrEmpty()) return emptyList()
    return try {
        val array = JSONArray(stored)
        (0 until array.length()).mapNotNull { index ->
            val entry = array.getJSONObject(index)
            val kind = SearchFilter.entries.firstOrNull { it.name == entry.getString("kind") } ?: return@mapNotNull null
            RecentSearch(
                sourceId = entry.getLong("source"),
                kind = kind,
                id = entry.getString("id"),
                title = entry.getString("title"),
                subtitle = entry.optString("subtitle").ifEmpty { null },
                coverArt = entry.optString("cover").ifEmpty { null },
            )
        }
    } catch (_: JSONException) {
        emptyList()
    }
}
