package com.example.qlibrary.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.util.SpineArtworkRenderer
import com.example.qlibrary.util.SpineColorExtractor
import com.example.qlibrary.util.SpineStyle
import kotlin.math.sin

/**
 * Dynamic Material You color tokens used when [ShelfWoodFinish.MATERIAL_YOU] is selected.
 */
data class DynamicShelfColors(
    val topBevel: Int,
    val frontTop: Int,
    val frontBottom: Int,
    val frameOuter: Int,
    val frameInner: Int,
    val alcoveTop: Int,
    val alcoveBottom: Int
)

object ShelfWidgetRenderer {

    private data class WoodPalette(
        val topBevel: Int,
        val frontTop: Int,
        val frontBottom: Int,
        val grainColor: Int,
        val highlightEdge: Int,
        val frameOuter: Int,
        val frameInner: Int,
        val alcoveLightTop: Int,
        val alcoveLightBottom: Int,
        val alcoveDarkTop: Int,
        val alcoveDarkBottom: Int,
        val isDynamicTonal: Boolean = false
    )

    private fun paletteFor(
        finish: ShelfWoodFinish,
        isDarkMode: Boolean,
        dynamicColors: DynamicShelfColors?
    ): WoodPalette = when (finish) {
        ShelfWoodFinish.MATERIAL_YOU -> {
            val resolved = dynamicColors ?: defaultDynamicColors(isDarkMode)
            WoodPalette(
                topBevel = resolved.topBevel,
                frontTop = resolved.frontTop,
                frontBottom = resolved.frontBottom,
                grainColor = Color.argb(if (isDarkMode) 26 else 22, 255, 255, 255),
                highlightEdge = Color.argb(if (isDarkMode) 68 else 120, 255, 255, 255),
                frameOuter = resolved.frameOuter,
                frameInner = resolved.frameInner,
                alcoveLightTop = resolved.alcoveTop,
                alcoveLightBottom = resolved.alcoveBottom,
                alcoveDarkTop = resolved.alcoveTop,
                alcoveDarkBottom = resolved.alcoveBottom,
                isDynamicTonal = true
            )
        }
        ShelfWoodFinish.OAK -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#8A623F") else Color.parseColor("#CE9F72"),
            frontTop = if (isDarkMode) Color.parseColor("#734F31") else Color.parseColor("#B68559"),
            frontBottom = if (isDarkMode) Color.parseColor("#4D331E") else Color.parseColor("#8A5E3B"),
            grainColor = Color.argb(if (isDarkMode) 48 else 38, 45, 24, 10),
            highlightEdge = Color.argb(if (isDarkMode) 56 else 92, 255, 236, 210),
            frameOuter = if (isDarkMode) Color.parseColor("#5C3D26") else Color.parseColor("#A3764D"),
            frameInner = if (isDarkMode) Color.parseColor("#3D2717") else Color.parseColor("#7D5635"),
            alcoveLightTop = Color.parseColor("#F4ECE1"),
            alcoveLightBottom = Color.parseColor("#E8DDD0"),
            alcoveDarkTop = Color.parseColor("#261E19"),
            alcoveDarkBottom = Color.parseColor("#1B1511")
        )
        ShelfWoodFinish.WALNUT -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#634432") else Color.parseColor("#7A5640"),
            frontTop = if (isDarkMode) Color.parseColor("#4F3425") else Color.parseColor("#61412F"),
            frontBottom = if (isDarkMode) Color.parseColor("#2E1D14") else Color.parseColor("#3E281C"),
            grainColor = Color.argb(56, 20, 10, 5),
            highlightEdge = Color.argb(60, 235, 205, 175),
            frameOuter = if (isDarkMode) Color.parseColor("#3E281C") else Color.parseColor("#543728"),
            frameInner = if (isDarkMode) Color.parseColor("#26170F") else Color.parseColor("#362217"),
            alcoveLightTop = Color.parseColor("#EFE6DC"),
            alcoveLightBottom = Color.parseColor("#DFD3C6"),
            alcoveDarkTop = Color.parseColor("#1E1714"),
            alcoveDarkBottom = Color.parseColor("#140F0D")
        )
        ShelfWoodFinish.BIRCH -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#B69C7B") else Color.parseColor("#EED9BC"),
            frontTop = if (isDarkMode) Color.parseColor("#9C8263") else Color.parseColor("#DEC39E"),
            frontBottom = if (isDarkMode) Color.parseColor("#786147") else Color.parseColor("#BFA17B"),
            grainColor = Color.argb(30, 110, 82, 48),
            highlightEdge = Color.argb(115, 255, 250, 240),
            frameOuter = if (isDarkMode) Color.parseColor("#8A7255") else Color.parseColor("#CEB08A"),
            frameInner = if (isDarkMode) Color.parseColor("#66523C") else Color.parseColor("#A88B66"),
            alcoveLightTop = Color.parseColor("#FAF6F0"),
            alcoveLightBottom = Color.parseColor("#F0E9DF"),
            alcoveDarkTop = Color.parseColor("#282420"),
            alcoveDarkBottom = Color.parseColor("#1E1B18")
        )
        ShelfWoodFinish.SLATE -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#5C6573") else Color.parseColor("#737D8C"),
            frontTop = if (isDarkMode) Color.parseColor("#474F5B") else Color.parseColor("#5B6472"),
            frontBottom = if (isDarkMode) Color.parseColor("#2D333C") else Color.parseColor("#3D444F"),
            grainColor = Color.argb(32, 15, 20, 28),
            highlightEdge = Color.argb(66, 225, 234, 246),
            frameOuter = if (isDarkMode) Color.parseColor("#3A414C") else Color.parseColor("#4F5764"),
            frameInner = if (isDarkMode) Color.parseColor("#242930") else Color.parseColor("#353C46"),
            alcoveLightTop = Color.parseColor("#EFF2F6"),
            alcoveLightBottom = Color.parseColor("#E2E7EE"),
            alcoveDarkTop = Color.parseColor("#1D2128"),
            alcoveDarkBottom = Color.parseColor("#15181E")
        )
    }

    private fun defaultDynamicColors(isDarkMode: Boolean): DynamicShelfColors = if (isDarkMode) {
        DynamicShelfColors(
            topBevel = Color.parseColor("#795D4F"),
            frontTop = Color.parseColor("#5E463A"),
            frontBottom = Color.parseColor("#423027"),
            frameOuter = Color.parseColor("#6F3B22"),
            frameInner = Color.parseColor("#4A2513"),
            alcoveTop = Color.parseColor("#221915"),
            alcoveBottom = Color.parseColor("#17110E")
        )
    } else {
        DynamicShelfColors(
            topBevel = Color.parseColor("#DFC1B2"),
            frontTop = Color.parseColor("#C7A08D"),
            frontBottom = Color.parseColor("#99725F"),
            frameOuter = Color.parseColor("#C28B70"),
            frameInner = Color.parseColor("#8B5A42"),
            alcoveTop = Color.parseColor("#FFF8F5"),
            alcoveBottom = Color.parseColor("#F3E7E0")
        )
    }

    /**
     * Renders the bookcase cabinet alcove backdrop (outer frame + recessed interior wall).
     */
    fun renderBookcaseBackdrop(
        widthPx: Int,
        heightPx: Int,
        woodFinish: ShelfWoodFinish,
        isDarkMode: Boolean,
        dynamicColors: DynamicShelfColors? = null
    ): Bitmap {
        val w = widthPx.coerceAtLeast(180)
        val h = heightPx.coerceAtLeast(100)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val palette = paletteFor(woodFinish, isDarkMode, dynamicColors)
        val outerRadius = (minOf(w, h) * 0.09f).coerceIn(16f, 38f)
        val frameThickness = (w * 0.018f).coerceIn(6f, 14f)
        val outerRect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val innerRect = RectF(
            frameThickness,
            frameThickness,
            w - frameThickness,
            h - frameThickness
        )
        val innerRadius = (outerRadius - frameThickness * 0.55f).coerceAtLeast(10f)

        // Outer bookcase frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                palette.frameOuter,
                palette.frameInner,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outerRect, outerRadius, outerRadius, framePaint)

        // Recessed interior back wall
        val alcoveTop = if (isDarkMode) palette.alcoveDarkTop else palette.alcoveLightTop
        val alcoveBottom = if (isDarkMode) palette.alcoveDarkBottom else palette.alcoveLightBottom
        val alcovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, innerRect.top, 0f, innerRect.bottom,
                alcoveTop,
                alcoveBottom,
                Shader.TileMode.CLAMP
            )
        }
        val innerClip = Path().apply {
            addRoundRect(innerRect, innerRadius, innerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(innerClip)
        canvas.drawRect(innerRect, alcovePaint)

        // Soft interior ambient depth shadows along the cabinet walls
        val sideShadowW = (w * 0.045f).coerceIn(10f, 32f)
        val topShadowH = (h * 0.07f).coerceIn(10f, 30f)
        val maxShadowAlpha = when {
            palette.isDynamicTonal && !isDarkMode -> 24
            palette.isDynamicTonal && isDarkMode -> 72
            isDarkMode -> 95
            else -> 38
        }

        canvas.drawRect(
            innerRect.left,
            innerRect.top,
            innerRect.left + sideShadowW,
            innerRect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    innerRect.left, 0f, innerRect.left + sideShadowW, 0f,
                    Color.argb(maxShadowAlpha, 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawRect(
            innerRect.right - sideShadowW,
            innerRect.top,
            innerRect.right,
            innerRect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    innerRect.right - sideShadowW, 0f, innerRect.right, 0f,
                    Color.TRANSPARENT,
                    Color.argb(maxShadowAlpha, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawRect(
            innerRect.left,
            innerRect.top,
            innerRect.right,
            innerRect.top + topShadowH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, innerRect.top, 0f, innerRect.top + topShadowH,
                    Color.argb((maxShadowAlpha * 0.85f).toInt(), 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()

        // Subtle outer specular rim on the frame
        canvas.drawRoundRect(
            RectF(1f, 1f, w - 1f, h - 1f),
            outerRadius,
            outerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.highlightEdge
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
        )

        return bitmap
    }

    /**
     * Renders a realistic 3D shelf plank with top bevel, wood grain (or Material You satin sheen),
     * and drop shadow. Positioned directly underneath a row of book spines so every book rests flush.
     */
    fun renderShelfPlank(
        widthPx: Int,
        heightPx: Int,
        woodFinish: ShelfWoodFinish,
        isDarkMode: Boolean,
        rowIndex: Int = 0,
        dynamicColors: DynamicShelfColors? = null
    ): Bitmap {
        val w = widthPx.coerceAtLeast(140)
        val h = heightPx.coerceAtLeast(14)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val palette = paletteFor(woodFinish, isDarkMode, dynamicColors)
        val shadowH = (h * 0.28f).coerceIn(3f, 12f)
        val plankBottom = (h - shadowH).coerceAtLeast(8f)
        val topBevelH = (plankBottom * 0.28f).coerceIn(2.5f, 8f)
        val radius = (plankBottom * (if (palette.isDynamicTonal) 0.28f else 0.18f)).coerceIn(2f, 6f)
        val plankRect = RectF(0f, 0f, w.toFloat(), plankBottom)

        // Drop shadow underneath the plank
        val shadowRect = RectF(4f, plankBottom - 1f, w - 4f, h.toFloat())
        canvas.drawRect(
            shadowRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, plankBottom - 1f, 0f, h.toFloat(),
                    Color.argb(if (isDarkMode) 125 else 60, 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )

        val plankClip = Path().apply {
            addRoundRect(plankRect, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(plankClip)

        // Front fascia gradient
        canvas.drawRect(
            plankRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, topBevelH, 0f, plankBottom,
                    palette.frontTop,
                    palette.frontBottom,
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Top receding shelf surface (where books rest)
        canvas.drawRect(
            0f, 0f, w.toFloat(), topBevelH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, topBevelH,
                    darken(palette.topBevel, 0.12f),
                    palette.topBevel,
                    Shader.TileMode.CLAMP
                )
            }
        )

        if (palette.isDynamicTonal) {
            // Subtle architectural brushed satin highlight across the Material You shelf fascia
            canvas.drawRect(
                0f,
                topBevelH,
                w.toFloat(),
                plankBottom,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), 0f,
                        intArrayOf(
                            Color.TRANSPARENT,
                            palette.grainColor,
                            Color.TRANSPARENT,
                            palette.grainColor,
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.25f, 0.55f, 0.78f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
        } else {
            // Subtle deterministic horizontal wood grain lines on the front fascia
            val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.grainColor
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            val grainLines = 4
            for (i in 0 until grainLines) {
                val baseY = topBevelH + ((plankBottom - topBevelH) * (i + 0.5f) / grainLines)
                val path = Path()
                val phase = (rowIndex * 1.7f) + i * 2.3f
                val amp = ((plankBottom - topBevelH) * 0.08f).coerceIn(0.6f, 1.8f)
                path.moveTo(0f, baseY)
                val steps = 16
                for (s in 1..steps) {
                    val x = (w.toFloat() * s) / steps
                    val y = baseY + sin(phase + s * 0.65f) * amp
                    path.lineTo(x, y)
                }
                canvas.drawPath(path, grainPaint)
            }
        }

        // Crisp front-edge lip highlight between top bevel and fascia
        canvas.drawRect(
            0f,
            topBevelH - 0.8f,
            w.toFloat(),
            topBevelH + 1.1f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.highlightEdge
            }
        )

        // Subtle side shading so the plank feels anchored at both ends
        val edgeShadowW = (w * 0.05f).coerceIn(8f, 26f)
        val endShadowAlpha = if (palette.isDynamicTonal) 42 else 65
        canvas.drawRect(
            0f, 0f, edgeShadowW, plankBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, edgeShadowW, 0f,
                    Color.argb(endShadowAlpha, 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawRect(
            w - edgeShadowW, 0f, w.toFloat(), plankBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    w - edgeShadowW, 0f, w.toFloat(), 0f,
                    Color.TRANSPARENT,
                    Color.argb(endShadowAlpha, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.restore()
        return bitmap
    }

    /**
     * Renders a crisp circular color dot for the native shelf header.
     */
    fun renderShelfDot(
        colorHex: String?,
        sizePx: Int = 28,
        fallbackColor: Int = Color.parseColor("#6750A4")
    ): Bitmap {
        val s = sizePx.coerceAtLeast(16)
        val bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val dotColor = SpineColorExtractor.parseColorSafe(colorHex, fallbackColor)
        val cx = s / 2f
        val cy = s / 2f
        val r = s * 0.40f

        canvas.drawCircle(cx, cy + 1f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 0, 0, 0)
        })
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColor
        })
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(75, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.06f).coerceAtLeast(1.2f)
        })
        return bitmap
    }

    /**
     * Renders a single book spine flush with the bottom edge of its slot so it rests directly
     * on top of the shelf plank underneath. Currently-reading books get a subtle silk bookmark
     * ribbon peeking over the top edge.
     */
    fun renderBookSpine(
        book: Book,
        index: Int,
        slotWidthPx: Int,
        slotHeightPx: Int,
        isDarkMode: Boolean
    ): Bitmap {
        val w = slotWidthPx.coerceAtLeast(16)
        val h = slotHeightPx.coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Subtle consistent horizontal gap between neighboring spines
        val gapX = (w * 0.04f).coerceIn(1.0f, 3.2f)
        val left = gapX
        val right = (w - gapX).coerceAtLeast(left + 10f)

        // Books in the same collection or series share the exact same spine height
        val heightSeed = when {
            book.collectionId != null -> ((book.collectionId.hashCode() * 37) and 0x7FFFFFFF) % 15
            !book.seriesName.isNullOrBlank() -> ((book.seriesName.trim().lowercase().hashCode() * 29) and 0x7FFFFFFF) % 15
            else -> ((book.title.hashCode() + index * 31) and 0x7FFFFFFF) % 16
        }
        // Leave top breathing room (especially for the optional reading bookmark ribbon)
        val spineH = h * (0.76f + heightSeed / 100f)
        val bottom = h.toFloat()
        val top = (bottom - spineH).coerceAtLeast(5f)
        val rect = RectF(left, top, right, bottom)

        val colors = SpineColorExtractor.resolveColors(
            title = book.title,
            primaryHex = book.spinePrimaryColor,
            secondaryHex = book.spineSecondaryColor
        )
        val primaryInt = SpineColorExtractor.parseColorSafe(colors.primaryHex, Color.parseColor("#2C3E50"))
        val secondaryInt = SpineColorExtractor.parseColorSafe(colors.secondaryHex, Color.parseColor("#F0E6D2"))
        val radius = (rect.width() * 0.11f).coerceIn(2.2f, 7f)
        val spineStyle = SpineStyle.fromName(book.spineStyle)

        // Subtle silk bookmark ribbon peeking over the top edge for books currently being read
        if (book.readingStatus == ReadingStatus.READING && rect.width() >= 16f) {
            drawReadingBookmark(canvas, rect)
        }

        SpineArtworkRenderer.drawVerticalSpine(
            canvas = canvas,
            rect = rect,
            title = book.title,
            primaryColor = primaryInt,
            secondaryColor = secondaryInt,
            style = spineStyle,
            cornerRadiusPx = radius,
            volumeNumber = book.seriesVolume,
            showVolumeBadge = true
        )

        // Grounding ambient-occlusion shadow along the bottom contact line where spine meets plank
        val contactH = (h * 0.03f).coerceIn(2f, 5f)
        canvas.drawRect(
            rect.left + 1f,
            rect.bottom - contactH,
            rect.right - 1f,
            rect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.bottom - contactH, 0f, rect.bottom,
                    Color.TRANSPARENT,
                    Color.argb(if (isDarkMode) 110 else 65, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
        )

        return bitmap
    }

    private fun drawReadingBookmark(canvas: Canvas, spineRect: RectF) {
        val ribbonW = (spineRect.width() * 0.26f).coerceIn(4.5f, 11f)
        val ribbonH = (spineRect.top * 0.72f).coerceIn(4.5f, 12f)
        val rx = spineRect.centerX()
        val rLeft = rx - ribbonW / 2f
        val rRight = rx + ribbonW / 2f
        val rTop = (spineRect.top - ribbonH).coerceAtLeast(1f)
        val rBottom = spineRect.top + 2f

        val path = Path().apply {
            moveTo(rLeft, rBottom)
            lineTo(rLeft, rTop)
            lineTo(rx, rTop + ribbonH * 0.28f)
            lineTo(rRight, rTop)
            lineTo(rRight, rBottom)
            close()
        }
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C63B3B")
                style = Paint.Style.FILL
            }
        )
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(70, 255, 220, 200)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
        )
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - factor)).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
