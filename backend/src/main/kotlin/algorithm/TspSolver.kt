package algorithm

import kotlin.math.roundToInt

data class TspNode(
    val id: String,
    val title: String,
    val latitude: Double,
    val longitude: Double
)

enum class TspAlgorithm(val apiName: String) {
    NEAREST_NEIGHBOR("nearest_neighbor"),
    TWO_OPT("2-opt"),
    EXACT("exact"),
    AUTO("auto");

    companion object {
        fun fromApiName(raw: String?): TspAlgorithm? {
            if (raw.isNullOrBlank()) return TWO_OPT
            return when (raw.trim().lowercase()) {
                "nn", "nearest_neighbor", "nearest-neighbor", "greedy" -> NEAREST_NEIGHBOR
                "2-opt", "2opt", "two_opt", "two-opt" -> TWO_OPT
                "exact", "held_karp", "held-karp", "dp" -> EXACT
                "auto" -> AUTO
                else -> null
            }
        }
    }
}

data class TspRunResult(
    val algorithm: String,
    val orderedNodes: List<TspNode>,
    val totalDistanceMeters: Double,
    val computationTimeMs: Double
)

data class TspComparisonBundle(
    val selectedResult: TspRunResult,
    val originalDistanceMeters: Double,
    val comparisons: List<TspRunResult>
)

object TspSolver {
    const val MAX_EXACT_NODES = 14
    const val AUTO_EXACT_THRESHOLD = 12

