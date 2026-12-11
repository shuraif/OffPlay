package dev.blackout.player.domain.model

enum class SortDirection {
    ASC,
    DESC;

    fun toggled(): SortDirection = if (this == ASC) DESC else ASC
}

enum class FolderSortField(val defaultDirection: SortDirection) {
    NAME(SortDirection.ASC),
    DATE_ADDED(SortDirection.DESC),
    VIDEO_COUNT(SortDirection.DESC),
    TOTAL_SIZE(SortDirection.DESC),
}

enum class VideoSortField(val defaultDirection: SortDirection) {
    NAME(SortDirection.ASC),
    DATE(SortDirection.DESC),
    SIZE(SortDirection.DESC),
    DURATION(SortDirection.DESC),
    RESOLUTION(SortDirection.DESC),
    LAST_PLAYED(SortDirection.DESC),
}

data class FolderSort(
    val field: FolderSortField = FolderSortField.NAME,
    val direction: SortDirection = field.defaultDirection,
) {
    fun encode(): String = "${field.name}:${direction.name}"

    companion object {
        fun decode(raw: String?): FolderSort {
            val parts = raw?.split(':') ?: return FolderSort()
            val field = FolderSortField.entries.firstOrNull { it.name == parts.getOrNull(0) } ?: return FolderSort()
            val direction = SortDirection.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: field.defaultDirection
            return FolderSort(field, direction)
        }
    }
}

data class VideoSort(
    val field: VideoSortField = VideoSortField.NAME,
    val direction: SortDirection = field.defaultDirection,
) {
    fun encode(): String = "${field.name}:${direction.name}"

    companion object {
        fun decode(raw: String?): VideoSort {
            val parts = raw?.split(':') ?: return VideoSort()
            val field = VideoSortField.entries.firstOrNull { it.name == parts.getOrNull(0) } ?: return VideoSort()
            val direction = SortDirection.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: field.defaultDirection
            return VideoSort(field, direction)
        }
    }
}
