package algorithm

import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

data class PoiFeature(
    val id: String,
    val title: String,
    val questId: String,
    val latitude: Double,
    val longitude: Double,
    val pointsReward: Int,
    val tags: Set<String>,
    val averageRating: Double? = null,
    val ratingsCount: Int = 0,
    val distanceMeters: Double? = null
)

data class UserInteraction(
    val userId: String,
    val poiId: String,
    val rating: Int? = null,
    val visited: Boolean = false,
    val isFavorite: Boolean = false,
    val viewCount: Int = 0
) {
    fun strength(): Double {
        val base = when {
            rating != null -> (rating.coerceIn(1, 5) / 5.0)
            isFavorite -> 0.85
            visited -> 0.65
            viewCount > 0 -> (0.20 + 0.05 * (viewCount - 1)).coerceAtMost(0.40)
            else -> 0.0
        }
        return if (isFavorite && rating != null) (base + 0.10).coerceAtMost(1.0) else base
    }
}

data class ScoredRecommendation(
    val poiId: String,
    val score: Double,
    val contentScore: Double,
    val cfScore: Double?,
    val distanceMeters: Double?,
    val reason: String
)

data class HybridFeedResult(
    val strategy: String,
    val userInteractionCount: Int,
    val totalCollaborativeUsers: Int,
    val totalCollaborativeInteractions: Int,
    val switchingThresholdMet: Boolean,
    val items: List<ScoredRecommendation>
)

object HybridRecommender {
    const val STRATEGY_HYBRID_CF = "HYBRID_CF"
    const val STRATEGY_CONTENT_FALLBACK = "CONTENT_BASED_FALLBACK"
    const val STRATEGY_CONTENT_ONLY = "CONTENT_ONLY"
    const val STRATEGY_CF_ONLY = "CF_ONLY"

    const val MIN_USER_INTERACTIONS_FOR_CF = 5
    const val MIN_GLOBAL_USERS_FOR_CF = 5
    const val MIN_GLOBAL_INTERACTIONS_FOR_CF = 20
    const val CF_TOP_K_NEIGHBORS = 15
    const val HYBRID_CF_WEIGHT = 0.50

    enum class Mode {
        SWITCHING_HYBRID,
        CONTENT_ONLY,
        CF_ONLY
    }

