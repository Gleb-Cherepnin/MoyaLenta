package app.moyalenta.core.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.moyalenta.core.model.AppError
import app.moyalenta.core.model.errorOrNull
import app.moyalenta.feed.domain.RefreshFeedUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val refresh: RefreshFeedUseCase,
    private val notifyNewVideos: NotifyNewVideosUseCase,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val error = refresh.automatic()?.errorOrNull()
        notifyNewVideos()
        val retry = error == AppError.NO_INTERNET && runAttemptCount < MAX_RETRIES
        return if (retry) Result.retry() else Result.success()
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
