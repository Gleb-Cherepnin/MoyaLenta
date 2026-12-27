package app.moyalenta.core.di

import app.moyalenta.channels.data.RoomChannelsRepository
import app.moyalenta.channels.domain.ChannelsRepository
import app.moyalenta.core.google.GoogleAuthorizer
import app.moyalenta.core.google.PlayServicesGoogleAuthorizer
import app.moyalenta.core.network.NetworkMonitor
import app.moyalenta.core.network.SystemNetworkMonitor
import app.moyalenta.core.notifications.NewVideosNotifier
import app.moyalenta.core.notifications.SystemNewVideosNotifier
import app.moyalenta.core.security.ApiKeyCipher
import app.moyalenta.core.security.KeystoreApiKeyCipher
import app.moyalenta.feed.data.RoomFeedRepository
import app.moyalenta.feed.data.YouTubeFeedSynchronizer
import app.moyalenta.feed.domain.FeedRepository
import app.moyalenta.feed.domain.FeedSynchronizer
import app.moyalenta.history.data.RoomWatchedRepository
import app.moyalenta.history.domain.WatchedRepository
import app.moyalenta.settings.data.DefaultAccountRepository
import app.moyalenta.settings.data.DefaultBackupRepository
import app.moyalenta.settings.data.PreferencesSettingsRepository
import app.moyalenta.settings.domain.AccountRepository
import app.moyalenta.settings.domain.BackupRepository
import app.moyalenta.settings.domain.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
    @Binds
    fun cipher(impl: KeystoreApiKeyCipher): ApiKeyCipher

    @Binds
    fun google(impl: PlayServicesGoogleAuthorizer): GoogleAuthorizer

    @Binds
    fun feed(impl: RoomFeedRepository): FeedRepository

    @Binds
    fun synchronizer(impl: YouTubeFeedSynchronizer): FeedSynchronizer

    @Binds
    fun watched(impl: RoomWatchedRepository): WatchedRepository

    @Binds
    fun channels(impl: RoomChannelsRepository): ChannelsRepository

    @Binds
    fun settings(impl: PreferencesSettingsRepository): SettingsRepository

    @Binds
    fun account(impl: DefaultAccountRepository): AccountRepository

    @Binds
    fun network(impl: SystemNetworkMonitor): NetworkMonitor

    @Binds
    fun notifier(impl: SystemNewVideosNotifier): NewVideosNotifier

    @Binds
    fun backup(impl: DefaultBackupRepository): BackupRepository
}
