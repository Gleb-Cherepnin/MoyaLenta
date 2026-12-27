package app.moyalenta.core.ui

import androidx.annotation.StringRes
import app.moyalenta.R
import app.moyalenta.core.model.AppError

enum class ErrorAction { RETRY, SETTINGS }

data class ErrorText(@param:StringRes val title: Int, @param:StringRes val text: Int, val action: ErrorAction)

@Suppress("CyclomaticComplexMethod") // Плоская таблица, а не логика. when гарантирует, что ни одна ошибка не забыта.
fun AppError.toText(): ErrorText = when (this) {
    AppError.NO_INTERNET -> retry(R.string.error_no_internet, R.string.error_no_internet_text)

    AppError.TIMEOUT -> retry(R.string.error_timeout)

    AppError.SERVER -> retry(R.string.error_server)

    AppError.RATE_LIMITED -> retry(R.string.error_rate)

    AppError.QUOTA_EXCEEDED -> retry(R.string.error_quota, R.string.error_quota_text)

    AppError.INVALID_KEY -> settings(R.string.error_key, R.string.error_key_text)

    AppError.KEY_RESTRICTED -> settings(R.string.error_restricted, R.string.error_restricted_text)

    AppError.API_DISABLED -> retry(R.string.error_api_disabled, R.string.error_api_disabled_text)

    AppError.KEY_UNAVAILABLE -> settings(R.string.error_key_lost, R.string.error_key_lost_text)

    AppError.SIGN_IN_REQUIRED -> settings(R.string.error_sign_in, R.string.error_sign_in_text)

    AppError.SIGN_IN_UNAVAILABLE -> settings(
        R.string.error_sign_in_unavailable,
        R.string.error_sign_in_unavailable_text,
    )

    AppError.APP_NOT_REGISTERED -> settings(R.string.error_not_registered, R.string.error_not_registered_text)

    AppError.NO_CHANNEL -> settings(R.string.error_no_channel, R.string.error_no_channel_text)

    AppError.SUBSCRIPTIONS_PRIVATE -> retry(R.string.error_private, R.string.error_private_text)

    AppError.CHANNEL_NOT_FOUND -> settings(R.string.error_channel, R.string.error_channel_text)

    AppError.NOT_CONFIGURED -> settings(R.string.error_not_configured, R.string.error_not_configured_text)

    AppError.BAD_BACKUP -> retry(R.string.error_backup, R.string.error_backup_text)

    AppError.FILE_ACCESS -> retry(R.string.error_file, R.string.error_file_text)

    AppError.NOT_FOUND, AppError.UNEXPECTED -> retry(R.string.error_unexpected)
}

private fun retry(title: Int, text: Int = R.string.error_later_text) = ErrorText(title, text, ErrorAction.RETRY)

private fun settings(title: Int, text: Int) = ErrorText(title, text, ErrorAction.SETTINGS)
