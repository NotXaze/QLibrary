package com.example.qlibrary.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import com.example.qlibrary.util.CoverImageStorage
import com.example.qlibrary.util.SpineArtworkRenderer
import com.example.qlibrary.util.SpineColorExtractor
import com.example.qlibrary.util.SpineStyle
import java.io.File
import kotlin.math.asin
import kotlin.math.cos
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
        val grainDark: Int,
        val grainLight: Int,
        val highlightEdge: Int,
        val frameOuter: Int,
        val frameInner: Int,
        val alcoveLightTop: Int,
        val alcoveLightBottom: Int,
        val alcoveDarkTop: Int,
        val alcoveDarkBottom: Int,
        val shadowTint: Int,
        val isDynamicTonal: Boolean = false,
        val isMineral: Boolean = false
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
                grainDark = Color.argb(if (isDarkMode) 22 else 16, 0, 0, 0),
                grainLight = Color.argb(if (isDarkMode) 20 else 28, 255, 255, 255),
                highlightEdge = Color.argb(if (isDarkMode) 42 else 66, 255, 255, 255),
                frameOuter = resolved.frameOuter,
                frameInner = resolved.frameInner,
                alcoveLightTop = resolved.alcoveTop,
                alcoveLightBottom = resolved.alcoveBottom,
                alcoveDarkTop = resolved.alcoveTop,
                alcoveDarkBottom = resolved.alcoveBottom,
                shadowTint = Color.rgb(18, 15, 14),
                isDynamicTonal = true
            )
        }
        ShelfWoodFinish.OAK -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#806348") else Color.parseColor("#C9AA86"),
            frontTop = if (isDarkMode) Color.parseColor("#6A5038") else Color.parseColor("#B3916C"),
            frontBottom = if (isDarkMode) Color.parseColor("#4B3725") else Color.parseColor("#8C6D4B"),
            grainDark = Color.argb(if (isDarkMode) 46 else 36, 48, 28, 14),
            grainLight = Color.argb(if (isDarkMode) 22 else 28, 242, 224, 198),
            highlightEdge = Color.argb(if (isDarkMode) 38 else 58, 246, 232, 212),
            frameOuter = if (isDarkMode) Color.parseColor("#5B442F") else Color.parseColor("#A38460"),
            frameInner = if (isDarkMode) Color.parseColor("#3B2B1C") else Color.parseColor("#7A5E40"),
            alcoveLightTop = Color.parseColor("#F5EFE7"),
            alcoveLightBottom = Color.parseColor("#EAE1D5"),
            alcoveDarkTop = Color.parseColor("#231D18"),
            alcoveDarkBottom = Color.parseColor("#181310"),
            shadowTint = Color.rgb(26, 17, 10)
        )
        ShelfWoodFinish.WALNUT -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#5C473A") else Color.parseColor("#755C4C"),
            frontTop = if (isDarkMode) Color.parseColor("#49372C") else Color.parseColor("#5D4638"),
            frontBottom = if (isDarkMode) Color.parseColor("#2F221A") else Color.parseColor("#3F2E24"),
            grainDark = Color.argb(if (isDarkMode) 52 else 46, 18, 10, 6),
            grainLight = Color.argb(if (isDarkMode) 20 else 24, 198, 168, 142),
            highlightEdge = Color.argb(if (isDarkMode) 34 else 48, 228, 206, 186),
            frameOuter = if (isDarkMode) Color.parseColor("#3E2F26") else Color.parseColor("#533F32"),
            frameInner = if (isDarkMode) Color.parseColor("#261C16") else Color.parseColor("#35271E"),
            alcoveLightTop = Color.parseColor("#F1EAE2"),
            alcoveLightBottom = Color.parseColor("#E4DBD0"),
            alcoveDarkTop = Color.parseColor("#1D1714"),
            alcoveDarkBottom = Color.parseColor("#130F0D"),
            shadowTint = Color.rgb(18, 12, 8)
        )
        ShelfWoodFinish.BIRCH -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#A69178") else Color.parseColor("#E6D7C1"),
            frontTop = if (isDarkMode) Color.parseColor("#907C64") else Color.parseColor("#D7C4A8"),
            frontBottom = if (isDarkMode) Color.parseColor("#705E4A") else Color.parseColor("#BBA486"),
            grainDark = Color.argb(if (isDarkMode) 34 else 28, 96, 74, 48),
            grainLight = Color.argb(if (isDarkMode) 22 else 34, 252, 246, 236),
            highlightEdge = Color.argb(if (isDarkMode) 42 else 68, 255, 249, 240),
            frameOuter = if (isDarkMode) Color.parseColor("#806D57") else Color.parseColor("#CBB699"),
            frameInner = if (isDarkMode) Color.parseColor("#5E4F3D") else Color.parseColor("#A48F72"),
            alcoveLightTop = Color.parseColor("#FAF7F2"),
            alcoveLightBottom = Color.parseColor("#F0EBE3"),
            alcoveDarkTop = Color.parseColor("#26231F"),
            alcoveDarkBottom = Color.parseColor("#1B1815"),
            shadowTint = Color.rgb(32, 25, 18)
        )
        ShelfWoodFinish.SLATE -> WoodPalette(
            topBevel = if (isDarkMode) Color.parseColor("#565D66") else Color.parseColor("#6D747E"),
            frontTop = if (isDarkMode) Color.parseColor("#444A52") else Color.parseColor("#575E68"),
            frontBottom = if (isDarkMode) Color.parseColor("#2E333A") else Color.parseColor("#3E444C"),
            grainDark = Color.argb(if (isDarkMode) 34 else 28, 16, 20, 26),
            grainLight = Color.argb(if (isDarkMode) 20 else 26, 214, 222, 232),
            highlightEdge = Color.argb(if (isDarkMode) 36 else 50, 222, 229, 238),
            frameOuter = if (isDarkMode) Color.parseColor("#3B4149") else Color.parseColor("#505760"),
            frameInner = if (isDarkMode) Color.parseColor("#252930") else Color.parseColor("#363B42"),
            alcoveLightTop = Color.parseColor("#F0F2F5"),
            alcoveLightBottom = Color.parseColor("#E3E7EC"),
            alcoveDarkTop = Color.parseColor("#1C1F24"),
            alcoveDarkBottom = Color.parseColor("#14171B"),
            shadowTint = Color.rgb(14, 17, 22),
            isMineral = true
        )
    }

    private fun defaultDynamicColors(isDarkMode: Boolean): DynamicShelfColors = if (isDarkMode) {
        DynamicShelfColors(
            topBevel = Color.parseColor("#735C4F"),
            frontTop = Color.parseColor("#5A463B"),
            frontBottom = Color.parseColor("#3F3028"),
            frameOuter = Color.parseColor("#614334"),
            frameInner = Color.parseColor("#422B20"),
            alcoveTop = Color.parseColor("#211A17"),
            alcoveBottom = Color.parseColor("#171210")
        )
    } else {
        DynamicShelfColors(
            topBevel = Color.parseColor("#DAC4B6"),
            frontTop = Color.parseColor("#C2A493"),
            frontBottom = Color.parseColor("#977867"),
            frameOuter = Color.parseColor("#B8917B"),
            frameInner = Color.parseColor("#876450"),
            alcoveTop = Color.parseColor("#FAF6F1"),
            alcoveBottom = Color.parseColor("#EFE7DF")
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
        val outerRadius = (minOf(w, h) * 0.085f).coerceIn(16f, 34f)
        val frameThickness = (w * 0.019f).coerceIn(6f, 13f)
        val outerRect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val innerRect = RectF(
            frameThickness,
            frameThickness,
            w - frameThickness,
            h - frameThickness
        )
        val innerRadius = (outerRadius - frameThickness * 0.60f).coerceAtLeast(9f)

        val outerClip = Path().apply {
            addRoundRect(outerRect, outerRadius, outerRadius, Path.Direction.CW)
        }

        // Outer cabinet carcass with natural overhead light graduation
        canvas.save()
        canvas.clipPath(outerClip)

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    lighten(palette.frameOuter, 0.06f),
                    palette.frameOuter,
                    palette.frameInner
                ),
                floatArrayOf(0f, 0.22f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(outerRect, framePaint)

        // Subtle vertical timber/stone grain along the side stiles
        if (!palette.isDynamicTonal) {
            val stileGrain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(palette.grainDark, (Color.alpha(palette.grainDark) * 0.55f).toInt())
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            val leftStileX = frameThickness * 0.42f
            val rightStileX = w - frameThickness * 0.48f
            canvas.drawLine(leftStileX, outerRadius * 0.4f, leftStileX, h - outerRadius * 0.4f, stileGrain)
            canvas.drawLine(rightStileX, outerRadius * 0.4f, rightStileX, h - outerRadius * 0.4f, stileGrain)
        }

        // Subtle mitered cabinet corner joinery hairlines (barely perceptible craft cue)
        val joinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(palette.shadowTint, if (isDarkMode) 44 else 26)
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
        }
        val miterOffset = frameThickness * 1.15f
        canvas.drawLine(outerRadius * 0.28f, outerRadius * 0.28f, miterOffset, miterOffset, joinPaint)
        canvas.drawLine(w - outerRadius * 0.28f, outerRadius * 0.28f, w - miterOffset, miterOffset, joinPaint)
        canvas.drawLine(outerRadius * 0.28f, h - outerRadius * 0.28f, miterOffset, h - miterOffset, joinPaint)
        canvas.drawLine(w - outerRadius * 0.28f, h - outerRadius * 0.28f, w - miterOffset, h - miterOffset, joinPaint)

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

        // Soft warm-tinted interior ambient occlusion with smooth quadratic falloff
        val sideShadowW = (w * 0.052f).coerceIn(12f, 34f)
        val topShadowH = (h * 0.085f).coerceIn(12f, 34f)
        val bottomShadowH = (h * 0.045f).coerceIn(6f, 18f)
        val maxShadowAlpha = when {
            palette.isDynamicTonal && !isDarkMode -> 20
            palette.isDynamicTonal && isDarkMode -> 58
            isDarkMode -> 76
            else -> 30
        }
        val shadowMidAlpha = (maxShadowAlpha * 0.34f).toInt()
        val sTint = palette.shadowTint

        // Left wall recess falloff
        canvas.drawRect(
            innerRect.left,
            innerRect.top,
            innerRect.left + sideShadowW,
            innerRect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    innerRect.left, 0f, innerRect.left + sideShadowW, 0f,
                    intArrayOf(
                        withAlpha(sTint, maxShadowAlpha),
                        withAlpha(sTint, shadowMidAlpha),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.38f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Right wall recess falloff
        canvas.drawRect(
            innerRect.right - sideShadowW,
            innerRect.top,
            innerRect.right,
            innerRect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    innerRect.right - sideShadowW, 0f, innerRect.right, 0f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        withAlpha(sTint, shadowMidAlpha),
                        withAlpha(sTint, maxShadowAlpha)
                    ),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Top cornice recess falloff
        canvas.drawRect(
            innerRect.left,
            innerRect.top,
            innerRect.right,
            innerRect.top + topShadowH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, innerRect.top, 0f, innerRect.top + topShadowH,
                    intArrayOf(
                        withAlpha(sTint, (maxShadowAlpha * 0.92f).toInt()),
                        withAlpha(sTint, (shadowMidAlpha * 0.9f).toInt()),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Subtle bottom alcove vignette
        canvas.drawRect(
            innerRect.left,
            innerRect.bottom - bottomShadowH,
            innerRect.right,
            innerRect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, innerRect.bottom - bottomShadowH, 0f, innerRect.bottom,
                    Color.TRANSPARENT,
                    withAlpha(sTint, (maxShadowAlpha * 0.42f).toInt()),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Crisp inner rabbet crease (dark shadow on top/sides, whisper-light catch on bottom lip)
        canvas.drawRoundRect(
            RectF(innerRect.left + 0.5f, innerRect.top + 0.5f, innerRect.right - 0.5f, innerRect.bottom - 0.5f),
            innerRadius,
            innerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
                shader = LinearGradient(
                    0f, innerRect.top, 0f, innerRect.bottom,
                    intArrayOf(
                        withAlpha(sTint, if (isDarkMode) 96 else 44),
                        withAlpha(sTint, if (isDarkMode) 48 else 20),
                        withAlpha(palette.highlightEdge, if (isDarkMode) 28 else 42)
                    ),
                    floatArrayOf(0f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()

        // Restrained matte top-down cabinet edge lighting (replaces uniform specular outline)
        canvas.drawRoundRect(
            RectF(0.75f, 0.75f, w - 0.75f, h - 0.75f),
            outerRadius,
            outerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.1f
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(
                        withAlpha(palette.highlightEdge, (Color.alpha(palette.highlightEdge) * 0.75f).toInt()),
                        Color.TRANSPARENT,
                        withAlpha(sTint, if (isDarkMode) 82 else 36)
                    ),
                    floatArrayOf(0f, 0.24f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.restore()
        return bitmap
    }

    /**
     * Renders a realistic 3D shelf plank with top bevel, organic wood grain (or Material You satin sheen),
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
        val shadowH = (h * 0.28f).coerceIn(3f, 11f)
        val plankBottom = (h - shadowH).coerceAtLeast(8f)
        val topBevelH = (plankBottom * 0.27f).coerceIn(2.4f, 7.5f)
        val radius = (plankBottom * (if (palette.isDynamicTonal) 0.26f else 0.16f)).coerceIn(2f, 5.5f)
        val plankRect = RectF(0f, 0f, w.toFloat(), plankBottom)
        val sTint = palette.shadowTint

        // Soft warm-tinted drop shadow underneath the plank with smooth two-stage falloff
        val shadowInset = (w * 0.012f).coerceIn(2f, 6f)
        val shadowRect = RectF(shadowInset, plankBottom - 1f, w - shadowInset, h.toFloat())
        val baseShadowAlpha = if (isDarkMode) 96 else 44
        canvas.drawRect(
            shadowRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, plankBottom - 1f, 0f, h.toFloat(),
                    intArrayOf(
                        withAlpha(sTint, baseShadowAlpha),
                        withAlpha(sTint, (baseShadowAlpha * 0.36f).toInt()),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        val plankClip = Path().apply {
            addRoundRect(plankRect, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(plankClip)

        // Front fascia base gradient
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
                    darken(palette.topBevel, 0.14f),
                    palette.topBevel,
                    Shader.TileMode.CLAMP
                )
            }
        )

        when {
            palette.isDynamicTonal -> drawDynamicSatinSheen(canvas, w.toFloat(), topBevelH, plankBottom, palette)
            palette.isMineral -> drawSlateMineralStrata(canvas, w.toFloat(), topBevelH, plankBottom, rowIndex, palette)
            else -> drawOrganicWoodGrain(canvas, w.toFloat(), topBevelH, plankBottom, rowIndex, palette)
        }

        // Restrained matte front-edge chamfer catchlight (tapered softly toward anchored ends)
        val lipH = (plankBottom * 0.065f).coerceIn(0.85f, 1.4f)
        canvas.drawRect(
            0f,
            topBevelH - lipH * 0.45f,
            w.toFloat(),
            topBevelH + lipH * 0.55f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), 0f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        palette.highlightEdge,
                        palette.highlightEdge,
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.08f, 0.92f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Crisp underside return shadow along the bottom edge of the fascia
        val undersideH = (plankBottom * 0.09f).coerceIn(1f, 2.2f)
        canvas.drawRect(
            0f,
            plankBottom - undersideH,
            w.toFloat(),
            plankBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, plankBottom - undersideH, 0f, plankBottom,
                    Color.TRANSPARENT,
                    withAlpha(sTint, if (isDarkMode) 90 else 48),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Subtle side shading where the plank meets the cabinet side walls
        val edgeShadowW = (w * 0.048f).coerceIn(8f, 24f)
        val endShadowAlpha = if (palette.isDynamicTonal) 34 else 52
        canvas.drawRect(
            0f, 0f, edgeShadowW, plankBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, edgeShadowW, 0f,
                    withAlpha(sTint, endShadowAlpha),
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
                    withAlpha(sTint, endShadowAlpha),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.restore()
        return bitmap
    }

    private fun drawDynamicSatinSheen(
        canvas: Canvas,
        w: Float,
        topBevelH: Float,
        plankBottom: Float,
        palette: WoodPalette
    ) {
        // Gentle, serene anodized-matte tonal falloff across the fascia
        canvas.drawRect(
            0f,
            topBevelH,
            w,
            plankBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w, 0f,
                    intArrayOf(
                        palette.grainDark,
                        Color.TRANSPARENT,
                        palette.grainLight,
                        Color.TRANSPARENT,
                        palette.grainDark
                    ),
                    floatArrayOf(0f, 0.16f, 0.44f, 0.80f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
    }

    private fun drawSlateMineralStrata(
        canvas: Canvas,
        w: Float,
        topBevelH: Float,
        plankBottom: Float,
        rowIndex: Int,
        palette: WoodPalette
    ) {
        val fasciaH = (plankBottom - topBevelH).coerceAtLeast(4f)
        var rng = ((rowIndex + 1) * 2654435761L) xor 0x5EED17L
        fun nextUnit(): Float {
            rng = (rng * 6364136223846793005L + 1442695040888963407L)
            return ((rng ushr 33) and 0x7FFFFFFFL).toFloat() / 0x7FFFFFFFL.toFloat()
        }

        // Broad subtle mineral tone shift across the stone face
        val lightZone = 0.24f + nextUnit() * 0.48f
        canvas.drawRect(
            0f,
            topBevelH,
            w,
            plankBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, topBevelH, w, plankBottom,
                    intArrayOf(
                        Color.TRANSPARENT,
                        withAlpha(palette.grainLight, (Color.alpha(palette.grainLight) * 0.7f).toInt()),
                        Color.TRANSPARENT,
                        withAlpha(palette.grainDark, (Color.alpha(palette.grainDark) * 0.6f).toInt()),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, lightZone, (lightZone + 0.18f).coerceAtMost(0.88f), 0.92f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2 delicate sedimentary strata hairlines (one shadow cleft, one faint quartz vein)
        val strataPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val cleftStart = w * (0.06f + nextUnit() * 0.22f)
        val cleftEnd = w * (0.64f + nextUnit() * 0.28f)
        val cleftY = topBevelH + fasciaH * (0.34f + nextUnit() * 0.36f)
        val cleftPath = Path().apply {
            moveTo(cleftStart, cleftY)
            quadTo(
                (cleftStart + cleftEnd) * 0.5f,
                cleftY + (nextUnit() - 0.5f) * fasciaH * 0.18f,
                cleftEnd,
                cleftY + (nextUnit() - 0.5f) * fasciaH * 0.14f
            )
        }
        strataPaint.strokeWidth = 0.9f
        strataPaint.shader = LinearGradient(
            cleftStart, cleftY, cleftEnd, cleftY,
            intArrayOf(Color.TRANSPARENT, palette.grainDark, palette.grainDark, Color.TRANSPARENT),
            floatArrayOf(0f, 0.22f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(cleftPath, strataPaint)

        val veinStart = w * (0.14f + nextUnit() * 0.30f)
        val veinEnd = (veinStart + w * (0.22f + nextUnit() * 0.26f)).coerceAtMost(w * 0.94f)
        val veinY = topBevelH + fasciaH * (0.22f + nextUnit() * 0.52f)
        val veinPath = Path().apply {
            moveTo(veinStart, veinY)
            quadTo(
                (veinStart + veinEnd) * 0.5f,
                veinY - fasciaH * 0.10f,
                veinEnd,
                veinY + fasciaH * 0.08f
            )
        }
        strataPaint.strokeWidth = 0.75f
        strataPaint.shader = LinearGradient(
            veinStart, veinY, veinEnd, veinY,
            intArrayOf(Color.TRANSPARENT, palette.grainLight, Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(veinPath, strataPaint)
    }

    private fun drawOrganicWoodGrain(
        canvas: Canvas,
        w: Float,
        topBevelH: Float,
        plankBottom: Float,
        rowIndex: Int,
        palette: WoodPalette
    ) {
        val fasciaH = (plankBottom - topBevelH).coerceAtLeast(4f)
        var rng = ((rowIndex + 1) * 1103515245L + 12345L) xor 0x3A5B7CL
        fun nextUnit(): Float {
            rng = (rng * 6364136223846793005L + 1442695040888963407L)
            return ((rng ushr 33) and 0x7FFFFFFFL).toFloat() / 0x7FFFFFFFL.toFloat()
        }

        // 1. Subtle longitudinal sapwood / heartwood tonal bands
        val heartCenter = 0.25f + nextUnit() * 0.50f
        canvas.drawRect(
            0f,
            topBevelH,
            w,
            plankBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, topBevelH, w, topBevelH,
                    intArrayOf(
                        Color.TRANSPARENT,
                        withAlpha(palette.grainLight, (Color.alpha(palette.grainLight) * 0.65f).toInt()),
                        Color.TRANSPARENT,
                        withAlpha(palette.grainDark, (Color.alpha(palette.grainDark) * 0.42f).toInt()),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(
                        0f,
                        (heartCenter - 0.18f).coerceAtLeast(0.08f),
                        heartCenter,
                        (heartCenter + 0.24f).coerceAtMost(0.92f),
                        1f
                    ),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2. Asymmetric, non-uniform wood fibers with organic cubic drift and tapered edge alpha
        val yFractions = floatArrayOf(0.14f, 0.29f, 0.43f, 0.51f, 0.68f, 0.84f)
        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val baseDarkAlpha = Color.alpha(palette.grainDark)
        val baseLightAlpha = Color.alpha(palette.grainLight)

        for (i in yFractions.indices) {
            val jitter = (nextUnit() - 0.5f) * 0.08f
            val y0 = topBevelH + fasciaH * (yFractions[i] + jitter).coerceIn(0.07f, 0.93f)
            val isLightFiber = (i == 2 || i == 4)
            val spanStart = if (i % 3 == 0) 0f else w * (0.04f + nextUnit() * 0.14f)
            val spanEnd = if (i % 2 == 0) w else w * (0.76f + nextUnit() * 0.22f)
            val spanW = (spanEnd - spanStart).coerceAtLeast(w * 0.35f)

            val drift1 = (nextUnit() - 0.5f) * fasciaH * 0.22f
            val drift2 = (nextUnit() - 0.5f) * fasciaH * 0.26f
            val driftEnd = (nextUnit() - 0.5f) * fasciaH * 0.16f

            val path = Path().apply {
                moveTo(spanStart, y0)
                cubicTo(
                    spanStart + spanW * (0.28f + nextUnit() * 0.10f),
                    y0 + drift1,
                    spanStart + spanW * (0.64f + nextUnit() * 0.10f),
                    y0 + drift2,
                    spanEnd,
                    (y0 + driftEnd).coerceIn(topBevelH + 0.6f, plankBottom - 0.6f)
                )
            }

            val baseColor = if (isLightFiber) palette.grainLight else palette.grainDark
            val peakAlpha = if (isLightFiber) {
                (baseLightAlpha * (0.55f + nextUnit() * 0.45f)).toInt()
            } else {
                (baseDarkAlpha * (0.48f + nextUnit() * 0.52f)).toInt()
            }
            fiberPaint.strokeWidth = (0.65f + nextUnit() * 0.72f).coerceIn(0.65f, 1.4f)
            fiberPaint.shader = LinearGradient(
                spanStart, y0, spanEnd, y0,
                intArrayOf(
                    withAlpha(baseColor, (peakAlpha * 0.15f).toInt()),
                    withAlpha(baseColor, peakAlpha),
                    withAlpha(baseColor, (peakAlpha * 0.72f).toInt()),
                    withAlpha(baseColor, (peakAlpha * 0.12f).toInt())
                ),
                floatArrayOf(0f, 0.24f, 0.74f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, fiberPaint)
        }

        // 3. Single elongated, whisper-subtle cathedral / heartwood arch contour per plank
        val archCenterX = w * (0.24f + ((rowIndex * 37) % 53) / 100f)
        val archHalfW = w * (0.16f + nextUnit() * 0.08f)
        val archBaseY = topBevelH + fasciaH * (0.64f + nextUnit() * 0.20f)
        val archPeakY = topBevelH + fasciaH * (0.22f + nextUnit() * 0.14f)
        val cathedralPath = Path().apply {
            moveTo((archCenterX - archHalfW).coerceAtLeast(0f), archBaseY)
            cubicTo(
                archCenterX - archHalfW * 0.45f,
                archPeakY,
                archCenterX + archHalfW * 0.45f,
                archPeakY,
                (archCenterX + archHalfW).coerceAtMost(w),
                archBaseY + fasciaH * 0.05f
            )
        }
        fiberPaint.strokeWidth = 0.85f
        val archAlpha = (baseDarkAlpha * 0.52f).toInt()
        fiberPaint.shader = LinearGradient(
            archCenterX - archHalfW, archBaseY, archCenterX + archHalfW, archBaseY,
            intArrayOf(Color.TRANSPARENT, withAlpha(palette.grainDark, archAlpha), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(cathedralPath, fiberPaint)

        // 4. Short natural wood-pore flecks scattered asymmetrically across fascia & top bevel
        val porePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 0.7f
        }
        val poreCount = (w / 46f).toInt().coerceIn(5, 11)
        for (p in 0 until poreCount) {
            val px = w * (0.05f + nextUnit() * 0.86f)
            val len = (5f + nextUnit() * 14f).coerceAtMost(w - px)
            val py = topBevelH + fasciaH * (0.12f + nextUnit() * 0.76f)
            porePaint.color = withAlpha(palette.grainDark, (baseDarkAlpha * (0.38f + nextUnit() * 0.42f)).toInt())
            canvas.drawLine(px, py, px + len, py + (nextUnit() - 0.5f) * 0.8f, porePaint)
        }

        // Faint longitudinal grain hint on the top bevel surface
        val topGrainY = topBevelH * 0.52f
        porePaint.color = withAlpha(palette.grainDark, (baseDarkAlpha * 0.36f).toInt())
        canvas.drawLine(w * 0.12f, topGrainY, w * 0.44f, topGrainY - 0.3f, porePaint)
        canvas.drawLine(w * 0.58f, topGrainY + 0.4f, w * 0.86f, topGrainY + 0.1f, porePaint)
    }

    /**
     * Renders a refined matte editorial color mark for the native shelf header.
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
        val r = s * 0.36f

        // Matte editorial ink disc with very subtle natural top-to-bottom tonal nuance
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, cy - r, cx, cy + r,
                lighten(dotColor, 0.06f),
                darken(dotColor, 0.05f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, fillPaint)

        // Whisper-thin matte inner perimeter so pale shelf colors stay crisp on light alcoves
        val strokeW = (s * 0.045f).coerceIn(0.75f, 1.25f)
        canvas.drawCircle(
            cx,
            cy,
            r - strokeW * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(darken(dotColor, 0.35f), 42)
                style = Paint.Style.STROKE
                strokeWidth = strokeW
            }
        )
        return bitmap
    }

    /**
     * Renders a single book spine flush with the bottom edge of its slot so it rests directly
     * on top of the shelf plank underneath. Currently-reading books get a subtle silk bookmark
     * ribbon hanging downward from the top edge.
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
        val heightSeed = computeSpineHeightSeed(book, index)
        // Leave subtle top breathing room above varying spine heights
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

        // Subtle silk bookmark ribbon hanging downward from the top edge for books currently being read
        if (book.readingStatus == ReadingStatus.READING && rect.width() >= 16f) {
            drawReadingBookmark(canvas, rect)
        }

        // Crisp, warm ambient-occlusion contact crease where spine rests on the plank (avoids muddy black band)
        drawPlankContactCrease(canvas, rect.left + 0.8f, rect.right - 0.8f, rect.bottom, h, isDarkMode)

        return bitmap
    }

    /**
     * Loads a local `file://` cover image downsampled to fit [maxDimensionPx].
     * Returns `null` for missing/remote/invalid covers so [renderFrontFacingBook] draws a fallback cover.
     */
    fun loadLocalCoverBitmap(coverUrl: String?, maxDimensionPx: Int): Bitmap? {
        val trimmed = coverUrl?.trim() ?: return null
        if (!trimmed.startsWith("file://")) return null
        return runCatching {
            val path = Uri.parse(trimmed).path ?: return@runCatching null
            val file = File(path)
            if (!file.exists() || !file.isFile) return@runCatching null

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return@runCatching null

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = CoverImageStorage.calculateInSampleSize(
                    width = boundsOptions.outWidth,
                    height = boundsOptions.outHeight,
                    maxDimensionPx = maxDimensionPx.coerceAtLeast(64)
                )
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
        }.getOrNull()
    }

    /**
     * Renders a book displayed front-facing (cover) resting flush on the shelf plank.
     * Falls back to a stylized clothbound cover using spine colors when [coverBitmap] is null.
     */
    fun renderFrontFacingBook(
        book: Book,
        index: Int,
        slotWidthPx: Int,
        slotHeightPx: Int,
        isDarkMode: Boolean,
        coverBitmap: Bitmap? = null
    ): Bitmap {
        val w = slotWidthPx.coerceAtLeast(24)
        val h = slotHeightPx.coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val gapX = (w * 0.045f).coerceIn(2f, 5f)
        val heightSeed = computeSpineHeightSeed(book, index)
        val desiredCoverH = h * (0.76f + heightSeed / 100f)
        val maxCoverW = (w - gapX * 2f).coerceAtLeast(16f)
        val aspect = 0.67f
        val coverW = (desiredCoverH * aspect).coerceAtMost(maxCoverW)
        val coverH = (coverW / aspect).coerceAtMost((h - 5f).coerceAtLeast(24f))

        val left = (w - coverW) * 0.5f
        val bottom = h.toFloat()
        val top = (bottom - coverH).coerceAtLeast(4f)
        val rect = RectF(left, top, left + coverW, bottom)
        val radius = (coverW * 0.07f).coerceIn(2.5f, 7f)

        // Subtle soft shadow behind the cover for shelf depth
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDarkMode) 96 else 52, 16, 10, 6)
        }
        canvas.drawRoundRect(
            RectF(rect.left + 1.5f, rect.top + 1.5f, rect.right + 2f, rect.bottom),
            radius,
            radius,
            shadowPaint
        )

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        if (coverBitmap != null && !coverBitmap.isRecycled && coverBitmap.width > 0 && coverBitmap.height > 0) {
            // Center-crop cover bitmap into rect
            val srcRatio = coverBitmap.width.toFloat() / coverBitmap.height.toFloat()
            val dstRatio = rect.width() / rect.height()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (coverBitmap.height * dstRatio).toInt().coerceIn(1, coverBitmap.width)
                val x0 = (coverBitmap.width - cropW) / 2
                Rect(x0, 0, x0 + cropW, coverBitmap.height)
            } else {
                val cropH = (coverBitmap.width / dstRatio).toInt().coerceIn(1, coverBitmap.height)
                val y0 = (coverBitmap.height - cropH) / 2
                Rect(0, y0, coverBitmap.width, y0 + cropH)
            }
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(coverBitmap, srcRect, rect, imgPaint)
        } else {
            // Stylized clothbound fallback cover using resolved spine colors
            val colors = SpineColorExtractor.resolveColors(
                title = book.title,
                primaryHex = book.spinePrimaryColor,
                secondaryHex = book.spineSecondaryColor
            )
            val primaryInt = SpineColorExtractor.parseColorSafe(colors.primaryHex, Color.parseColor("#2C3E50"))
            val secondaryInt = SpineColorExtractor.parseColorSafe(colors.secondaryHex, Color.parseColor("#F0E6D2"))

            canvas.drawRect(
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        lighten(primaryInt, 0.08f),
                        darken(primaryInt, 0.14f),
                        Shader.TileMode.CLAMP
                    )
                }
            )

            // Inner editorial frame
            val inset = (coverW * 0.10f).coerceIn(3f, 8f)
            canvas.drawRoundRect(
                RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset),
                (radius * 0.5f).coerceAtLeast(1.5f),
                (radius * 0.5f).coerceAtLeast(1.5f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (coverW * 0.02f).coerceIn(0.8f, 1.8f)
                    color = withAlpha(secondaryInt, 165)
                }
            )

            // Centered title snippet
            val innerW = (rect.width() - inset * 2.8f).coerceAtLeast(8f)
            val titleSize = (coverW * 0.155f).coerceIn(6.5f, 15f)
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryInt
                textSize = titleSize
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val displayTitle = TextUtils.ellipsize(book.title, titlePaint, innerW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(
                displayTitle,
                rect.centerX(),
                rect.centerY() - titleSize * 0.1f,
                titlePaint
            )

            val author = book.authors.firstOrNull()
            if (!author.isNullOrBlank() && coverW >= 34f) {
                val authorSize = (coverW * 0.10f).coerceIn(5.5f, 10f)
                val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(secondaryInt, 200)
                    textSize = authorSize
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                val displayAuthor = TextUtils.ellipsize(author, authorPaint, innerW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(
                    displayAuthor,
                    rect.centerX(),
                    rect.bottom - inset - authorSize * 1.1f,
                    authorPaint
                )
            }
        }

        // Subtle left-edge hinge groove so it reads as a physical book cover
        val creaseW = (coverW * 0.10f).coerceIn(2f, 6f)
        canvas.drawRect(
            rect.left,
            rect.top,
            rect.left + creaseW,
            rect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, 0f, rect.left + creaseW, 0f,
                    intArrayOf(
                        Color.argb(56, 0, 0, 0),
                        Color.argb(30, 255, 255, 255),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.restore()

        // Crisp hairline border around cover edges
        canvas.drawRoundRect(
            rect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (coverW * 0.015f).coerceIn(0.6f, 1.2f)
                color = Color.argb(if (isDarkMode) 56 else 38, 255, 255, 255)
            }
        )

        if (book.readingStatus == ReadingStatus.READING && rect.width() >= 22f) {
            drawReadingBookmark(canvas, rect)
        }

        drawPlankContactCrease(canvas, rect.left + 0.8f, rect.right - 0.8f, rect.bottom, h, isDarkMode)
        return bitmap
    }

    /**
     * Renders a slightly tilted book at the end of a shelf row, leaning left against
     * the previous upright book with its bottom-left corner resting flush on the plank.
     */
    fun renderLeaningBookSpine(
        book: Book,
        index: Int,
        slotWidthPx: Int,
        slotHeightPx: Int,
        bookWidthPx: Int,
        tiltDegrees: Float,
        isDarkMode: Boolean
    ): Bitmap {
        val w = slotWidthPx.coerceAtLeast(24)
        val h = slotHeightPx.coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val gapX = (bookWidthPx * 0.04f).coerceIn(1.0f, 3.0f)
        val desiredBookW = (bookWidthPx - 2f * gapX).coerceIn(10f, (w - 4f).coerceAtLeast(10f))
        val heightSeed = computeSpineHeightSeed(book, index)
        val baseSpineH = h * (0.76f + heightSeed / 100f)

        val availW = (w - 2f * gapX).coerceAtLeast(desiredBookW)
        val availH = (h - 5f).coerceAtLeast(40f)
        var thetaRad = Math.toRadians(tiltDegrees.coerceIn(6f, 16f).toDouble()).toFloat()

        // Cap tilt angle if needed so the leaning spine never clips its slot bounds
        if (baseSpineH * sin(thetaRad) + desiredBookW * cos(thetaRad) > availW) {
            val maxSin = ((availW - desiredBookW) / baseSpineH).coerceIn(0f, 0.35f)
            thetaRad = minOf(thetaRad, asin(maxSin))
        }
        val neededH = baseSpineH * cos(thetaRad) + desiredBookW * sin(thetaRad)
        val spineH = if (neededH > availH) {
            ((availH - desiredBookW * sin(thetaRad)) / cos(thetaRad)).coerceAtLeast(36f)
        } else {
            baseSpineH
        }

        val pivotX = gapX + spineH * sin(thetaRad)
        val pivotY = h.toFloat()

        // Natural tapered elliptical shadow on the plank concentrated beneath the touching corner
        val shadowSpan = (desiredBookW * 1.18f).coerceAtLeast(14f)
        val shadowCenterX = (pivotX + desiredBookW * 0.32f).coerceIn(4f, w - 4f)
        val shadowH = (h * 0.042f).coerceIn(2.5f, 6f)
        val warmShadow = Color.rgb(22, 16, 12)
        val groundAlpha = if (isDarkMode) 82 else 46
        canvas.save()
        canvas.translate(shadowCenterX, h - shadowH * 0.18f)
        canvas.scale(1f, (shadowH / shadowSpan).coerceIn(0.14f, 0.35f))
        canvas.drawCircle(
            0f,
            0f,
            shadowSpan,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    -shadowSpan * 0.18f, 0f, shadowSpan,
                    intArrayOf(
                        withAlpha(warmShadow, groundAlpha),
                        withAlpha(warmShadow, (groundAlpha * 0.35f).toInt()),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()

        val colors = SpineColorExtractor.resolveColors(
            title = book.title,
            primaryHex = book.spinePrimaryColor,
            secondaryHex = book.spineSecondaryColor
        )
        val primaryInt = SpineColorExtractor.parseColorSafe(colors.primaryHex, Color.parseColor("#2C3E50"))
        val secondaryInt = SpineColorExtractor.parseColorSafe(colors.secondaryHex, Color.parseColor("#F0E6D2"))
        val radius = (desiredBookW * 0.11f).coerceIn(2.2f, 7f)
        val spineStyle = SpineStyle.fromName(book.spineStyle)

        val rect = RectF(0f, -spineH, desiredBookW, 0f)

        canvas.save()
        canvas.translate(pivotX, pivotY)
        canvas.rotate(-Math.toDegrees(thetaRad.toDouble()).toFloat())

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

        // Subtle ambient shading from leaning into the upright neighbor on the left,
        // paired with a soft grazing top-right light on the tilted plane
        val tiltClip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(tiltClip)
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.bottom, rect.right, rect.top,
                    intArrayOf(
                        withAlpha(warmShadow, if (isDarkMode) 36 else 22),
                        Color.TRANSPARENT,
                        Color.argb(if (isDarkMode) 14 else 22, 255, 250, 242)
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()

        if (book.readingStatus == ReadingStatus.READING && rect.width() >= 16f) {
            drawReadingBookmark(canvas, rect)
        }

        drawPlankContactCrease(canvas, rect.left + 0.8f, rect.right - 0.8f, rect.bottom, h, isDarkMode, scaleFactor = 0.82f)
        canvas.restore()

        return bitmap
    }

    /**
     * Renders a single book lying horizontally as part of an end-of-row stack.
     * Its length matches the exact vertical spine height it would have when standing in a
     * [verticalSlotHeightPx]-tall row (same series/collection share identical lengths).
     */
    fun renderHorizontalBookSpine(
        book: Book,
        index: Int,
        slotWidthPx: Int,
        slotHeightPx: Int,
        verticalSlotHeightPx: Int,
        stackPositionFromBottom: Int,
        isDarkMode: Boolean
    ): Bitmap {
        val w = slotWidthPx.coerceAtLeast(48)
        val h = slotHeightPx.coerceAtLeast(14)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Exact same spine length formula as vertical books (same series/collection = identical length)
        val heightSeed = computeSpineHeightSeed(book, index)
        val targetLength = verticalSlotHeightPx * (0.76f + heightSeed / 100f)
        val bookLength = targetLength.coerceIn(36f, (w - 2f).coerceAtLeast(36f))
        val slack = (w - bookLength).coerceAtLeast(0f)
        val maxJitter = (w * 0.035f).coerceAtMost(slack)
        val seed = ((book.title.hashCode() + index * 37) and 0x7FFFFFFF)
        val left = if (stackPositionFromBottom == 0) 0f else ((seed % 5) / 4f) * maxJitter
        val right = (left + bookLength).coerceAtMost(w.toFloat())
        val topGap = (h * 0.03f).coerceIn(0.6f, 1.6f)
        val rect = RectF(left, topGap, right, h.toFloat())

        val colors = SpineColorExtractor.resolveColors(
            title = book.title,
            primaryHex = book.spinePrimaryColor,
            secondaryHex = book.spineSecondaryColor
        )
        val primaryInt = SpineColorExtractor.parseColorSafe(colors.primaryHex, Color.parseColor("#2C3E50"))
        val secondaryInt = SpineColorExtractor.parseColorSafe(colors.secondaryHex, Color.parseColor("#F0E6D2"))
        val radius = (rect.height() * 0.11f).coerceIn(2.2f, 7f)
        val spineStyle = SpineStyle.fromName(book.spineStyle)

        canvas.save()
        canvas.translate(rect.right, rect.top)
        canvas.rotate(90f)
        SpineArtworkRenderer.drawVerticalSpine(
            canvas = canvas,
            rect = RectF(0f, 0f, rect.height(), rect.width()),
            title = book.title,
            primaryColor = primaryInt,
            secondaryColor = secondaryInt,
            style = spineStyle,
            cornerRadiusPx = radius,
            volumeNumber = book.seriesVolume,
            showVolumeBadge = true
        )
        canvas.restore()

        // Horizontal overhead lighting & crisp inter-book / plank grounding crease
        val warmShadow = Color.rgb(22, 16, 12)
        val horizClip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(horizClip)

        // Subtle overhead grazing light along the upper rounded shoulder of the lying book
        val topLightH = (rect.height() * 0.22f).coerceIn(2f, 6f)
        canvas.drawRect(
            rect.left,
            rect.top,
            rect.right,
            rect.top + topLightH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.top, 0f, rect.top + topLightH,
                    Color.argb(if (isDarkMode) 20 else 30, 255, 250, 242),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Tight contact shadow along bottom edge (slightly tighter on upper stacked books)
        val contactH = (rect.height() * 0.14f).coerceIn(1.8f, 4.2f)
        val baseAlpha = when {
            stackPositionFromBottom == 0 && isDarkMode -> 76
            stackPositionFromBottom == 0 -> 48
            isDarkMode -> 64
            else -> 40
        }
        canvas.drawRect(
            rect.left,
            rect.bottom - contactH,
            rect.right,
            rect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.bottom - contactH, 0f, rect.bottom,
                    intArrayOf(
                        Color.TRANSPARENT,
                        withAlpha(warmShadow, (baseAlpha * 0.32f).toInt()),
                        withAlpha(warmShadow, baseAlpha)
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()

        return bitmap
    }

    /**
     * Renders a decorative bookend standing flush on the shelf plank.
     */
    fun renderBookend(
        style: ShelfBookendStyle,
        slotWidthPx: Int,
        slotHeightPx: Int,
        isDarkMode: Boolean
    ): Bitmap = ShelfBookendRenderer.renderBookendBitmap(
        style = style,
        slotWidthPx = slotWidthPx,
        slotHeightPx = slotHeightPx,
        isDarkMode = isDarkMode
    )

    private fun drawPlankContactCrease(
        canvas: Canvas,
        left: Float,
        right: Float,
        bottom: Float,
        slotHeightPx: Int,
        isDarkMode: Boolean,
        scaleFactor: Float = 1f
    ) {
        val contactH = (slotHeightPx * 0.026f).coerceIn(1.8f, 4.4f)
        val warmShadow = Color.rgb(22, 16, 12)
        val peakAlpha = ((if (isDarkMode) 74 else 42) * scaleFactor).toInt()
        canvas.drawRect(
            left,
            bottom - contactH,
            right,
            bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, bottom - contactH, 0f, bottom,
                    intArrayOf(
                        Color.TRANSPARENT,
                        withAlpha(warmShadow, (peakAlpha * 0.28f).toInt()),
                        withAlpha(warmShadow, peakAlpha)
                    ),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
    }

    private fun computeSpineHeightSeed(book: Book, index: Int): Int = when {
        book.collectionId != null -> ((book.collectionId.hashCode() * 37) and 0x7FFFFFFF) % 15
        !book.seriesName.isNullOrBlank() -> ((book.seriesName.trim().lowercase().hashCode() * 29) and 0x7FFFFFFF) % 15
        else -> ((book.title.hashCode() + index * 31) and 0x7FFFFFFF) % 16
    }

    private fun drawReadingBookmark(
        canvas: Canvas,
        spineRect: RectF
    ) {
        val ribbonW = (spineRect.width() * 0.22f).coerceIn(4.2f, 10.5f)
        val ribbonH = minOf(spineRect.height() * 0.135f, ribbonW * 1.75f).coerceIn(7f, 18.5f)
        val rx = spineRect.centerX()
        val rLeft = rx - ribbonW / 2f
        val rRight = rx + ribbonW / 2f
        val rTop = spineRect.top - 0.6f
        val rBottom = spineRect.top + ribbonH
        val notchDepth = ribbonH * 0.24f

        val path = Path().apply {
            moveTo(rLeft, rTop)
            lineTo(rRight, rTop)
            lineTo(rRight, rBottom)
            lineTo(rx, rBottom - notchDepth)
            lineTo(rLeft, rBottom)
            close()
        }

        // Soft layered cast shadow hugging the spine surface
        val shadowBase = Color.rgb(24, 14, 12)
        canvas.save()
        canvas.translate(0.9f, 1.4f)
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(shadowBase, 34)
                style = Paint.Style.FILL
            }
        )
        canvas.restore()

        canvas.save()
        canvas.translate(0.45f, 0.75f)
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(shadowBase, 52)
                style = Paint.Style.FILL
            }
        )
        canvas.restore()

        // Woven silk ribbon body (deep Venetian crimson with subtle vertical sheen)
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rLeft, rTop, rRight, rBottom,
                    intArrayOf(
                        Color.parseColor("#B83A3A"),
                        Color.parseColor("#A12D2D"),
                        Color.parseColor("#7D1F21")
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                style = Paint.Style.FILL
            }
        )

        // Subtle satin fold sheen along the left woven selvedge & headcap tuck shadow
        canvas.save()
        canvas.clipPath(path)
        val selvedgeW = (ribbonW * 0.18f).coerceAtLeast(0.8f)
        canvas.drawRect(
            rLeft + selvedgeW * 0.5f,
            rTop,
            rLeft + selvedgeW * 1.5f,
            rBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(46, 255, 224, 210)
            }
        )
        canvas.drawRect(
            rLeft,
            rTop,
            rRight,
            rTop + (ribbonH * 0.16f).coerceIn(1.2f, 2.8f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rTop, 0f, rTop + 2.8f,
                    Color.argb(64, 30, 8, 8),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - factor)).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun lighten(color: Int, factor: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
