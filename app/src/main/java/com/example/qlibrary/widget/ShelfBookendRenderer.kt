package com.example.qlibrary.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Editorial vector-quality Canvas renderer for QLibrary shelf bookends.
 * Draws directly in a normalized coordinate space anchored flush on the bottom shelf plank
 * so proportions stay crisp and undistorted across any widget size or Compose preview.
 */
object ShelfBookendRenderer {

    /**
     * Renders a bookend bitmap sized to fit its widget slot while resting flush on the shelf plank.
     */
    fun renderBookendBitmap(
        style: ShelfBookendStyle,
        slotWidthPx: Int,
        slotHeightPx: Int,
        isDarkMode: Boolean
    ): Bitmap {
        val w = slotWidthPx.coerceAtLeast(24)
        val h = slotHeightPx.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBookend(canvas, w.toFloat(), h.toFloat(), style, isDarkMode)
        return bitmap
    }

    /**
     * Draws [style] onto [canvas] inside `[0..widthPx, 0..heightPx]`, resting flush on `y = heightPx`.
     */
    fun drawBookend(
        canvas: Canvas,
        widthPx: Float,
        heightPx: Float,
        style: ShelfBookendStyle,
        isDarkMode: Boolean
    ) {
        if (widthPx <= 2f || heightPx <= 2f) return

        // Logical design box (cx = 0, plankY = 0, object extends upward into negative Y)
        val designW = when (style) {
            ShelfBookendStyle.COLOSSEUM -> 74f
            ShelfBookendStyle.ATREIDES_BULL -> 64f
            ShelfBookendStyle.WORLD_GLOBE, ShelfBookendStyle.DEATH_STAR_GLOBE -> 62f
            ShelfBookendStyle.POTTED_PLANT, ShelfBookendStyle.MANDRAKE -> 52f
            ShelfBookendStyle.ANTIQUE_COLUMN, ShelfBookendStyle.BARAD_DUR -> 50f
            ShelfBookendStyle.AMETHYST_GEODE -> 52f
        }
        val designH = when (style) {
            ShelfBookendStyle.BARAD_DUR -> 108f
            ShelfBookendStyle.ATREIDES_BULL -> 104f
            ShelfBookendStyle.WORLD_GLOBE, ShelfBookendStyle.DEATH_STAR_GLOBE -> 102f
            ShelfBookendStyle.ANTIQUE_COLUMN -> 98f
            ShelfBookendStyle.POTTED_PLANT, ShelfBookendStyle.MANDRAKE -> 96f
            ShelfBookendStyle.AMETHYST_GEODE -> 94f
            ShelfBookendStyle.COLOSSEUM -> 54f
        }

        val scale = minOf((widthPx * 0.98f) / designW, (heightPx * 0.96f) / designH)
        val cx = widthPx / 2f
        val plankY = heightPx

        canvas.save()
        canvas.translate(cx, plankY)
        canvas.scale(scale, scale)

        drawContactShadow(canvas, designW * 0.42f, isDarkMode)

        when (style) {
            ShelfBookendStyle.POTTED_PLANT -> drawPottedPlant(canvas, isDarkMode)
            ShelfBookendStyle.MANDRAKE -> drawMandrake(canvas, isDarkMode)
            ShelfBookendStyle.ANTIQUE_COLUMN -> drawAntiqueColumn(canvas, isDarkMode)
            ShelfBookendStyle.BARAD_DUR -> drawBaradDur(canvas, isDarkMode)
            ShelfBookendStyle.ATREIDES_BULL -> drawAtreidesBull(canvas, isDarkMode)
            ShelfBookendStyle.AMETHYST_GEODE -> drawAmethystGeode(canvas, isDarkMode)
            ShelfBookendStyle.COLOSSEUM -> drawColosseum(canvas, isDarkMode)
            ShelfBookendStyle.WORLD_GLOBE -> drawWorldGlobe(canvas, isDarkMode)
            ShelfBookendStyle.DEATH_STAR_GLOBE -> drawDeathStarGlobe(canvas, isDarkMode)
        }

        canvas.restore()
    }

    private fun drawContactShadow(canvas: Canvas, halfW: Float, isDarkMode: Boolean) {
        val coreAlpha = if (isDarkMode) 96 else 58
        val midAlpha = if (isDarkMode) 42 else 22
        val warmDark = Color.rgb(20, 14, 10)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, -1f, halfW,
                intArrayOf(
                    withAlpha(warmDark, coreAlpha),
                    withAlpha(warmDark, midAlpha),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        canvas.scale(1f, 0.22f)
        canvas.drawCircle(0f, -3.5f, halfW, paint)
        canvas.restore()
    }

    private data class BotanicalLeaf(
        val stemFromX: Float,
        val stemFromY: Float,
        val baseX: Float,
        val baseY: Float,
        val ctrlX: Float,
        val ctrlY: Float,
        val tipX: Float,
        val tipY: Float,
        val halfWidth: Float,
        val fillBase: Int,
        val fillTip: Int,
        val stemColor: Int,
        val veinColor: Int,
        val drawLateralVeins: Boolean = true
    )

    private fun drawBotanicalLeaf(canvas: Canvas, leaf: BotanicalLeaf) {
        // 1. Gently curved petiole emerging from the soil or crown
        val stemCtrlX = (leaf.stemFromX + leaf.baseX) * 0.5f + (leaf.ctrlX - leaf.baseX) * 0.14f
        val stemCtrlY = (leaf.stemFromY + leaf.baseY) * 0.5f - 1.5f
        val stemPath = Path().apply {
            moveTo(leaf.stemFromX, leaf.stemFromY)
            quadTo(stemCtrlX, stemCtrlY, leaf.baseX, leaf.baseY)
        }
        canvas.drawPath(
            stemPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = leaf.stemColor
                style = Paint.Style.STROKE
                strokeWidth = (leaf.halfWidth * 0.24f).coerceIn(1.0f, 1.85f)
                strokeCap = Paint.Cap.ROUND
            }
        )

        // 2. Organic asymmetric tapered leaf blade built around the quadratic midrib
        val dx = leaf.tipX - leaf.baseX
        val dy = leaf.tipY - leaf.baseY
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len

        // Sample points along the curved midrib (t = 0.34 belly, t = 0.72 upper taper)
        fun midribX(t: Float): Float {
            val u = 1f - t
            return u * u * leaf.baseX + 2f * u * t * leaf.ctrlX + t * t * leaf.tipX
        }
        fun midribY(t: Float): Float {
            val u = 1f - t
            return u * u * leaf.baseY + 2f * u * t * leaf.ctrlY + t * t * leaf.tipY
        }

        val b1x = midribX(0.32f)
        val b1y = midribY(0.32f)
        val b2x = midribX(0.70f)
        val b2y = midribY(0.70f)
        val w = leaf.halfWidth

        val bladePath = Path().apply {
            moveTo(leaf.baseX, leaf.baseY)
            // Left margin (slightly fuller belly for natural asymmetry)
            cubicTo(
                b1x + nx * w * 1.18f, b1y + ny * w * 1.18f,
                b2x + nx * w * 0.54f, b2y + ny * w * 0.54f,
                leaf.tipX, leaf.tipY
            )
            // Right margin returning to leaf base
            cubicTo(
                b2x - nx * w * 0.46f, b2y - ny * w * 0.46f,
                b1x - nx * w * 1.06f, b1y - ny * w * 1.06f,
                leaf.baseX, leaf.baseY
            )
            close()
        }

        // Base-to-tip botanical pigment gradient
        val bladePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                leaf.baseX, leaf.baseY, leaf.tipX, leaf.tipY,
                leaf.fillBase,
                leaf.fillTip,
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        canvas.drawPath(bladePath, bladePaint)

        // Folded half-blade shading along the curved midrib for gentle botanical volume
        val shadeHalfPath = Path().apply {
            moveTo(leaf.baseX, leaf.baseY)
            quadTo(leaf.ctrlX, leaf.ctrlY, leaf.tipX, leaf.tipY)
            cubicTo(
                b2x - nx * w * 0.46f, b2y - ny * w * 0.46f,
                b1x - nx * w * 1.06f, b1y - ny * w * 1.06f,
                leaf.baseX, leaf.baseY
            )
            close()
        }
        canvas.save()
        canvas.clipPath(bladePath)
        canvas.drawPath(
            shadeHalfPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(38, 16, 30, 18)
                style = Paint.Style.FILL
            }
        )