    fun recommend(
        targetUserId: String?,
        candidates: List<PoiFeature>,
        explicitInterestWeights: Map<String, Double>,
        allInteractions: List<UserInteraction>,
        userLocation: GeoCoordinate? = null,
        excludeVisited: Boolean = false,
        limit: Int = 20,
        mode: Mode = Mode.SWITCHING_HYBRID
    ): HybridFeedResult {
        if (candidates.isEmpty()) {
            return HybridFeedResult(
                strategy = STRATEGY_CONTENT_FALLBACK,
                userInteractionCount = 0,
                totalCollaborativeUsers = 0,
                totalCollaborativeInteractions = 0,
                switchingThresholdMet = false,
                items = emptyList()
            )
        }

        val poiById = candidates.associateBy { it.id }

        // Build per-user interaction vectors (poiId -> strength)
        val interactionsByUser = mutableMapOf<String, MutableMap<String, Double>>()
        val targetVisitedIds = mutableSetOf<String>()
        var totalInteractions = 0

        for (inter in allInteractions) {
            val strength = inter.strength()
            if (strength <= 0.0) continue
            totalInteractions++
            interactionsByUser
                .getOrPut(inter.userId) { mutableMapOf() }
                .merge(inter.poiId, strength) { a, b -> maxOf(a, b) }
            if (inter.userId == targetUserId && inter.visited) {
                targetVisitedIds.add(inter.poiId)
            }
        }

        val targetInteractions = targetUserId?.let { interactionsByUser[it] }.orEmpty()
        val userInteractionCount = targetInteractions.size
        val activeUsersCount = interactionsByUser.count { it.value.isNotEmpty() }

        // Compute content-based tag profile from explicit onboarding interests + positive implicit history
        val userTagProfile = buildUserTagProfile(
            explicitInterests = explicitInterestWeights,
            targetInteractions = targetInteractions,
            poiById = poiById
        )

        // Compute collaborative neighbors when needed
        val neighbors = if (targetUserId != null && mode != Mode.CONTENT_ONLY && targetInteractions.isNotEmpty()) {
            findSimilarUsers(
                targetUserId = targetUserId,
                targetVector = targetInteractions,
                allUserVectors = interactionsByUser
            )
        } else {
            emptyList()
        }

        val cfThresholdMet = targetUserId != null &&
            userInteractionCount >= MIN_USER_INTERACTIONS_FOR_CF &&
            activeUsersCount >= MIN_GLOBAL_USERS_FOR_CF &&
            totalInteractions >= MIN_GLOBAL_INTERACTIONS_FOR_CF &&
            neighbors.isNotEmpty()

        val filteredCandidates = if (excludeVisited && targetVisitedIds.isNotEmpty()) {
            candidates.filterNot { it.id in targetVisitedIds }
        } else {
            candidates
        }

        val effectiveStrategy = when (mode) {
            Mode.CONTENT_ONLY -> STRATEGY_CONTENT_ONLY
            Mode.CF_ONLY -> STRATEGY_CF_ONLY
            Mode.SWITCHING_HYBRID -> if (cfThresholdMet) STRATEGY_HYBRID_CF else STRATEGY_CONTENT_FALLBACK
        }

        val scored = filteredCandidates.map { poi ->
            val distance = poi.distanceMeters ?: userLocation?.let { loc ->
                GeoUtils.haversineDistanceMeters(loc.latitude, loc.longitude, poi.latitude, poi.longitude)
            }

            val isVisited = poi.id in targetVisitedIds
            val noveltyMultiplier = if (isVisited) 0.65 else 1.0

            val cbScore = computeContentScore(
                poi = poi,
                userTagProfile = userTagProfile,
                distanceMeters = distance,
                hasLocation = userLocation != null || poi.distanceMeters != null
            ) * noveltyMultiplier

            val cfRaw = if (neighbors.isNotEmpty()) {
                predictCollaborativeScore(
                    poiId = poi.id,
                    neighbors = neighbors,
                    allUserVectors = interactionsByUser
                )
            } else {
                null
            }
            val cfScore = cfRaw?.let { it * noveltyMultiplier }

            val finalScore = when (mode) {
                Mode.CONTENT_ONLY -> cbScore
                Mode.CF_ONLY -> cfScore ?: (0.10 * computeQualityScore(poi) * noveltyMultiplier)
                Mode.SWITCHING_HYBRID -> {
                    if (cfThresholdMet) {
                        val effectiveCf = cfScore ?: (0.40 * cbScore)
                        HYBRID_CF_WEIGHT * effectiveCf + (1.0 - HYBRID_CF_WEIGHT) * cbScore
                    } else {
                        cbScore
                    }
                }
            }

            val reason = buildReason(
                strategy = effectiveStrategy,
                poi = poi,
                userTagProfile = userTagProfile,
                cfScore = cfScore,
                distanceMeters = distance
            )

            ScoredRecommendation(
                poiId = poi.id,
                score = roundScore(finalScore),
                contentScore = roundScore(cbScore),
                cfScore = cfScore?.let { roundScore(it) },
                distanceMeters = distance,
                reason = reason
            )
        }.sortedWith(
            compareByDescending<ScoredRecommendation> { it.score }
                .thenBy { it.distanceMeters ?: Double.MAX_VALUE }
                .thenBy { it.poiId }
        ).take(limit.coerceIn(1, 100))

        return HybridFeedResult(
            strategy = effectiveStrategy,
            userInteractionCount = userInteractionCount,
            totalCollaborativeUsers = activeUsersCount,
            totalCollaborativeInteractions = totalInteractions,
            switchingThresholdMet = cfThresholdMet,
            items = scored
        )
    }

