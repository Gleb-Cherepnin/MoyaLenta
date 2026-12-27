package app.moyalenta.core.network

/**
 * Чем подписан запрос к YouTube. Секрет уходит заголовком, а не в URL: так он не попадает в тексты исключений
 * и логи прокси. Обычные классы вместо data, чтобы секрет не утёк и через toString.
 */
sealed interface ApiAuth {
    val headers: Map<String, String>

    /** Личный ключ пользователя: у него своя квота, но подписки должны быть открыты. */
    class Key(val value: String) : ApiAuth {
        override val headers get() = mapOf("X-Goog-Api-Key" to value)
    }

    /** Вход через Google: подписки читаются от имени владельца, даже закрытые. */
    class Google(val accessToken: String) : ApiAuth {
        override val headers get() = mapOf("Authorization" to "Bearer $accessToken")
    }
}
