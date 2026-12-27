package com.subtracks.data.model

data class LyricLine(
    val startMs: Long?,
    val text: String,
)

data class Lyrics(
    val synced: Boolean,
    val lines: List<LyricLine>,
)
