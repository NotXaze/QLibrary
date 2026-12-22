package com.example.qlibrary.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class SpineColors(
    val primaryHex: String,
    val secondaryHex: String
)

enum class SpineStyle(val label: String) {
    CLASSIC_BANDS("Classique"),
    PLEIADE("Pléiade"),
    MINIMALIST("Épuré"),
    FRAMED("Encadré"),
    TOP_ACCENT("Bicolore"),
    LABEL_PLATE("Étiquette"),
    VERTICAL_STRIPE("Demi-reliure"),
    ART_DECO("Art Déco"),
    DOTS("Ornements"),
    DIAGONAL_SASH("Ruban");

    companion object {
        fun fromName(name: String?): SpineStyle {
            if (name.isNullOrBlank()) return CLASSIC_BANDS
            val normalized = name.trim().uppercase(Locale.ROOT)
            if (normalized == "CLASSIC") return CLASSIC_BANDS
            return entries.firstOrNull { it.name == normalized } ?: CLASSIC_BANDS
        }
    }
}

object SpineColorExtractor {

    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
    private const val MAX_ANALYSIS_DIMENSION_PX = 144

    private val curatedFallbackPalettes = listOf(
        SpineColors("#2C3E50", "#F0E6D2"), // Bleu nuit & crème
        SpineColors("#6B2737", "#F4DFB0"), // Bordeaux & or pâle
        SpineColors("#2D4F3C", "#E8F0E4"), // Vert forêt & sauge clair
        SpineColors("#8C5A2B", "#FFF4E0"), // Ocre & ivoire
        SpineColors("#4A3B5C", "#F0E6F6"), // Prune & lavande claire
        SpineColors("#1F5C66", "#E0F2F1"), // Canard & menthe pâle
        SpineColors("#8B3A2B", "#FBE9E7"), // Terracotta & crème
        SpineColors("#3E4A59", "#ECEFF1"), // Ardoise & gris clair
        SpineColors("#5B4636", "#F3E5D8"), // Brun cuir & parchemin
        SpineColors("#284B7A", "#E3EEF9")  // Bleu roi & bleu glacier
    )

    val editableColorSwatches = listOf(
        // Bleus & verts de reliure
        "#1B2A4A", "#2C3E50", "#284B7A", "#1F5C66",
        "#2D4F3C", "#4E6E58",
        // Rouges, ocres & cuirs
        "#6B2737", "#8B2635", "#8B3A2B", "#A65E2E",
        "#8C5A2B", "#5B4636",
        // Prunes, ardoises & sombres
        "#4A3B5C", "#6A4C6E", "#3E4A59", "#1E1B18",
        // Ors, parchemins & clairs
        "#C9A227", "#D4AF37", "#E6C77A", "#F4DFB0",
        "#F0E6D2", "#E8DFD3", "#D9B8B4", "#FAF8F5"
    )

    fun defaultColorsForTitle(title: String): SpineColors {
        val hash = title.trim().lowercase().hashCode()
        val index = (hash and 0x7FFFFFFF) % curatedFallbackPalettes.size
        return curatedFallbackPalettes[index]
    }

    fun resolveColors(
        title: String,
        primaryHex: String?,
        secondaryHex: String?
    ): SpineColors {
        val fallback = defaultColorsForTitle(title)
        val p = primaryHex?.takeIf { isValidHex(it) }?.trim()?.uppercase() ?: fallback.primaryHex
        val s = secondaryHex?.takeIf { isValidHex(it) }?.trim()?.uppercase() ?: fallback.secondaryHex
        return SpineColors(primaryHex = p, secondaryHex = s)
    }

    fun isValidHex(hex: String?): Boolean {
        if (hex.isNullOrBlank()) return false
        return HEX_COLOR_REGEX.matches(hex.trim())
    }

    fun toHex(color: Int): String = String.format(Locale.ROOT, "#%06X", 0xFFFFFF and color)

    fun parseColorSafe(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return runCatching { Color.parseColor(hex.trim()) }.getOrDefault(fallback)
    }