    private fun buildUserTagProfile(
        explicitInterests: Map<String, Double>,
        targetInteractions: Map<String, Double>,
        poiById: Map<String, PoiFeature>
    ): Map<String, Double> {
        val weights = mutableMapOf<String, Double>()
        for ((tag, w) in explicitInterests) {
            if (w > 0.0) {
                weights[tag] = (weights[tag] ?: 0.0) + w
            }
        }
        for ((poiId, strength) in targetInteractions) {
            if (strength >= 0.60) {
                val poi = poiById[poiId] ?: continue
                for (tag in poi.tags) {
                    weights[tag] = (weights[tag] ?: 0.0) + strength * 0.55
                }
            }
        }
        val maxWeight = weights.values.maxOrNull() ?: return emptyMap()
        if (maxWeight <= 0.0) return emptyMap()
        return weights.mapValues { (_, v) -> v / maxWeight }
    }

    private fun computeContentScore(
        poi: PoiFeature,
        userTagProfile: Map<String, Double>,
        distanceMeters: Double?,
        hasLocation: Boolean
    ): Double {
        val tagScore = if (userTagProfile.isEmpty() || poi.tags.isEmpty()) {
            0.45
        } else {
            val dot = poi.tags.sumOf { tag -> userTagProfile[tag] ?: 0.0 }
            val userNorm = sqrt(userTagProfile.values.sumOf { it * it })
            val poiNorm = sqrt(poi.tags.size.toDouble())
            if (userNorm > 0.0 && poiNorm > 0.0) (dot / (userNorm * poiNorm)).coerceIn(0.0, 1.0) else 0.0
        }

        val qualityScore = computeQualityScore(poi)

        return if (hasLocation && distanceMeters != null) {
            val geoScore = exp(-distanceMeters / 3000.0).coerceIn(0.0, 1.0)
            0.50 * tagScore + 0.25 * geoScore + 0.25 * qualityScore
        } else {
            0.65 * tagScore + 0.35 * qualityScore
        }
    }

    private fun computeQualityScore(poi: PoiFeature): Double {
        val priorMean = 4.0
        val priorWeight = 3.0
        val avg = poi.averageRating
        val count = poi.ratingsCount
        val bayesian = if (avg != null && count > 0) {
            (priorWeight * priorMean + avg * count) / (priorWeight + count)
        } else {
            priorMean
        }
        val normalizedRating = (bayesian / 5.0).coerceIn(0.0, 1.0)
        val rewardScore = (poi.pointsReward / 25.0).coerceIn(0.0, 1.0)
        return 0.80 * normalizedRating + 0.20 * rewardScore
    }

    private data class NeighborSimilarity(
        val userId: String,
        val similarity: Double
    )

    private fun findSimilarUsers(
        targetUserId: String,
        targetVector: Map<String, Double>,
        allUserVectors: Map<String, Map<String, Double>>
    ): List<NeighborSimilarity> {
        val targetNorm = sqrt(targetVector.values.sumOf { it * it })
        if (targetNorm <= 0.0) return emptyList()

        val neighbors = mutableListOf<NeighborSimilarity>()
        for ((otherUserId, otherVector) in allUserVectors) {
            if (otherUserId == targetUserId || otherVector.isEmpty()) continue

            var dot = 0.0
            var overlap = 0
            for ((poiId, targetVal) in targetVector) {
                val otherVal = otherVector[poiId]
                if (otherVal != null) {
                    dot += targetVal * otherVal
                    overlap++
                }
            }
            if (overlap == 0 || dot <= 0.0) continue

            val otherNorm = sqrt(otherVector.values.sumOf { it * it })
            if (otherNorm <= 0.0) continue

            val cosine = dot / (targetNorm * otherNorm)
            val shrinkage = overlap.toDouble() / (overlap + 2.0)
            val sim = cosine * shrinkage
            if (sim > 0.05) {
                neighbors.add(NeighborSimilarity(otherUserId, sim))
            }
        }
        return neighbors.sortedByDescending { it.similarity }.take(CF_TOP_K_NEIGHBORS)
    }

