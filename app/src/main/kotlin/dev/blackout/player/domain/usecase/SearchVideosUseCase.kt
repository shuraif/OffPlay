package dev.blackout.player.domain.usecase

import dev.blackout.player.domain.model.VideoItem
import java.text.Collator
import javax.inject.Inject

/** Searches all videos across folders by display name, case-insensitively (§5.1.3). */
class SearchVideosUseCase @Inject constructor() {

    operator fun invoke(videos: List<VideoItem>, query: String): List<VideoItem> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        val collator = nameCollator()
        return videos
            .filter { containsIgnoringCase(it.name, needle, collator) }
            .sortedWith { a, b -> collator.compare(a.name, b.name) }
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
