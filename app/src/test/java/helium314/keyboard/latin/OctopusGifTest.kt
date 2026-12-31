package helium314.keyboard.latin

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = android.app.Application::class)
class OctopusGifTest {
    private val source = KlipySource("test")
    @Test fun skipsMissingMediaAndSeparatesPreview() {
        val data = JSONObject("""{"data":[{},{"file":{"sm":{"gif":{"url":"https://a/s"}},"md":{"gif":{"url":"https://a/m"}}}}],"has_next":true}""")
        val page = source.parse(data)
        assertEquals(GifItem("GIF", "https://a/s", "https://a/m"), page.items.single())
        assertTrue(page.more)
        assertFalse(source.parse(JSONObject("""{"data":[]}""")).more)
    }
    @Test fun rejectsNonGifAndOversizedCanvas() {
        assertFalse(source.validGif(ByteArray(100)))
        val bytes = "GIF89a".toByteArray() + byteArrayOf(1,0,1,0,0,0,0)
        assertTrue(source.validGif(bytes))
        bytes[7] = 9
        assertFalse(source.validGif(bytes))
    }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsThirdPartyMedia() { source.download("https://klipy.com.example.org/a.gif", false) }
}
