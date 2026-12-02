package com.luma.core.database.widgets

import com.luma.core.database.LumaDatabase
import com.luma.core.database.entity.WidgetConfigurationEntity
import com.luma.core.database.homelayout.HomeLayoutMapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * One widget instance on a Home page. [kind] is the widget module's kind name; the
 * database layer does not interpret it. [widthCells]/[heightCells] are in grid cells
 * of the page the widget sits on; [options] is a small string map for kind-specific
 * settings.
 *
 * The entity has no page column, so [page] is kept in the options map under
 * [PAGE_OPTION] — reserved, never surfaced through [options] — which avoids a schema
 * change for a value that is only ever read with the rest of the row.
 */
data class WidgetConfiguration(
    val id: String,
    val kind: String,
    val page: Int,
    val widthCells: Int,
    val heightCells: Int,
    val options: Map<String, String> = emptyMap(),
    val updatedAt: Long = 0L,
)

/** Reserved options key carrying the Home page; see [WidgetConfiguration]. */
const val PAGE_OPTION = "page"

interface WidgetConfigurationRepository {
    /** Every configured widget, newest change first. */
    val configurations: Flow<List<WidgetConfiguration>>

    suspend fun upsert(configuration: WidgetConfiguration)

    /** Returns the number of rows removed (0 when the id was unknown). */
    suspend fun delete(id: String): Int
}

class RoomWidgetConfigurationRepository(private val database: LumaDatabase) : WidgetConfigurationRepository {

    private val dao get() = database.homeDao()

    override val configurations: Flow<List<WidgetConfiguration>> = dao.observeWidgetConfigurations().map { rows ->
        rows.map { it.toModel() }
    }

    override suspend fun upsert(configuration: WidgetConfiguration) {
        dao.upsertWidgetConfiguration(configuration.toEntity())
    }

    override suspend fun delete(id: String): Int = dao.deleteWidgetConfiguration(id)
}

/**
 * `optionsJson` is a flat string map with no nesting, so it is stored as `key=value`
 * lines rather than pulling a JSON library into `:core:database`. Keys and values are
 * escaped (`\` → `\\`, newline → `\n`, `=` → `\e`) so any string round-trips.
 */
object WidgetOptionCodec {
    fun encode(options: Map<String, String>): String =
        options.entries.joinToString("\n") { (key, value) -> "${escape(key)}=${escape(value)}" }

    fun decode(raw: String): Map<String, String> =
        raw.lineSequence()
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val separator = line.indexOf('=')
                if (separator <= 0) null else unescape(line.substring(0, separator)) to unescape(line.substring(separator + 1))
            }
            .toMap()

    private fun escape(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace("=", "\\e")

    private fun unescape(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    'n' -> out.append('\n')
                    'e' -> out.append('=')
                    '\\' -> out.append('\\')
                    else -> out.append(text[i + 1])
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}

private fun WidgetConfigurationEntity.toModel(): WidgetConfiguration {
    val decoded = WidgetOptionCodec.decode(optionsJson)
    return WidgetConfiguration(
        id = id,
        kind = kind,
        page = decoded[PAGE_OPTION]?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        widthCells = widthCells,
        heightCells = heightCells,
        options = decoded - PAGE_OPTION,
        updatedAt = updatedAt,
    )
}

private fun WidgetConfiguration.toEntity() = WidgetConfigurationEntity(
    id = id,
    kind = kind,
    layoutId = HomeLayoutMapper.DEFAULT_LAYOUT_ID,
    widthCells = widthCells.coerceAtLeast(1),
    heightCells = heightCells.coerceAtLeast(1),
    optionsJson = WidgetOptionCodec.encode(options + (PAGE_OPTION to page.coerceAtLeast(0).toString())),
    updatedAt = if (updatedAt > 0L) updatedAt else System.currentTimeMillis(),
)
