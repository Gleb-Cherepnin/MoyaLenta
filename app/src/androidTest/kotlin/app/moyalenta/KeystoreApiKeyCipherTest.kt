package app.moyalenta

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moyalenta.core.security.KeystoreApiKeyCipher
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** AndroidKeyStore существует только на устройстве, поэтому проверяем там. */
@RunWith(AndroidJUnit4::class)
class KeystoreApiKeyCipherTest {
    private val cipher = KeystoreApiKeyCipher()
    private val key = "AIzaNotARealKeyJustForThisTest"

    @Test
    fun encryptsAndDecrypts() {
        val encrypted = cipher.encrypt(key)
        assertEquals(key, KeystoreApiKeyCipher().decrypt(encrypted))
        assertFalse(String(Base64.getDecoder().decode(encrypted), Charsets.ISO_8859_1).contains(key))
        assertNotEquals("вектор инициализации каждый раз новый", encrypted, cipher.encrypt(key))
    }

    @Test
    fun rejectsDamagedData() {
        val bytes = Base64.getDecoder().decode(cipher.encrypt(key))
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
        assertNull(cipher.decrypt(Base64.getEncoder().encodeToString(bytes)))
        assertNull(cipher.decrypt("не base64"))
        assertNull(cipher.decrypt(""))
    }
}
