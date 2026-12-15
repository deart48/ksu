package com.example.myvoronesh

import androidx.compose.ui.graphics.Color
import com.example.myvoronesh.core.ui.theme.QuestPalette
import com.example.myvoronesh.data.remote.ApiResponse
import com.example.myvoronesh.data.remote.AuthResponse
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.PhotoDto
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.data.remote.QuestDto
import com.example.myvoronesh.data.remote.ToggleVisitedResponse
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApiModelsAndMediaUrlTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun authResponse_parsesJwtAccessAndRefreshTokens() {
        val raw = """
            {
              "success": true,
              "token": "legacy-or-access",
              "accessToken": "jwt-access-123",
              "refreshToken": "refresh-456",
              "expiresIn": 900,
              "userId": "u-1",
              "user": {
                "id": "u-1",
                "login": "tester",
                "name": "Tester",
                "role": "USER"
              }
            }
        """.trimIndent()

        val parsed = json.decodeFromString<AuthResponse>(raw)
        assertTrue(parsed.success)
        assertEquals("jwt-access-123", parsed.resolvedAccessToken())
        assertEquals("refresh-456", parsed.refreshToken)
        assertEquals(900L, parsed.expiresIn)
        assertEquals("USER", parsed.user?.role)
    }

    @Test
    fun pointAndQuestAndPhotoDtos_parsePhase1Fields() {
        val questJson = """
            {"id":"q1","title":"Literature","color":"#FFD54F","difficulty":"easy","estimatedTimeMinutes":45,"orderIndex":1,"isSelected":1,"isEnabled":1,"totalPoints":5,"completedPoints":2}
        """.trimIndent()
        val quest = json.decodeFromString<QuestDto>(questJson)
        assertEquals("easy", quest.difficulty)
        assertEquals(45, quest.estimatedTimeMinutes)
        assertEquals(5, quest.totalPoints)

        val pointJson = """
            {"id":"p1","questId":"q1","title":"Pushkin","description":"Desc","shortDescription":"Short","latitude":51.67,"longitude":39.20,"visitDurationMin":25,"pointsReward":15,"visited":1}
        """.trimIndent()
        val point = json.decodeFromString<PointDto>(pointJson)
        assertEquals(25, point.visitDurationMin)
        assertEquals(15, point.pointsReward)
        assertEquals("Short", point.shortDescription)

        val photoJson = """
            {"id":"ph1","photoUrl":"photos/u1/ph1.jpg","fullUrl":"https://api.example/uploads/photos/u1/ph1.jpg","isPublic":true}
        """.trimIndent()
        val photo = json.decodeFromString<PhotoDto>(photoJson)
        assertTrue(photo.isPublic)

        val toggleResp = json.decodeFromString<ApiResponse<ToggleVisitedResponse>>(
            """{"success":true,"data":{"visited":true}}"""
        )
        assertTrue(toggleResp.success)
        assertEquals(true, toggleResp.data?.visited)
    }

    @Test
    fun mediaUrlResolver_handlesAbsoluteAndRelativePaths() {
        val base = "https://api.myvoronesh.example/"
        assertEquals(
            "https://cdn.example/a.jpg",
            MediaUrlResolver.resolve("https://cdn.example/a.jpg", null, base)
        )
        assertEquals(
            "https://api.myvoronesh.example/uploads/points/1.jpg",
            MediaUrlResolver.resolve("/uploads/points/1.jpg", null, base)
        )
        assertEquals(
            "https://api.myvoronesh.example/uploads/photos/u1/p.jpg",
            MediaUrlResolver.resolve(null, "photos/u1/p.jpg", base)
        )
        assertNull(MediaUrlResolver.resolve("  ", null, base))
    }

    @Test
    fun questPalette_resolvesAdaptiveDesignTokensByQuestId() {
        assertEquals(Color(0xFFFF9898), QuestPalette.accentFor("architecture", isDark = true))
        assertEquals(Color(0xFFE15B5B), QuestPalette.accentFor("architecture", isDark = false))
        assertEquals(Color(0xFFA8FFA6), QuestPalette.accentFor("parks", isDark = true))
        assertEquals(Color(0xFF2F8A3A), QuestPalette.accentFor("parks", isDark = false))
    }
}
