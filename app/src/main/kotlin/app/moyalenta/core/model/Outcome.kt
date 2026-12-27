package app.moyalenta.core.model

enum class AppError {
    NO_INTERNET,
    TIMEOUT,
    SERVER,
    RATE_LIMITED,
    QUOTA_EXCEEDED,
    INVALID_KEY,
    KEY_RESTRICTED,
    API_DISABLED,
    KEY_UNAVAILABLE,
    SIGN_IN_REQUIRED,
    SIGN_IN_UNAVAILABLE,
    APP_NOT_REGISTERED,
    NO_CHANNEL,
    SUBSCRIPTIONS_PRIVATE,
    CHANNEL_NOT_FOUND,
    NOT_FOUND,
    NOT_CONFIGURED,
    BAD_BACKUP,
    FILE_ACCESS,
    UNEXPECTED,
    ;

    /** Повторять имеет смысл только то, что проходит само. */
    val isTransient: Boolean get() = this == TIMEOUT || this == SERVER || this == RATE_LIMITED

    /** Касается всех запросов сразу, а не одного канала. */
    val isGlobal: Boolean
        get() = when (this) {
            NO_INTERNET, QUOTA_EXCEEDED, INVALID_KEY, KEY_RESTRICTED, API_DISABLED, KEY_UNAVAILABLE,
            SIGN_IN_REQUIRED, SIGN_IN_UNAVAILABLE, APP_NOT_REGISTERED,
            -> true

            else -> false
        }
}

sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>

    data class Failure(val error: AppError) : Outcome<Nothing>
}

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

inline fun <T, R> Outcome<T>.flatMap(transform: (T) -> Outcome<R>): Outcome<R> = when (this) {
    is Outcome.Success -> transform(value)
    is Outcome.Failure -> this
}

fun <T> Outcome<T>.errorOrNull(): AppError? = (this as? Outcome.Failure)?.error
