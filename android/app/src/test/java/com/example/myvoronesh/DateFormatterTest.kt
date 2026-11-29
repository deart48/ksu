package com.example.myvoronesh

import com.example.myvoronesh.profile.utils.formatBirthDate
import com.example.myvoronesh.profile.utils.normalizeBirthDateFromApi
import com.example.myvoronesh.profile.utils.normalizeBirthDateToApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateFormatterTest {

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
}