        // Delicate curved central midrib tapering before the tip
        val midEndX = midribX(0.84f)
        val midEndY = midribY(0.84f)
        val midCtrlX = (leaf.baseX + leaf.ctrlX) * 0.5f * 0.4f + leaf.ctrlX * 0.6f
        val midCtrlY = (leaf.baseY + leaf.ctrlY) * 0.5f * 0.4f + leaf.ctrlY * 0.6f
        val veinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = leaf.veinColor
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.14f).coerceIn(0.65f, 1.05f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(
            Path().apply {
                moveTo(leaf.baseX, leaf.baseY)
                quadTo(midCtrlX, midCtrlY, midEndX, midEndY)
            },
            veinPaint
        )

        // Subtle lateral vein wisps on larger foreground leaves
        if (leaf.drawLateralVeins && w >= 4.4f) {
            val sideVeinPaint = Paint(veinPaint).apply {
                strokeWidth = (w * 0.09f).coerceIn(0.45f, 0.7f)
                color = withAlpha(leaf.veinColor, (Color.alpha(leaf.veinColor) * 0.62f).toInt())
            }
            for (t in floatArrayOf(0.32f, 0.56f)) {
                val vx = midribX(t)
                val vy = midribY(t)
                val tipT = (t + 0.20f).coerceAtMost(0.86f)
                val tx = midribX(tipT)
                val ty = midribY(tipT)
                val span = w * (1f - t * 0.55f) * 0.66f
                canvas.drawLine(vx, vy, tx + nx * span, ty + ny * span, sideVeinPaint)
                canvas.drawLine(vx, vy, tx - nx * span * 0.9f, ty - ny * span * 0.9f, sideVeinPaint)
            }
        }
        canvas.restore()
    }

    private fun drawTerracottaPot(canvas: Canvas, isDarkMode: Boolean) {
        val potTopW = 35f
        val potBotW = 24f
        val potH = 33f
        val potTopY = -potH

        // Dark recessed interior soil bed just behind the lip
        canvas.drawOval(
            RectF(-potTopW / 2f + 1.5f, potTopY - 1.4f, potTopW / 2f - 1.5f, potTopY + 3.2f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#352419") }
        )

        // Matte unglazed terracotta body
        val potPath = Path().apply {
            moveTo(-potTopW / 2f, potTopY + 6.8f)
            lineTo(potTopW / 2f, potTopY + 6.8f)
            lineTo(potBotW / 2f, 0f)
            lineTo(-potBotW / 2f, 0f)
            close()
        }
        val potPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -potTopW / 2f, potTopY, potTopW / 2f, potTopY,
                intArrayOf(
                    Color.parseColor("#B36748"),
                    Color.parseColor("#CE8462"),
                    Color.parseColor("#A4593B"),
                    Color.parseColor("#753B25")
                ),
                floatArrayOf(0f, 0.30f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(potPath, potPaint)

        // Soft cast shadow directly beneath the flared pot collar
        canvas.save()
        canvas.clipPath(potPath)
        canvas.drawRect(
            -potTopW / 2f,
            potTopY + 6.8f,
            potTopW / 2f,
            potTopY + 11.4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, potTopY + 6.8f, 0f, potTopY + 11.4f,
                    Color.argb(68, 42, 16, 8),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Subtle unglazed mineral patina bands on clay body
        canvas.drawLine(
            -potTopW * 0.36f, potTopY + 18f, potTopW * 0.22f, potTopY + 18.6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(24, 245, 224, 205)
                strokeWidth = 1.2f
                strokeCap = Paint.Cap.ROUND
            }
        )
        canvas.restore()

        // Flared matte terracotta rim with subtle top highlight
        val rimRect = RectF(-potTopW / 2f - 2.0f, potTopY, potTopW / 2f + 2.0f, potTopY + 7.4f)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rimRect.left, potTopY, rimRect.right, potTopY,
                intArrayOf(
                    Color.parseColor("#BE7150"),
                    Color.parseColor("#D8906D"),
                    Color.parseColor("#AA5E40"),
                    Color.parseColor("#834229")
                ),
                floatArrayOf(0f, 0.32f, 0.74f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rimRect, 2.0f, 2.0f, rimPaint)

        // Soft top-edge clay highlight (slightly lifted in dark mode for crisp silhouette)
        canvas.drawLine(
            rimRect.left + 2.2f, potTopY + 0.8f, rimRect.right - 2.2f, potTopY + 0.8f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(if (isDarkMode) 56 else 44, 255, 232, 214)
                strokeWidth = 0.85f
                strokeCap = Paint.Cap.ROUND
            }
        )
    }

    private fun drawPottedPlant(canvas: Canvas, isDarkMode: Boolean) {
        val potTopY = -33f
        val stemDark = Color.parseColor("#335136")
        val stemMid = Color.parseColor("#426645")
        val veinSoft = Color.argb(74, 228, 240, 214)
        val veinBright = Color.argb(92, 238, 246, 224)

        // Back foliage layer (deeper muted forest greens for botanical depth)
        val backLeaves = listOf(
            BotanicalLeaf(
                stemFromX = -5f, stemFromY = potTopY + 1f,
                baseX = -8f, baseY = potTopY - 8f,
                ctrlX = -17f, ctrlY = potTopY - 24f,
                tipX = -23.5f, tipY = potTopY - 36f,
                halfWidth = 5.4f,
                fillBase = Color.parseColor("#355639"),
                fillTip = Color.parseColor("#4B734E"),
                stemColor = stemDark,
                veinColor = veinSoft,
                drawLateralVeins = false
            ),
            BotanicalLeaf(
                stemFromX = 5f, stemFromY = potTopY + 1f,
                baseX = 7.5f, baseY = potTopY - 9f,
                ctrlX = 17.5f, ctrlY = potTopY - 23f,
                tipX = 23f, tipY = potTopY - 34f,
                halfWidth = 5.2f,
                fillBase = Color.parseColor("#315036"),
                fillTip = Color.parseColor("#466D49"),
                stemColor = stemDark,
                veinColor = veinSoft,
                drawLateralVeins = false
            ),
            BotanicalLeaf(
                stemFromX = -2f, stemFromY = potTopY + 1f,
                baseX = -3.5f, baseY = potTopY - 12f,
                ctrlX = -10.5f, ctrlY = potTopY - 36f,
                tipX = -7.5f, tipY = potTopY - 58f,
                halfWidth = 5.8f,
                fillBase = Color.parseColor("#3D6442"),
                fillTip = Color.parseColor("#5C8A5F"),
                stemColor = stemDark,
                veinColor = veinSoft
            ),
            BotanicalLeaf(
                stemFromX = 2.5f, stemFromY = potTopY + 1f,
                baseX = 4f, baseY = potTopY - 11f,
                ctrlX = 11.5f, ctrlY = potTopY - 34f,
                tipX = 12f, tipY = potTopY - 54f,
                halfWidth = 5.6f,
                fillBase = Color.parseColor("#385D3D"),
                fillTip = Color.parseColor("#548057"),
                stemColor = stemDark,
                veinColor = veinSoft
            )
        )
        for (leaf in backLeaves) {
            drawBotanicalLeaf(canvas, leaf)
        }

        // Foreground foliage layer (warmer sunlit sage & eucalyptus blades)
        val frontLeaves = listOf(
            BotanicalLeaf(
                stemFromX = -4f, stemFromY = potTopY + 1f,
                baseX = -6.5f, baseY = potTopY - 5f,
                ctrlX = -15.5f, ctrlY = potTopY - 15f,
                tipX = -22f, tipY = potTopY - 17.5f,
                halfWidth = 4.9f,
                fillBase = Color.parseColor("#4A754D"),
                fillTip = Color.parseColor("#6E9E6E"),
                stemColor = stemMid,
                veinColor = veinBright
            ),
            BotanicalLeaf(
                stemFromX = 0f, stemFromY = potTopY + 1f,
                baseX = -0.5f, baseY = potTopY - 10f,
                ctrlX = -3.5f, ctrlY = potTopY - 30f,
                tipX = 2.5f, tipY = potTopY - 50f,
                halfWidth = 5.2f,
                fillBase = Color.parseColor("#4F7D53"),
                fillTip = Color.parseColor("#77A876"),
                stemColor = stemMid,
                veinColor = veinBright
            ),
            BotanicalLeaf(
                stemFromX = 3f, stemFromY = potTopY + 1f,
                baseX = 5.5f, baseY = potTopY - 6f,
                ctrlX = 14f, ctrlY = potTopY - 17f,
                tipX = 19.5f, tipY = potTopY - 21f,
                halfWidth = 4.8f,
                fillBase = Color.parseColor("#46704A"),
                fillTip = Color.parseColor("#69986A"),
                stemColor = stemMid,
                veinColor = veinBright
            )
        )
        for (leaf in frontLeaves) {
            drawBotanicalLeaf(canvas, leaf)
        }

        // Potting soil mound behind the pot lip
        canvas.drawArc(
            RectF(-15.5f, potTopY - 3.0f, 15.5f, potTopY + 3.2f),
            180f, 180f, true,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#463122") }
        )

        drawTerracottaPot(canvas, isDarkMode)

        // Small organic foreground leaf arching delicately over the right terracotta rim
        drawBotanicalLeaf(
            canvas,
            BotanicalLeaf(
                stemFromX = 7.5f, stemFromY = potTopY + 0.5f,
                baseX = 10.5f, baseY = potTopY - 1.5f,
                ctrlX = 16.5f, ctrlY = potTopY - 2.0f,
                tipX = 20.5f, tipY = potTopY + 5.2f,
                halfWidth = 3.5f,
                fillBase = Color.parseColor("#548157"),
                fillTip = Color.parseColor("#7BAA79"),
                stemColor = stemMid,
                veinColor = veinBright,
                drawLateralVeins = false
            )
        )
    }

    private fun drawMandrake(canvas: Canvas, isDarkMode: Boolean) {
        val potTopY = -33f
        val crownY = -65.5f
        val stemCol = Color.parseColor("#355237")
        val veinCol = Color.argb(80, 232, 240, 214)

        // Botanical herb crown of organically arched, tapered leaves emerging from the root crown
        val crownLeaves = listOf(
            BotanicalLeaf(
                stemFromX = -2.5f, stemFromY = crownY + 2f,
                baseX = -5.5f, baseY = crownY - 2f,
                ctrlX = -15f, ctrlY = crownY - 9f,
                tipX = -22f, tipY = crownY - 10f,
                halfWidth = 4.2f,
                fillBase = Color.parseColor("#355739"),
                fillTip = Color.parseColor("#4F7850"),
                stemColor = stemCol,
                veinColor = veinCol,
                drawLateralVeins = false
            ),
            BotanicalLeaf(
                stemFromX = 2.5f, stemFromY = crownY + 2f,
                baseX = 5.5f, baseY = crownY - 2f,
                ctrlX = 14.5f, ctrlY = crownY - 8.5f,
                tipX = 21.5f, tipY = crownY - 9f,
                halfWidth = 4.1f,
                fillBase = Color.parseColor("#315135"),
                fillTip = Color.parseColor("#49714B"),
                stemColor = stemCol,
                veinColor = veinCol,
                drawLateralVeins = false
            ),
            BotanicalLeaf(
                stemFromX = -1.5f, stemFromY = crownY + 2f,
                baseX = -3.2f, baseY = crownY - 4f,
                ctrlX = -10.5f, ctrlY = crownY - 16f,
                tipX = -12.5f, tipY = crownY - 24.5f,
                halfWidth = 4.7f,
                fillBase = Color.parseColor("#426A46"),
                fillTip = Color.parseColor("#639162"),
                stemColor = stemCol,
                veinColor = veinCol
            ),
            BotanicalLeaf(
                stemFromX = 1.5f, stemFromY = crownY + 2f,
                baseX = 3.5f, baseY = crownY - 3.5f,
                ctrlX = 10f, ctrlY = crownY - 15.5f,
                tipX = 13f, tipY = crownY - 23f,
                halfWidth = 4.5f,
                fillBase = Color.parseColor("#3C6240"),
                fillTip = Color.parseColor("#5C875C"),
                stemColor = stemCol,
                veinColor = veinCol
            ),
            BotanicalLeaf(
                stemFromX = 0f, stemFromY = crownY + 2f,
                baseX = -0.6f, baseY = crownY - 4.5f,
                ctrlX = -2.2f, ctrlY = crownY - 17f,
                tipX = 1.5f, tipY = crownY - 27.5f,
                halfWidth = 4.8f,
                fillBase = Color.parseColor("#4B764E"),
                fillTip = Color.parseColor("#73A270"),
                stemColor = stemCol,
                veinColor = veinCol
            ),
            BotanicalLeaf(
                stemFromX = 1.0f, stemFromY = crownY + 1.5f,
                baseX = 2.5f, baseY = crownY - 2.5f,
                ctrlX = 6.5f, ctrlY = crownY - 10.5f,
                tipX = 5.5f, tipY = crownY - 17.5f,
                halfWidth = 3.4f,
                fillBase = Color.parseColor("#558458"),
                fillTip = Color.parseColor("#80AE7B"),
                stemColor = stemCol,
                veinColor = veinCol,
                drawLateralVeins = false
            )
        )
        for (leaf in crownLeaves) {
            drawBotanicalLeaf(canvas, leaf)
        }

        // Dark soil mound peeking above the terracotta pot rim
        val soilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, potTopY - 4.5f, 0f, potTopY + 2f,
                Color.parseColor("#493222"),
                Color.parseColor("#2A1B12"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawArc(
            RectF(-16f, potTopY - 4.4f, 16f, potTopY + 3.4f),
            180f, 180f, true, soilPaint
        )

        // Sculpted gnarled root arms (tapered organic root tendrils instead of plain ovals)
        val leftArmPath = Path().apply {
            moveTo(-10.5f, -45.5f)
            cubicTo(-15.5f, -45.0f, -18.5f, -41.5f, -19.2f, -36.8f)
            quadTo(-16.8f, -36.5f, -15.4f, -39.2f)
            cubicTo(-14.2f, -41.0f, -12.0f, -40.8f, -9.8f, -40.2f)
            close()
        }
        canvas.drawPath(leftArmPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#BC9463") })

        val rightArmPath = Path().apply {
            moveTo(10.5f, -45.2f)
            cubicTo(15.2f, -44.2f, 18.2f, -40.5f, 18.8f, -36.2f)
            quadTo(16.4f, -36.0f, 15.0f, -38.8f)
            cubicTo(13.8f, -40.5f, 11.8f, -40.6f, 9.8f, -40.0f)
            close()
        }
        canvas.drawPath(rightArmPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#8F693E") })

        // Main bulbous mandrake root body & carved figurine head
        val rootPath = Path().apply {
            moveTo(-12.2f, potTopY + 1.5f)
            cubicTo(-15.0f, -40.5f, -13.2f, -46.8f, -10.4f, -49.5f)
            cubicTo(-14.2f, -53.2f, -14.0f, -63.8f, -6.8f, -66.6f)
            quadTo(0f, -68.6f, 6.8f, -66.4f)
            cubicTo(14.0f, -63.6f, 14.2f, -53.2f, 10.4f, -49.5f)
            cubicTo(13.2f, -46.8f, 14.8f, -40.5f, 12.2f, potTopY + 1.5f)
            close()
        }
        val rootPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -14.5f, -52f, 14.5f, -48f,
                intArrayOf(
                    Color.parseColor("#BA9364"),
                    Color.parseColor("#DAC095"),
                    Color.parseColor("#AC8252"),
                    Color.parseColor("#75522F")
                ),
                floatArrayOf(0f, 0.30f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(rootPath, rootPaint)

        // Subtle crown recess shadow beneath the herb stems
        canvas.drawOval(
            RectF(-7.6f, -67.8f, 7.6f, -64.0f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(54, 48, 32, 16) }
        )

        // Botanical engraving bark creases & gnarled root fibers
        val barkInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(82, 74, 47, 22)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(Path().apply {
            moveTo(-9.5f, -44.2f)
            quadTo(-4.5f, -42.4f, 1.2f, -43.8f)
            moveTo(3.0f, -39.8f)
            quadTo(7.2f, -38.4f, 10.2f, -40.4f)
            moveTo(-10.2f, -37.6f)
            quadTo(-6.2f, -36.2f, -3.2f, -37.8f)
            moveTo(-5.8f, -48.5f)
            quadTo(0f, -47.4f, 5.4f, -48.6f)
            // Fine vertical rootlet fiber strokes near soil
            moveTo(-6.5f, -35.5f)
            quadTo(-7.2f, -33.2f, -8.0f, -31.8f)
            moveTo(4.2f, -36.0f)
            quadTo(5.0f, -33.5f, 5.8f, -31.8f)
        }, barkInk)

        // Subtle warm terracotta-clay figurine cheek contour (very faint engraving shading, no anime blush)
        val cheekShade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(30, 112, 68, 36)
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(RectF(-10.2f, -55.0f, -6.4f, -51.6f), 20f, 115f, false, cheekShade)
        canvas.drawArc(RectF(6.4f, -55.0f, 10.2f, -51.6f), 45f, 115f, false, cheekShade)

        // Tasteful woodcut / botanical figurine face: small matte espresso ink eyes & arched brows
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A1B11") }
        canvas.drawCircle(-4.4f, -56.2f, 1.42f, eyePaint)
        canvas.drawCircle(4.4f, -56.2f, 1.42f, eyePaint)

        // Subtle matte carved eyelid sheen (replaces oversized anime white glints)
        val eyeMatteCatch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(92, 232, 212, 184) }
        canvas.drawCircle(-4.8f, -56.65f, 0.38f, eyeMatteCatch)
        canvas.drawCircle(4.0f, -56.65f, 0.38f, eyeMatteCatch)

        // Expressive botanical-engraving furrowed eyebrows (soft curved arcs)
        val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4D3119")
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(Path().apply {
            moveTo(-7.2f, -59.6f)
            quadTo(-4.8f, -59.5f, -2.5f, -58.3f)
            moveTo(7.2f, -59.6f)
            quadTo(4.8f, -59.5f, 2.5f, -58.3f)
        }, browPaint)

        // Petite carved figurine surprised mouth (understated woodcut mark)
        canvas.drawOval(
            RectF(-1.55f, -53.6f, 1.55f, -50.2f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4A2B18") }
        )
        canvas.drawArc(
            RectF(-2.1f, -53.6f, 2.1f, -49.9f),
            40f, 100f, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(95, 230, 206, 170)
                style = Paint.Style.STROKE
                strokeWidth = 0.65f
                strokeCap = Paint.Cap.ROUND
            }
        )

        // Shared matte terracotta pot in foreground
        drawTerracottaPot(canvas, isDarkMode)

        // Subtle potting soil crumbs resting on rim
        val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3E291A") }
        canvas.drawCircle(-10.2f, potTopY + 0.6f, 0.9f, speckPaint)
        canvas.drawCircle(9.2f, potTopY + 0.7f, 0.8f, speckPaint)
    }

    private fun drawAntiqueColumn(canvas: Canvas, isDarkMode: Boolean) {
        val totalH = 94f
        val topY = -totalH

        // Warm honed travertine / limestone shading
        val stonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -20f, 0f, 20f, 0f,
                intArrayOf(
                    Color.parseColor("#C7BFB2"),
                    Color.parseColor("#EDE7DC"),
                    Color.parseColor("#D5CEC0"),
                    Color.parseColor("#9B9385")
                ),
                floatArrayOf(0f, 0.30f, 0.74f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDarkMode) 64 else 46, 36, 30, 22)
        }
        val rimHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDarkMode) 76 else 64, 255, 252, 244)
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            strokeCap = Paint.Cap.ROUND
        }

        // Attic base: plinth + lower torus + scotia + upper torus
        canvas.drawRoundRect(RectF(-19.5f, -7.2f, 19.5f, 0f), 1.4f, 1.4f, stonePaint)
        canvas.drawRoundRect(RectF(-16.2f, -11.6f, 16.2f, -7.0f), 2.2f, 2.2f, stonePaint)
        canvas.drawRoundRect(RectF(-14.6f, -15.2f, 14.6f, -11.4f), 1.6f, 1.6f, stonePaint)

        // Tapered shaft with subtle classical entasis (gentle convex swelling)
        val shaftPath = Path().apply {
            moveTo(-13.2f, -15.0f)
            quadTo(-13.1f, -46f, -11.6f, topY + 16.5f)
            lineTo(11.6f, topY + 16.5f)
            quadTo(13.1f, -46f, 13.2f, -15.0f)
            close()
        }
        canvas.drawPath(shaftPath, stonePaint)

        // 5 classical recessed flutes with rounded apophyge ends & directional shading
        val fluteCenters = floatArrayOf(-8.4f, -4.2f, 0f, 4.2f, 8.4f)
        for (i in fluteCenters.indices) {
            val fx = fluteCenters[i]
            val fluteW = if (i == 0 || i == 4) 1.75f else 2.25f
            val fRect = RectF(fx - fluteW / 2f, topY + 19.5f, fx + fluteW / 2f, -18.2f)
            val depthAlpha = when (i) {
                0 -> 28
                1 -> 34
                2 -> 40
                3 -> 48
                else -> 54
            }
            val fPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    fRect.left, 0f, fRect.right, 0f,
                    intArrayOf(
                        Color.argb(depthAlpha, 44, 38, 28),
                        Color.argb((depthAlpha * 0.35f).toInt(), 44, 38, 28),
                        Color.argb(if (i <= 2) 52 else 28, 255, 252, 245)
                    ),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(fRect, fluteW * 0.5f, fluteW * 0.5f, fPaint)
        }

        // Whisper-subtle travertine mineral vein wisps across shaft
        canvas.save()
        canvas.clipPath(shaftPath)
        val veinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(24, 96, 86, 72)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        canvas.drawPath(Path().apply {
            moveTo(-12f, -52f)
            quadTo(-2f, -49f, 9f, -54f)
            moveTo(-8f, -29f)
            quadTo(3f, -27f, 12f, -31f)
        }, veinPaint)
        canvas.restore()

        // Necking astragal collar ring
        canvas.drawRoundRect(RectF(-12.6f, topY + 14.5f, 12.6f, topY + 17.0f), 1.2f, 1.2f, stonePaint)

        // Sculpted curved Doric echinus & abacus capital
        val echinusPath = Path().apply {
            moveTo(-12.0f, topY + 14.8f)
            quadTo(-16.2f, topY + 12.2f, -17.6f, topY + 7.6f)
            lineTo(17.6f, topY + 7.6f)
            quadTo(16.2f, topY + 12.2f, 12.0f, topY + 14.8f)
            close()
        }
        canvas.drawPath(echinusPath, stonePaint)
        canvas.drawRoundRect(RectF(-20.2f, topY, 20.2f, topY + 7.8f), 1.6f, 1.6f, stonePaint)

        // Architectural undercut shadows & crisp upper bevel catchlights
        canvas.drawRect(-12.4f, topY + 16.8f, 12.4f, topY + 18.2f, shadePaint)
        canvas.drawRect(-17.4f, topY + 7.6f, 17.4f, topY + 9.0f, shadePaint)
        canvas.drawRect(-14.4f, -15.2f, 14.4f, -13.9f, shadePaint)
        canvas.drawRect(-16.0f, -11.7f, 16.0f, -10.6f, shadePaint)
        canvas.drawRect(-19.0f, -7.4f, 19.0f, -6.4f, shadePaint)

        canvas.drawLine(-19.0f, topY + 0.8f, 19.0f, topY + 0.8f, rimHighlight)
        canvas.drawLine(-15.0f, -11.2f, 10.0f, -11.2f, rimHighlight)
    }

    private fun drawBaradDur(canvas: Canvas, isDarkMode: Boolean) {
        val eyeY = -91.0f

        // Restrained furnace-ember glow around the Eye (no loud airbrushed smudge)
        val outerHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, eyeY, 15.5f,
                intArrayOf(
                    Color.argb(if (isDarkMode) 150 else 124, 245, 138, 32),
                    Color.argb(if (isDarkMode) 76 else 58, 214, 62, 12),
                    Color.argb(18, 140, 22, 4),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.08f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, eyeY, 15.5f, outerHaloPaint)

        // Wrought-iron / obsidian stone tones (slightly lifted cool edge contrast in dark mode)
        val towerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -19f, 0f, 19f, 0f,
                intArrayOf(
                    Color.parseColor(if (isDarkMode) "#252931" else "#1D2026"),
                    Color.parseColor(if (isDarkMode) "#464D5A" else "#3C424D"),
                    Color.parseColor("#252932"),
                    Color.parseColor("#13151A")
                ),
                floatArrayOf(0f, 0.28f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val darkFlankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -21f, 0f, 21f, 0f,
                intArrayOf(
                    Color.parseColor(if (isDarkMode) "#1E2229" else "#171A20"),
                    Color.parseColor(if (isDarkMode) "#373D47" else "#2E333C"),
                    Color.parseColor("#101217")
                ),
                floatArrayOf(0f, 0.34f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        // Broad stepped obsidian fortress plinth
        canvas.drawPath(Path().apply {
            moveTo(-21.0f, 0f)
            lineTo(-19.2f, -13.5f)
            lineTo(-15.8f, -23.5f)
            lineTo(-14.2f, -28f)
            lineTo(14.6f, -28f)
            lineTo(15.6f, -23f)
            lineTo(19.6f, -14.2f)
            lineTo(21.2f, 0f)
            close()
        }, darkFlankPaint)

        // Asymmetric gothic flying buttresses (subtle sculpted height variations so it feels wrought, not mirrored)
        val buttressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Left buttresses (catch cool key light)
        buttressPaint.color = Color.parseColor(if (isDarkMode) "#373D48" else "#2E333D")
        canvas.drawPath(Path().apply {
            moveTo(-12f, -1.5f)
            lineTo(-22.2f, -1.5f)
            lineTo(-19.2f, -19.5f)
            lineTo(-16.2f, -29.2f)
            lineTo(-14.8f, -21.5f)
            lineTo(-10.8f, -34.5f)
            close()
        }, buttressPaint)
        buttressPaint.color = Color.parseColor(if (isDarkMode) "#3C434F" else "#333944")
        canvas.drawPath(Path().apply {
            moveTo(-8.8f, -30f)
            lineTo(-16.6f, -32.2f)
            lineTo(-14.2f, -48.5f)
            lineTo(-12.9f, -55.8f)
            lineTo(-10.5f, -46.5f)
            lineTo(-7.8f, -58.5f)
            close()
        }, buttressPaint)
        buttressPaint.color = Color.parseColor(if (isDarkMode) "#424956" else "#383F4B")
        canvas.drawPath(Path().apply {
            moveTo(-6.4f, -56f)
            lineTo(-12.8f, -58.2f)
            lineTo(-11.2f, -73.2f)
            lineTo(-9.6f, -77.6f)
            lineTo(-7.4f, -69.2f)
            close()
        }, buttressPaint)

        // Right buttresses (deeper shadow side, subtly varied ridge heights)
        buttressPaint.color = Color.parseColor("#171A21")
        canvas.drawPath(Path().apply {
            moveTo(12f, -1.5f)
            lineTo(22.0f, -1.5f)
            lineTo(19.4f, -18.5f)
            lineTo(16.6f, -27.2f)
            lineTo(14.9f, -20.5f)
            lineTo(11.0f, -33.2f)
            close()
        }, buttressPaint)
        buttressPaint.color = Color.parseColor("#191D24")
        canvas.drawPath(Path().apply {
            moveTo(8.8f, -30f)
            lineTo(16.4f, -31.8f)
            lineTo(14.4f, -47.2f)
            lineTo(13.0f, -54.0f)
            lineTo(10.6f, -45.5f)
            lineTo(7.9f, -57.2f)
            close()
        }, buttressPaint)
        buttressPaint.color = Color.parseColor("#1C2028")
        canvas.drawPath(Path().apply {
            moveTo(6.4f, -56f)
            lineTo(12.6f, -57.8f)
            lineTo(11.0f, -72.0f)
            lineTo(9.5f, -76.2f)
            lineTo(7.3f, -68.5f)
            close()
        }, buttressPaint)

        // Central tapered spire core
        canvas.drawPath(Path().apply {
            moveTo(-14.2f, 0f)
            lineTo(-11.2f, -30f)
            lineTo(-9.2f, -56f)
            lineTo(-8.0f, -80f)
            lineTo(8.0f, -80f)
            lineTo(9.2f, -56f)
            lineTo(11.2f, -30f)
            lineTo(14.2f, 0f)
            close()
        }, towerPaint)

        // Stepped battlements & undercut shadows
        val tierPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(if (isDarkMode) "#333944" else "#2B3039")
        }
        val tierShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(96, 0, 0, 0) }
        val tiers = arrayOf(
            floatArrayOf(-27f, 15.2f, 3.0f),
            floatArrayOf(-53f, 12.0f, 2.8f),
            floatArrayOf(-76f, 10.4f, 3.2f)
        )
        for (t in tiers) {
            val ty = t[0]
            val tw = t[1]
            val th = t[2]
            canvas.drawRoundRect(RectF(-tw, ty, tw, ty + th), 0.7f, 0.7f, tierPaint)
            canvas.drawRect(-tw + 1f, ty + th, tw - 1f, ty + th + 1.4f, tierShadePaint)
        }

        // Central vertical gothic spine rib
        val ribPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -2.4f, 0f, 2.4f, 0f,
                intArrayOf(
                    Color.parseColor(if (isDarkMode) "#555D6E" else "#484F5D"),
                    Color.parseColor("#2E333D"),
                    Color.parseColor("#14171D")
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(Path().apply {
            moveTo(-2.4f, 0f)
            lineTo(-1.6f, -78f)
            lineTo(0f, -81f)
            lineTo(1.6f, -78f)
            lineTo(2.4f, 0f)
            close()
        }, ribPaint)

        // Crisp cool-slate architectural rim highlights (keeps dark silhouette legible in dark mode)
        val edgeHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDarkMode) 94 else 52, 178, 190, 210)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(-19.0f, -14f, -16.2f, -29.0f, edgeHighlightPaint)
        canvas.drawLine(-14.2f, -48.5f, -12.9f, -55.5f, edgeHighlightPaint)
        canvas.drawLine(-11.2f, -73f, -9.6f, -77.5f, edgeHighlightPaint)

        // Subtle recessed forge slit near base
        val slitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, -15f, 0f, -6.5f,
                intArrayOf(
                    Color.parseColor("#F59A28"),
                    Color.parseColor("#CF3C0D"),
                    Color.parseColor("#5C1004")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(-1.05f, -15.0f, 1.05f, -7.2f), 0.9f, 0.9f, slitPaint)

        // Twin curved obsidian horns framing the Eye
        val hornPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hornRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(162, 248, 128, 38)
            style = Paint.Style.STROKE
            strokeWidth = 0.95f
            strokeCap = Paint.Cap.ROUND
        }
        for (side in floatArrayOf(-1f, 1f)) {
            hornPaint.color = Color.parseColor(
                if (side < 0f) {
                    if (isDarkMode) "#333944" else "#2A2F38"
                } else {
                    "#191C23"
                }
            )
            canvas.drawPath(Path().apply {
                moveTo(side * 4.4f, -78f)
                lineTo(side * 10.6f, -78f)
                quadTo(side * 12.0f, -91.5f, side * 7.6f, -105.0f)
                quadTo(side * 8.0f, -92.5f, side * 5.0f, -83f)
                close()
            }, hornPaint)

            canvas.drawPath(Path().apply {
                moveTo(side * 5.3f, -83.5f)
                quadTo(side * 7.9f, -92.5f, side * 7.6f, -104.0f)
            }, hornRimPaint)
        }

        // Subtle ember catch on crown beneath the Eye
        val crownGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, -80f, 8.2f,
                Color.argb(92, 245, 112, 22),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(-9.5f, -84.5f, 9.5f, -75.5f, crownGlowPaint)

        // Concentrated Eye of Sauron (almond ember flame + vertical obsidian slit pupil)
        canvas.save()
        canvas.translate(0f, eyeY)

        val eyePath = Path().apply {
            moveTo(-7.2f, 0f)
            quadTo(0f, -5.3f, 7.2f, 0f)
            quadTo(0f, 5.3f, -7.2f, 0f)
            close()
        }
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 7.4f,
                intArrayOf(
                    Color.parseColor("#FFF0AE"),
                    Color.parseColor("#F5A21B"),
                    Color.parseColor("#D63806"),
                    Color.parseColor("#6B0C02")
                ),
                floatArrayOf(0.08f, 0.34f, 0.70f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(eyePath, eyePaint)
        canvas.drawPath(
            eyePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(145, 255, 222, 132)
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
            }
        )

        // Vertical black slit pupil
        canvas.drawPath(Path().apply {
            moveTo(0f, -3.5f)
            quadTo(1.25f, 0f, 0f, 3.5f)
            quadTo(-1.25f, 0f, 0f, -3.5f)
            close()
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0403") })

        canvas.restore()
    }

    private fun drawAtreidesBull(canvas: Canvas, isDarkMode: Boolean) {
        val pedTopY = -39.0f

        // Sober dark basalt monolith pedestal (lifted gently in dark mode so outline stays crisp)
        val stonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -22f, 0f, 22f, 0f,
                intArrayOf(
                    Color.parseColor(if (isDarkMode) "#33312F" else "#282726"),
                    Color.parseColor(if (isDarkMode) "#54504B" else "#474440"),
                    Color.parseColor(if (isDarkMode) "#393633" else "#2F2D2A"),
                    Color.parseColor(if (isDarkMode) "#22201E" else "#1B1A19")
                ),
                floatArrayOf(0f, 0.30f, 0.70f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        // Stepped plinth foot
        canvas.drawRoundRect(RectF(-23.0f, -5.2f, 23.0f, 0f), 1.3f, 1.3f, stonePaint)
        canvas.drawRoundRect(RectF(-19.2f, -8.8f, 19.2f, -5.0f), 1.1f, 1.1f, stonePaint)

        // Monolithic pedestal shaft
        canvas.drawPath(Path().apply {
            moveTo(-16.8f, -8.6f)
            lineTo(-15.6f, pedTopY + 4.6f)
            lineTo(15.6f, pedTopY + 4.6f)
            lineTo(16.8f, -8.6f)
            close()
        }, stonePaint)

        // Recessed antique-bronze inlay frame on pedestal front
        canvas.drawRect(
            -11.8f, -31.2f, 11.8f, -12.4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(74, 186, 146, 86)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
        )

        // Subtle engraved Atreides chevron crest
        canvas.drawPath(Path().apply {
            moveTo(-5.2f, -24.2f)
            lineTo(0f, -19.2f)
            lineTo(5.2f, -24.2f)
            moveTo(-3.0f, -26.2f)
            lineTo(0f, -23.2f)
            lineTo(3.0f, -26.2f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(86, 204, 166, 102)
            style = Paint.Style.STROKE
            strokeWidth = 0.95f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        })

        // Top cornice cap + understated antique bronze edge catch
        canvas.drawRoundRect(RectF(-20.6f, pedTopY, 20.6f, pedTopY + 4.8f), 1.3f, 1.3f, stonePaint)
        canvas.drawRect(
            -19.8f, pedTopY, 19.8f, pedTopY + 0.9f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(if (isDarkMode) 96 else 78, 222, 184, 120) }
        )

        // Undercut shadow creases on pedestal steps
        val pedShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(84, 0, 0, 0) }
        canvas.drawRect(-16.4f, pedTopY + 4.7f, 16.4f, pedTopY + 6.0f, pedShadePaint)
        canvas.drawRect(-19.0f, -9.0f, 19.0f, -8.0f, pedShadePaint)
        canvas.drawRect(-22.5f, -5.4f, 22.5f, -4.5f, pedShadePaint)

        // Lost-wax patinated antique bronze shader (restrained warm patina, less garish yellow)
        val bronzePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -25f, -96f, 24f, -40f,
                intArrayOf(
                    Color.parseColor("#E1BD7A"),
                    Color.parseColor("#B88547"),
                    Color.parseColor("#764D26"),
                    Color.parseColor("#3B2513")
                ),
                floatArrayOf(0f, 0.30f, 0.66f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val darkBronzePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -24f, -90f, 24f, -40f,
                intArrayOf(
                    Color.parseColor("#9B6E3B"),
                    Color.parseColor("#5E3D1E"),
                    Color.parseColor("#2B1A0D")
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        // Cast-bronze sculpture base plate
        val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -25f, 0f, 25f, 0f,
                intArrayOf(
                    Color.parseColor("#6B4725"),
                    Color.parseColor("#BD8C4D"),
                    Color.parseColor("#734C27"),
                    Color.parseColor("#392312")
                ),
                floatArrayOf(0f, 0.34f, 0.74f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(-25.0f, pedTopY - 2.5f, 25.0f, pedTopY + 0.2f), 1.1f, 1.1f, platePaint)

        val baseY = pedTopY - 2.1f

        // Far hind leg & sculpted curved tail
        canvas.drawPath(Path().apply {
            moveTo(-16.2f, baseY)
            lineTo(-14.0f, -55f)
            lineTo(-10.6f, -57f)
            lineTo(-12.4f, baseY)
            close()
        }, darkBronzePaint)

        canvas.drawPath(Path().apply {
            moveTo(-19.4f, -59.5f)
            cubicTo(-26.8f, -62.5f, -27.8f, -71.5f, -23.0f, -77.0f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#926736")
            style = Paint.Style.STROKE
            strokeWidth = 1.65f
            strokeCap = Paint.Cap.ROUND
        })

        // Muscular rearing Salusan Bull silhouette (smoother sculptural anatomy)
        canvas.drawPath(Path().apply {
            moveTo(-22.0f, baseY)
            quadTo(-20.8f, -47.0f, -19.8f, -52.8f)
            quadTo(-22.2f, -60.5f, -18.2f, -66.5f)
            cubicTo(-15.2f, -73.8f, -11.2f, -83.4f, -5.2f, -86.4f)
            quadTo(-0.8f, -88.2f, 2.4f, -84.8f)
            lineTo(6.2f, -80.2f)
            quadTo(5.6f, -77.6f, 3.8f, -77.2f)
            lineTo(-0.6f, -76.8f)
            // Raised forelegs tucked in charge
            lineTo(5.4f, -71.6f)
            lineTo(3.8f, -68.4f)
            lineTo(-2.6f, -71.0f)
            lineTo(2.0f, -64.8f)
            lineTo(-0.4f, -62.6f)
            lineTo(-5.8f, -66.8f)
            quadTo(-11.2f, -61.5f, -15.0f, -55.0f)
            quadTo(-16.8f, -48.0f, -18.0f, baseY)
            close()
        }, bronzePaint)

        // Tapered filled sweeping horns (replaces uniform round-cap strokes)
        canvas.drawPath(Path().apply {
            moveTo(0.4f, -84.6f)
            quadTo(6.2f, -88.6f, 9.2f, -96.4f)
            quadTo(5.8f, -90.6f, 2.2f, -85.8f)
            close()
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DFBA73") })

        canvas.drawPath(Path().apply {
            moveTo(-1.8f, -85.6f)
            quadTo(1.8f, -91.0f, 4.4f, -97.4f)
            quadTo(1.8f, -92.4f, -0.4f, -86.6f)
            close()
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#A8773E") })

        // Burnished bronze highlight along rearing spine
        canvas.drawPath(Path().apply {
            moveTo(-17.8f, -65.5f)
            cubicTo(-14.6f, -73.0f, -10.6f, -82.0f, -4.6f, -85.2f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 248, 224, 168)
            style = Paint.Style.STROKE
            strokeWidth = 1.05f
            strokeCap = Paint.Cap.ROUND
        })

        // Flowing outstretched bronze cape (muleta)
        val capePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, -72f, 23f, -46f,
                intArrayOf(
                    Color.parseColor("#D9B06B"),
                    Color.parseColor("#A8743B"),
                    Color.parseColor("#664120"),
                    Color.parseColor("#3B2412")
                ),
                floatArrayOf(0f, 0.42f, 0.80f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(Path().apply {
            moveTo(13.6f, -70.4f)
            cubicTo(6.8f, -68.2f, 2.4f, -61.8f, -1.4f, -56.4f)
            quadTo(4.6f, -53.6f, 11.2f, -55.0f)
            quadTo(16.4f, -56.0f, 20.2f, -49.6f)
            cubicTo(22.2f, -55.4f, 21.0f, -64.4f, 16.4f, -69.4f)
            close()
        }, capePaint)

        // Cape fold ridge highlight
        canvas.drawPath(Path().apply {
            moveTo(13.0f, -69.2f)
            quadTo(6.0f, -66.0f, 0.4f, -57.8f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(118, 248, 222, 164)
            style = Paint.Style.STROKE
            strokeWidth = 0.95f
            strokeCap = Paint.Cap.ROUND
        })

        // Matador figure braced on right
        canvas.drawPath(Path().apply {
            moveTo(14.0f, baseY)
            lineTo(16.7f, -57.8f)
            lineTo(19.4f, -57.8f)
            lineTo(16.9f, baseY)
            close()
        }, bronzePaint)
        canvas.drawPath(Path().apply {
            moveTo(20.4f, baseY)
            lineTo(18.4f, -57.8f)
            lineTo(20.6f, -57.8f)
            lineTo(23.2f, baseY)
            close()
        }, bronzePaint)
        canvas.drawPath(Path().apply {
            moveTo(16.4f, -57.4f)
            quadTo(15.2f, -66.2f, 14.6f, -73.4f)
            lineTo(20.2f, -72.8f)
            quadTo(21.2f, -65.4f, 20.2f, -57.4f)
            close()
        }, bronzePaint)

        // Sculpted extended arm holding the muleta
        canvas.drawPath(Path().apply {
            moveTo(15.6f, -72.8f)
            lineTo(10.8f, -69.4f)
            lineTo(11.6f, -67.6f)
            lineTo(16.2f, -70.4f)
            close()
        }, bronzePaint)

        // Matador head + sculpted montera cap
        canvas.drawCircle(
            17.3f, -77.2f, 2.75f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC9857") }
        )
        canvas.save()
        canvas.translate(17.3f, -79.8f)
        canvas.rotate(-4.5f)
        canvas.drawOval(
            RectF(-3.8f, -1.25f, 3.8f, 1.25f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#54351A") }
        )
        canvas.restore()

        // Subtle burnished catchlight along matador's shoulder & back
        canvas.drawPath(Path().apply {
            moveTo(19.8f, -72.2f)
            quadTo(20.6f, -64.8f, 19.6f, -58.4f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(96, 248, 224, 172)
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
            strokeCap = Paint.Cap.ROUND
        })
    }

    private fun drawAmethystGeode(canvas: Canvas, isDarkMode: Boolean) {
        val h = 79f

        // 1. Organic basalt stone outer crust (smooth rounded mineral silhouette on flat cut base)
        val crustPath = Path().apply {
            moveTo(-17.5f, 0f)
            cubicTo(-22.5f, -14f, -23.0f, -34f, -17.5f, -54f)
            cubicTo(-13.5f, -68f, -5.5f, -h, 2.5f, -h + 1.5f)
            cubicTo(11.5f, -h + 4.5f, 18.0f, -56f, 20.5f, -36f)
            cubicTo(22.2f, -21f, 20.5f, -9f, 16.8f, 0f)
            close()
        }
        val crustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -22f, -h, 22f, 0f,
                intArrayOf(
                    Color.parseColor(if (isDarkMode) "#9C9892" else "#8D8984"),
                    Color.parseColor("#6B6763"),
                    Color.parseColor("#474442"),
                    Color.parseColor("#333130")
                ),
                floatArrayOf(0f, 0.42f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(crustPath, crustPaint)

        // Subtle stone bevel light along upper-left crust
        canvas.drawPath(Path().apply {
            moveTo(-17.0f, -52f)
            cubicTo(-13.0f, -66f, -5.0f, -h + 1.5f, 2.0f, -h + 2.2f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDarkMode) 70 else 48, 232, 228, 220)
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
            strokeCap = Paint.Cap.ROUND
        })

        // 2. Outer grey-taupe agate chalcedony collar
        val agatePath = Path().apply {
            moveTo(-14.2f, -4.5f)
            cubicTo(-18.2f, -17f, -18.0f, -34f, -13.2f, -50f)
            cubicTo(-9.5f, -61f, -3.2f, -70.5f, 2.4f, -69.2f)
            cubicTo(9.2f, -67.5f, 14.0f, -51f, 16.0f, -34f)
            cubicTo(17.2f, -21f, 15.8f, -11f, 13.0f, -4.5f)
            close()
        }
        canvas.drawPath(
            agatePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#BFB9C2") }
        )

        // 3. Pale translucent white-lavender quartz lining
        val quartzPath = Path().apply {
            moveTo(-12.2f, -6.5f)
            cubicTo(-15.5f, -18f, -15.4f, -34f, -11.0f, -48f)
            cubicTo(-7.6f, -58f, -2.5f, -66.5f, 2.2f, -65.5f)
            cubicTo(7.8f, -64.0f, 11.8f, -49f, 13.5f, -33.5f)
            cubicTo(14.5f, -22f, 13.2f, -12.5f, 11.2f, -6.5f)
            close()
        }
        canvas.drawPath(
            quartzPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E8E2EE") }
        )

        // 4. Deep recessed amethyst crystal cavity
        val cavityPath = Path().apply {
            moveTo(-9.8f, -9.0f)
            cubicTo(-12.5f, -19.5f, -12.2f, -34f, -8.4f, -46.5f)
            cubicTo(-5.6f, -55.0f, -1.6f, -61.8f, 2.0f, -61.0f)
            cubicTo(6.5f, -59.8f, 9.6f, -47.0f, 10.8f, -33.0f)
            cubicTo(11.6f, -22.5f, 10.6f, -14.0f, 9.0f, -9.0f)
            close()
        }
        val cavityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, -35f, 28f,
                intArrayOf(
                    Color.parseColor("#2B103D"),
                    Color.parseColor("#4D1E6B"),
                    Color.parseColor("#773B9E")
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(cavityPath, cavityPaint)

        // 5. Layered prismatic amethyst crystals radiating inward from cavity walls
        canvas.save()
        canvas.clipPath(cavityPath)

        fun drawCrystalPoint(
            bx1: Float, by1: Float,
            bx2: Float, by2: Float,
            tipX: Float, tipY: Float,
            litHex: String,
            shadeHex: String
        ) {
            val midBaseX = (bx1 + bx2) * 0.5f
            val midBaseY = (by1 + by2) * 0.5f
            val litFace = Path().apply {
                moveTo(bx1, by1)
                lineTo(midBaseX, midBaseY)
                lineTo(tipX, tipY)
                close()
            }
            val shadeFace = Path().apply {
                moveTo(midBaseX, midBaseY)
                lineTo(bx2, by2)
                lineTo(tipX, tipY)
                close()
            }
            canvas.drawPath(litFace, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(litHex) })
            canvas.drawPath(shadeFace, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(shadeHex) })
            // Crisp facet ridge line
            canvas.drawLine(
                midBaseX, midBaseY, tipX, tipY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(86, 245, 228, 255)
                    strokeWidth = 0.55f
                }
            )
        }

        // Upper crown crystals
        drawCrystalPoint(-7.5f, -54f, 0.5f, -61f, -0.5f, -44f, "#BE8BE6", "#763BA3")
        drawCrystalPoint(0.5f, -61f, 8.5f, -52f, 2.5f, -42f, "#D7B2F4", "#8A4CB8")
        // Left-wall crystals pointing inward
        drawCrystalPoint(-12.5f, -43f, -11.5f, -29f, -2.5f, -34f, "#B47CE0", "#652E8F")
        drawCrystalPoint(-11.8f, -28f, -9.5f, -15f, -1.5f, -22f, "#C99AEB", "#753AA3")
        // Right-wall crystals pointing inward
        drawCrystalPoint(11.5f, -41f, 12.2f, -27f, 2.2f, -32f, "#9E63CC", "#522178")
        drawCrystalPoint(11.6f, -26f, 9.5f, -13f, 2.4f, -20f, "#AE74DA", "#5F2987")
        // Lower-bed crystals pointing upward
        drawCrystalPoint(-8.5f, -9f, -1.0f, -9f, -3.2f, -19.5f, "#9457C2", "#4B1E6E")
        drawCrystalPoint(-1.0f, -9f, 7.8f, -9f, 2.0f, -18.5f, "#AA70D6", "#5D2885")
        // Prominent foreground center prism
        drawCrystalPoint(-4.5f, -32f, 3.2f, -30f, -0.8f, -45.5f, "#DFC0F8", "#894BB8")

        // Recessed inner cavity vignette along rim for authentic depth
        canvas.drawPath(
            cavityPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(65, 38, 12, 56)
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
            }
        )
        canvas.restore()
    }

    private data class GlobeStandTheme(
        val base1: Int,
        val base2: Int,
        val base3: Int,
        val metalLight: Int,
        val metalMid: Int,
        val metalDark: Int
    )

    private fun drawGlobeStand(
        canvas: Canvas,
        gy: Float,
        r: Float,
        tiltRad: Float,
        theme: GlobeStandTheme,
        isDarkMode: Boolean
    ) {
        // Turned pedestal foot with stepped lathe moldings
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -18f, 0f, 18f, 0f,
                intArrayOf(theme.base1, theme.base2, theme.base1, theme.base3),
                floatArrayOf(0f, 0.34f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(-17.2f, -5.6f, 17.2f, 0f), 2.4f, 2.4f, basePaint)
        canvas.drawRoundRect(RectF(-12.2f, -9.8f, 12.2f, -5.3f), 2.0f, 2.0f, basePaint)
        canvas.drawRoundRect(RectF(-7.2f, -12.4f, 7.2f, -9.4f), 1.5f, 1.5f, basePaint)

        // Subtle rim highlight on upper pedestal collar for dark-mode legibility
        canvas.drawLine(
            -11.0f, -9.2f, 8.0f, -9.2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(if (isDarkMode) 56 else 36, 255, 248, 238)
                strokeWidth = 0.7f
                strokeCap = Paint.Cap.ROUND
            }
        )

        // Turned metal stem & collar ring
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -2.6f, 0f, 2.6f, 0f,
                intArrayOf(theme.metalLight, theme.metalMid, theme.metalDark),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(-2.2f, -23.5f, 2.2f, -12.0f, stemPaint)
        canvas.drawRoundRect(RectF(-5.2f, -13.2f, 5.2f, -11.4f), 0.9f, 0.9f, stemPaint)

        // Tilted polar axis rod & tiny polar finials
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.metalMid
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND
        }
        val sinT = sin(tiltRad)
        val cosT = cos(tiltRad)
        val pinLen = r + 5.0f
        canvas.drawLine(
            sinT * pinLen, gy - cosT * pinLen,
            -sinT * pinLen, gy + cosT * pinLen,
            axisPaint
        )
        val finialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.metalLight }
        canvas.drawCircle(sinT * (pinLen + 0.5f), gy - cosT * (pinLen + 0.5f), 1.35f, finialPaint)
        canvas.drawCircle(-sinT * (pinLen + 0.5f), gy + cosT * (pinLen + 0.5f), 1.35f, finialPaint)

        // Brushed brass/steel meridian arc
        val arcR = r + 4.4f
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.8f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                -arcR, gy - arcR, arcR, gy + arcR,
                intArrayOf(theme.metalLight, theme.metalMid, theme.metalDark),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val tiltDeg = Math.toDegrees(tiltRad.toDouble()).toFloat()
        canvas.drawArc(
            RectF(-arcR, gy - arcR, arcR, gy + arcR),
            -90f + tiltDeg,
            180f,
            false,
            arcPaint
        )
    }

    private fun drawWorldGlobe(canvas: Canvas, isDarkMode: Boolean) {
        val gy = -51f
        val r = 23.2f
        val tilt = 0.34f

        drawGlobeStand(
            canvas = canvas,
            gy = gy,
            r = r,
            tiltRad = tilt,
            theme = GlobeStandTheme(
                base1 = Color.parseColor("#4D3526"),
                base2 = Color.parseColor("#73523D"),
                base3 = Color.parseColor("#2E1E14"),
                metalLight = Color.parseColor("#E8CFA0"),
                metalMid = Color.parseColor("#B8914B"),
                metalDark = Color.parseColor("#755825")
            ),
            isDarkMode = isDarkMode
        )

        // Vintage cartographic ocean sphere (muted library teal-slate)
        val oceanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                -7.5f, gy - 7.5f, r * 1.25f,
                intArrayOf(
                    Color.parseColor("#5488A0"),
                    Color.parseColor("#2E607A"),
                    Color.parseColor("#183A4E")
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, gy, r, oceanPaint)

        val sphereClip = Path().apply { addCircle(0f, gy, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(sphereClip)

        // Delicate cartographic graticule
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(30, 245, 240, 224)
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
        }
        canvas.save()
        canvas.rotate(14f, 0f, gy)
        for (dy in floatArrayOf(-11f, 0f, 11f)) {
            canvas.drawOval(RectF(-r, gy + dy - 4.5f, r, gy + dy + 4.5f), gridPaint)
        }
        for (dx in floatArrayOf(-10f, 0f, 10f)) {
            canvas.drawOval(RectF(dx - 6.8f, gy - r, dx + 6.8f, gy + r), gridPaint)
        }
        canvas.restore()

        // Vintage parchment-sage landmass gradient
        val landPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -18f, gy - 18f, 16f, gy + 18f,
                Color.parseColor("#A7BC8E"),
                Color.parseColor("#7B9668"),
                Shader.TileMode.CLAMP
            )
        }
        val coastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 36, 58, 42)
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }

        // Europe (smooth curved coastline)
        val europe = Path().apply {
            moveTo(-3.2f, gy - 13.5f)
            quadTo(2.5f, gy - 17.2f, 9.2f, gy - 16.0f)
            quadTo(15.2f, gy - 14.0f, 14.2f, gy - 9.2f)
            quadTo(12.2f, gy - 5.2f, 7.6f, gy - 4.6f)
            quadTo(3.2f, gy - 6.0f, -0.6f, gy - 5.2f)
            quadTo(-4.8f, gy - 6.2f, -4.4f, gy - 9.8f)
            close()
        }
        canvas.drawPath(europe, landPaint)
        canvas.drawPath(europe, coastPaint)

        // Africa (smooth curved silhouette + warm ochre Sahara wash)
        val africa = Path().apply {
            moveTo(-3.6f, gy - 2.2f)
            quadTo(3.5f, gy - 3.4f, 9.8f, gy - 1.5f)
            cubicTo(15.2f, gy + 1.2f, 16.0f, gy + 6.5f, 12.2f, gy + 11.5f)
            quadTo(9.2f, gy + 17.5f, 4.2f, gy + 17.2f)
            quadTo(1.2f, gy + 13.5f, 0.8f, gy + 8.8f)
            quadTo(-5.8f, gy + 6.8f, -6.2f, gy + 2.0f)
            close()
        }
        canvas.drawPath(africa, landPaint)
        canvas.drawPath(africa, coastPaint)

        // Subtle Sahara desert ochre wash clipped inside Africa
        canvas.save()
        canvas.clipPath(africa)
        canvas.drawOval(
            RectF(-5f, gy - 2.5f, 13.5f, gy + 5.5f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(124, 212, 184, 128) }
        )
        canvas.restore()

        // Greenland & subtle British Isles / Madagascar touches
        canvas.drawOval(RectF(-15.0f, gy - 18.8f, -6.2f, gy - 13.4f), landPaint)
        canvas.drawOval(RectF(14.0f, gy + 10.0f, 16.4f, gy + 14.5f), landPaint)

        // Americas edge on left
        val americas = Path().apply {
            moveTo(-24f, gy - 12.5f)
            quadTo(-17.5f, gy - 11.0f, -14.8f, gy - 7.5f)
            quadTo(-13.6f, gy - 3.0f, -17.2f, gy + 1.5f)
            quadTo(-19.5f, gy + 4.5f, -14.5f, gy + 8.5f)
            quadTo(-13.5f, gy + 13.5f, -16.8f, gy + 18.2f)
            lineTo(-24f, gy + 14.5f)
            close()
        }
        canvas.drawPath(americas, landPaint)
        canvas.drawPath(americas, coastPaint)

        // Matte spherical varnish shading & gentle terminator crescent
        drawMatteSphereLighting(canvas, gy, r, highlightAlpha = 52, shadeAlpha = 76)
        canvas.restore()
    }

    private fun drawDeathStarGlobe(canvas: Canvas, isDarkMode: Boolean) {
        val gy = -51f
        val r = 23.2f
        val tilt = 0.34f

        drawGlobeStand(
            canvas = canvas,
            gy = gy,
            r = r,
            tiltRad = tilt,
            theme = GlobeStandTheme(
                base1 = Color.parseColor(if (isDarkMode) "#333842" else "#2A2E36"),
                base2 = Color.parseColor(if (isDarkMode) "#515966" else "#474E59"),
                base3 = Color.parseColor("#181B20"),
                metalLight = Color.parseColor("#B0B8C4"),
                metalMid = Color.parseColor("#67707E"),
                metalDark = Color.parseColor("#2E333C")
            ),
            isDarkMode = isDarkMode
        )

        // Precision brushed titanium-steel orb
        val hullPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                -8.5f, gy - 8.5f, r * 1.22f,
                intArrayOf(
                    Color.parseColor("#C2C9D2"),
                    Color.parseColor("#808895"),
                    Color.parseColor("#3B414C")
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, gy, r, hullPaint)

        val sphereClip = Path().apply { addCircle(0f, gy, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(sphereClip)

        // Curved 3D latitude panel seams (respects spherical projection instead of flat straight lines)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(56, 22, 26, 34)
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }
        val latOffsets = floatArrayOf(-14.0f, -7.2f, 6.8f, 13.8f)
        for (dy in latOffsets) {
            val curveBow = dy * 0.14f
            canvas.drawPath(Path().apply {
                moveTo(-r - 1f, gy + dy - curveBow)
                quadTo(0f, gy + dy + curveBow, r + 1f, gy + dy - curveBow)
            }, panelPaint)
        }

        // Subtle staggered hull plating blocks following spherical zones
        val plateDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(30, 18, 22, 28) }
        val plateLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(24, 232, 238, 246) }
        canvas.drawRect(-14.5f, gy + 6.8f, -5.0f, gy + 13.6f, plateDark)
        canvas.drawRect(5.5f, gy - 13.8f, 15.2f, gy - 7.2f, plateDark)
        canvas.drawRect(1.5f, gy + 6.8f, 11.5f, gy + 13.6f, plateLight)
        canvas.drawRect(-17.0f, gy + 2.4f, -9.0f, gy + 6.8f, plateLight)

        // Recessed dark equatorial trench with crisp upper shadow & subtle lower lip catchlight
        canvas.drawPath(Path().apply {
            moveTo(-r - 1f, gy - 1.5f)
            quadTo(0f, gy - 0.9f, r + 1f, gy - 1.5f)
            lineTo(r + 1f, gy + 1.6f)
            quadTo(0f, gy + 2.2f, -r - 1f, gy + 1.6f)
            close()
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#21252D") })

        canvas.drawPath(Path().apply {
            moveTo(-r - 1f, gy + 1.8f)
            quadTo(0f, gy + 2.4f, r + 1f, gy + 1.8f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(62, 235, 240, 248)
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        })

        // Foreshortened elliptical concave superlaser dish (tilted to match upper-left sphere curvature)
        val dx = -7.0f
        val dy = gy - 9.0f
        val dr = 7.4f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.rotate(-22f)
        canvas.scale(0.88f, 1.0f)

        val dishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                1.8f, 1.8f, dr,
                intArrayOf(
                    Color.parseColor("#2A303A"),
                    Color.parseColor("#545C69"),
                    Color.parseColor("#9AA3B0")
                ),
                floatArrayOf(0f, 0.70f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, 0f, dr, dishPaint)

        // Concentric focusing rings & fine radial emitter struts
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(64, 20, 24, 30)
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
        }
        canvas.drawCircle(0f, 0f, dr * 0.62f, ringPaint)
        canvas.drawCircle(0f, 0f, dr * 0.34f, ringPaint)
        for (a in 0 until 6) {
            val rad = Math.toRadians(a * 60.0)
            canvas.drawLine(
                (cos(rad) * 1.8).toFloat(),
                (sin(rad) * 1.8).toFloat(),
                (cos(rad) * dr * 0.94).toFloat(),
                (sin(rad) * dr * 0.94).toFloat(),
                Paint(ringPaint).apply { color = Color.argb(42, 20, 24, 30) }
            )
        }
        // Crisp bevel rim around dish
        canvas.drawCircle(
            0f, 0f, dr,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(115, 22, 26, 33)
                style = Paint.Style.STROKE
                strokeWidth = 0.85f
            }
        )
        // Central emitter lens dot
        canvas.drawCircle(0f, 0f, 1.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A1E25") })
        canvas.restore()

        drawMatteSphereLighting(canvas, gy, r, highlightAlpha = 44, shadeAlpha = 72)
        canvas.restore()
    }

    private fun drawMatteSphereLighting(
        canvas: Canvas,
        gy: Float,
        r: Float,
        highlightAlpha: Int,
        shadeAlpha: Int
    ) {
        // Soft diffused key light (replaces harsh glossy plastic sheen circle)
        val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                -r * 0.34f, gy - r * 0.34f, r * 0.78f,
                intArrayOf(
                    Color.argb(highlightAlpha, 255, 252, 245),
                    Color.argb((highlightAlpha * 0.32f).toInt(), 255, 252, 245),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, gy, r, keyPaint)

        // Subtle curved shadow terminator on lower-right limb
        val limbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -r * 0.35f, gy - r * 0.35f, r * 0.95f, gy + r * 0.95f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    Color.argb(shadeAlpha, 12, 16, 22)
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, gy, r, limbPaint)

        // Whisper-soft rim outline for clean separation on dark backgrounds
        canvas.drawCircle(
            0f, gy, r - 0.45f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(34, 255, 252, 245)
                style = Paint.Style.STROKE
                strokeWidth = 0.75f
            }
        )
    }

    private fun drawColosseum(canvas: Canvas, isDarkMode: Boolean) {
        // Warm Roman travertine gradient (key light from top-left, shadowed right flank)
        val stonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -36f, 0f, 36f, 0f,
                intArrayOf(
                    Color.parseColor("#C2B5A0"),
                    Color.parseColor("#F0E9DC"),
                    Color.parseColor("#D3C7B3"),
                    Color.parseColor("#A99C88"),
                    Color.parseColor("#7D7261")
                ),
                floatArrayOf(0f, 0.26f, 0.64f, 0.88f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val innerWallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -20f, 0f, 34f, 0f,
                intArrayOf(
                    Color.parseColor("#786C5B"),
                    Color.parseColor("#A39580"),
                    Color.parseColor("#615647")
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val vaultPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(if (isDarkMode) "#262019" else "#3A3126")
        }
        val innerArchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(138, 26, 20, 14)
        }
        val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDarkMode) 112 else 76, 36, 28, 18)
        }
        val soffitHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(62, 238, 228, 210)
            style = Paint.Style.STROKE
            strokeWidth = 0.45f
            strokeCap = Paint.Cap.ROUND
        }

        // Recessed inner amphitheater ring (visible behind the iconic broken right façade)
        canvas.drawPath(Path().apply {
            moveTo(-30f, -3f)
            lineTo(-30f, -34.5f)
            quadTo(0f, -37.2f, 33.0f, -33.8f)
            lineTo(34.0f, -3f)
            close()
        }, innerWallPaint)

        // Inner recessed arches peeking out on the right side
        val innerArchXs = floatArrayOf(13.5f, 20.0f, 26.0f, 30.8f)
        for (yBase in floatArrayOf(-13.5f, -24.5f)) {
            for (ax in innerArchXs) {
                val hw = if (ax > 27f) 1.35f else 1.85f
                val arcCenterY = yBase - 4.5f
                val archPath = Path().apply {
                    arcTo(
                        RectF(ax - hw, arcCenterY - hw, ax + hw, arcCenterY + hw),
                        180f, 180f, true
                    )
                    lineTo(ax + hw, yBase)
                    lineTo(ax - hw, yBase)
                    close()
                }
                canvas.drawPath(archPath, innerArchPaint)
            }
        }

        // Main outer travertine façade (wide curved amphitheater + stepped diagonal break on right)
        canvas.drawPath(Path().apply {
            moveTo(-35.5f, -3.2f)
            lineTo(-34.8f, -44.2f)
            quadTo(-14.0f, -47.2f, 8.5f, -45.5f)
            lineTo(11.5f, -35.8f)
            lineTo(18.8f, -35.2f)
            lineTo(22.2f, -25.4f)
            lineTo(34.6f, -24.2f)
            lineTo(35.5f, -3.2f)
            close()
        }, stonePaint)

        // Grounded travertine step base flush on the shelf plank
        canvas.drawRoundRect(RectF(-37.0f, -3.6f, 37.0f, 0f), 1.2f, 1.2f, stonePaint)

        // 3 tiers of foreshortened Roman arches (wider in center, narrower toward curved flanks)
        val archXs = floatArrayOf(-31.0f, -25.6f, -19.5f, -12.8f, -5.8f, 1.2f, 8.2f, 15.0f, 21.4f, 27.2f, 31.8f)
        val tierSpecs = arrayOf(
            floatArrayOf(-4.2f, 7.8f, 33.0f),
            floatArrayOf(-15.2f, 7.6f, 33.0f),
            floatArrayOf(-26.0f, 7.4f, 17.0f)
        )
        for (spec in tierSpecs) {
            val yBotBase = spec[0]
            val archH = spec[1]
            val maxX = spec[2]
            for (cx in archXs) {
                if (cx > maxX) continue
                val norm = abs(cx) / 34.0f
                val halfW = 2.15f * maxOf(0.56f, cos((norm * 1.05f).toDouble()).toFloat())
                val curveLift = (1f - norm * norm) * 1.15f
                val yB = yBotBase - curveLift
                val topY = yB - archH
                val arcCenterY = topY + halfW

                val archPath = Path().apply {
                    arcTo(
                        RectF(cx - halfW, arcCenterY - halfW, cx + halfW, arcCenterY + halfW),
                        180f, 180f, true
                    )
                    lineTo(cx + halfW, yB)
                    lineTo(cx - halfW, yB)
                    close()
                }
                canvas.drawPath(archPath, vaultPaint)

                // Subtle inner stone soffit highlight
                val soffitR = (halfW - 0.25f).coerceAtLeast(0.5f)
                canvas.drawArc(
                    RectF(cx - soffitR, arcCenterY - soffitR, cx + soffitR, arcCenterY + soffitR),
                    198f, 99f, false, soffitHighlightPaint
                )
            }
        }

        // Top attic story (rectangular windows along the intact upper ring)
        for (wx in floatArrayOf(-27.5f, -19.5f, -11.5f, -3.5f, 4.2f)) {
            val norm = abs(wx) / 34.0f
            val lift = (1f - norm * norm) * 1.15f
            canvas.drawRoundRect(
                RectF(wx - 1.25f, -42.2f - lift, wx + 1.25f, -39.2f - lift),
                0.35f, 0.35f, vaultPaint
            )
        }

        // Curved horizontal cornice ledges + undercut cast shadows
        fun drawCurvedCornice(leftX: Float, rightX: Float, baseY: Float, thickness: Float) {
            val rightOffset = if (rightX > 20f) 0.3f else -0.6f
            canvas.drawPath(Path().apply {
                moveTo(leftX, baseY)
                quadTo(0f, baseY - 2.2f, rightX, baseY + rightOffset)
                lineTo(rightX, baseY + thickness + rightOffset)
                quadTo(0f, baseY + thickness - 2.2f, leftX, baseY + thickness)
                close()
            }, stonePaint)

            canvas.drawPath(Path().apply {
                moveTo(leftX + 0.6f, baseY + thickness)
                quadTo(0f, baseY + thickness - 2.2f, rightX - 0.6f, baseY + thickness + rightOffset)
                lineTo(rightX - 0.6f, baseY + thickness + 1.0f + rightOffset)
                quadTo(0f, baseY + thickness + 1.0f - 2.2f, leftX + 0.6f, baseY + thickness + 1.0f)
                close()
            }, shadePaint)
        }

        drawCurvedCornice(-36.2f, 36.2f, -14.0f, 1.8f)
        drawCurvedCornice(-35.8f, 35.4f, -24.8f, 1.8f)
        drawCurvedCornice(-35.4f, 19.4f, -35.6f, 1.8f)
        drawCurvedCornice(-35.6f, 9.2f, -45.2f, 2.0f)

        // Subtle top travertine rim catchlight
        canvas.drawPath(Path().apply {
            moveTo(-34.6f, -44.8f)
            quadTo(-14.0f, -47.0f, 8.2f, -45.4f)
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDarkMode) 92 else 112, 255, 251, 242)
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            strokeCap = Paint.Cap.ROUND
        })
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
