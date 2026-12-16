package com.example.myvoronesh.data.local

import com.example.myvoronesh.core.platform.ConnectivityObserver
import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.currentTimeMillis
import com.example.myvoronesh.core.utils.currentIsoUtcTimestamp
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.CreateSavedRouteRequest
import com.example.myvoronesh.data.remote.PointRatingRequest
import com.example.myvoronesh.data.remote.SetQuestEnabledRequest
import com.example.myvoronesh.data.remote.UpdateInterestsRequest
import com.example.myvoronesh.data.remote.VisitToggleRequest
import com.example.myvoronesh.data.remote.isNetworkOrTransientError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SyncFlushResult(
    val processed: Int = 0,
    val succeeded: Int = 0,
    val droppedClientErrors: Int = 0,
    val remaining: Int = 0,
    val abortedOnNetworkError: Boolean = false
)

class OfflineSyncManager(
    private val apiService: ApiService,
    private val cacheStore: OfflineCacheStore,
    private val connectivityObserver: ConnectivityObserver,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    autoObserveConnectivity: Boolean = true
) {
    private val flushMutex = Mutex()
    private val json = cacheStore.json

    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline
    val pendingCount: StateFlow<Int> = cacheStore.pendingActionsCount

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val _lastSyncedAtMs = MutableStateFlow<Long?>(null)
    val lastSyncedAtMs: StateFlow<Long?> = _lastSyncedAtMs.asStateFlow()

    init {
        if (autoObserveConnectivity) {
            scope.launch {
                var wasOnline = isOnline.value
                if (wasOnline && cacheStore.getPendingActionsCount() > 0) {
                    flushPendingActions()
                }
                connectivityObserver.isOnline.collect { nowOnline ->
                    if (nowOnline && (!wasOnline || cacheStore.getPendingActionsCount() > 0)) {
                        flushPendingActions()
                    }
                    wasOnline = nowOnline
                }
            }
        }
    }

    fun triggerSync() {
        connectivityObserver.refresh()
        scope.launch {
            flushPendingActions()
        }
    }

    fun enqueueCheckIn(
        pointId: String,
        visited: Boolean,
        location: GeoPoint?,
        clientRecordedAt: String = currentIsoUtcTimestamp()
    ): PendingActionRecord {
        val payload = CheckInActionPayload(
            pointId = pointId,
            latitude = location?.latitude,
            longitude = location?.longitude,
            accuracyMeters = location?.accuracyMeters,
            visited = visited,
            clientRecordedAt = clientRecordedAt
        )
        return cacheStore.enqueueAction(
            actionType = PendingActionTypes.CHECK_IN,
            targetId = pointId,
            payloadJson = json.encodeToString(payload),
            clientRecordedAt = clientRecordedAt,
            replaceExistingForTypeAndTarget = false
        )
    }

    fun enqueueFavorite(pointId: String, favorite: Boolean): PendingActionRecord {
        val type = if (favorite) PendingActionTypes.FAVORITE_ADD else PendingActionTypes.FAVORITE_REMOVE
        val payload = FavoriteActionPayload(pointId = pointId)
        return cacheStore.replacePendingActionsByTypesAndTarget(
            actionTypesToRemove = listOf(PendingActionTypes.FAVORITE_ADD, PendingActionTypes.FAVORITE_REMOVE),
            targetId = pointId,
            newActionType = type,
            payloadJson = json.encodeToString(payload)
        )
    }

    fun enqueueRatePoint(pointId: String, rating: Int, notes: String?): PendingActionRecord {
        val payload = RatePointActionPayload(pointId = pointId, rating = rating, notes = notes)
        return cacheStore.enqueueAction(
            actionType = PendingActionTypes.RATE_POINT,
            targetId = pointId,
            payloadJson = json.encodeToString(payload),
            replaceExistingForTypeAndTarget = true
        )
    }

    fun enqueueUpdateInterests(tagIds: List<String>): PendingActionRecord {
        val payload = UpdateInterestsActionPayload(tagIds = tagIds)
        return cacheStore.enqueueAction(
            actionType = PendingActionTypes.UPDATE_INTERESTS,
            targetId = "interests",
            payloadJson = json.encodeToString(payload),
            replaceExistingForTypeAndTarget = true
        )
    }

    fun enqueueSaveRoute(
        localRouteId: String,
        title: String,
        poiIds: List<String>,
        totalDistanceMeters: Double,
        algorithm: String
    ): PendingActionRecord {
        val payload = SaveRouteActionPayload(
            localRouteId = localRouteId,
            title = title,
            poiIds = poiIds,
            totalDistanceMeters = totalDistanceMeters,
            algorithm = algorithm
        )
        return cacheStore.enqueueAction(
            actionType = PendingActionTypes.SAVE_ROUTE,
            targetId = localRouteId,
            payloadJson = json.encodeToString(payload),
            replaceExistingForTypeAndTarget = true
        )
    }

    fun enqueueDeleteRoute(routeId: String) {
        if (cacheStore.hasPendingAction(PendingActionTypes.SAVE_ROUTE, routeId)) {
            cacheStore.deletePendingActionsByTypeAndTarget(PendingActionTypes.SAVE_ROUTE, routeId)
            return
        }
        val payload = DeleteRouteActionPayload(routeId = routeId)
        cacheStore.enqueueAction(
            actionType = PendingActionTypes.DELETE_ROUTE,
            targetId = routeId,
            payloadJson = json.encodeToString(payload),
            replaceExistingForTypeAndTarget = true
        )
    }

    fun enqueuePoiView(pointId: String) {
        if (cacheStore.hasPendingAction(PendingActionTypes.POI_VIEW, pointId)) return
        val payload = PoiViewActionPayload(pointId = pointId)
        cacheStore.enqueueAction(
            actionType = PendingActionTypes.POI_VIEW,
            targetId = pointId,
            payloadJson = json.encodeToString(payload),
            replaceExistingForTypeAndTarget = true
        )
    }

    fun enqueueQuestToggle(questId: String) {
        val payload = QuestToggleActionPayload(questId = questId)
        cacheStore.enqueueAction(
            actionType = PendingActionTypes.QUEST_TOGGLE,
            targetId = questId,
            payloadJson = json.encodeToString(payload),
            replaceExistingForTypeAndTarget = false
        )
    }

    fun enqueueQuestEnabled(questId: String, enabled: Boolean) {
        val payload = QuestEnabledActionPayload(questId = questId, enabled = enabled)
        cacheStore.enqueueAction(
            actionType = PendingActionTypes.QUEST_ENABLED,
            targetId = questId,
            payloadJson = json.encodeToString(payload),
            replaceExistingForTypeAndTarget = true
        )
    }

    suspend fun flushPendingActions(): SyncFlushResult = flushMutex.withLock {
        val actions = cacheStore.getPendingActions()
        if (actions.isEmpty()) {
            _lastSyncError.value = null
            return@withLock SyncFlushResult(remaining = 0)
        }
        if (!connectivityObserver.isOnline.value) {
            return@withLock SyncFlushResult(remaining = actions.size, abortedOnNetworkError = true)
        }

        _isSyncing.value = true
        var processed = 0
        var succeeded = 0
        var dropped = 0
        var aborted = false

        try {
            for (action in actions) {
                cacheStore.updatePendingActionStatus(
                    id = action.id,
                    status = PendingActionStatus.SYNCING,
                    lastError = action.lastError,
                    retryCount = action.retryCount
                )
                processed++

                try {
                    val outcome = executeAction(action)
                    when (outcome) {
                        ActionExecutionOutcome.Succeeded -> {
                            cacheStore.deletePendingAction(action.id)
                            succeeded++
                        }

                        is ActionExecutionOutcome.RejectedByServer -> {
                            cacheStore.deletePendingAction(action.id)
                            dropped++
                            _lastSyncError.value = outcome.reason
                        }
                    }
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    if (isNetworkOrTransientError(e)) {
                        cacheStore.updatePendingActionStatus(
                            id = action.id,
                            status = PendingActionStatus.PENDING,
                            lastError = e.message,
                            retryCount = action.retryCount + 1L
                        )
                        _lastSyncError.value = e.message
                        aborted = true
                        break
                    } else {
                        // Permanent 4xx validation/permission rejection: drop so queue doesn't wedge
                        cacheStore.deletePendingAction(action.id)
                        dropped++
                        _lastSyncError.value = e.message
                    }
                }
            }

            if (!aborted && dropped == 0) {
                _lastSyncError.value = null
            }
            if (succeeded > 0) {
                _lastSyncedAtMs.value = currentTimeMillis()
            }
        } finally {
            _isSyncing.value = false
        }

        return@withLock SyncFlushResult(
            processed = processed,
            succeeded = succeeded,
            droppedClientErrors = dropped,
            remaining = cacheStore.getPendingActionsCount(),
            abortedOnNetworkError = aborted
        )
    }

    private sealed interface ActionExecutionOutcome {
        data object Succeeded : ActionExecutionOutcome
        data class RejectedByServer(val reason: String?) : ActionExecutionOutcome
    }

    private suspend fun executeAction(action: PendingActionRecord): ActionExecutionOutcome {
        when (action.actionType) {
            PendingActionTypes.CHECK_IN -> {
                val payload = json.decodeFromString<CheckInActionPayload>(action.payloadJson)
                val request = VisitToggleRequest(
                    latitude = payload.latitude,
                    longitude = payload.longitude,
                    accuracyMeters = payload.accuracyMeters,
                    visited = payload.visited,
                    clientRecordedAt = payload.clientRecordedAt
                )
                val response = try {
                    if (payload.visited && payload.latitude != null && payload.longitude != null) {
                        apiService.checkInPoint(payload.pointId, request)
                    } else {
                        apiService.togglePointVisitedWithGeo(payload.pointId, request)
                    }
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    if (!isNetworkOrTransientError(e)) {
                        cacheStore.setLocalPointVisited(payload.pointId, visited = !payload.visited)
                        return ActionExecutionOutcome.RejectedByServer(e.message)
                    }
                    throw e
                }
                val data = response.data
                if (data != null && data.anomalyDetected) {
                    cacheStore.setLocalPointVisited(payload.pointId, visited = false)
                    return ActionExecutionOutcome.RejectedByServer(data.anomalyReason ?: response.message)
                }
                cacheStore.setLocalPointVisited(
                    pointId = payload.pointId,
                    visited = data?.visited ?: payload.visited,
                    visitedAt = data?.recordedAt ?: payload.clientRecordedAt,
                    geoVerified = data?.geoVerified ?: false
                )
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.FAVORITE_ADD -> {
                val payload = json.decodeFromString<FavoriteActionPayload>(action.payloadJson)
                apiService.addFavorite(payload.pointId)
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.FAVORITE_REMOVE -> {
                val payload = json.decodeFromString<FavoriteActionPayload>(action.payloadJson)
                apiService.removeFavorite(payload.pointId)
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.RATE_POINT -> {
                val payload = json.decodeFromString<RatePointActionPayload>(action.payloadJson)
                val res = apiService.ratePoint(
                    payload.pointId,
                    PointRatingRequest(rating = payload.rating, notes = payload.notes)
                )
                if (res.success && res.data != null) {
                    cacheStore.upsertPointReviews(res.data)
                }
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.UPDATE_INTERESTS -> {
                val payload = json.decodeFromString<UpdateInterestsActionPayload>(action.payloadJson)
                val res = apiService.updateUserInterests(UpdateInterestsRequest(payload.tagIds))
                if (res.success && res.data != null) {
                    cacheStore.upsertUserInterests(
                        tagIds = res.data.tagIds.toSet(),
                        weights = res.data.weights,
                        onboardingCompleted = res.data.hasCompletedOnboarding
                    )
                }
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.SAVE_ROUTE -> {
                val payload = json.decodeFromString<SaveRouteActionPayload>(action.payloadJson)
                val res = apiService.createSavedRoute(
                    CreateSavedRouteRequest(
                        title = payload.title,
                        poiIds = payload.poiIds,
                        totalDistanceMeters = payload.totalDistanceMeters,
                        algorithm = payload.algorithm
                    )
                )
                if (res.success && res.data != null) {
                    cacheStore.replaceLocalRouteWithServerRoute(payload.localRouteId, res.data)
                }
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.DELETE_ROUTE -> {
                val payload = json.decodeFromString<DeleteRouteActionPayload>(action.payloadJson)
                apiService.deleteSavedRoute(payload.routeId)
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.POI_VIEW -> {
                val payload = json.decodeFromString<PoiViewActionPayload>(action.payloadJson)
                apiService.recordPoiView(payload.pointId)
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.QUEST_TOGGLE -> {
                val payload = json.decodeFromString<QuestToggleActionPayload>(action.payloadJson)
                apiService.toggleQuest(payload.questId)
                return ActionExecutionOutcome.Succeeded
            }

            PendingActionTypes.QUEST_ENABLED -> {
                val payload = json.decodeFromString<QuestEnabledActionPayload>(action.payloadJson)
                apiService.setQuestEnabled(payload.questId, SetQuestEnabledRequest(payload.enabled))
                return ActionExecutionOutcome.Succeeded
            }

            else -> return ActionExecutionOutcome.RejectedByServer("Unknown action ${action.actionType}")
        }
    }
}
