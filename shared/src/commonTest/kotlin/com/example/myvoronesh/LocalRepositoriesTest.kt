package com.example.myvoronesh

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.local.KeyValueStore
import com.example.myvoronesh.data.local.LocalFavoritesRepository
import com.example.myvoronesh.data.local.LocalInterestsRepository
import com.example.myvoronesh.data.local.LocalRouteRepository
import com.example.myvoronesh.features.map.models.QuestPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalRepositoriesTest {

    private class InMemoryKv : KeyValueStore {
        private val strings = mutableMapOf<String, String>()
        private val booleans = mutableMapOf<String, Boolean>()

        override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
            booleans[key] ?: defaultValue

        override fun putBoolean(key: String, value: Boolean) {
            booleans[key] = value
        }

        override fun getString(key: String, defaultValue: String?): String? =
            strings[key] ?: defaultValue

        override fun putString(key: String, value: String?) {
            if (value == null) strings.remove(key) else strings[key] = value
        }
    }

    @Test
    fun interestsAndFavorites_persistAndToggleCleanly() {
        val kv = InMemoryKv()
        val interests = LocalInterestsRepository(kv)
        assertFalse(interests.hasCompletedOnboarding.value)

        interests.toggleInterest("architecture")
        interests.toggleInterest("parks")
        assertEquals(setOf("architecture", "parks"), interests.selectedInterests.value)

        interests.toggleInterest("parks")
        assertEquals(setOf("architecture"), interests.selectedInterests.value)
        interests.markOnboardingCompleted()
        assertTrue(interests.hasCompletedOnboarding.value)

        val favorites = LocalFavoritesRepository(kv)
        favorites.toggleFavorite("p1")
        assertTrue(favorites.isFavorite("p1"))
        favorites.toggleFavorite("p1")
        assertFalse(favorites.isFavorite("p1"))
    }

    @Test
    fun routeRepositoryAndDiscoveryRanking_workEndToEnd() {
        val kv = InMemoryKv()
        val routes = LocalRouteRepository(kv)
        val p1 = QuestPoint("1", "architecture", "Успенский храм", "Храм", 51.6738, 39.2117)
        val p2 = QuestPoint("2", "parks", "Кольцовский сквер", "Сквер", 51.6659, 39.2020)
        val p3 = QuestPoint("3", "music", "Филармония", "Зал", 51.6678, 39.2056)

        routes.addToRoute("1")
        routes.addToRoute("2")
        routes.addToRoute("3")
        routes.movePoint(0, 2)
        assertEquals(listOf("2", "3", "1"), routes.basketPointIds.value)

        routes.saveCompletedRoute("Прогулка", listOf(p1, p2, p3))
        assertEquals(1, routes.savedRoutes.value.size)
        assertEquals(2, routes.activityStreakDays.value)

        val discovery = DiscoveryRepository()
        val ranked = discovery.rankRecommendations(
            points = listOf(p2, p1, p3),
            interests = setOf("architecture"),
            userLocation = GeoPoint(51.6735, 39.2115)
        )
        assertEquals("1", ranked.first().point.id)
    }
}
