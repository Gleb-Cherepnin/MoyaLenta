package app.moyalenta.settings.data

import app.moyalenta.core.model.AppSettings
import app.moyalenta.core.model.ThemeMode
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Формат резервной копии. Ключа API здесь нет намеренно, как и метаданных видео: их вернёт YouTube. */
@Serializable
data class BackupDto(
    val version: Int,
    val watched: List<WatchedDto> = emptyList(),
    val channels: List<ChannelFlagsDto> = emptyList(),
    val settings: SettingsDto = SettingsDto(),
) {
    @Serializable
    data class WatchedDto(val id: String, val at: Long)

    @Serializable
    data class ChannelFlagsDto(val id: String, val hidden: Boolean = false, val pinned: Boolean = false)

    @Serializable
    data class SettingsDto(
        val hideShorts: Boolean = false,
        val theme: String = ThemeMode.DARK.name,
        val refreshHours: Int = AppSettings.DEFAULT_REFRESH_HOURS,
    )

    companion object {
        const val VERSION = 1
    }
}

class BackupCodec @Inject constructor(private val json: Json) {
    fun encode(backup: BackupDto): String = json.encodeToString(backup)

    /** null, если это не наша копия, она повреждена или сделана более новой версией. */
    @Suppress("SwallowedException")
    fun decode(text: String): BackupDto? = try {
        json.decodeFromString<BackupDto>(text).takeIf { it.isValid() }
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun BackupDto.isValid() = version in 1..BackupDto.VERSION &&
        watched.all { VIDEO_ID.matches(it.id) } &&
        channels.all { CHANNEL_ID.matches(it.id) } &&
        settings.refreshHours in AppSettings.REFRESH_OPTIONS

    private companion object {
        val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        val CHANNEL_ID = Regex("UC[A-Za-z0-9_-]{22}")
    }
}
