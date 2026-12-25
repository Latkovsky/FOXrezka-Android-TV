package com.latkovsky.rezka.tv

import com.latkovsky.rezka.tv.core.Episode

internal const val SEEK_STEP_MS = 10_000L

internal fun nextEpisodeId(episodes: List<Episode>, selectedEpisodeId: String): String? {
    val selectedIndex = episodes.indexOfFirst { it.episodeId == selectedEpisodeId }
    if (selectedIndex < 0) return null
    return episodes.getOrNull(selectedIndex + 1)?.episodeId
}

internal fun clampSeekTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val target = positionMs + deltaMs
    return if (durationMs > 0L) target.coerceIn(0L, durationMs) else target.coerceAtLeast(0L)
}

internal fun wrapIndex(current: Int, delta: Int, count: Int): Int {
    if (count <= 0) return 0
    return ((current + delta) % count + count) % count
}

internal fun seekFeedbackText(deltaMs: Long): String =
    if (deltaMs < 0L) "−10 сек" else "+10 сек"
