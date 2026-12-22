package com.example.qlibrary.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.util.SpineArtworkRenderer
import com.example.qlibrary.util.SpineColorExtractor
import com.example.qlibrary.util.SpineStyle

object ReadStackWidgetRenderer {

    fun renderHorizontalSpineBitmap(
        book: Book,
        widthPx: Int,
        heightPx: Int,
        widthRatio: Float = ReadStackWidgetLayout.spineWidthRatioForBook(book),
        isDarkMode: Boolean = false
    ): Bitmap {
        val safeWidth = widthPx.coerceAtLeast(48)
        val safeHeight = heightPx.coerceAtLeast(18)
        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val resolved = SpineColorExtractor.resolveColors(
            title = book.title,
            primaryHex = book.spinePrimaryColor,
            secondaryHex = book.spineSecondaryColor
        )
        val primaryColor = SpineColorExtractor.parseColorSafe(resolved.primaryHex, 0xFF3E2723.toInt())
        val secondaryColor = SpineColorExtractor.parseColorSafe(resolved.secondaryHex, 0xFFD7CCC8.toInt())

        val shadowPx = (safeHeight * 0.08f).coerceIn(1.5f, 3.5f)
        val spineHeight = (safeHeight - shadowPx).coerceAtLeast(14f)
        val clampedRatio = widthRatio.coerceIn(0.84f, 1.0f)
        val insetX = ((safeWidth * (1f - clampedRatio)) / 2f).coerceAtLeast(0f)
        val rect = RectF(insetX, 0f, safeWidth - insetX, spineHeight)
        val cornerRadius = (spineHeight * 0.17f).coerceIn(3f, 8f)

        // Subtle contact shadow underneath each stacked book
        canvas.drawRoundRect(
            RectF(rect.left + 1.5f, spineHeight - 1f, rect.right - 1.5f, safeHeight.toFloat()),
            cornerRadius,
            cornerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, spineHeight - 1f, 0f, safeHeight.toFloat(),
                    Color.argb(if (isDarkMode) 115 else 62, 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )

        SpineArtworkRenderer.drawHorizontalSpine(
            canvas = canvas,
            rect = rect,
            title = book.title,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            style = SpineStyle.fromName(book.spineStyle),
            cornerRadiusPx = cornerRadius
        )

        return bitmap
    }
}
