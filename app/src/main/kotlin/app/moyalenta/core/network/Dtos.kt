package app.moyalenta.core.network

import kotlinx.serialization.Serializable

@Serializable
data class PageDto<T>(
    val items: List<T> = emptyList(),
    val nextPageToken: String? = null,
    val pageInfo: PageInfoDto? = null,
)

@Serializable
data class PageInfoDto(val totalResults: Int = 0)

@Serializable
data class ThumbnailDto(val url: String)

@Serializable
data class ChannelDto(
    val id: String,
    val snippet: ChannelSnippetDto? = null,
    val contentDetails: ChannelContentDto? = null,
)

@Serializable
data class ChannelSnippetDto(val title: String = "", val customUrl: String? = null)

@Serializable
data class ChannelContentDto(val relatedPlaylists: RelatedPlaylistsDto = RelatedPlaylistsDto())

@Serializable
data class RelatedPlaylistsDto(val uploads: String? = null)

@Serializable
data class SubscriptionDto(val snippet: SubscriptionSnippetDto)

@Serializable
data class SubscriptionSnippetDto(
    /** Канал подписчика, а не того, на кого подписаны. */
    val channelId: String? = null,
    val title: String,
    val resourceId: ResourceIdDto,
    val thumbnails: Map<String, ThumbnailDto> = emptyMap(),
)

@Serializable
data class ResourceIdDto(val channelId: String)

@Serializable
data class PlaylistItemDto(val contentDetails: PlaylistItemContentDto)

@Serializable
data class PlaylistItemContentDto(val videoId: String, val videoPublishedAt: String? = null)

@Serializable
data class VideoDto(
    val id: String,
    val snippet: VideoSnippetDto,
    val contentDetails: VideoContentDto = VideoContentDto(),
)

@Serializable
data class VideoSnippetDto(
    val publishedAt: String,
    val channelId: String,
    val channelTitle: String = "",
    val title: String,
    val thumbnails: Map<String, ThumbnailDto> = emptyMap(),
    val liveBroadcastContent: String = "none",
)

@Serializable
data class VideoContentDto(val duration: String? = null)

@Serializable
data class ErrorEnvelopeDto(val error: ErrorDto? = null)

@Serializable
data class ErrorDto(val errors: List<ErrorReasonDto> = emptyList(), val details: List<ErrorReasonDto> = emptyList())

@Serializable
data class ErrorReasonDto(val reason: String? = null)
