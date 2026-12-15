package com.example.myvoronesh

import com.example.myvoronesh.core.utils.formatBirthDate
import com.example.myvoronesh.core.utils.isValidBirthDate
import com.example.myvoronesh.core.utils.isValidEmail
import com.example.myvoronesh.core.utils.normalizeBirthDateFromApi
import com.example.myvoronesh.core.utils.normalizeBirthDateToApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DateFormatterAndValidatorTest {

    @Test
    fun birthDateConverters_handleApiAndDisplayFormats() {
        assertEquals("15.05.1998", normalizeBirthDateFromApi("1998-05-15"))
        assertEquals("15.05.1998", normalizeBirthDateFromApi("15.05.1998"))
        assertEquals("", normalizeBirthDateFromApi(""))

        assertEquals("1998-05-15", normalizeBirthDateToApi("15.05.1998"))
        assertEquals("1998-05-15", normalizeBirthDateToApi("1998-05-15"))
        assertNull(normalizeBirthDateToApi(" "))

        assertEquals("15.05.1998", formatBirthDate("15.05.1998"))
        assertEquals("15.05.1998", formatBirthDate("15051998"))
        assertEquals("—", formatBirthDate(""))
    }

    @Test
    fun birthDateValidation_checksLeapYearsAndMonths() {
        assertTrue(isValidBirthDate("29.02.2000"))
        assertFalse(isValidBirthDate("29.02.2001"))
        assertFalse(isValidBirthDate("31.04.1995"))
        assertFalse(isValidBirthDate("99.99.2000"))
    }

    @Test
    fun emailValidation_handlesValidAndInvalidAddresses() {
        assertTrue(isValidEmail("user@voronezh.ru"))
        assertTrue(isValidEmail("  explorer+test@example.com  "))
        assertFalse(isValidEmail("not-an-email"))
        assertFalse(isValidEmail("user@domain"))
        assertFalse(isValidEmail(""))
    }
}
