package dev.blackout.player.domain.model

/** A request from another app to play one video (`ACTION_VIEW`). */
data class ExternalLaunch(
    val uri: String,
    val title: String?,
    val startPositionMs: Long?,
)

object ExternalIntentParser {
    private const val ACTION_VIEW = "android.intent.action.VIEW"
    private val allowedSchemes = setOf("content", "file")

    /** Never trust external URIs: only `content://` and `file://` are accepted. */
    fun parse(action: String?, data: String?, extraTitle: String?, positionExtraMs: Long?): ExternalLaunch? {
        if (action != ACTION_VIEW) return null
        val uri = data?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val scheme = uri.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme !in allowedSchemes) return null
        return ExternalLaunch(
            uri = uri,
            title = extraTitle?.takeIf { it.isNotBlank() },
            startPositionMs = positionExtraMs?.takeIf { it > 0 },
        )
    }
}
