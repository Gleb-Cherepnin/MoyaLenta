package app.moyalenta.core.network

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/** Ключ передаётся заголовком, а не в URL: так он не попадает в тексты исключений и логи прокси. */
interface YouTubeApi {
    @GET("channels")
    suspend fun channels(
        @Header(KEY_HEADER) key: String,
        @Query("part") part: String,
        @Query("id") ids: String? = null,
        @Query("forHandle") handle: String? = null,
        @Query("maxResults") maxResults: Int = PAGE_SIZE,
    ): PageDto<ChannelDto>

    @GET("subscriptions")
    suspend fun subscriptions(
        @Header(KEY_HEADER) key: String,
        @Query("channelId") channelId: String,
        @Query("pageToken") pageToken: String? = null,
        @Query("part") part: String = "snippet",
        @Query("maxResults") maxResults: Int = PAGE_SIZE,
    ): PageDto<SubscriptionDto>

    @GET("playlistItems")
    suspend fun playlistItems(
        @Header(KEY_HEADER) key: String,
        @Query("playlistId") playlistId: String,
        @Query("pageToken") pageToken: String? = null,
        @Query("part") part: String = "contentDetails",
        @Query("maxResults") maxResults: Int = PAGE_SIZE,
    ): PageDto<PlaylistItemDto>

    @GET("videos")
    suspend fun videos(
        @Header(KEY_HEADER) key: String,
        @Query("id") ids: String,
        @Query("part") part: String = "snippet,contentDetails",
    ): PageDto<VideoDto>

    companion object {
        const val BASE_URL = "https://www.googleapis.com/youtube/v3/"
        const val PAGE_SIZE = 50
        private const val KEY_HEADER = "X-Goog-Api-Key"
    }
}
