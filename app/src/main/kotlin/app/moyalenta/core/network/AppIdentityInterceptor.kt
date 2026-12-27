package app.moyalenta.core.network

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.Response

/** Называет приложение Google, чтобы ключ можно было привязать к пакету и подписи в Google Cloud. */
class AppIdentityInterceptor @Inject constructor(@param:ApplicationContext private val context: Context) : Interceptor {
    private val certificate: String? by lazy { signature()?.let(::sha1) }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder().header("X-Android-Package", context.packageName)
        certificate?.let { request.header("X-Android-Cert", it) }
        return chain.proceed(request.build())
    }

    @SuppressLint("PackageManagerGetSignatures") // Читаем только собственную подпись, ничего ею не проверяем.
    @Suppress("DEPRECATION")
    private fun signature(): Signature? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners?.firstOrNull()
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()
        }
    }

    private fun sha1(signature: Signature): String =
        MessageDigest.getInstance("SHA-1").digest(signature.toByteArray()).joinToString("") { "%02X".format(it) }
}
