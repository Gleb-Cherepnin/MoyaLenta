package app.moyalenta.core

import app.moyalenta.core.network.ChannelRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelRefTest {
    private val id = "UC" + "a".repeat(22)

    @Test
    fun `понимает ID, ник и ссылки`() {
        val expected = mapOf(
            id to ChannelRef.Id(id),
            " $id " to ChannelRef.Id(id),
            "https://www.youtube.com/channel/$id" to ChannelRef.Id(id),
            "@Nick" to ChannelRef.Handle("@Nick"),
            "Nick" to ChannelRef.Handle("@Nick"),
            "https://youtube.com/@Nick/videos?x=1" to ChannelRef.Handle("@Nick"),
            "m.youtube.com/@Ник" to ChannelRef.Handle("@Ник"),
        )
        expected.forEach { (input, ref) -> assertEquals(input, ref, ChannelRef.parse(input)) }
    }

    @Test
    fun `отвергает мусор`() {
        listOf("", "@", "a b c", "https://example.com/@Nick").forEach { assertNull(it, ChannelRef.parse(it)) }
    }
}