    fun buildDistanceMatrix(nodes: List<TspNode>): Array<DoubleArray> {
        val n = nodes.size
        val matrix = Array(n) { DoubleArray(n) }
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val d = GeoUtils.haversineDistanceMeters(
                    nodes[i].latitude,
                    nodes[i].longitude,
                    nodes[j].latitude,
                    nodes[j].longitude
                )
                matrix[i][j] = d
                matrix[j][i] = d
            }
        }
        return matrix
    }

    fun buildStartDistances(
        nodes: List<TspNode>,
        start: GeoCoordinate?
    ): DoubleArray? {
        if (start == null) return null
        return DoubleArray(nodes.size) { i ->
            GeoUtils.haversineDistanceMeters(
                start.latitude,
                start.longitude,
                nodes[i].latitude,
                nodes[i].longitude
            )
        }
    }

    fun pathDistance(
        order: IntArray,
        matrix: Array<DoubleArray>,
        startDistances: DoubleArray?
    ): Double {
        if (order.isEmpty()) return 0.0
        var total = if (startDistances != null) startDistances[order[0]] else 0.0
        for (i in 0 until order.size - 1) {
            total += matrix[order[i]][order[i + 1]]
        }
        return total
    }

    fun totalRouteDistanceMeters(
        nodes: List<TspNode>,
        start: GeoCoordinate? = null
    ): Double {
        if (nodes.isEmpty()) return 0.0
        val matrix = buildDistanceMatrix(nodes)
        val startDist = buildStartDistances(nodes, start)
        return pathDistance(IntArray(nodes.size) { it }, matrix, startDist)
    }

    fun solveNearestNeighbor(
        nodes: List<TspNode>,
        start: GeoCoordinate? = null,
        matrix: Array<DoubleArray> = buildDistanceMatrix(nodes),
        startDistances: DoubleArray? = buildStartDistances(nodes, start)
    ): TspRunResult {
        val startNs = System.nanoTime()
        val n = nodes.size
        if (n <= 1) {
            val d = pathDistance(IntArray(n) { it }, matrix, startDistances)
            return TspRunResult(
                algorithm = TspAlgorithm.NEAREST_NEIGHBOR.apiName,
                orderedNodes = nodes,
                totalDistanceMeters = d,
                computationTimeMs = elapsedMs(startNs)
            )
        }

        val visited = BooleanArray(n)
        val order = IntArray(n)
        var current: Int

        if (startDistances == null) {
            current = 0
        } else {
            var bestFirst = 0
            for (i in 1 until n) {
                if (startDistances[i] < startDistances[bestFirst]) {
                    bestFirst = i
                }
            }
            current = bestFirst
        }

        visited[current] = true
        order[0] = current

        for (step in 1 until n) {
            var bestNext = -1
            var bestDist = Double.MAX_VALUE
            for (candidate in 0 until n) {
                if (!visited[candidate]) {
                    val d = matrix[current][candidate]
                    if (d < bestDist) {
                        bestDist = d
                        bestNext = candidate
                    }
                }
            }
            visited[bestNext] = true
            order[step] = bestNext
            current = bestNext
        }

        val dist = pathDistance(order, matrix, startDistances)
        return TspRunResult(
            algorithm = TspAlgorithm.NEAREST_NEIGHBOR.apiName,
            orderedNodes = order.map { nodes[it] },
            totalDistanceMeters = dist,
            computationTimeMs = elapsedMs(startNs)
        )
    }

    fun solveTwoOpt(
        nodes: List<TspNode>,
        start: GeoCoordinate? = null,
        matrix: Array<DoubleArray> = buildDistanceMatrix(nodes),
        startDistances: DoubleArray? = buildStartDistances(nodes, start),
        maxIterations: Int = 500
    ): TspRunResult {
        val startNs = System.nanoTime()
        val n = nodes.size
        if (n <= 2) {
            val nn = solveNearestNeighbor(nodes, start, matrix, startDistances)
            return nn.copy(
                algorithm = TspAlgorithm.TWO_OPT.apiName,
                computationTimeMs = elapsedMs(startNs)
            )
        }

        // Seed with Nearest Neighbor tour
        val nnOrder = nearestNeighborOrder(n, matrix, startDistances)
        val order = nnOrder.copyOf()
        val firstMutable = if (startDistances == null) 1 else 0

        var improved = true
        var iteration = 0
        while (improved && iteration < maxIterations) {
            improved = false
            iteration++
            for (i in firstMutable until n - 1) {
                for (k in i + 1 until n) {
                    val delta = twoOptDelta(order, i, k, matrix, startDistances)
                    if (delta < -1e-6) {
                        reverseSegment(order, i, k)
                        improved = true
                    }
                }
            }
        }

        val dist = pathDistance(order, matrix, startDistances)
        return TspRunResult(
            algorithm = TspAlgorithm.TWO_OPT.apiName,
            orderedNodes = order.map { nodes[it] },
            totalDistanceMeters = dist,
            computationTimeMs = elapsedMs(startNs)
        )
    }

    /**
     * Exact Held-Karp dynamic programming solver for open-path TSP.
     * Complexity: O(N^2 * 2^N). Guarded at N <= MAX_EXACT_NODES (14).
     */
    fun solveExactHeldKarp(
        nodes: List<TspNode>,
        start: GeoCoordinate? = null,
        matrix: Array<DoubleArray> = buildDistanceMatrix(nodes),
        startDistances: DoubleArray? = buildStartDistances(nodes, start)
    ): TspRunResult {
        val startNs = System.nanoTime()
        val n = nodes.size
        require(n <= MAX_EXACT_NODES) {
            "Exact Held-Karp TSP supports at most $MAX_EXACT_NODES points (got $n)"
        }
        if (n <= 1) {
            val d = pathDistance(IntArray(n) { it }, matrix, startDistances)
            return TspRunResult(
                algorithm = TspAlgorithm.EXACT.apiName,
                orderedNodes = nodes,
                totalDistanceMeters = d,
                computationTimeMs = elapsedMs(startNs)
            )
        }

        val stateCount = 1 shl n
        val dp = Array(stateCount) { DoubleArray(n) { Double.POSITIVE_INFINITY } }
        val parent = Array(stateCount) { IntArray(n) { -1 } }

        if (startDistances == null) {
            // Fixed anchor at index 0
            dp[1][0] = 0.0
        } else {
            for (i in 0 until n) {
                dp[1 shl i][i] = startDistances[i]
            }
        }

        for (mask in 1 until stateCount) {
            if (startDistances == null && (mask and 1) == 0) continue
            for (last in 0 until n) {
                if ((mask and (1 shl last)) == 0) continue
                val currentCost = dp[mask][last]
                if (!currentCost.isFinite()) continue

                var rem = (stateCount - 1) xor mask
                while (rem != 0) {
                    val nextBit = rem and -rem
                    val next = Integer.numberOfTrailingZeros(nextBit)
                    val nextMask = mask or nextBit
                    val candidate = currentCost + matrix[last][next]
                    if (candidate < dp[nextMask][next]) {
                        dp[nextMask][next] = candidate
                        parent[nextMask][next] = last
                    }
                    rem = rem xor nextBit
                }
            }
        }

        val fullMask = stateCount - 1
        var bestLast = 0
        var bestCost = Double.POSITIVE_INFINITY
        for (i in 0 until n) {
            if (dp[fullMask][i] < bestCost) {
                bestCost = dp[fullMask][i]
                bestLast = i
            }
        }

        val order = IntArray(n)
        var mask = fullMask
        var curr = bestLast
        for (pos in n - 1 downTo 0) {
            order[pos] = curr
            val prev = parent[mask][curr]
            mask = mask xor (1 shl curr)
            curr = prev
        }

        val verifiedDistance = pathDistance(order, matrix, startDistances)
        return TspRunResult(
            algorithm = TspAlgorithm.EXACT.apiName,
            orderedNodes = order.map { nodes[it] },
            totalDistanceMeters = verifiedDistance,
            computationTimeMs = elapsedMs(startNs)
        )
    }

    fun optimizeAndCompare(
        nodes: List<TspNode>,
        algorithm: TspAlgorithm = TspAlgorithm.TWO_OPT,
        start: GeoCoordinate? = null
    ): TspComparisonBundle {
        val matrix = buildDistanceMatrix(nodes)
        val startDistances = buildStartDistances(nodes, start)
        val originalDistance = pathDistance(IntArray(nodes.size) { it }, matrix, startDistances)

        val nnResult = solveNearestNeighbor(nodes, start, matrix, startDistances)
        val twoOptResult = solveTwoOpt(nodes, start, matrix, startDistances)
        val exactResult = if (nodes.size <= MAX_EXACT_NODES) {
            solveExactHeldKarp(nodes, start, matrix, startDistances)
        } else {
            null
        }

        val comparisons = buildList {
            add(nnResult)
            add(twoOptResult)
            if (exactResult != null) add(exactResult)
        }

        val selected = when (algorithm) {
            TspAlgorithm.NEAREST_NEIGHBOR -> nnResult
            TspAlgorithm.TWO_OPT -> twoOptResult
            TspAlgorithm.EXACT -> exactResult ?: throw IllegalArgumentException(
                "Exact Held-Karp TSP supports at most $MAX_EXACT_NODES points (got ${nodes.size})"
            )
            TspAlgorithm.AUTO -> if (nodes.size <= AUTO_EXACT_THRESHOLD && exactResult != null) {
                exactResult
            } else {
                twoOptResult
            }
        }

        return TspComparisonBundle(
            selectedResult = selected,
            originalDistanceMeters = originalDistance,
            comparisons = comparisons
        )
    }

    fun improvementPercent(baselineMeters: Double, optimizedMeters: Double): Double {
        if (baselineMeters <= 1e-6) return 0.0
        val pct = ((baselineMeters - optimizedMeters) / baselineMeters) * 100.0
        return (pct * 100.0).roundToInt() / 100.0
    }

    private fun nearestNeighborOrder(
        n: Int,
        matrix: Array<DoubleArray>,
        startDistances: DoubleArray?
    ): IntArray {
        val visited = BooleanArray(n)
        val order = IntArray(n)
        var current = if (startDistances == null) {
            0
        } else {
            var bestFirst = 0
            for (i in 1 until n) {
                if (startDistances[i] < startDistances[bestFirst]) {
                    bestFirst = i
                }
            }
            bestFirst
        }

        visited[current] = true
        order[0] = current
        for (step in 1 until n) {
            var bestNext = -1
            var bestDist = Double.MAX_VALUE
            for (c in 0 until n) {
                if (!visited[c] && matrix[current][c] < bestDist) {
                    bestDist = matrix[current][c]
                    bestNext = c
                }
            }
            visited[bestNext] = true
            order[step] = bestNext
            current = bestNext
        }
        return order
    }

    private fun twoOptDelta(
        order: IntArray,
        i: Int,
        k: Int,
        matrix: Array<DoubleArray>,
        startDistances: DoubleArray?
    ): Double {
        val beforeStart = if (i == 0) {
            startDistances!![order[0]]
        } else {
            matrix[order[i - 1]][order[i]]
        }
        val afterEnd = if (k < order.lastIndex) {
            matrix[order[k]][order[k + 1]]
        } else {
            0.0
        }

        val newBeforeStart = if (i == 0) {
            startDistances!![order[k]]
        } else {
            matrix[order[i - 1]][order[k]]
        }
        val newAfterEnd = if (k < order.lastIndex) {
            matrix[order[i]][order[k + 1]]
        } else {
            0.0
        }

        return (newBeforeStart + newAfterEnd) - (beforeStart + afterEnd)
    }

    private fun reverseSegment(order: IntArray, leftInit: Int, rightInit: Int) {
        var left = leftInit
        var right = rightInit
        while (left < right) {
            val tmp = order[left]
            order[left] = order[right]
            order[right] = tmp
            left++
            right--
        }
    }

    private fun elapsedMs(startNs: Long): Double =
        ((System.nanoTime() - startNs) / 1_000_000.0).let {
            (it * 1000.0).roundToInt() / 1000.0
        }
}
