package com.example.qlibrary.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import java.util.Locale

/**
 * Unified high-craft renderer for book spines shared across Compose previews,
 * the vertical Shelf widget, and the horizontal Read Stack widget.
 */
object SpineArtworkRenderer {

    fun drawVerticalSpine(
        canvas: Canvas,
        rect: RectF,
        title: String,
        primaryColor: Int,
        secondaryColor: Int,
        style: SpineStyle,
        cornerRadiusPx: Float = (rect.width() * 0.12f).coerceIn(3f, 8f),
        volumeNumber: Int? = null,
        showVolumeBadge: Boolean = true
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w <= 1f || h <= 1f) return
        val safeRadius = cornerRadiusPx.coerceAtLeast(0f)

        val clipPath = Path().apply {
            addRoundRect(rect, safeRadius, safeRadius, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipPath(clipPath)

        // 1. Base cover material fill
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            this.style = Paint.Style.FILL
        }
        canvas.drawRect(rect, basePaint)

        // 2. Style-specific decorations (clipped cleanly inside spine silhouette)
        drawStyleDecorations(
            canvas = canvas,
            rect = rect,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            style = style
        )

        // 3. Realistic bookbinding curvature, hinge grooves (mors), and head/tailcap bevel
        drawBindingLighting(canvas, rect)

        // 4. Typography & optional volume number
        drawTitleAndVolume(
            canvas = canvas,
            rect = rect,
            title = title,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            style = style,
            volumeNumber = volumeNumber,
            showVolumeBadge = showVolumeBadge
        )

        // 5. Crisp inner rim edge so neighboring books of similar hue remain clearly separated
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(34, 0, 0, 0)
            this.style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRoundRect(
            RectF(rect.left + 0.5f, rect.top + 0.5f, rect.right - 0.5f, rect.bottom - 0.5f),
            safeRadius,
            safeRadius,
            rimPaint
        )

        canvas.restore()
    }

    /**
     * Renders a horizontal book spine (book lying flat on a stack) by drawing the vertical
     * spine rotated +90° clockwise so the cylindrical highlight sits along the top edge and
     * the title reads left-to-right naturally.
     */
    fun drawHorizontalSpine(
        canvas: Canvas,
        rect: RectF,
        title: String,
        primaryColor: Int,
        secondaryColor: Int,
        style: SpineStyle,
        cornerRadiusPx: Float = (rect.height() * 0.16f).coerceIn(3f, 8f)
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w <= 1f || h <= 1f) return

