package app.moyalenta.core.google

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.moyalenta.core.model.AppError
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.tasks.await

sealed interface GoogleAccess {
    /** Не data class: токен не должен попасть в лог через toString. */
    class Granted(val accessToken: String) : GoogleAccess

    /** Нужно показать экран Google с выбором аккаунта и согласием. */
    class NeedsConsent(val screen: PendingIntent) : GoogleAccess

    data object Cancelled : GoogleAccess

    /** [details]: код и текст Google, по ним видно, что не так с настройкой. */
    data class Failed(val error: AppError, val details: String? = null) : GoogleAccess
}

/** Доступ к YouTube от имени пользователя. Пароль приложение не видит, токен живёт около часа и не сохраняется. */
interface GoogleAuthorizer {
    /** Без [chooseAccount] Google молча выдаёт токен для уже разрешённого аккаунта. Работает и в фоне. */
    suspend fun authorize(chooseAccount: Boolean = false): GoogleAccess

    /** Разбирает ответ экрана из [GoogleAccess.NeedsConsent]. */
    fun fromResult(data: Intent?): GoogleAccess

    /** YouTube отклонил токен: следующий [authorize] должен выдать новый. */
    suspend fun forget(accessToken: String)
}

class PlayServicesGoogleAuthorizer @Inject constructor(@param:ApplicationContext private val context: Context) :
    GoogleAuthorizer {
    private val client by lazy { Identity.getAuthorizationClient(context) }

    override suspend fun authorize(chooseAccount: Boolean): GoogleAccess {
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(YOUTUBE_READONLY))
        if (chooseAccount) request.setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
        return try {
            client.authorize(request.build()).await().toAccess()
        } catch (e: ApiException) {
            e.toAccess()
        }
    }

    override fun fromResult(data: Intent?): GoogleAccess = try {
        client.getAuthorizationResultFromIntent(data).toAccess()
    } catch (e: ApiException) {
        e.toAccess()
    }

    @Suppress("SwallowedException") // Не вышло: повтор с тем же токеном вернёт 401, и приложение попросит войти.
    override suspend fun forget(accessToken: String) {
        try {
            client.clearToken(ClearTokenRequest.builder().setToken(accessToken).build()).await()
        } catch (e: ApiException) {
            return
        }
    }

    private fun AuthorizationResult.toAccess(): GoogleAccess {
        val consent = pendingIntent
        val token = accessToken
        return when {
            hasResolution() && consent != null -> GoogleAccess.NeedsConsent(consent)

            // На экране Google можно войти, но снять галочку доступа к YouTube.
            token == null || YOUTUBE_READONLY.scopeUri !in grantedScopes ->
                GoogleAccess.Failed(AppError.SIGN_IN_REQUIRED)

            else -> GoogleAccess.Granted(token)
        }
    }

    private fun ApiException.toAccess(): GoogleAccess = when (statusCode) {
        CommonStatusCodes.CANCELED -> GoogleAccess.Cancelled

        CommonStatusCodes.NETWORK_ERROR -> GoogleAccess.Failed(AppError.NO_INTERNET)

        CommonStatusCodes.TIMEOUT -> GoogleAccess.Failed(AppError.TIMEOUT)

        CommonStatusCodes.SIGN_IN_REQUIRED -> GoogleAccess.Failed(AppError.SIGN_IN_REQUIRED)

        // Пакета и подписи этой сборки нет среди клиентов OAuth в Google Cloud.
        CommonStatusCodes.DEVELOPER_ERROR -> GoogleAccess.Failed(AppError.APP_NOT_REGISTERED, message)

        // Нет или устарели сервисы Google Play, но бывают и другие причины: их покажет details.
        else -> GoogleAccess.Failed(AppError.SIGN_IN_UNAVAILABLE, message)
    }

    private companion object {
        val YOUTUBE_READONLY = Scope("https://www.googleapis.com/auth/youtube.readonly")
    }
}
