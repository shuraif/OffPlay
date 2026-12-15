package dev.blackout.player.domain.usecase

import dev.blackout.player.domain.model.VideoItem
import java.text.Collator
import javax.inject.Inject

/** Searches all videos across folders by display name, case-insensitively (§5.1.3). */
class SearchVideosUseCase @Inject constructor() {

    operator fun invoke(videos: List<VideoItem>, query: String): List<VideoItem> {
        if (query.isBlank()) return emptyList()
        val collator = nameCollator()
        return filter(videos, query).sortedWith { a, b -> collator.compare(a.name, b.name) }
    }

    /**
     * For a list that is already sorted, such as the videos of one folder: keeps the incoming order, and a blank query
     * keeps everything (the opposite of [invoke], which has nothing to show until something is typed).
     */
    fun filter(videos: List<VideoItem>, query: String): List<VideoItem> {
        val needle = query.trim()
        if (needle.isEmpty()) return videos
        val collator = nameCollator()
        return videos.filter { containsIgnoringCase(it.name, needle, collator) }
    }

    /**
     * Collator-based substring match. [Collator] has no `contains`, so slide a window over the haystack
     * and compare with collation rules (handles case and, via SECONDARY strength, keeps accents distinct).
     */
    private fun containsIgnoringCase(haystack: String, needle: String, collator: Collator): Boolean {
        if (needle.length > haystack.length) return false
        for (start in 0..haystack.length - needle.length) {
            if (collator.compare(haystack.substring(start, start + needle.length), needle) == 0) return true
        }
        return false
    }
}
