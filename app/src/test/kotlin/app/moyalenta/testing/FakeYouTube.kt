package app.moyalenta.testing

import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest

/** Поддельный YouTube: отвечает по тем же правилам, что настоящий API, и помнит все запросы. */
class FakeYouTube : Dispatcher() {
    data class FakeVideo(
        val id: String,
        val channelId: String,
        val publishedAt: Instant,
        val duration: String = "PT10M",
        val live: String = "none",
        val title: String = "Видео $id",
    )

    val subscriptions = CopyOnWriteArrayList<String>()
    val videos = CopyOnWriteArrayList<FakeVideo>()

    /** Канал того, кому принадлежит токен. null: у аккаунта нет канала. */
    var me: String? = ME
    val requests = CopyOnWriteArrayList<RecordedRequest>()

    /** Сколько YouTube заявляет в totalResults сверх реального списка. */
    var phantomSubscriptions = 0
    var subscriptionsPageSize = 50

    /** Подмена ответа: вернуть null, чтобы ответить как обычно. */
    var intercept: (RecordedRequest) -> MockResponse? = { null }

    fun count(path: String): Int = requests.count { it.url.encodedPath.endsWith("/$path") }

    override fun dispatch(request: RecordedRequest): MockResponse {
        requests += request
        intercept(request)?.let { return it }
        return when (request.url.pathSegments.last()) {
            "channels" -> channels(request)
            "subscriptions" -> subscriptions(request)
            "playlistItems" -> playlistItems(request)
            "videos" -> videos(request)
            else -> error(404, "notFound")
        }
    }

    private fun channels(request: RecordedRequest): MockResponse {
        val ids = request.url.queryParameter("id")?.split(",")
            ?: listOfNotNull(me).takeIf { request.isMine() }
            ?: listOf(ME).filter { request.url.queryParameter("forHandle") == "@me" }
        return json(
            ids.joinToString(",", """{"items":[""", "]}") {
                """{"id":"$it","snippet":{"title":"Канал $it","customUrl":"@me"},
                "contentDetails":{"relatedPlaylists":{"uploads":"UU${it.drop(2)}"}}}"""
            },
        )
    }

    private fun subscriptions(request: RecordedRequest): MockResponse {
        val (items, next) = page(subscriptions, request, subscriptionsPageSize)
        val owner = if (request.isMine()) me else request.url.queryParameter("channelId")
        val body = items.joinToString(",") {
            """{"snippet":{"channelId":"$owner","title":"Канал $it",
            "resourceId":{"channelId":"$it"},"thumbnails":{}}}"""
        }
        val total = subscriptions.size + phantomSubscriptions
        return json("""{"items":[$body],"pageInfo":{"totalResults":$total}$next}""")
    }

    private fun playlistItems(request: RecordedRequest): MockResponse {
        val channel = "UC" + request.url.queryParameter("playlistId").orEmpty().drop(2)
        val uploads = videos.filter { it.channelId == channel }.sortedByDescending { it.publishedAt }
        val (items, next) = page(uploads, request, PAGE)
        val body = items.joinToString(",") {
            """{"contentDetails":{"videoId":"${it.id}","videoPublishedAt":"${it.publishedAt}"}}"""
        }
        return json("""{"items":[$body]$next}""")
    }

    private fun videos(request: RecordedRequest): MockResponse {
        val ids = request.url.queryParameter("id").orEmpty().split(",")
        val body = videos.filter { it.id in ids }.joinToString(",") {
            """{"id":"${it.id}","snippet":{"publishedAt":"${it.publishedAt}","channelId":"${it.channelId}",
            "channelTitle":"Канал ${it.channelId}","title":"${it.title}","liveBroadcastContent":"${it.live}"},
            "contentDetails":{"duration":"${it.duration}"}}"""
        }
        return json("""{"items":[$body]}""")
    }

    private fun RecordedRequest.isMine() = url.queryParameter("mine") == "true"

    private fun <T> page(all: List<T>, request: RecordedRequest, size: Int): Pair<List<T>, String> {
        val offset = request.url.queryParameter("pageToken")?.toInt() ?: 0
        val next = (offset + size).takeIf { it < all.size }
        return all.drop(offset).take(size) to next?.let { ""","nextPageToken":"$it"""" }.orEmpty()
    }

    companion object {
        private const val PAGE = 50
        const val KEY = "AIzaTestKeyTestKeyTestKeyTestKey1234567"
        val ME = channelId("me")

        fun channelId(name: String) = "UC" + name.padEnd(22, '0')

        fun videoId(name: String) = name.padEnd(11, '0')

        fun json(body: String, code: Int = 200) = MockResponse.Builder()
            .code(code).addHeader("Content-Type", "application/json").body(body).build()

        fun error(code: Int, reason: String) =
            json("""{"error":{"code":$code,"errors":[{"reason":"$reason"}]}}""", code)
    }
}
