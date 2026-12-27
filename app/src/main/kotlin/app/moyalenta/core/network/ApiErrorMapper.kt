package app.moyalenta.core.network

import app.moyalenta.core.model.AppError
import java.io.IOException
import java.io.InterruptedIOException
import javax.inject.Inject
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

class ApiErrorMapper @Inject constructor(private val json: Json) {
    fun map(e: Exception): AppError = when (e) {
        is HttpException -> fromHttp(e.code(), e.response()?.errorBody()?.string().orEmpty())
        is InterruptedIOException -> AppError.TIMEOUT
        is IOException -> AppError.NO_INTERNET
        else -> AppError.UNEXPECTED
    }

    fun fromHttp(code: Int, body: String): AppError {
        val reasons = parseReasons(body)
        return reasons.firstNotNullOfOrNull { REASONS[it] } ?: when (code) {
            HTTP_UNAUTHORIZED -> AppError.SIGN_IN_REQUIRED
            HTTP_NOT_FOUND -> AppError.NOT_FOUND
            HTTP_TOO_MANY -> AppError.RATE_LIMITED
            in HTTP_SERVER_ERRORS -> AppError.SERVER
            else -> AppError.UNEXPECTED
        }
    }

    @Suppress("SwallowedException") // Тело не JSON: остаётся судить по HTTP-коду.
    private fun parseReasons(body: String): List<String> = try {
        val error = json.decodeFromString<ErrorEnvelopeDto>(body).error
        // details точнее: в errors неверный ключ выглядит как общий badRequest.
        (error?.details.orEmpty() + error?.errors.orEmpty()).mapNotNull { it.reason }
    } catch (e: SerializationException) {
        emptyList()
    }

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY = 429
        val HTTP_SERVER_ERRORS = 500..599
        val REASONS = mapOf(
            "quotaExceeded" to AppError.QUOTA_EXCEEDED,
            "dailyLimitExceeded" to AppError.QUOTA_EXCEEDED,
            "rateLimitExceeded" to AppError.RATE_LIMITED,
            "userRateLimitExceeded" to AppError.RATE_LIMITED,
            "RATE_LIMIT_EXCEEDED" to AppError.RATE_LIMITED,
            "API_KEY_INVALID" to AppError.INVALID_KEY,
            "keyInvalid" to AppError.INVALID_KEY,
            "keyExpired" to AppError.INVALID_KEY,
            "SERVICE_DISABLED" to AppError.API_DISABLED,
            "accessNotConfigured" to AppError.API_DISABLED,
            "API_KEY_SERVICE_BLOCKED" to AppError.KEY_RESTRICTED,
            "API_KEY_ANDROID_APP_BLOCKED" to AppError.KEY_RESTRICTED,
            "API_KEY_IP_ADDRESS_BLOCKED" to AppError.KEY_RESTRICTED,
            "API_KEY_HTTP_REFERRER_BLOCKED" to AppError.KEY_RESTRICTED,
            "ipRefererBlocked" to AppError.KEY_RESTRICTED,
            "subscriptionForbidden" to AppError.SUBSCRIPTIONS_PRIVATE,
            "ACCESS_TOKEN_SCOPE_INSUFFICIENT" to AppError.SIGN_IN_REQUIRED,
            "insufficientPermissions" to AppError.SIGN_IN_REQUIRED,
            "youtubeSignupRequired" to AppError.NO_CHANNEL,
            "subscriberNotFound" to AppError.CHANNEL_NOT_FOUND,
            "channelNotFound" to AppError.CHANNEL_NOT_FOUND,
        )
    }
}
