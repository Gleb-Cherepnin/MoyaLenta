package app.moyalenta.testing

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.moyalenta.channels.data.RoomChannelsRepository
import app.moyalenta.core.database.AppDatabase
import app.moyalenta.core.model.Outcome
import app.moyalenta.core.network.ApiErrorMapper
import app.moyalenta.core.network.QuotaTracker
import app.moyalenta.core.network.YouTubeApi
import app.moyalenta.core.network.YouTubeDataSource
import app.moyalenta.core.security.ApiKeyCipher
import app.moyalenta.feed.data.RoomFeedRepository
import app.moyalenta.feed.data.UploadsScanner
import app.moyalenta.feed.data.YouTubeFeedSynchronizer
import app.moyalenta.feed.domain.RefreshFeedUseCase
import app.moyalenta.history.data.RoomWatchedRepository
import app.moyalenta.settings.data.BackupCodec
import app.moyalenta.settings.data.DefaultAccountRepository
import app.moyalenta.settings.data.DefaultBackupRepository
import app.moyalenta.settings.data.PreferencesSettingsRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.serialization.json.Json
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.rules.ExternalResource
import org.junit.rules.TemporaryFolder
import org.robolectric.shadows.ShadowLooper
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.create

class MutableClock(var now: Instant = Instant.parse("2026-12-20T12:00:00Z")) : Clock() {
    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    fun advance(duration: Duration) {
        now += duration
    }
}

/** В Robolectric нет AndroidKeyStore. Настоящее шифрование проверяет инструментальный тест. */
class FakeCipher : ApiKeyCipher {
    var broken = false

    override fun encrypt(plain: String) = plain.reversed()

    override fun decrypt(encrypted: String) = encrypted.reversed().takeUnless { broken }
}

/** Весь слой данных поверх настоящей Room в памяти и поддельного YouTube. */
class DataLayer : ExternalResource() {
    private val folder = TemporaryFolder()
    private val server = MockWebServer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val context: Context get() = ApplicationProvider.getApplicationContext()
    val clock = MutableClock()
    val youTube = FakeYouTube()
    val cipher = FakeCipher()
    val google = FakeGoogle()
    private val viewModels = mutableListOf<ViewModel>()
    private val json = Json { ignoreUnknownKeys = true }

    val db by lazy {
        Room.inMemoryDatabaseBuilder<AppDatabase>(context).setDriver(AndroidSQLiteDriver()).build()
    }
    val store by lazy { PreferenceDataStoreFactory.create(scope = scope) { folder.newFile("s.preferences_pb") } }
    val quota by lazy { QuotaTracker(db.syncDao(), clock) }
    val remote by lazy {
        val api = Retrofit.Builder()
            .baseUrl(server.url("/youtube/v3/"))
            .client(OkHttpClient.Builder().callTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS).build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create<YouTubeApi>()
        YouTubeDataSource(api, quota, ApiErrorMapper(json))
    }
    val settings by lazy { PreferencesSettingsRepository(store) }
    val account by lazy { DefaultAccountRepository(store, cipher, remote, quota, db.syncDao(), google) }
    val feed by lazy { RoomFeedRepository(db.videoDao()) }
    val watched by lazy { RoomWatchedRepository(db.watchedDao(), clock) }
    val channels by lazy { RoomChannelsRepository(db.channelDao()) }
    val synchronizer by lazy { newSynchronizer() }
    val refresh by lazy { RefreshFeedUseCase(synchronizer, account, clock) }
    val backup by lazy {
        DefaultBackupRepository(
            context,
            db.watchedDao(),
            db.channelDao(),
            settings,
            BackupCodec(json),
            Dispatchers.IO,
        )
    }

    fun newSynchronizer() = YouTubeFeedSynchronizer(
        remote,
        UploadsScanner(remote, db.channelDao(), db.videoDao()),
        account,
        db.channelDao(),
        db.videoDao(),
        db.watchedDao(),
        db.syncDao(),
        clock,
    )

    suspend fun connect() {
        check(account.connect(FakeYouTube.KEY, "@me") is Outcome.Success)
    }

    suspend fun feedIds(): List<String> = feed.observeFeed().first().map { it.id }

    /** Добавляет канал с одним видео указанного возраста и возвращает ID видео. */
    fun publish(channel: String, video: String, age: Duration = Duration.ofHours(1), live: String = "none"): String {
        val channelId = FakeYouTube.channelId(channel)
        youTube.subscriptions.addIfAbsent(channelId)
        val id = FakeYouTube.videoId(video)
        youTube.videos += FakeYouTube.FakeVideo(id, channelId, clock.now - age, live = live)
        return id
    }

    /** ViewModel, работу которой нужно остановить до закрытия базы. */
    fun <T : ViewModel> track(viewModel: T): T = viewModel.also { viewModels += it }

    fun stopServer() = server.close()

    override fun before() {
        folder.create()
        server.dispatcher = youTube
        server.start()
    }

    override fun after() {
        stopViewModels()
        db.close()
        scope.cancel()
        server.close()
        folder.delete()
    }

    /** Корутины завершаются через главный поток, на котором идёт и сам тест: прокручиваем его, а не блокируем. */
    private fun stopViewModels() {
        val jobs = viewModels.map { it.viewModelScope.coroutineContext.job }
        jobs.forEach { it.cancel() }
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MS)
        while (jobs.any { !it.isCompleted } && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(POLL_MS)
        }
    }

    private companion object {
        const val POLL_MS = 5L
        const val TIMEOUT_MS = 2_000L
    }
}
