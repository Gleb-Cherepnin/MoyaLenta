package app.moyalenta.core

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.network.ApiAuth
import app.moyalenta.core.network.ApiErrorMapper
import app.moyalenta.core.network.QuotaTracker
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeYouTube
import app.moyalenta.testing.FakeYouTube.Companion.KEY
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YouTubeDataSourceTest {
    @get:Rule
    val data = DataLayer()

    private suspend fun request() = data.remote.videos(ApiAuth.Key(KEY), listOf("x"))

    @Test
    fun `временная ошибка повторяется, каждая попытка тратит квоту`() = runTest {
        data.youTube.intercept = { FakeYouTube.error(503, "backendError").takeIf { data.youTube.requests.size < 3 } }
        assertTrue(request() is Outcome.Success)
        assertEquals(3, data.youTube.requests.size)
        assertEquals(3, data.quota.observeUsedToday().first())
    }

    @Test
    fun `повторы конечны, постоянная ошибка не повторяется`() = runTest {
        data.youTube.intercept = { FakeYouTube.error(500, "backendError") }
        assertEquals(Outcome.Failure(AppError.SERVER), request())
        assertEquals(3, data.youTube.requests.size)

        data.youTube.intercept = { FakeYouTube.error(403, "accessNotConfigured") }
        assertEquals(Outcome.Failure(AppError.API_DISABLED), request())
        assertEquals(4, data.youTube.requests.size)
    }

    @Test
    fun `исчерпанная квота останавливает запросы до полуночи по Лос-Анджелесу`() = runTest {
        data.youTube.intercept = { FakeYouTube.error(403, "quotaExceeded") }
        assertEquals(Outcome.Failure(AppError.QUOTA_EXCEEDED), request())
        assertEquals(QuotaTracker.DAILY_LIMIT, data.quota.observeUsedToday().first())

        data.youTube.intercept = { null }
        data.clock.advance(Duration.ofHours(19))
        assertEquals(Outcome.Failure(AppError.QUOTA_EXCEEDED), request())
        assertEquals("второй запрос не ушёл в сеть", 1, data.youTube.requests.size)

        data.clock.advance(Duration.ofHours(2))
        assertTrue(request() is Outcome.Success)
    }

    @Test
    fun `ключ уходит заголовком и не попадает в адрес`() = runTest {
        request()
        val sent = data.youTube.requests.single()
        assertEquals(KEY, sent.headers["X-Goog-Api-Key"])
        assertFalse(sent.url.toString().contains(KEY))
    }

    @Test
    fun `испорченный JSON превращается в типизированную ошибку`() = runTest {
        data.youTube.intercept = { FakeYouTube.json("<html>") }
        assertEquals(Outcome.Failure(AppError.UNEXPECTED), request())
    }

    @Test
    fun `причины ошибок Google распознаются`() {
        val mapper = ApiErrorMapper(Json { ignoreUnknownKeys = true })
        val invalid = """{"error":{"code":400,"errors":[{"reason":"badRequest"}],
            "details":[{"@type":"x","reason":"API_KEY_INVALID"}]}}"""
        assertEquals(AppError.INVALID_KEY, mapper.fromHttp(400, invalid))
        val cases = mapOf(
            "subscriptionForbidden" to AppError.SUBSCRIPTIONS_PRIVATE,
            "quotaExceeded" to AppError.QUOTA_EXCEEDED,
            "API_KEY_ANDROID_APP_BLOCKED" to AppError.KEY_RESTRICTED,
        )
        cases.forEach { (reason, expected) ->
            assertEquals(expected, mapper.fromHttp(403, """{"error":{"errors":[{"reason":"$reason"}]}}"""))
        }
        assertEquals(AppError.SERVER, mapper.fromHttp(502, "bad gateway"))
        assertEquals(AppError.NOT_FOUND, mapper.fromHttp(404, ""))
    }
}
