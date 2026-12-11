package com.katami.app.data.transfer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.katami.app.R
import com.katami.app.data.local.entity.Ownership
import com.katami.app.data.photo.decodePhoto
import java.io.File
import java.io.OutputStream

internal fun writeArchivePdf(
    context: Context,
    output: OutputStream,
    data: ArchiveData,
    findPhoto: (String) -> File?
) {
    val document = PdfDocument()
    val layout = CatalogPdf(context, document)
    try {
        val people = data.people.associateBy { it.id }
        val owners = data.ownerships.groupBy { it.nodeId }
        layout.text(context.getString(R.string.pdf_title), 24, bold = true)
        if (data.nodes.isEmpty()) layout.text(context.getString(R.string.catalog_empty_title), 12)
        for (item in data.nodes) {
            layout.reserve(84)
            layout.gap(16)
            layout.text(item.title, 18, bold = true)
            item.year?.let { layout.text(context.getString(R.string.detail_year, it), 11) }
            item.origin.takeIf(String::isNotBlank)?.let { layout.text(it, 11) }
            item.photoUri?.let(findPhoto)?.let { decodePhoto(it, 512) }?.let { photo ->
                try {
                    layout.photo(photo)
                } finally {
                    photo.recycle()
                }
            }
            layout.text(context.getString(R.string.owner_title), 12, bold = true)
            val history = owners[item.id].orEmpty().sortedBy(Ownership::fromYear)
            if (history.isEmpty()) layout.text(context.getString(R.string.owner_empty), 11)
            for (record in history) {
                val name = people.getValue(record.personId).name
                val period = if (record.toYear == null) {
                    context.getString(R.string.owner_current, record.fromYear)
                } else {
                    context.getString(R.string.owner_period, record.fromYear, record.toYear)
                }
                layout.text(context.getString(R.string.pdf_owner, period, name), 11)
                record.note?.takeIf(String::isNotBlank)?.let { layout.text(it, 10) }
            }
        }
        layout.finish()
        document.writeTo(output)
    } finally {
        layout.finish()
        document.close()
    }
}

private class CatalogPdf(private val context: Context, private val document: PdfDocument) {
    private val width = 595
    private val height = 842
    private val margin = 44
    private val bottom = height - margin
    private val contentWidth = width - 2 * margin
    private var pageNumber = 0
    private var page = newPage()
    private var pageOpen = true
    private var y = margin

    fun reserve(points: Int) {
        if (y + points > bottom) {
            finish()
            page = newPage()
            pageOpen = true
            y = margin
        }
    }

    fun gap(points: Int) {
        reserve(points)
        y += points
    }

    fun text(value: String, points: Int, bold: Boolean = false) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = points.toFloat()
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val block = StaticLayout.Builder.obtain(value, 0, value.length, paint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
        var line = 0
        while (line < block.lineCount) {
            val top = block.getLineTop(line)
            reserve(block.getLineBottom(line) - top)
            var end = line + 1
            while (end < block.lineCount && y + block.getLineBottom(end) - top <= bottom) end++
            val slice = block.getLineBottom(end - 1) - top
            page.canvas.renderAt(margin, y, slice, top) { block.draw(this) }
            y += slice
            line = end
        }
        if (y + 5 <= bottom) y += 5
    }

    fun photo(bitmap: Bitmap) {
        val scale = minOf(240f / bitmap.width, 160f / bitmap.height, 1f)
        val photoWidth = bitmap.width * scale
        val photoHeight = bitmap.height * scale
        val photoBottom = kotlin.math.ceil(photoHeight).toInt() + 8
        reserve(photoBottom)
        val rect = RectF(margin.toFloat(), y.toFloat(), margin + photoWidth, y + photoHeight)
        page.canvas.drawBitmap(bitmap, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
        y += photoBottom
    }

    fun finish() {
        if (!pageOpen) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f }
        page.canvas.drawText(
            context.getString(R.string.pdf_page, pageNumber),
            margin.toFloat(), (height - 20).toFloat(), paint
        )
        document.finishPage(page)
        pageOpen = false
    }

    private fun newPage(): PdfDocument.Page {
        pageNumber++
        return document.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
    }

    private inline fun Canvas.renderAt(x: Int, y: Int, height: Int, offset: Int, render: Canvas.() -> Unit) {
        val saved = save()
        clipRect(x, y, x + contentWidth, y + height)
        translate(x.toFloat(), (y - offset).toFloat())
        render()
        restoreToCount(saved)
    }
}