    suspend fun extractFromCoverUrl(
        context: Context,
        coverUrl: String?,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ): SpineColors? {
        if (coverUrl.isNullOrBlank()) return null
        val trimmedUrl = coverUrl.trim()
        val safeUrl = if (trimmedUrl.startsWith("http://")) {
            trimmedUrl.replaceFirst("http://", "https://")
        } else {
            trimmedUrl
        }
        return withContext(ioDispatcher) {
            try {
                // Fast OOM-safe sampled decoding for local cover files
                if (safeUrl.startsWith("file://")) {
                    val localColors = extractFromLocalFileUri(safeUrl)
                    if (localColors != null) return@withContext localColors
                }

                val loader = Coil.imageLoader(context.applicationContext)
                val request = ImageRequest.Builder(context.applicationContext)
                    .data(safeUrl)
                    .size(96, 144)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                if (result is SuccessResult) {
                    val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@withContext null
                    extractFromBitmap(bitmap)
                } else {
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun extractFromLocalFileUri(fileUri: String): SpineColors? {
        val path = Uri.parse(fileUri).path ?: return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = CoverImageStorage.calculateInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimensionPx = MAX_ANALYSIS_DIMENSION_PX
            )
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
        return try {
            extractFromBitmap(bitmap)
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    fun extractFromBitmap(bitmap: Bitmap): SpineColors {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return curatedFallbackPalettes.first()
        }
        var workingBitmap: Bitmap = bitmap
        var ownsWorkingBitmap = false
        return try {
            if (bitmap.config == Bitmap.Config.HARDWARE) {
                workingBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                    ?: return curatedFallbackPalettes.first()
                ownsWorkingBitmap = true
            }
            val w = workingBitmap.width
            val h = workingBitmap.height
            val largest = max(w, h)
            if (largest > MAX_ANALYSIS_DIMENSION_PX) {
                val scale = MAX_ANALYSIS_DIMENSION_PX.toFloat() / largest.toFloat()
                val targetW = (w * scale).roundToInt().coerceAtLeast(1)
                val targetH = (h * scale).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(workingBitmap, targetW, targetH, true)
                if (ownsWorkingBitmap && workingBitmap !== scaled && !workingBitmap.isRecycled) {
                    workingBitmap.recycle()
                }
                workingBitmap = scaled
                ownsWorkingBitmap = scaled !== bitmap
            }
            val sw = workingBitmap.width
            val sh = workingBitmap.height
            val pixels = IntArray(sw * sh)
            workingBitmap.getPixels(pixels, 0, sw, 0, 0, sw, sh)
            extractTwoColorsFromArgb(pixels)
        } catch (_: OutOfMemoryError) {
            curatedFallbackPalettes.first()
        } finally {
            if (ownsWorkingBitmap && !workingBitmap.isRecycled) {
                workingBitmap.recycle()
            }
        }
    }

    /**
     * Pure pixel-based extraction (testable on JVM without Android Color APIs).
     * Extracts a dominant spine background color and a harmonious accent/text color.
     */
    fun extractTwoColorsFromArgb(pixels: IntArray): SpineColors {
        if (pixels.isEmpty()) return curatedFallbackPalettes.first()

        data class Bucket(
            var count: Int = 0,
            var rSum: Long = 0,
            var gSum: Long = 0,
            var bSum: Long = 0
        ) {
            fun avgR(): Int = (rSum / count).toInt().coerceIn(0, 255)
            fun avgG(): Int = (gSum / count).toInt().coerceIn(0, 255)
            fun avgB(): Int = (bSum / count).toInt().coerceIn(0, 255)
        }

        val buckets = HashMap<Int, Bucket>()
        for (argb in pixels) {
            val a = (argb ushr 24) and 0xFF
            if (a < 180) continue
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            // Quantize to 16 levels per channel (4 bits)
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val bucket = buckets.getOrPut(key) { Bucket() }
            bucket.count++
            bucket.rSum += r
            bucket.gSum += g
            bucket.bSum += b
        }

        if (buckets.isEmpty()) return curatedFallbackPalettes.first()

        val scored = buckets.values.map { bucket ->
            val r = bucket.avgR()
            val g = bucket.avgG()
            val b = bucket.avgB()
            val sat = saturation(r, g, b)
            val lum = relativeLuminance(r, g, b)
            // Prefer rich colors; mildly penalize pure white or pure black backgrounds
            val extremePenalty = when {
                lum > 0.88 -> 0.25
                lum < 0.04 -> 0.45
                else -> 1.0
            }
            val score = bucket.count * (1.0 + sat * 2.2) * extremePenalty
            Triple(Triple(r, g, b), score, bucket.count)
        }.sortedByDescending { it.second }

        val primaryRgb = scored.first().first
        val primaryLum = relativeLuminance(primaryRgb.first, primaryRgb.second, primaryRgb.third)

        // Pick a second color from the cover that is visually distinct from the primary
        val secondaryCandidate = scored.drop(1).firstOrNull { (rgb, _, count) ->
            count >= (pixels.size / 120).coerceAtLeast(1) &&
                colorDistance(primaryRgb, rgb) >= 75.0 &&
                contrastRatio(primaryRgb, rgb) >= 2.2
        }?.first

        // Ensure legible text/accent contrast against primary
        val secondaryRgb = if (secondaryCandidate != null && contrastRatio(primaryRgb, secondaryCandidate) >= 3.0) {
            secondaryCandidate
        } else {
            // Fall back to high-contrast warm cream or deep charcoal
            if (primaryLum < 0.42) Triple(245, 239, 230) else Triple(30, 27, 24)
        }

        return SpineColors(
            primaryHex = rgbToHex(primaryRgb.first, primaryRgb.second, primaryRgb.third),
            secondaryHex = rgbToHex(secondaryRgb.first, secondaryRgb.second, secondaryRgb.third)
        )
    }

    private fun rgbToHex(r: Int, g: Int, b: Int): String =
        String.format(Locale.ROOT, "#%02X%02X%02X", r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

    private fun saturation(r: Int, g: Int, b: Int): Double {
        val rf = r / 255.0
        val gf = g / 255.0
        val bf = b / 255.0
        val mx = max(rf, max(gf, bf))
        val mn = min(rf, min(gf, bf))
        return if (mx == 0.0) 0.0 else (mx - mn) / mx
    }

    private fun colorDistance(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>): Double {
        val dr = (a.first - b.first).toDouble()
        val dg = (a.second - b.second).toDouble()
        val db = (a.third - b.third).toDouble()
        return kotlin.math.sqrt(dr * dr + dg * dg + db * db)
    }

    fun relativeLuminance(r: Int, g: Int, b: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    fun contrastRatio(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>): Double {
        val la = relativeLuminance(a.first, a.second, a.third)
        val lb = relativeLuminance(b.first, b.second, b.third)
        val lighter = max(la, lb)
        val darker = min(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
