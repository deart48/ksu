package com.example.myvoronesh

import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidBuildConfigTest {

    @Test
    fun apiBaseUrl_endsWithSlash() {
        assertTrue(BuildConfig.API_BASE_URL.endsWith("/"))
    }
}
