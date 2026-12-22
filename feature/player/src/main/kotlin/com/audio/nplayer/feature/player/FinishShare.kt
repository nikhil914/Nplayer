package com.audio.nplayer.feature.player

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.audio.nplayer.core.designsystem.component.MAX_STARS
import com.audio.nplayer.core.designsystem.component.loadCoverBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/** Own class so its manifest entry can't clash with another library's FileProvider. */
class ShareFileProvider : FileProvider()

/** What goes on the picture. The private note is left out on purpose. */
internal data class FinishCard(
    val title: String,
    val author: String?,
    val coverUri: String?,
    val rating: Int?,
    /** "Finished 22 Dec 2026", "11h 20m over 9 days"; empty lines are skipped. */
    val lines: List<String>,
    val appName: String,
    val background: Int,
)

/** Draws the "finished" picture on the phone and hands it to the share sheet. */
internal object FinishShare {
    private const val WIDTH = 1080
    private const val HEIGHT = 1350
    private const val COVER = 620
    private const val MARGIN = 90

    suspend fun share(context: Context, card: FinishCard, chooserTitle: String) {
        val uri = withContext(Dispatchers.IO) { save(context, render(context, card)) }
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(card.title, uri) // carries the read permission and the preview
        context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** One file, replaced each time. */
    private fun save(context: Context, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "finished.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    }

    internal suspend fun render(context: Context, card: FinishCard): Bitmap {
        val cover = card.coverUri?.let { runCatching { loadCoverBitmap(context, it, COVER) }.getOrNull() }
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(card.background)
        var y = MARGIN.toFloat()
        if (cover != null) {
            drawCover(canvas, cover, y)
            y += COVER + 60
        } else {
            y += COVER / 3f // no art: the title moves up towards the middle
        }
        y += drawText(canvas, card.title, y, size = 60f, bold = true, maxLines = 2) + 12
        card.author?.takeIf { it.isNotBlank() }?.let { y += drawText(canvas, it, y, size = 40f, alpha = 200, maxLines = 1) + 20 }
        card.rating?.let {
            drawStars(canvas, it, y + 34)
            y += 90
        }
        card.lines.filter { it.isNotBlank() }.forEach { y += drawText(canvas, it, y, size = 38f, alpha = 200, maxLines = 1) + 8 }
        drawText(canvas, card.appName, HEIGHT - MARGIN - 20f, size = 34f, alpha = 150, maxLines = 1)
        return bitmap
    }

    /** Centre-cropped to a rounded square. */
    private fun drawCover(canvas: Canvas, cover: Bitmap, top: Float) {
        val side = minOf(cover.width, cover.height)
        val from = Rect((cover.width - side) / 2, (cover.height - side) / 2, (cover.width + side) / 2, (cover.height + side) / 2)
        val left = (WIDTH - COVER) / 2f
        val to = RectF(left, top, left + COVER, top + COVER)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(to, 36f, 36f, Path.Direction.CW) })
        canvas.drawBitmap(cover, from, to, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    /** Centred text; returns its height. */
    private fun drawText(canvas: Canvas, text: String, top: Float, size: Float, bold: Boolean = false, alpha: Int = 255, maxLines: Int): Int {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.alpha = alpha
            textSize = size
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, WIDTH - 2 * MARGIN)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(MARGIN.toFloat(), top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }

    private fun drawStars(canvas: Canvas, rating: Int, centerY: Float) {
        val gap = 76f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until MAX_STARS) {
            paint.color = if (i < rating) Color.WHITE else Color.argb(70, 255, 255, 255)
            canvas.drawPath(star(WIDTH / 2f + (i - (MAX_STARS - 1) / 2f) * gap, centerY, 30f), paint)
        }
    }

    private fun star(cx: Float, cy: Float, radius: Float): Path = Path().apply {
        for (point in 0 until 10) {
            val r = if (point % 2 == 0) radius else radius * 0.42f
            val angle = Math.PI * point / 5 - Math.PI / 2
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (point == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}
