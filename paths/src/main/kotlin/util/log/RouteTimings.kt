package util.log

import bot.DirectoryConstants
import java.io.BufferedWriter
import java.io.File
import java.lang.management.ManagementFactory

object RouteTimings {
    val enabled: Boolean
        get() = AnalysisLogs.enabled

    const val PREPARE = "prepare"
    const val ROUTE = "route"
    const val PASSABLE = "passable"
    const val CUSTOMIZE = "customize"
    const val GRIDS = "grids"
    const val SEARCH = "search"
    const val GOAL = "goal"
    const val DIAG = "diag"

    const val GOAL_CALLS = "goalCalls"
    const val GOAL_MISSES = "goalMisses"
    const val BFS_ITERATIONS = "bfsIterations"
    const val BFS_MODE = "bfsMode"
    const val UNSAFE_GOALS = "unsafeGoals"
    const val SAFE_TO_ATTACK_BLOCKED = "safeToAttackBlocked"

    const val FRAME = "frame"
    const val LINK_X = "linkX"
    const val LINK_Y = "linkY"
    const val LINK_DIR = "linkDir"
    const val NEAREST_DIST = "nearestDist"
    const val NEAREST_TYPE = "nearestType"
    const val NEAREST_FRONT_OK = "nearestFrontOk"

    const val MODE_SAFE_GOAL = 1
    const val MODE_SAFE_CLOSEST = 2
    const val MODE_RELAXED_GOAL = 3
    const val MODE_RELAXED_CLOSEST = 4
    const val MODE_NOTHING = 5
    const val MODE_START_IS_GOAL = 6

    private const val FLUSH_EVERY = 200

    private val timedColumns = listOf(PREPARE, ROUTE, PASSABLE, CUSTOMIZE, GRIDS, SEARCH, GOAL, DIAG)
    private val countColumns = listOf(GOAL_CALLS, GOAL_MISSES, BFS_ITERATIONS, BFS_MODE, UNSAFE_GOALS, SAFE_TO_ATTACK_BLOCKED)
    private val contextColumns = listOf(FRAME, LINK_X, LINK_Y, LINK_DIR, NEAREST_DIST, NEAREST_TYPE, NEAREST_FRONT_OK)

    private val nanos = HashMap<String, Long>()
    private val counts = HashMap<String, Int>()
    private val context = HashMap<String, Any>()
    private var routeStart = 0L
    private var allocStart = 0L
    private var rowsSinceFlush = 0
    private var writer: BufferedWriter? = null

    // com.sun.management is HotSpot only; without it the alloc column is -1
    private val threadBean = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean

    private fun allocatedBytes(): Long =
        threadBean?.getThreadAllocatedBytes(Thread.currentThread().id) ?: -1

    fun begin() {
        if (!enabled) return
        nanos.clear()
        counts.clear()
        context.clear()
        allocStart = allocatedBytes()
        routeStart = System.nanoTime()
    }

    inline fun <T> time(section: String, block: () -> T): T {
        if (!enabled) return block()
        val start = System.nanoTime()
        try {
            return block()
        } finally {
            add(section, System.nanoTime() - start)
        }
    }

    fun add(section: String, elapsedNanos: Long) {
        nanos[section] = (nanos[section] ?: 0L) + elapsedNanos
    }

    fun count(name: String, amount: Int = 1) {
        if (!enabled) return
        counts[name] = (counts[name] ?: 0) + amount
    }

    fun note(name: String, value: Any) {
        if (!enabled) return
        context[name] = value
    }

    fun countOf(name: String): Int? = counts[name]

    fun set(name: String, value: Int) {
        if (!enabled) return
        counts[name] = value
    }

    fun end(
        mapLoc: Int, algorithm: String, enemies: Int, projectiles: Int, pathSize: Int,
        canAttack: Boolean, canUseSword: Boolean, linkAttacking: Boolean, attackable: Int
    ) {
        if (!enabled || !DirectoryConstants.enableInfo) return
        val totalNanos = System.nanoTime() - routeStart
        val allocated = allocStart.takeIf { it >= 0 }?.let { (allocatedBytes() - it) / 1024 } ?: -1
        val row = listOf(mapLoc, algorithm, enemies, projectiles, pathSize, totalNanos / 1000) +
                timedColumns.map { (nanos[it] ?: 0L) / 1000 } +
                countColumns.map { counts[it] ?: 0 } +
                listOf(allocated, canAttack, canUseSword, linkAttacking, attackable) +
                contextColumns.map { context[it] ?: "" }
        val out = writer ?: open()
        out.write(row.joinToString(","))
        out.newLine()
        if (++rowsSinceFlush >= FLUSH_EVERY) {
            out.flush()
            rowsSinceFlush = 0
        }
    }

    private fun open(): BufferedWriter {
        val file = File(DirectoryConstants.file("timing", "routeTimings_${System.currentTimeMillis()}.csv"))
        return file.bufferedWriter().also { out ->
            val header = listOf("mapLoc", "algorithm", "enemies", "projectiles", "pathSize", "totalUs") +
                    timedColumns.map { "${it}Us" } + countColumns +
                    listOf("allocKB", "canAttack", "canUseSword", "linkAttacking", "attackable") +
                    contextColumns
            out.write(header.joinToString(","))
            out.newLine()
            writer = out
            Runtime.getRuntime().addShutdownHook(Thread { out.flush() })
        }
    }
}
