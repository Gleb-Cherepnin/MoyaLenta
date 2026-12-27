package app.moyalenta.testing

import android.content.Intent
import app.moyalenta.core.google.GoogleAccess
import app.moyalenta.core.google.GoogleAuthorizer

/** Поддельные сервисы Google: выдают [token], пока [next] не велит ответить иначе. */
class FakeGoogle : GoogleAuthorizer {
    var token = "ya29.first"
    var next: GoogleAccess? = null
    var consentResult: GoogleAccess = GoogleAccess.Cancelled
    val forgotten = mutableListOf<String>()
    val choices = mutableListOf<Boolean>()

    override suspend fun authorize(chooseAccount: Boolean): GoogleAccess {
        choices += chooseAccount
        return next ?: GoogleAccess.Granted(token)
    }

    override fun fromResult(data: Intent?): GoogleAccess = consentResult

    override suspend fun forget(accessToken: String) {
        forgotten += accessToken
        token = "ya29.renewed"
    }
}
