package app.moyalenta.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.core.google.GoogleAccess
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.model.errorOrNull
import app.moyalenta.core.network.ApiAuth
import app.moyalenta.onboarding.ui.ConnectViewModel
import app.moyalenta.testing.DataLayer
import app.moyalenta.testing.FakeYouTube
import app.moyalenta.testing.FakeYouTube.Companion.KEY
import app.moyalenta.testing.MainDispatcherRule
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GoogleSignInTest {
    @get:Rule(order = 0)
    val main = MainDispatcherRule()

    @get:Rule(order = 1)
    val data = DataLayer()

    private suspend fun signIn() = check(data.account.connectGoogle(data.google.token) is Outcome.Success)

    @Test
    fun `вход подключает свой канал, токен не сохраняется, лента грузится без ключа`() = runTest {
        val id = data.publish("a", "one")
        signIn()
        assertTrue(data.synchronizer.sync() is Outcome.Success)
        assertEquals(listOf(id), data.feedIds())
        val account = data.account.account.first()
        assertEquals(FakeYouTube.ME, account?.channelId)
        assertEquals(true, account?.google)
        assertFalse(data.store.data.first().asMap().values.any { it.toString().contains("ya29") })
        data.youTube.requests.forEach {
            assertEquals("Bearer ya29.first", it.headers["Authorization"])
            assertNull(it.headers["X-Goog-Api-Key"])
            assertFalse(it.url.toString().contains("ya29"))
        }
        assertFalse(data.account.credentials().toString().contains("ya29"))
    }

    @Test
    fun `отклонённый токен обновляется один раз и незаметно`() = runTest {
        val id = data.publish("a", "one")
        signIn()
        data.youTube.intercept = { request ->
            FakeYouTube.error(401, "authError").takeIf { request.headers["Authorization"] != "Bearer ya29.renewed" }
        }
        assertTrue(data.synchronizer.sync() is Outcome.Success)
        assertEquals(listOf("ya29.first"), data.google.forgotten)
        assertEquals(listOf(id), data.feedIds())
    }

    @Test
    fun `отозванный доступ просит войти заново и сохраняет ленту`() = runTest {
        val id = data.publish("a", "one")
        signIn()
        data.synchronizer.sync()
        data.youTube.intercept = { FakeYouTube.error(401, "authError") }
        val before = data.youTube.requests.size
        assertEquals(AppError.SIGN_IN_REQUIRED, data.synchronizer.sync().errorOrNull())
        assertEquals("одна попытка со старым токеном и одна с новым", before + 2, data.youTube.requests.size)

        data.google.next = GoogleAccess.NeedsConsent(consentScreen())
        assertEquals(AppError.SIGN_IN_REQUIRED, data.synchronizer.sync().errorOrNull())
        assertEquals("без токена в сеть не ходим", before + 2, data.youTube.requests.size)
        assertEquals(listOf(id), data.feedIds())
    }

    @Test
    fun `подписки другого аккаунта не подменяют ленту`() = runTest {
        val id = data.publish("a", "one")
        signIn()
        data.synchronizer.sync()
        data.youTube.me = FakeYouTube.channelId("other")
        data.youTube.subscriptions[0] = FakeYouTube.channelId("b")
        assertEquals(AppError.SIGN_IN_REQUIRED, data.synchronizer.sync().errorOrNull())
        assertEquals(listOf(id), data.feedIds())
    }

    @Test
    fun `аккаунт без канала не подключается`() = runTest {
        data.youTube.me = null
        assertEquals(Outcome.Failure(AppError.NO_CHANNEL), data.account.connectGoogle("ya29.x"))
        assertNull(data.account.account.first())
    }

    @Test
    fun `переход со своего ключа на Google стирает ключ и бережёт просмотренное`() = runTest {
        val id = data.publish("a", "one")
        data.connect()
        data.synchronizer.sync()
        data.watched.markWatched(id)
        signIn()
        assertFalse(data.store.data.first().asMap().values.contains(KEY.reversed()))
        data.synchronizer.sync()
        assertEquals(emptyList<String>(), data.feedIds())

        data.connect()
        assertEquals(false, data.account.account.first()?.google)
        assertTrue((data.account.credentials() as Outcome.Success).value.auth is ApiAuth.Key)
    }

    @Test
    fun `выход забывает аккаунт, но не просмотренное`() = runTest {
        val id = data.publish("a", "one")
        signIn()
        data.synchronizer.sync()
        data.watched.markWatched(id)
        data.account.disconnect()
        assertNull(data.account.account.first())
        assertEquals(Outcome.Failure(AppError.NOT_CONFIGURED), data.account.credentials())
        assertEquals(1, data.watched.observeHistory().first().size)
    }

    @Test
    fun `общий лимит растягивает автообновление у тех, кто вошёл через Google`() = runTest {
        repeat(200) { data.publish("c$it", "v$it") }
        signIn()
        assertNotNull(data.refresh.automatic())
        data.clock.advance(Duration.ofHours(2))
        assertNull(data.refresh.automatic())
        data.clock.advance(Duration.ofHours(4))
        assertNotNull(data.refresh.automatic())
    }

    @Test
    fun `экран входа ведёт через согласие Google, отмена не ошибка`() = runTest {
        val vm = data.track(ConnectViewModel(data.account, data.google))
        data.google.next = GoogleAccess.NeedsConsent(consentScreen())
        vm.onGoogle()
        assertNotNull(vm.state.first { it.consent != null }.consent)
        assertEquals("человек сам выбирает аккаунт", listOf(true), data.google.choices)
        vm.onConsentShown()
        vm.onConsentResult(null)
        val cancelled = vm.state.first { !it.checking }
        assertNull(cancelled.error)
        assertFalse(cancelled.connected)

        data.google.consentResult = GoogleAccess.Failed(AppError.SIGN_IN_UNAVAILABLE, "8: сбой")
        vm.onConsentResult(null)
        val failed = vm.state.first { it.error != null }
        assertEquals(AppError.SIGN_IN_UNAVAILABLE, failed.error)
        assertEquals("8: сбой", failed.errorDetails)

        data.google.consentResult = GoogleAccess.Granted(data.google.token)
        vm.onConsentResult(Intent())
        assertTrue(vm.state.first { it.connected }.connected)
    }

    private fun consentScreen(): PendingIntent =
        PendingIntent.getActivity(data.context, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)
}
