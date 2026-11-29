package com.example.myvoronesh

import com.example.myvoronesh.data.remote.ApiResponse
import com.example.myvoronesh.data.remote.AuthResponse
import com.example.myvoronesh.data.remote.MediaUrlResolver
import com.example.myvoronesh.data.remote.PhotoDto
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.data.remote.QuestDto
import com.example.myvoronesh.data.remote.ToggleVisitedResponse
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiModelsAndMediaUrlTest {

    private val gson = Gson()

    @Test
    fun authResponse_parsesJwtAccessAndRefreshTokens() {
        val json = """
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

        val parsed = gson.fromJson(json, AuthResponse::class.java)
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
        val quest = gson.fromJson(questJson, QuestDto::class.java)
        assertEquals("easy", quest.difficulty)
        assertEquals(45, quest.estimatedTimeMinutes)
        assertEquals(5, quest.totalPoints)

        val pointJson = """
            {"id":"p1","questId":"q1","title":"Pushkin","description":"Desc","shortDescription":"Short","latitude":51.67,"longitude":39.20,"visitDurationMin":25,"pointsReward":15,"visited":1}
        """.trimIndent()
        val point = gson.fromJson(pointJson, PointDto::class.java)
        assertEquals(25, point.visitDurationMin)
        assertEquals(15, point.pointsReward)
        assertEquals("Short", point.shortDescription)

        val photoJson = """
            {"id":"ph1","photoUrl":"photos/u1/ph1.jpg","fullUrl":"https://api.example/uploads/photos/u1/ph1.jpg","isPublic":true}
        """.trimIndent()
        val photo = gson.fromJson(photoJson, PhotoDto::class.java)
        assertTrue(photo.isPublic)

        val toggleType = object : TypeToken<ApiResponse<ToggleVisitedResponse>>() {}.type
        val toggleResp: ApiResponse<ToggleVisitedResponse> = gson.fromJson(
            """{"success":true,"data":{"visited":true}}""",
            toggleType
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
}
