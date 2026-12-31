package helium314.keyboard.latin

import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

class OctopusGifProvider : FileProvider()

internal data class GifItem(val title: String, val preview: String, val full: String)
internal data class GifPage(val items: List<GifItem>, val more: Boolean)
internal interface GifSource {
    fun search(query: String, page: Int): GifPage
    fun download(url: String, preview: Boolean): ByteArray
}

internal class KlipySource(private val key: String) : GifSource {
    override fun search(query: String, page: Int): GifPage {
        require(key.isNotEmpty() && page > 0)
        val path = if (query.isBlank()) "trending" else "search"
        val args = "page=$page&per_page=12&content_filter=high&format_filter=gif" +
            if (query.isBlank()) "" else "&q=" + URLEncoder.encode(query.trim(), "UTF-8")
        val bytes = read("https://api.klipy.com/api/v1/$key/gifs/$path?$args", 512 * 1024)
        return parse(JSONObject(String(bytes, Charsets.UTF_8)).getJSONObject("data"))
    }

    internal fun parse(data: JSONObject): GifPage {
        val rows = data.getJSONArray("data")
        val items = buildList {
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val files = row.optJSONObject("file") ?: continue
                fun gif(size: String) = files.optJSONObject(size)?.optJSONObject("gif")
                    ?.optString("url")?.takeIf { it.startsWith("https://") }
                val full = gif("md") ?: gif("hd") ?: gif("sm") ?: continue
                add(GifItem(row.optString("title").ifBlank { "GIF" }, gif("xs") ?: gif("sm") ?: full, full))
            }
        }
        return GifPage(items, data.optBoolean("has_next", rows.length() == 12))
    }

    override fun download(url: String, preview: Boolean): ByteArray {
        val bytes = read(url, if (preview) 2_000_000 else 8_000_000)
        require(validGif(bytes))
        return bytes
    }

    internal fun validGif(bytes: ByteArray): Boolean {
        if (bytes.size < 13 || String(bytes, 0, 6, Charsets.US_ASCII) !in listOf("GIF87a", "GIF89a")) return false
        fun size(i: Int) = (bytes[i].toInt() and 255) + 256 * (bytes[i + 1].toInt() and 255)
        return size(6) in 1..2048 && size(8) in 1..2048
    }

    private fun read(address: String, limit: Int): ByteArray {
        val url = URL(address)
        require(url.protocol == "https" && url.host.endsWith(".klipy.com") && url.port in listOf(-1, 443))
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5000
            connection.readTimeout = 8000
            connection.useCaches = false
            check(connection.responseCode == 200 && connection.contentLength <= limit)
            return connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    check(!Thread.currentThread().isInterrupted)
                    val n = input.read(buffer)
                    if (n == -1) break
                    check(output.size() + n <= limit)
                    output.write(buffer, 0, n)
                }
                output.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }
}