    private fun predictCollaborativeScore(
        poiId: String,
        neighbors: List<NeighborSimilarity>,
        allUserVectors: Map<String, Map<String, Double>>
    ): Double? {
        var weightedSum = 0.0
        var weightTotal = 0.0
        for (neighbor in neighbors) {
            val score = allUserVectors[neighbor.userId]?.get(poiId) ?: continue
            weightedSum += neighbor.similarity * score
            weightTotal += neighbor.similarity
        }
        if (weightTotal <= 0.0) return null
        return (weightedSum / weightTotal).coerceIn(0.0, 1.0)
    }

    private fun buildReason(
        strategy: String,
        poi: PoiFeature,
        userTagProfile: Map<String, Double>,
        cfScore: Double?,
        distanceMeters: Double?
    ): String {
        val matchedTags = poi.tags.filter { (userTagProfile[it] ?: 0.0) > 0.3 }
        return when {
            strategy == STRATEGY_HYBRID_CF && cfScore != null && cfScore >= 0.70 ->
                "Похожие исследователи высоко оценили это место"
            matchedTags.isNotEmpty() && distanceMeters != null && distanceMeters <= 1500.0 ->
                "Рядом с вами и по вашим интересам"
            matchedTags.isNotEmpty() ->
                "Подходит под ваши интересы"
            distanceMeters != null && distanceMeters <= 1500.0 ->
                "Недалеко от вашей текущей позиции"
            else ->
                "Популярная локация Воронежа"
        }
    }

    private fun roundScore(value: Double): Double =
        (value * 10_000.0).roundToInt() / 10_000.0
}

data class StrategyEvalMetrics(
    val strategyName: String,
    val precisionAt5: Double,
    val precisionAt10: Double,
    val warmPrecisionAt5: Double,
    val warmPrecisionAt10: Double,
    val coldPrecisionAt5: Double,
    val coldPrecisionAt10: Double
)

data class SyntheticEvaluationReport(
    val totalPois: Int,
    val warmUsersCount: Int,
    val coldStartUsersCount: Int,
    val totalInteractions: Int,
    val contentOnly: StrategyEvalMetrics,
    val cfOnly: StrategyEvalMetrics,
    val switchingHybrid: StrategyEvalMetrics
)

/**
 * Generates a realistic synthetic user-POI interaction dataset over the 39 Voronezh POIs
 * and computes offline Precision@K (K=5, K=10) comparing Content-Only, CF-Only, and Switching Hybrid
 * across both warm users and cold-start users.
 */
object SyntheticRecommenderEvaluator {

    private data class Persona(
        val name: String,
        val primaryTags: Set<String>,
        val preferredPoiIds: Set<String>,
        val centerLat: Double,
        val centerLon: Double
    )

