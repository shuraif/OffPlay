package dev.blackout.player.domain.model

/** Multi-select state for the video lists (CLAUDE.md §5.1.4). Pure so it can be unit-tested. */
data class VideoSelection(val ids: Set<Long> = emptySet()) {
    /** Selection mode is on exactly while something is selected: deselecting the last item leaves it. */
    val isActive: Boolean get() = ids.isNotEmpty()
    val count: Int get() = ids.size

    operator fun contains(id: Long): Boolean = id in ids

    /** Long-press: starts a selection with [id], or toggles it when a selection is already running. */
    fun longPress(id: Long): VideoSelection = if (isActive) toggle(id) else VideoSelection(setOf(id))

    fun toggle(id: Long): VideoSelection = VideoSelection(if (id in ids) ids - id else ids + id)

    fun selectAll(visible: Collection<Long>): VideoSelection = VideoSelection(visible.toSet())

    fun allSelected(visible: Collection<Long>): Boolean = visible.isNotEmpty() && ids.containsAll(visible)

    /** Drops ids that are no longer listed (deleted, renamed away, or filtered out). */
    fun pruned(visible: Set<Long>): VideoSelection = if (ids.all { it in visible }) this else VideoSelection(ids intersect visible)

    fun cleared(): VideoSelection = VideoSelection()
}
