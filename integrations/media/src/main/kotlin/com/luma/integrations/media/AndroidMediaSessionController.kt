package com.luma.integrations.media

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import com.luma.core.common.log.LumaLog
import java.util.concurrent.CopyOnWriteArraySet

/** A callback fired when the now-playing snapshot changes. */
private typealias Listener = () -> Unit

/**
 * [MediaSessionController] over `MediaSessionManager.getActiveSessions(listener)` on
 * Android 5+. If the listener component is not an enabled notification listener the
 * call throws; that is reported as "not available", never bypassed.
 */
class AndroidMediaSessionController(
    context: Context,
    private val listenerComponent: ComponentName,
    private val listenerEnabled: () -> Boolean,
) : MediaSessionController {

    private val appContext: Context = context.applicationContext
    private val manager: MediaSessionManager? = appContext.getSystemService(MediaSessionManager::class.java)
    private val listeners = CopyOnWriteArraySet<Listener>()
    private var registered: MediaSessionManager.OnActiveSessionsChangedListener? = null

    @Volatile
    private var cache: NowPlaying? = null

    override val available: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && manager != null && listenerEnabled()

    override fun nowPlaying(): NowPlaying? {
        refresh()
        return cache
    }

    override fun toggle(): Boolean = withController { controller ->
        val state = controller.playbackState
        if (state?.state == PlaybackState.STATE_PLAYING) controller.transportControls.pause() else controller.transportControls.play()
    }

    override fun next(): Boolean = withController { it.transportControls.skipToNext() }

    override fun previous(): Boolean = withController { it.transportControls.skipToPrevious() }

    override fun addListener(listener: () -> Unit): () -> Unit {
        listeners += listener
        if (registered == null) {
            val systemListener = MediaSessionManager.OnActiveSessionsChangedListener { onChange() }
            registered = systemListener
            runCatching { manager?.addOnActiveSessionsChangedListener(systemListener, null) }
                .onFailure { LumaLog.w(TAG, "Media sessions not observable: ${it.message}") }
        }
        onChange()
        return {
            listeners -= listener
        }
    }

    private fun onChange() {
        refresh()
        listeners.forEach { it() }
    }

    private fun refresh() {
        cache = primaryController()?.let(::describe)
    }

    private fun sessions(): List<MediaController> {
        if (!available) return emptyList()
        return runCatching { manager?.getActiveSessions(listenerComponent).orEmpty() }.getOrElse { emptyList() }
    }

    private fun primaryController(): MediaController? {
        val all = sessions()
        return all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: all.firstOrNull()
    }

    private fun withController(block: (MediaController) -> Unit): Boolean {
        val controller = primaryController() ?: return false
        return runCatching { block(controller); true }.getOrElse { false }
    }

    private fun describe(controller: MediaController): NowPlaying {
        val metadata = controller.metadata
        val state = controller.playbackState
        return NowPlaying(
            packageName = controller.packageName,
            title = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE),
            artist = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST),
            album = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM),
            isPlaying = state?.state == PlaybackState.STATE_PLAYING,
            positionMs = state?.currentPosition,
            durationMs = metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION),
        )
    }

    private companion object {
        const val TAG = "MediaSessions"
    }
}
