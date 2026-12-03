package com.luma.integrations.media

/** Whatever is playing right now, as the system media session reports it. */
data class NowPlaying(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val isPlaying: Boolean,
    val positionMs: Long?,
    val durationMs: Long?,
)

/**
 * Read and transport-control the current media session.
 *
 * Android only lets an app see other apps' media sessions if it is an enabled
 * notification listener — the same grant the Notifications feature needs. [available]
 * says whether that is so; nothing here works around it.
 */
interface MediaSessionController {
    /** True when Luma is allowed to see media sessions at all (notification access granted). */
    val available: Boolean

    fun nowPlaying(): NowPlaying?

    fun toggle(): Boolean
    fun next(): Boolean
    fun previous(): Boolean

    /**
     * Calls [listener] whenever the active sessions or their playback state change. The
     * returned function unregisters; nothing is observed while no listener is attached.
     */
    fun addListener(listener: () -> Unit): () -> Unit
}