        canvas.save()
        canvas.translate(rect.centerX(), rect.centerY())
        canvas.rotate(90f)
        val verticalRect = RectF(-h / 2f, -w / 2f, h / 2f, w / 2f)
        drawVerticalSpine(
            canvas = canvas,
            rect = verticalRect,
            title = title,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            style = style,
            cornerRadiusPx = cornerRadiusPx,
            volumeNumber = null,
            showVolumeBadge = false
        )
        canvas.restore()
    }

    private fun drawStyleDecorations(
        canvas: Canvas,
        rect: RectF,
        primaryColor: Int,
        secondaryColor: Int,
        style: SpineStyle
    ) {
        val w = rect.width()
        val h = rect.height()
        val cx = rect.centerX()
        val accentSolid = withAlpha(secondaryColor, 232)
        val accentSoft = withAlpha(secondaryColor, 155)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentSolid
            this.style = Paint.Style.FILL
        }
        val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentSoft
            this.style = Paint.Style.FILL
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 0, 0, 0)
            this.style = Paint.Style.FILL
        }
        val hairline = (w * 0.032f).coerceIn(1f, 2.2f)

        when (style) {
            SpineStyle.CLASSIC_BANDS -> {
                val bandH = (h * 0.022f).coerceIn(2f, 5.5f)
                val gap = (h * 0.014f).coerceIn(1.5f, 3.8f)

                // Top double fillet (main band + fine inner rule)
                val topMainY = rect.top + h * 0.072f
                canvas.drawRect(rect.left, topMainY + bandH, rect.right, topMainY + bandH + 1.2f, shadowPaint)
                canvas.drawRect(rect.left, topMainY, rect.right, topMainY + bandH, accentPaint)
                canvas.drawRect(rect.left, topMainY + bandH + gap, rect.right, topMainY + bandH + gap + hairline, softPaint)

                // Bottom double fillet (mirrored)
                val botMainY = rect.bottom - h * 0.072f - bandH
                canvas.drawRect(rect.left, botMainY - gap - hairline, rect.right, botMainY - gap, softPaint)
                canvas.drawRect(rect.left, botMainY + bandH, rect.right, botMainY + bandH + 1.2f, shadowPaint)
                canvas.drawRect(rect.left, botMainY, rect.right, botMainY + bandH, accentPaint)

                // Subtle centered lozenge at head & tail when space permits
                if (w >= 20f) {
                    val rx = (w * 0.09f).coerceIn(1.8f, 4.2f)
                    val ry = rx * 1.15f
                    drawDiamond(canvas, cx, rect.top + h * 0.036f, rx, ry, softPaint)
                    drawDiamond(canvas, cx, rect.bottom - h * 0.036f, rx, ry, softPaint)
                }
            }

            SpineStyle.PLEIADE -> {
                // Five authentic raised leather bands ("nerfs") with gold fillets
                val nerfPositions = floatArrayOf(0.075f, 0.155f, 0.755f, 0.835f, 0.915f)
                val nerfH = (h * 0.020f).coerceIn(2.2f, 5.2f)
                val ridgeLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(62, 255, 255, 255)
                }
                val ridgeDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(105, 0, 0, 0)
                }
                for (frac in nerfPositions) {
                    val y = rect.top + h * frac
                    // Raised highlight on upper lip
                    canvas.drawRect(rect.left, y - nerfH * 0.55f, rect.right, y - nerfH * 0.15f, ridgeLight)
                    // Gold/accent fillet across the crest of the rib
                    canvas.drawRect(rect.left, y - nerfH * 0.20f, rect.right, y + nerfH * 0.25f, accentPaint)
                    // Cast shadow directly beneath the rib
                    canvas.drawRect(rect.left, y + nerfH * 0.25f, rect.right, y + nerfH * 0.85f, ridgeDark)
                }

                // Recessed title cartouche ("pièce de titre") between ribs 2 and 3
                val insetX = (w * 0.11f).coerceIn(2f, 6f)
                val panelRect = RectF(
                    rect.left + insetX,
                    rect.top + h * 0.19f,
                    rect.right - insetX,
                    rect.top + h * 0.72f
                )
                val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(46, 0, 0, 0)
                    this.style = Paint.Style.FILL
                }
                val panelStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(secondaryColor, 185)
                    this.style = Paint.Style.STROKE
                    strokeWidth = hairline.coerceIn(1f, 2f)
                }
                canvas.drawRoundRect(panelRect, 2f, 2f, panelFill)
                canvas.drawRoundRect(panelRect, 2f, 2f, panelStroke)

                // Collector star/diamond motif in the lower compartment
                if (w >= 18f) {
                    val r = (w * 0.11f).coerceIn(2f, 5f)
                    drawFourPointStar(canvas, cx, rect.top + h * 0.875f, r, accentPaint)
                }
            }

            SpineStyle.MINIMALIST -> {
                // Clean contemporary edition: whisper-thin footer rule + optional tiny mark
                val ruleInset = w * 0.22f
                val ruleY = rect.bottom - h * 0.095f
                canvas.drawRect(
                    rect.left + ruleInset,
                    ruleY,
                    rect.right - ruleInset,
                    ruleY + hairline,
                    softPaint
                )
            }

            SpineStyle.FRAMED -> {
                val insetX = (w * 0.13f).coerceIn(2.5f, 7f)
                val insetY = h * 0.055f
                val strokeW = (w * 0.042f).coerceIn(1.2f, 2.6f)
                val outerRect = RectF(
                    rect.left + insetX,
                    rect.top + insetY,
                    rect.right - insetX,
                    rect.bottom - insetY
                )
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentSolid
                    this.style = Paint.Style.STROKE
                    strokeWidth = strokeW
                }
                canvas.drawRoundRect(outerRect, 2.5f, 2.5f, framePaint)

                // Inner delicate double frame + corner pips when spine is wide enough
                if (w >= 26f) {
                    val innerGap = strokeW * 1.9f
                    val innerRect = RectF(
                        outerRect.left + innerGap,
                        outerRect.top + innerGap,
                        outerRect.right - innerGap,
                        outerRect.bottom - innerGap
                    )
                    if (innerRect.width() > 6f && innerRect.height() > 16f) {
                        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = withAlpha(secondaryColor, 125)
                            this.style = Paint.Style.STROKE
                            strokeWidth = (strokeW * 0.55f).coerceAtLeast(0.9f)
                        }
                        canvas.drawRect(innerRect, innerPaint)
                    }
                    val pip = (strokeW * 1.15f).coerceIn(1.8f, 3.6f)
                    canvas.drawRect(outerRect.left, outerRect.top, outerRect.left + pip, outerRect.top + pip, accentPaint)
                    canvas.drawRect(outerRect.right - pip, outerRect.top, outerRect.right, outerRect.top + pip, accentPaint)
                    canvas.drawRect(outerRect.left, outerRect.bottom - pip, outerRect.left + pip, outerRect.bottom, accentPaint)
                    canvas.drawRect(outerRect.right - pip, outerRect.bottom - pip, outerRect.right, outerRect.bottom, accentPaint)
                }
            }

            SpineStyle.TOP_ACCENT -> {
                // Balanced two-tone cloth-and-paper split (upper color block + thin base cap)
                val headerBottom = rect.top + h * 0.23f
                val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(secondaryColor, 244)
                }
                canvas.drawRect(rect.left, rect.top, rect.right, headerBottom, blockPaint)
                // Crisp recessed seam below header block
                canvas.drawRect(rect.left, headerBottom, rect.right, headerBottom + 1.8f, shadowPaint)
                canvas.drawRect(
                    rect.left + w * 0.14f,
                    headerBottom + (h * 0.018f).coerceIn(2f, 4.5f),
                    rect.right - w * 0.14f,
                    headerBottom + (h * 0.018f).coerceIn(2f, 4.5f) + hairline,
                    softPaint
                )

                // Subtle balancing foot cap
                val footTop = rect.bottom - h * 0.058f
                canvas.drawRect(rect.left, footTop - 1.2f, rect.right, footTop, shadowPaint)
                canvas.drawRect(rect.left, footTop, rect.right, rect.bottom, blockPaint)
            }

            SpineStyle.LABEL_PLATE -> {
                // Subtle head/tail hairlines on the cloth spine
                canvas.drawRect(rect.left, rect.top + h * 0.06f, rect.right, rect.top + h * 0.06f + hairline, softPaint)
                canvas.drawRect(rect.left, rect.bottom - h * 0.06f - hairline, rect.right, rect.bottom - h * 0.06f, softPaint)

                // Pasted paper title plate in the center (secondary fill, primary text & inner border)
                val insetX = (w * 0.13f).coerceIn(2.5f, 7f)
                val plateRect = RectF(
                    rect.left + insetX,
                    rect.top + h * 0.13f,
                    rect.right - insetX,
                    rect.bottom - h * 0.13f
                )
                val plateRadius = (w * 0.06f).coerceIn(1.5f, 3.5f)

                // Subtle drop shadow under the paper plate
                val plateShadow = RectF(
                    plateRect.left + 1.2f,
                    plateRect.top + 1.5f,
                    plateRect.right + 1.2f,
                    plateRect.bottom + 1.5f
                )
                canvas.drawRoundRect(plateShadow, plateRadius, plateRadius, shadowPaint)

                val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(secondaryColor, 246)
                    this.style = Paint.Style.FILL
                }
                canvas.drawRoundRect(plateRect, plateRadius, plateRadius, platePaint)

                if (w >= 24f) {
                    val innerInset = (w * 0.065f).coerceIn(1.8f, 3.5f)
                    val innerPlate = RectF(
                        plateRect.left + innerInset,
                        plateRect.top + innerInset,
                        plateRect.right - innerInset,
                        plateRect.bottom - innerInset
                    )
                    val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = withAlpha(primaryColor, 150)
                        this.style = Paint.Style.STROKE
                        strokeWidth = (hairline * 0.85f).coerceAtLeast(0.9f)
                    }
                    canvas.drawRoundRect(innerPlate, (plateRadius * 0.5f).coerceAtLeast(1f), (plateRadius * 0.5f).coerceAtLeast(1f), innerStroke)
                }
            }

            SpineStyle.VERTICAL_STRIPE -> {
                // Quarter-binding / demi-reliure: full-height left cloth edge + parallel hairline
                val stripeRight = rect.left + w * 0.21f
                canvas.drawRect(rect.left, rect.top, stripeRight, rect.bottom, accentPaint)
                canvas.drawRect(stripeRight, rect.top, stripeRight + 1.5f, rect.bottom, shadowPaint)

                val lineX = stripeRight + (w * 0.065f).coerceIn(2f, 4.5f)
                canvas.drawRect(
                    lineX,
                    rect.top + h * 0.045f,
                    lineX + hairline,
                    rect.bottom - h * 0.045f,
                    softPaint
                )
            }

            SpineStyle.ART_DECO -> {
                // Geometric stepped chevrons at head and tail + fine side rules
                val strokeW = (w * 0.045f).coerceIn(1.2f, 2.6f)
                val decoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentSolid
                    this.style = Paint.Style.STROKE
                    strokeWidth = strokeW
                    strokeCap = Paint.Cap.SQUARE
                    strokeJoin = Paint.Join.MITER
                }
                val padX = w * 0.14f
                val chevronDrop = (h * 0.042f).coerceIn(4f, 11f)
                val step = (h * 0.024f).coerceIn(2.5f, 6.5f)

                // Top double chevron pointing downward
                val topY1 = rect.top + h * 0.065f
                drawChevron(canvas, rect.left + padX, rect.right - padX, topY1, topY1 + chevronDrop, decoPaint)
                drawChevron(canvas, rect.left + padX, rect.right - padX, topY1 + step, topY1 + step + chevronDrop, decoPaint)
                // Horizontal anchor bar under top chevrons
                val topRuleY = topY1 + step + chevronDrop + step * 0.7f
                canvas.drawLine(rect.left + padX, topRuleY, rect.right - padX, topRuleY, decoPaint)

                // Bottom double chevron pointing upward
                val botY1 = rect.bottom - h * 0.065f
                drawChevron(canvas, rect.left + padX, rect.right - padX, botY1, botY1 - chevronDrop, decoPaint)
                drawChevron(canvas, rect.left + padX, rect.right - padX, botY1 - step, botY1 - step - chevronDrop, decoPaint)
                val botRuleY = botY1 - step - chevronDrop - step * 0.7f
                canvas.drawLine(rect.left + padX, botRuleY, rect.right - padX, botRuleY, decoPaint)

                // Fine side framing lines along the title zone
                if (w >= 26f) {
                    val sidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = withAlpha(secondaryColor, 115)
                        strokeWidth = (strokeW * 0.55f).coerceAtLeast(0.9f)
                    }
                    canvas.drawLine(rect.left + padX, topRuleY + step * 0.6f, rect.left + padX, botRuleY - step * 0.6f, sidePaint)
                    canvas.drawLine(rect.right - padX, topRuleY + step * 0.6f, rect.right - padX, botRuleY - step * 0.6f, sidePaint)
                }
            }

            SpineStyle.DOTS -> {
                // Symmetrical diamond + dot + rule bookplate ornaments at head and tail
                val topCenterY = rect.top + h * 0.095f
                val botCenterY = rect.bottom - h * 0.095f
                drawOrnamentCluster(canvas, rect, cx, topCenterY, w, h, hairline, accentPaint, softPaint)
                drawOrnamentCluster(canvas, rect, cx, botCenterY, w, h, hairline, accentPaint, softPaint)
            }

            SpineStyle.DIAGONAL_SASH -> {
                // Crisp parallel diagonal ribbons at top and bottom (clipped cleanly to spine)
                val slant = (w * 0.55f).coerceIn(8f, 28f)
                val mainThickness = (h * 0.048f).coerceIn(5f, 13f)
                val thinThickness = (h * 0.015f).coerceIn(1.8f, 4f)
                val gap = (h * 0.016f).coerceIn(2f, 4.5f)

                // Top ribbons
                val topStart = rect.top + h * 0.05f
                drawDiagonalBar(canvas, rect.left - 2f, rect.right + 2f, topStart, slant, mainThickness, accentPaint)
                drawDiagonalBar(
                    canvas,
                    rect.left - 2f,
                    rect.right + 2f,
                    topStart + mainThickness + gap,
                    slant,
                    thinThickness,
                    softPaint
                )

                // Bottom ribbons
                val botStart = rect.bottom - h * 0.05f - slant - mainThickness
                drawDiagonalBar(
                    canvas,
                    rect.left - 2f,
                    rect.right + 2f,
                    botStart - gap - thinThickness,
                    slant,
                    thinThickness,
                    softPaint
                )
                drawDiagonalBar(canvas, rect.left - 2f, rect.right + 2f, botStart, slant, mainThickness, accentPaint)
            }
        }
    }

    private fun drawBindingLighting(canvas: Canvas, rect: RectF) {
        // Horizontal cylindrical shading + realistic left/right binding hinge grooves (mors)
        val horizontalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, 0f, rect.right, 0f,
                intArrayOf(
                    Color.argb(82, 0, 0, 0),
                    Color.argb(18, 0, 0, 0),
                    Color.argb(54, 0, 0, 0),
                    Color.argb(46, 255, 255, 255),
                    Color.argb(28, 255, 255, 255),
                    Color.argb(0, 255, 255, 255),
                    Color.argb(34, 0, 0, 0),
                    Color.argb(16, 255, 255, 255),
                    Color.argb(92, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.07f, 0.105f, 0.135f, 0.28f, 0.58f, 0.865f, 0.895f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, horizontalPaint)

        // Subtle headcap specular highlight & tailcap grounding shadow
        val verticalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.bottom,
                intArrayOf(
                    Color.argb(42, 255, 255, 255),
                    Color.argb(0, 255, 255, 255),
                    Color.argb(0, 0, 0, 0),
                    Color.argb(58, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.035f, 0.955f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, verticalPaint)
    }

    private fun drawTitleAndVolume(
        canvas: Canvas,
        rect: RectF,
        title: String,
        primaryColor: Int,
        secondaryColor: Int,
        style: SpineStyle,
        volumeNumber: Int?,
        showVolumeBadge: Boolean
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w < 13f) return

        val rawTitle = title.trim().ifBlank { "Sans titre" }
        val displayTitle = if (style == SpineStyle.ART_DECO) {
            rawTitle.uppercase(Locale.getDefault())
        } else {
            rawTitle
        }

        val usesSerif = when (style) {
            SpineStyle.CLASSIC_BANDS,
            SpineStyle.PLEIADE,
            SpineStyle.FRAMED,
            SpineStyle.LABEL_PLATE,
            SpineStyle.DOTS -> true
            SpineStyle.MINIMALIST,
            SpineStyle.TOP_ACCENT,
            SpineStyle.VERTICAL_STRIPE,
            SpineStyle.ART_DECO,
            SpineStyle.DIAGONAL_SASH -> false
        }

        val textColor = if (style == SpineStyle.LABEL_PLATE) primaryColor else secondaryColor
        val sizeFactor = when (style) {
            SpineStyle.VERTICAL_STRIPE -> 0.38f
            SpineStyle.FRAMED, SpineStyle.LABEL_PLATE, SpineStyle.PLEIADE -> 0.40f
            SpineStyle.ART_DECO -> 0.37f
            else -> 0.43f
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = (w * sizeFactor).coerceIn(8.5f, 26f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(
                if (usesSerif) Typeface.SERIF else Typeface.SANS_SERIF,
                Typeface.BOLD
            )
            letterSpacing = when (style) {
                SpineStyle.ART_DECO -> 0.09f
                SpineStyle.MINIMALIST -> 0.04f
                else -> 0.01f
            }
        }

        val maxTextW = when (style) {
            SpineStyle.PLEIADE -> h * 0.48f
            SpineStyle.TOP_ACCENT -> h * 0.56f
            SpineStyle.ART_DECO -> h * 0.56f
            SpineStyle.DIAGONAL_SASH -> h * 0.56f
            SpineStyle.LABEL_PLATE -> h * 0.62f
            SpineStyle.CLASSIC_BANDS, SpineStyle.DOTS -> h * 0.66f
            SpineStyle.MINIMALIST -> h * 0.72f
            SpineStyle.FRAMED, SpineStyle.VERTICAL_STRIPE -> h * 0.74f
        }

        val ellipsized = TextUtils.ellipsize(
            displayTitle,
            textPaint,
            maxTextW.coerceAtLeast(1f),
            TextUtils.TruncateAt.END
        ).toString()

        val fm = textPaint.fontMetrics
        val textBaselineOffset = -(fm.ascent + fm.descent) / 2f

        val titleX = if (style == SpineStyle.VERTICAL_STRIPE) {
            rect.left + w * 0.63f
        } else {
            rect.centerX()
        }
        val titleY = when (style) {
            SpineStyle.PLEIADE -> rect.top + h * 0.455f
            SpineStyle.TOP_ACCENT -> rect.top + h * 0.585f
            SpineStyle.MINIMALIST -> rect.top + h * 0.46f
            else -> rect.centerY()
        }

        canvas.save()
        canvas.translate(titleX, titleY)
        canvas.rotate(-90f)
        // Subtle crisp text shadow on wider non-inverted spines to improve readability
        if (w >= 26f && style != SpineStyle.LABEL_PLATE) {
            val shadowTextPaint = TextPaint(textPaint).apply {
                color = Color.argb(46, 0, 0, 0)
            }
            canvas.drawText(ellipsized, 0f, textBaselineOffset + 1f, shadowTextPaint)
        }
        canvas.drawText(ellipsized, 0f, textBaselineOffset, textPaint)
        canvas.restore()

        // Optional volume number badge or minimalist top accent mark
        if (showVolumeBadge && w >= 22f) {
            if (style == SpineStyle.TOP_ACCENT) {
                val badgeY = rect.top + h * 0.115f
                if (volumeNumber != null && volumeNumber > 0) {
                    drawSmallUprightBadge(
                        canvas = canvas,
                        text = volumeNumber.toString(),
                        centerX = rect.centerX(),
                        centerY = badgeY,
                        maxWidth = w * 0.72f,
                        textSizePx = (w * 0.34f).coerceIn(8f, 15f),
                        color = primaryColor,
                        usesSerif = false
                    )
                } else {
                    // Subtle geometric mark inside the upper block so it looks composed
                    val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = withAlpha(primaryColor, 155)
                    }
                    val r = (w * 0.09f).coerceIn(1.8f, 4f)
                    drawDiamond(canvas, rect.centerX(), badgeY, r, r, markPaint)
                }
            } else if (volumeNumber != null && volumeNumber > 0) {
                val footY = when (style) {
                    SpineStyle.MINIMALIST -> rect.bottom - h * 0.048f
                    SpineStyle.VERTICAL_STRIPE -> rect.bottom - h * 0.055f
                    else -> null
                }
                if (footY != null) {
                    drawSmallUprightBadge(
                        canvas = canvas,
                        text = volumeNumber.toString(),
                        centerX = if (style == SpineStyle.VERTICAL_STRIPE) rect.left + w * 0.63f else rect.centerX(),
                        centerY = footY,
                        maxWidth = w * 0.65f,
                        textSizePx = (w * 0.30f).coerceIn(7.5f, 13f),
                        color = withAlpha(secondaryColor, 220),
                        usesSerif = usesSerif
                    )
                }
            }
        }
    }

    private fun drawSmallUprightBadge(
        canvas: Canvas,
        text: String,
        centerX: Float,
        centerY: Float,
        maxWidth: Float,
        textSizePx: Float,
        color: Int,
        usesSerif: Boolean
    ) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSizePx
            this.textAlign = Paint.Align.CENTER
            this.typeface = Typeface.create(
                if (usesSerif) Typeface.SERIF else Typeface.SANS_SERIF,
                Typeface.BOLD
            )
        }
        val ellipsized = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
        val fm = paint.fontMetrics
        val baseline = centerY - (fm.ascent + fm.descent) / 2f
        canvas.drawText(ellipsized, centerX, baseline, paint)
    }

    private fun drawDiamond(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        paint: Paint
    ) {
        val path = Path().apply {
            moveTo(cx, cy - ry)
            lineTo(cx + rx, cy)
            lineTo(cx, cy + ry)
            lineTo(cx - rx, cy)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawFourPointStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        paint: Paint
    ) {
        val inner = r * 0.36f
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawChevron(
        canvas: Canvas,
        leftX: Float,
        rightX: Float,
        edgeY: Float,
        tipY: Float,
        paint: Paint
    ) {
        val cx = (leftX + rightX) / 2f
        val path = Path().apply {
            moveTo(leftX, edgeY)
            lineTo(cx, tipY)
            lineTo(rightX, edgeY)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawOrnamentCluster(
        canvas: Canvas,
        rect: RectF,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        hairline: Float,
        accentPaint: Paint,
        softPaint: Paint
    ) {
        val rx = (w * 0.12f).coerceIn(2.2f, 5.5f)
        val ry = rx * 1.15f
        val dotR = (w * 0.045f).coerceIn(1.2f, 2.5f)
        val dotOffsetY = ry + (h * 0.018f).coerceIn(2.5f, 5.5f)

        // Delicate horizontal rule split around the central diamond
        val ruleInset = w * 0.12f
        val gap = rx + (w * 0.06f).coerceIn(1.5f, 3.5f)
        if (cx - gap > rect.left + ruleInset) {
            canvas.drawRect(rect.left + ruleInset, cy - hairline / 2f, cx - gap, cy + hairline / 2f, softPaint)
            canvas.drawRect(cx + gap, cy - hairline / 2f, rect.right - ruleInset, cy + hairline / 2f, softPaint)
        }

        // Central diamond + vertical companion dots
        drawDiamond(canvas, cx, cy, rx, ry, accentPaint)
        canvas.drawCircle(cx, cy - dotOffsetY, dotR, softPaint)
        canvas.drawCircle(cx, cy + dotOffsetY, dotR, softPaint)
    }

    private fun drawDiagonalBar(
        canvas: Canvas,
        leftX: Float,
        rightX: Float,
        topLeftY: Float,
        slantDrop: Float,
        thickness: Float,
        paint: Paint
    ) {
        val path = Path().apply {
            moveTo(leftX, topLeftY)
            lineTo(rightX, topLeftY + slantDrop)
            lineTo(rightX, topLeftY + slantDrop + thickness)
            lineTo(leftX, topLeftY + thickness)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