    fun evaluateOnPois(
        pois: List<PoiFeature>,
        warmUsersCount: Int = 50,
        coldStartUsersCount: Int = 10,
        seed: Long = 20260404L
    ): SyntheticEvaluationReport {
        val rng = Random(seed)

        // Personas reflect realistic Voronezh exploration profiles (some cross-theme latent sub-clusters)
        val personas = listOf(
            Persona(
                name = "CenterHeritage",
                primaryTags = setOf("architecture", "literature"),
                preferredPoiIds = setOf(
                    "arch_1", "arch_2", "arch_3", "arch_4", "arch_5", "arch_6",
                    "arch_10", "arch_12", "bac197f5-d8f0-11f0-b4b0-d88083cf072b",
                    "bac199d4-d8f0-11f0-b4b0-d88083cf072b", "bac19a39-d8f0-11f0-b4b0-d88083cf072b",
                    "bac19a79-d8f0-11f0-b4b0-d88083cf072b", "park_1", "park_2"
                ),
                centerLat = 51.6685,
                centerLon = 39.2055
            ),
            Persona(
                name = "ParksAndArt",
                primaryTags = setOf("parks", "street_art"),
                preferredPoiIds = setOf(
                    "park_1", "park_2", "park_3", "park_4", "park_5", "park_7", "park_8",
                    "art_1", "art_2", "art_3", "art_4", "art_5"
                ),
                centerLat = 51.6750,
                centerLon = 39.1950
            ),
            Persona(
                name = "MusicAndCulture",
                primaryTags = setOf("music", "architecture"),
                preferredPoiIds = setOf(
                    "mus_1", "mus_2", "mus_3", "mus_4", "mus_5",
                    "arch_6", "arch_9", "arch_11", "arch_12", "art_3", "park_5"
                ),
                centerLat = 51.6650,
                centerLon = 39.2020
            ),
            Persona(
                name = "MemoryAndHistory",
                primaryTags = setOf("memory", "architecture"),
                preferredPoiIds = setOf(
                    "78e6bfea-d8ef-11f0-b4b0-d88083cf072b",
                    "78e6c231-d8ef-11f0-b4b0-d88083cf072b",
                    "78e6c2c9-d8ef-11f0-b4b0-d88083cf072b",
                    "78e6c301-d8ef-11f0-b4b0-d88083cf072b",
                    "78e6c34f-d8ef-11f0-b4b0-d88083cf072b",
                    "park_6", "arch_1", "arch_4", "arch_10"
                ),
                centerLat = 51.6780,
                centerLon = 39.1900
            ),
            Persona(
                name = "UrbanWalkers",
                primaryTags = setOf("street_art", "music", "parks"),
                preferredPoiIds = setOf(
                    "art_1", "art_3", "art_4", "art_5", "mus_1", "mus_3", "mus_4",
                    "park_1", "park_3", "park_5", "arch_2", "arch_9"
                ),
                centerLat = 51.6660,
                centerLon = 39.2040
            )
        )

        val trainInteractions = mutableListOf<UserInteraction>()
        val warmHoldoutRelevant = mutableMapOf<String, Set<String>>()
        val warmInterests = mutableMapOf<String, Map<String, Double>>()
        val warmLocations = mutableMapOf<String, GeoCoordinate>()

        for (u in 0 until warmUsersCount) {
            val userId = "synth_warm_$u"
            val persona = personas[u % personas.size]
            // Intentionally keep explicit onboarding sparse/noisy for half of warm users to reflect evolving preferences
            warmInterests[userId] = if (u % 2 == 0) {
                persona.primaryTags.take(1).associateWith { 1.0 }
            } else {
                emptyMap()
            }
            warmLocations[userId] = GeoCoordinate(
                persona.centerLat + (rng.nextDouble() - 0.5) * 0.01,
                persona.centerLon + (rng.nextDouble() - 0.5) * 0.01
            )

            val positives = pois.filter { it.id in persona.preferredPoiIds }
                .shuffled(rng)
            val negatives = pois.filterNot { it.id in persona.preferredPoiIds }
                .shuffled(rng)
                .take(4)

            // Hold out 30% of positive items as ground truth; 70% stay in train
            val splitIdx = ((positives.size * 0.7).roundToInt()).coerceAtLeast(6).coerceAtMost(positives.size - 3)
            val trainPos = positives.take(splitIdx)
            val testPos = positives.drop(splitIdx).map { it.id }.toSet()
            warmHoldoutRelevant[userId] = testPos

            for (poi in trainPos) {
                val isCorePersona = poi.id in persona.preferredPoiIds
                val rating = if (isCorePersona) rng.nextInt(4, 6) else rng.nextInt(3, 5)
                trainInteractions.add(
                    UserInteraction(
                        userId = userId,
                        poiId = poi.id,
                        rating = rating,
                        visited = true,
                        isFavorite = isCorePersona && rng.nextDouble() < 0.65,
                        viewCount = rng.nextInt(1, 4)
                    )
                )
            }
            for (poi in negatives) {
                trainInteractions.add(
                    UserInteraction(
                        userId = userId,
                        poiId = poi.id,
                        rating = rng.nextInt(1, 3),
                        visited = false,
                        isFavorite = false,
                        viewCount = 1
                    )
                )
            }
        }

        // Cold-start users: 0 train interactions, only onboarding tags
        val coldInterests = mutableMapOf<String, Map<String, Double>>()
        val coldRelevant = mutableMapOf<String, Set<String>>()
        val coldLocations = mutableMapOf<String, GeoCoordinate>()

        for (c in 0 until coldStartUsersCount) {
            val userId = "synth_cold_$c"
            val persona = personas[c % personas.size]
            coldInterests[userId] = persona.primaryTags.associateWith { 1.0 }
            coldLocations[userId] = GeoCoordinate(persona.centerLat, persona.centerLon)
            coldRelevant[userId] = pois
                .filter { it.tags.any { t -> t in persona.primaryTags } }
                .map { it.id }
                .toSet()
        }

        // Aggregate average ratings from training set for PoiFeatures
        val ratingsByPoi = trainInteractions.filter { it.rating != null }.groupBy { it.poiId }
        val enrichedPois = pois.map { poi ->
            val list = ratingsByPoi[poi.id].orEmpty()
            if (list.isEmpty()) poi else poi.copy(
                averageRating = list.mapNotNull { it.rating }.average(),
                ratingsCount = list.size
            )
        }

        fun evaluateMode(mode: HybridRecommender.Mode, name: String): StrategyEvalMetrics {
            val warmP5 = mutableListOf<Double>()
            val warmP10 = mutableListOf<Double>()
            for ((userId, relevant) in warmHoldoutRelevant) {
                val rec = HybridRecommender.recommend(
                    targetUserId = userId,
                    candidates = enrichedPois,
                    explicitInterestWeights = warmInterests[userId].orEmpty(),
                    allInteractions = trainInteractions,
                    userLocation = warmLocations[userId],
                    excludeVisited = true,
                    limit = 10,
                    mode = mode
                )
                val ids = rec.items.map { it.poiId }
                warmP5.add(precisionAtK(ids, relevant, 5))
                warmP10.add(precisionAtK(ids, relevant, 10))
            }

            val coldP5 = mutableListOf<Double>()
            val coldP10 = mutableListOf<Double>()
            for ((userId, relevant) in coldRelevant) {
                val rec = HybridRecommender.recommend(
                    targetUserId = userId,
                    candidates = enrichedPois,
                    explicitInterestWeights = coldInterests[userId].orEmpty(),
                    allInteractions = trainInteractions,
                    userLocation = coldLocations[userId],
                    excludeVisited = true,
                    limit = 10,
                    mode = mode
                )
                val ids = rec.items.map { it.poiId }
                coldP5.add(precisionAtK(ids, relevant, 5))
                coldP10.add(precisionAtK(ids, relevant, 10))
            }

            val allP5 = warmP5 + coldP5
            val allP10 = warmP10 + coldP10
            return StrategyEvalMetrics(
                strategyName = name,
                precisionAt5 = roundMetric(allP5.average()),
                precisionAt10 = roundMetric(allP10.average()),
                warmPrecisionAt5 = roundMetric(warmP5.average()),
                warmPrecisionAt10 = roundMetric(warmP10.average()),
                coldPrecisionAt5 = roundMetric(coldP5.average()),
                coldPrecisionAt10 = roundMetric(coldP10.average())
            )
        }

        return SyntheticEvaluationReport(
            totalPois = pois.size,
            warmUsersCount = warmUsersCount,
            coldStartUsersCount = coldStartUsersCount,
            totalInteractions = trainInteractions.size,
            contentOnly = evaluateMode(HybridRecommender.Mode.CONTENT_ONLY, "Content-Based"),
            cfOnly = evaluateMode(HybridRecommender.Mode.CF_ONLY, "Collaborative Filtering"),
            switchingHybrid = evaluateMode(HybridRecommender.Mode.SWITCHING_HYBRID, "Switching Hybrid")
        )
    }

    private fun precisionAtK(rankedIds: List<String>, relevantIds: Set<String>, k: Int): Double {
        if (k <= 0) return 0.0
        val topK = rankedIds.take(k)
        if (topK.isEmpty()) return 0.0
        val hits = topK.count { it in relevantIds }
        return hits.toDouble() / k.toDouble()
    }

    private fun roundMetric(value: Double): Double =
        (value * 10_000.0).roundToInt() / 10_000.0
}
