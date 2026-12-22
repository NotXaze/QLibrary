package com.example.qlibrary.ui.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IsbnValidatorTest {

    @Test
    fun testCleanIsbn() {
        assertEquals("9780134685991", IsbnValidator.cleanIsbn("978-0-13-468599-1"))
        assertEquals("0134685997", IsbnValidator.cleanIsbn(" 0-13-468599-7 "))
        assertEquals("080442957X", IsbnValidator.cleanIsbn("0-8044-2957-x"))
        assertEquals("", IsbnValidator.cleanIsbn("   ---  "))
    }

    @Test
    fun testIsValidIsbn13() {
        assertTrue(IsbnValidator.isValidIsbn13("9780134685991"))
        assertTrue(IsbnValidator.isValidIsbn13("9780596520687"))
        assertTrue(IsbnValidator.isValidIsbn13("9791032305690")) // Valid 979 prefix
        assertFalse(IsbnValidator.isValidIsbn13("9780134685990")) // Wrong checksum
        assertFalse(IsbnValidator.isValidIsbn13("3017620422003")) // Valid EAN-13, but not 978/979 ISBN prefix
        assertFalse(IsbnValidator.isValidIsbn13("978013468599X")) // Non-digit in ISBN-13
        assertFalse(IsbnValidator.isValidIsbn13("12345")) // Too short
    }

    @Test
    fun testIsValidIsbn10() {
        assertTrue(IsbnValidator.isValidIsbn10("0134685997"))
        assertTrue(IsbnValidator.isValidIsbn10("080442957X"))
        assertFalse(IsbnValidator.isValidIsbn10("0134685990")) // Wrong checksum
        assertFalse(IsbnValidator.isValidIsbn10("08044295X7")) // X not in last position
        assertFalse(IsbnValidator.isValidIsbn10("ABCDEFGHIJ")) // Invalid chars
    }

    @Test
    fun testIsValidIsbnCombined() {
        assertTrue(IsbnValidator.isValidIsbn("978-0-13-468599-1"))
        assertTrue(IsbnValidator.isValidIsbn("0-8044-2957-x"))
        assertFalse(IsbnValidator.isValidIsbn("3017620422003"))
        assertFalse(IsbnValidator.isValidIsbn(""))
    }

    @Test
    fun testExtractValidIsbn() {
        assertEquals("9780134685991", IsbnValidator.extractValidIsbn("978-0-13-468599-1"))
        assertEquals("080442957X", IsbnValidator.extractValidIsbn("ISBN 0-8044-2957-X"))
        // Optical scan fallback accepts 978/979 13-digit EAN and 10-digit strings
        assertEquals("9780134685990", IsbnValidator.extractValidIsbn("9780134685990"))
        assertNull(IsbnValidator.extractValidIsbn("3017620422003")) // Non-book EAN-13 rejected
        assertNull(IsbnValidator.extractValidIsbn("INVALID123"))
        assertNull(IsbnValidator.extractValidIsbn("12345"))
    }
}
