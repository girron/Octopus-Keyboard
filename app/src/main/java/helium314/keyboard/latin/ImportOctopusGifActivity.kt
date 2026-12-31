package helium314.keyboard.latin

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import java.io.File

/** Only the files explicitly picked by the user are copied. No media library permission. */
class ImportOctopusGifActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "image/gif"
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            try { startActivityForResult(picker, 1) } catch (_: android.content.ActivityNotFoundException) {
                finish()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) { finish(); return }
        val uris = buildList {
            data.data?.let { add(it) }
            data.clipData?.let { clips ->
                for (i in 0 until minOf(clips.itemCount, 12)) clips.getItemAt(i).uri?.let { add(it) }
            }
        }.distinct().take(12)
        Thread {
            val folder = File(filesDir, "saved-gifs")
            folder.mkdirs()
            val count = uris.count { uri ->
                runCatching {
                    require(uri.scheme == "content" && uri.authority?.startsWith(packageName) == false)
                    val bytes = requireNotNull(contentResolver.openInputStream(uri)).use {
                        it.takeGifBytes()
                    }
                    require(KlipySource("").validGif(bytes))
                    val id = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
                        .joinToString("") { "%02x".format(it) }
                    val file = File(folder, "$id.gif")
                    if (!file.exists()) {
                        require(folder.listFiles().orEmpty().size < 60)
                        file.writeBytes(bytes)
                    }
                }.isSuccess
            }
            runOnUiThread {
                Toast.makeText(this, "Saved $count of ${uris.size} GIFs. Reopen the GIF panel.", Toast.LENGTH_LONG).show()
                finish()
            }
        }.start()
    }

    private fun java.io.InputStream.takeGifBytes(): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            require(output.size() + n <= 8_000_000)
            output.write(buffer, 0, n)
        }
        return output.toByteArray()
    }
}
