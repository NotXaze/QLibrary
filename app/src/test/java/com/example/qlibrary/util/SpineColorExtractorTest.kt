package com.example.qlibrary.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpineColorExtractorTest {

    @Test
    fun extractTwoColors_prefersDominantRichColorAndContrastingAccent() {
        val pixels = IntArray(100) { index ->
            if (index < 75) {
                // Deep teal background (#125560)
                (0xFF shl 24) or (0x12 shl 16) or (0x55 shl 8) or 0x60
            } else {
                // Warm gold accent (#E6B830)
                (0xFF shl 24) or (0xE6 shl 16) or (0xB8 shl 8) or 0x30
            }
        }

        val colors = SpineColorExtractor.extractTwoColorsFromArgb(pixels)
        assertTrue(SpineColorExtractor.isValidHex(colors.primaryHex))
        assertTrue(SpineColorExtractor.isValidHex(colors.secondaryHex))
        assertEquals("#125560", colors.primaryHex)
        assertEquals("#E6B830", colors.secondaryHex)
    }

    @Test
    fun extractTwoColors_fallsBackToHighContrastSecondaryWhenMonochrome() {
        val pixels = IntArray(100) {
            // Solid dark navy (#1A233A)
            (0xFF shl 24) or (0x1A shl 16) or (0x23 shl 8) or 0x3A
        }

        val colors = SpineColorExtractor.extractTwoColorsFromArgb(pixels)
        assertEquals("#1A233A", colors.primaryHex)
        // Secondary should be light cream for contrast
        assertEquals("#F5EFE6", colors.secondaryHex)
    }

    @Test
    fun extractTwoColors_ignoresTransparentPixels() {
        val pixels = IntArray(50) { 0x00000000 }
        val colors = SpineColorExtractor.extractTwoColorsFromArgb(pixels)
        assertTrue(SpineColorExtractor.isValidHex(colors.primaryHex))
        assertTrue(SpineColorExtractor.isValidHex(colors.secondaryHex))
    }

    @Test
    fun isValidHex_validatesFormat() {
        assertTrue(SpineColorExtractor.isValidHex("#2C3E50"))
        assertTrue(SpineColorExtractor.isValidHex("#abcdef"))
        assertFalse(SpineColorExtractor.isValidHex("2C3E50"))
        assertFalse(SpineColorExtractor.isValidHex("#FFF"))
        assertFalse(SpineColorExtractor.isValidHex(null))
    }

    @Test
    fun resolveColors_keepsCustomValidColors() {
        val resolved = SpineColorExtractor.resolveColors("Dune", "#8c5a2b", "#fff4e0")
        assertEquals("#8C5A2B", resolved.primaryHex)
        assertEquals("#FFF4E0", resolved.secondaryHex)
    }

    @Test
    fun spineStyle_fromName_supportsAllEntriesAndLegacyValues() {
        assertEquals(10, SpineStyle.entries.size)
        for (style in SpineStyle.entries) {
            assertEquals(style, SpineStyle.fromName(style.name))
            assertEquals(style, SpineStyle.fromName(style.name.lowercase()))
            assertTrue(style.label.isNotBlank())
        }
        assertEquals(SpineStyle.CLASSIC_BANDS, SpineStyle.fromName("CLASSIC"))
        assertEquals(SpineStyle.CLASSIC_BANDS, SpineStyle.fromName(null))
        assertEquals(SpineStyle.CLASSIC_BANDS, SpineStyle.fromName("UNKNOWN_STYLE"))
    }

    @Test
    fun editableColorSwatches_areAllValidHexColors() {
        assertTrue(SpineColorExtractor.editableColorSwatches.size >= 16)
        for (hex in SpineColorExtractor.editableColorSwatches) {
            assertTrue("Invalid swatch hex: $hex", SpineColorExtractor.isValidHex(hex))
        }
    }

    @Test
    fun extractTwoColors_emptyPixelsFallsBackToCuratedPalette() {
        val colors = SpineColorExtractor.extractTwoColorsFromArgb(IntArray(0))
        assertTrue(SpineColorExtractor.isValidHex(colors.primaryHex))
        assertTrue(SpineColorExtractor.isValidHex(colors.secondaryHex))
    }

    @Test
    fun extractTwoColors_monochromeLightUsesDarkSecondaryForContrast() {
        val pixels = IntArray(100) {
            // Soft warm beige (#E8DEC8)
            (0xFF shl 24) or (0xE8 shl 16) or (0xDE shl 8) or 0xC8
        }
        val colors = SpineColorExtractor.extractTwoColorsFromArgb(pixels)
        assertEquals("#E8DEC8", colors.primaryHex)
        assertEquals("#1E1B18", colors.secondaryHex)
    }

    @Test
    fun resolveColors_replacesInvalidCustomHexWithDeterministicFallback() {
        val fallback = SpineColorExtractor.defaultColorsForTitle("Fondation")
        val resolved = SpineColorExtractor.resolveColors("Fondation", "not-a-color", "#123")
        assertEquals(fallback.primaryHex, resolved.primaryHex)
        assertEquals(fallback.secondaryHex, resolved.secondaryHex)
    }

    @Test
    fun contrastRatio_blackAndWhiteIsMaximum21() {
        val ratio = SpineColorExtractor.contrastRatio(Triple(255, 255, 255), Triple(0, 0, 0))
        assertEquals(21.0, ratio, 0.01)
    }

    @Test
    fun coverImageStorage_calculateInSampleSize_returnsExpectedPowersOfTwo() {
        assertEquals(1, CoverImageStorage.calculateInSampleSize(800, 600, 1200))
        assertEquals(1, CoverImageStorage.calculateInSampleSize(1200, 1200, 1200))
        assertEquals(2, CoverImageStorage.calculateInSampleSize(2400, 1800, 1200))
        assertEquals(4, CoverImageStorage.calculateInSampleSize(4800, 3600, 1200))
        assertEquals(8, CoverImageStorage.calculateInSampleSize(9600, 7200, 1200))
        assertEquals(1, CoverImageStorage.calculateInSampleSize(0, 0, 1200))
        assertEquals(1, CoverImageStorage.calculateInSampleSize(4000, 3000, 0))
    }

    @Test
    fun coverImageStorage_remoteUrlHelpers_detectAndUpgradeHttp() {
        assertTrue(CoverImageStorage.isRemoteHttpUrl("https://example.com/a.jpg"))
        assertTrue(CoverImageStorage.isRemoteHttpUrl("  HTTP://example.com/a.jpg  "))
        assertFalse(CoverImageStorage.isRemoteHttpUrl("file:///data/user/0/app/files/covers/a.jpg"))
        assertFalse(CoverImageStorage.isRemoteHttpUrl("content://media/picker/123"))
        assertFalse(CoverImageStorage.isRemoteHttpUrl(null))
        assertFalse(CoverImageStorage.isRemoteHttpUrl("   "))

        assertEquals("https://example.com/a.jpg", CoverImageStorage.normalizeRemoteUrl("http://example.com/a.jpg"))
        assertEquals("https://example.com/a.jpg", CoverImageStorage.normalizeRemoteUrl("  HTTP://example.com/a.jpg "))
        assertEquals("https://example.com/a.jpg", CoverImageStorage.normalizeRemoteUrl("https://example.com/a.jpg"))
    }
}
