package app.moyalenta.core.network

/** То, как пользователь назвал свой канал: ID, @ник или ссылка на канал. */
sealed interface ChannelRef {
    data class Id(val value: String) : ChannelRef

    data class Handle(val value: String) : ChannelRef

    companion object {
        private val ID = Regex("UC[A-Za-z0-9_-]{22}")
        private val HANDLE = Regex("""[\p{L}\p{N}._·-]{1,30}""")
        private val URL_PREFIX = Regex("""^(https?://)?(www\.|m\.)?youtube\.com/""", RegexOption.IGNORE_CASE)

        fun parse(input: String): ChannelRef? {
            val path = input.trim()
                .replace(URL_PREFIX, "")
                .removePrefix("channel/")
                .substringBefore('?')
                .substringBefore('/')
            val handle = path.removePrefix("@")
            return when {
                ID.matches(path) -> Id(path)
                HANDLE.matches(handle) -> Handle("@$handle")
                else -> null
            }
        }
    }
}
