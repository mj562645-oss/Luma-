package com.luma.core.common.log

/**
 * Logging facade for Luma OS.
 *
 * `core:common` is a plain Kotlin module, so it cannot call `android.util.Log`
 * directly without making every consumer untestable. Instead the application
 * installs a [LogSink] at startup; with no sink installed logging is a no-op,
 * which is exactly what unit tests want.
 *
 * Nothing here writes to disk, and no log line ever leaves the device.
 */
object LumaLog {

    enum class Level { Verbose, Debug, Info, Warn, Error }

    fun interface LogSink {
        fun log(level: Level, tag: String, message: String, error: Throwable?)
    }

    @Volatile
    var sink: LogSink? = null

    @Volatile
    var minLevel: Level = Level.Debug

    fun v(tag: String, message: String) = dispatch(Level.Verbose, tag, message, null)
    fun d(tag: String, message: String) = dispatch(Level.Debug, tag, message, null)
    fun i(tag: String, message: String) = dispatch(Level.Info, tag, message, null)
    fun w(tag: String, message: String) = dispatch(Level.Warn, tag, message, null)
    fun e(tag: String, message: String, error: Throwable? = null) =
        dispatch(Level.Error, tag, message, error)

    private fun dispatch(level: Level, tag: String, message: String, error: Throwable?) {
        val current = sink ?: return
        if (level.ordinal < minLevel.ordinal) return
        // A broken sink must never take the app down.
        runCatching { current.log(level, tag, message, error) }
    }
}

/** Sink backed by logcat. Installed once from the Application subclass. */
object AndroidLogSink : LumaLog.LogSink {
    override fun log(level: LumaLog.Level, tag: String, message: String, error: Throwable?) {
        val text = if (error != null) "$message\n${android.util.Log.getStackTraceString(error)}" else message
        when (level) {
            LumaLog.Level.Verbose -> android.util.Log.v(tag, text)
            LumaLog.Level.Debug -> android.util.Log.d(tag, text)
            LumaLog.Level.Info -> android.util.Log.i(tag, text)
            LumaLog.Level.Warn -> android.util.Log.w(tag, text)
            LumaLog.Level.Error -> android.util.Log.e(tag, text)
        }
    }
}
