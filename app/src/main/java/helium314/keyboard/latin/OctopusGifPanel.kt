package helium314.keyboard.latin

import android.content.ClipDescription
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Executors

/** Owns only a temporary overlay. The IME never changes the active text field for search. */
class OctopusGifPanel(
    private val ime: LatinIME,
    private val root: InputView,
    private val close: Runnable
) {
    companion object { const val PANEL_TAG = "octopus.panel.gif" }
    private val context = root.context
    private val editor = ime.currentInputEditorInfo
    private val connection = ime.currentInputConnection
    private val ui = Handler(Looper.getMainLooper())
    private val source: GifSource = KlipySource(BuildConfig.KLIPY_CLIENT_KEY)
    private val panel = column()
    private val footer = TextView(context)
    private val body = FrameLayout(context)
    private val field = label("Search GIFs", 0xFF393941.toInt()) {
        if (!local) edit() else if (!sending) {
            val intent = android.content.Intent(ime, ImportOctopusGifActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            close.run()
            ime.startActivity(intent)
        }
    }
    private var local = BuildConfig.KLIPY_CLIENT_KEY.isBlank()
    private var query = ""
    private var generation = 0
    private var pool = Executors.newFixedThreadPool(3)
    private var closed = false
    private var sending = false
    private val previews = mutableListOf<ImageView>()

    private fun dp(n: Int) = (n * context.resources.displayMetrics.density).toInt()
    private fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(context).apply { gravity = Gravity.CENTER }
    private fun label(title: String, color: Int = 0xFF484851.toInt(), action: () -> Unit) =
        TextView(context).apply {
            text = title
            gravity = Gravity.CENTER
            textSize = 15f
            setTextColor(Color.WHITE)
            background = GradientDrawable().also {
                it.cornerRadius = dp(9).toFloat()
                it.setColor(color)
            }
            setPadding(dp(3), 0, dp(3), 0)
            setOnClickListener { action() }
        }

    private fun LinearLayout.key(view: View, share: Float = 1f) {
        addView(view, LinearLayout.LayoutParams(0, -1, share).apply {
            setMargins(dp(2), dp(2), dp(2), dp(2))
        })
    }

    fun open(strip: View, keyboard: View) {
        val area = android.graphics.Rect(0, 0, keyboard.width, keyboard.height)
        root.offsetDescendantRectToMyCoords(keyboard, area)
        val top = android.graphics.Rect(0, 0, strip.width, strip.height)
        root.offsetDescendantRectToMyCoords(strip, top)
        area.union(top)
        panel.tag = PANEL_TAG
        panel.isClickable = true
        panel.setBackgroundColor(0xFF202026.toInt())
        panel.setPadding(dp(4), dp(3), dp(4), dp(4))
        root.addView(panel, FrameLayout.LayoutParams(area.width(), area.height(),
            Gravity.TOP or Gravity.LEFT).apply { leftMargin = area.left; topMargin = area.top })
        val header = row()
        header.key(label("ABC") { close.run() }.apply { contentDescription = "Back to keyboard" })
        header.key(field, 4f)
        if (BuildConfig.KLIPY_CLIENT_KEY.isNotBlank()) {
            header.key(label("Saved") {
                if (!sending) {
                    local = !local
                    (header.getChildAt(2) as TextView).text = if (local) "Online" else "Saved"
                    query = ""
                    load(1)
                }
            })
        }
        panel.addView(header, -1, dp(44))
        panel.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        panel.addView(footer.apply {
            text = if (local) "Long press a saved GIF to remove it" else "Powered by KLIPY"
            gravity = Gravity.CENTER
            textSize = 11f
            setTextColor(0xFFCACAD4.toInt())
        }, -1, dp(18))
        field.isSingleLine = true
        field.ellipsize = android.text.TextUtils.TruncateAt.START
        val accepts = editor != null && connection != null &&
            EditorInfoCompat.getContentMimeTypes(editor).any { ClipDescription.compareMimeTypes("image/gif", it) }
        when {
            !accepts -> message("This app doesn’t accept GIFs here. Tap ABC to return.")
            else -> load(1)
        }
        if (!accepts) {
            field.isEnabled = false
            header.getChildAt(2)?.isEnabled = false
        }
    }

    private fun message(text: String, action: (() -> Unit)? = null) {
        body.removeAllViews()
        body.addView(label(text, Color.TRANSPARENT) { action?.invoke() }.apply {
            isClickable = action != null
        })
    }

    private fun showQuery() { field.text = query.ifEmpty { "Search GIFs" } }

    private fun reset() {
        generation++
        pool.shutdownNow()
        previews.forEach { (it.drawable as? Animatable)?.stop(); it.setImageDrawable(null) }
        previews.clear()
        body.removeAllViews()
    }

    fun dispose() {
        closed = true
        reset()
        ui.removeCallbacksAndMessages(null)
        root.removeView(panel)
    }

    private fun edit(numbers: Boolean = false) {
        if (sending) return
        reset()
        val keys = column()
        body.addView(keys)
        fun addRow(line: LinearLayout) = keys.addView(line, LinearLayout.LayoutParams(-1, 0, 1f))
        val rows = if (numbers) listOf("1234567890", "-/:;()&@", ".,?!'#")
            else listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        for ((index, chars) in rows.withIndex()) {
            val line = row()
            if (index == 1) line.setPadding(dp(12), 0, dp(12), 0)
            for (letter in chars) line.key(label(letter.toString()) {
                if (query.length < 64) query += letter
                showQuery()
            })
            if (index == 2) line.key(label("⌫") {
                query = query.dropLast(1)
                showQuery()
            }.apply { contentDescription = "Delete search character" }, 1.5f)
            addRow(line)
        }
        addRow(row().apply {
            key(label(if (numbers) "abc" else "123") { edit(!numbers) })
            key(label("space") { if (query.length < 64) query += " "; showQuery() }, 2.6f)
            key(label("Search", 0xFF2364CC.toInt()) {
                query = query.trim()
                showQuery()
                load(1)
            }, 1.6f)
        })
    }

    private fun <T> work(task: () -> T, fail: () -> Unit, done: (T) -> Unit) {
        val ticket = generation
        pool.execute {
            val result = runCatching(task)
            ui.post {
                if (!closed && ticket == generation) result.fold(done) { fail() }
            }
        }
    }

    private fun load(page: Int) {
        if (sending) return
        reset()
        pool = Executors.newFixedThreadPool(3)
        footer.text = if (local) "Long press a saved GIF to remove it" else "Powered by KLIPY"
        val term = query
        if (local) {
            field.text = "+ Add GIFs from phone"
            work({
                val files = File(context.filesDir, "saved-gifs").listFiles().orEmpty()
                    .filter { it.extension == "gif" }.sortedByDescending { it.lastModified() }
                val start = (page - 1) * 12
                GifPage(files.drop(start).take(12).map { GifItem("saved GIF", it.path, it.path) },
                    files.size > start + 12)
            }, { message("Couldn’t load saved GIFs.") }) { result ->
                if (result.items.isEmpty() && page > 1) load(page - 1)
                else if (result.items.isEmpty()) message("Tap + Add GIFs from phone to choose GIF files (up to 8 MB each).")
                else render(result, page)
            }
            return
        }
        showQuery()
        message("Loading GIFs…")
        work({ source.search(term, page) }, {
            message("Couldn’t load GIFs. Tap to retry.") { load(page) }
        }) { result ->
            if (result.items.isEmpty()) {
                message("No GIFs found. Tap to search again.") { edit() }
            } else render(result, page)
        }
    }

    private fun render(result: GifPage, page: Int) {
        body.removeAllViews()
        val list = column()
        body.addView(ScrollView(context).apply { addView(list) })
        if (!local && page == 1) {
            val topics = row()
            for (topic in listOf("Trending", "LOL", "Yes", "No", "Love")) {
                topics.key(label(topic) {
                    if (!sending) {
                        query = if (topic == "Trending") "" else topic
                        showQuery()
                        load(1)
                    }
                }, if (topic == "Trending") 1.6f else 1f)
            }
            list.addView(topics, -1, dp(38))
        }
        val columns = if (panel.width > dp(500)) 4 else 3
        for (group in result.items.chunked(columns)) {
            val line = row()
            list.addView(line, -1, dp(92))
            group.forEach { item ->
                val tile = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(0xFF383840.toInt())
                    contentDescription = "Insert " + item.title
                }
                if (local) tile.setOnLongClickListener {
                    if (!sending) {
                        reset()
                        val options = row()
                        options.key(label("Cancel") { load(page) })
                        options.key(label("Remove saved copy") { File(item.full).delete(); load(page) })
                        body.addView(options)
                    }
                    true
                }
                previews.add(tile)
                line.key(tile)
                work({
                    val bytes = if (item.preview.startsWith("/")) File(item.preview).readBytes() else source.download(item.preview, true)
                    if (Build.VERSION.SDK_INT >= 28) {
                        ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                            decoder.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 240))
                        }
                    } else BitmapDrawable(context.resources, BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
                }, {
                    tile.setImageResource(android.R.drawable.ic_menu_revert)
                    tile.contentDescription = "Retry GIF previews"
                    tile.setOnClickListener { load(page) }
                }) { drawable ->
                    tile.setImageDrawable(drawable)
                    (drawable as? Animatable)?.start()
                    tile.setOnClickListener { send(item, page) }
                }
            }
            repeat(columns - group.size) { line.key(Space(context)) }
        }
        val nav = row()
        if (page > 1) nav.key(label("Previous") { load(page - 1) })
        if (result.more) nav.key(label("More GIFs") { load(page + 1) })
        if (nav.childCount > 0) list.addView(nav, -1, dp(46))
    }

    private fun send(item: GifItem, page: Int) {
        if (sending) return
        sending = true
        reset()
        pool = Executors.newSingleThreadExecutor()
        message("Preparing GIF…")
        fun failed() {
            sending = false
            message("Couldn’t insert GIF. Tap to return to results.") { load(page) }
        }
        work({
            val data = if (item.full.startsWith("/")) File(item.full).readBytes() else source.download(item.full, false)
            val dir = File(context.cacheDir, "octopus-gifs")
            dir.mkdirs()
            dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 86400000L }
                ?.forEach { it.delete() }
            File.createTempFile("gif-", ".gif", dir).apply { writeBytes(data) }
        }, { failed() }) { file ->
            if (editor == null || connection == null || ime.currentInputConnection !== connection ||
                ime.currentInputEditorInfo !== editor) {
                file.delete()
                close.run()
                return@work
            }
            val accepted = runCatching {
                val uri = FileProvider.getUriForFile(context, context.packageName + ".octopus.gifs", file)
                val content = InputContentInfoCompat(uri, ClipDescription("GIF", arrayOf("image/gif")), null)
                if (Build.VERSION.SDK_INT < 25) {
                    context.grantUriPermission(editor.packageName, uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                InputConnectionCompat.commitContent(connection, editor, content,
                    InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
            }.getOrDefault(false)
            if (accepted) close.run() else {
                file.delete()
                failed()
            }
        }
    }
}
