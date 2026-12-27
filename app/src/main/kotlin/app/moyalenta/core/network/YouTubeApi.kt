package app.moyalenta.core.network

import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.Query

interface YouTubeApi {
    @GET("channels")
    suspend fun channels(
        @HeaderMap auth: Map<String, String>,
        @Query("part") part: String,
        @Query("id") ids: String? = null,
        @Query("forHandle") handle: String? = null,
        @Query("mine") mine: Boolean? = null,
        @Query("maxResults") maxResults: Int = PAGE_SIZE,
    ): PageDto<ChannelDto>

    @GET("subscriptions")
    suspend fun subscriptions(
        @HeaderMap auth: Map<String, String>,
        @Query("channelId") channelId: String? = null,
        @Query("mine") mine: Boolean? = null,
        @Query("pageToken") pageToken: String? = null,
        @Query("part") part: String = "snippet",
        @Query("maxResults") maxResults: Int = PAGE_SIZE,
    ): PageDto<SubscriptionDto>

    @GET("playlistItems")
    suspend fun playlistItems(
        @HeaderMap auth: Map<String, String>,
        @Query("playlistId") playlistId: String,
        @Query("pageToken") pageToken: String? = null,
        @Query("part") part: String = "contentDetails",
        @Query("maxResults") maxResults: Int = PAGE_SIZE,
    ): PageDto<PlaylistItemDto>

    @GET("videos")
    suspend fun videos(
        @HeaderMap auth: Map<String, String>,
        @Query("id") ids: String,
        @Query("part") part: String = "snippet,contentDetails",
    ): PageDto<VideoDto>

    companion object {
        const val BASE_URL = "https://www.googleapis.com/youtube/v3/"
        const val PAGE_SIZE = 50
    }
}
