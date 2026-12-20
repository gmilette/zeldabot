package util.log

import bot.state.Addresses
import bot.DirectoryConstants
import bot.plan.action.aliveEnemies
import bot.state.GamePad
import bot.state.MapLocationState
import bot.state.distTo
import java.io.BufferedWriter
import java.io.File

object DecisionLog {
    val enabled: Boolean
        get() = AnalysisLogs.enabled

    const val ACTION = "action"
    const val REFLEX = "reflex"
    const val REFLEX_SLOT = "reflexSlot"
    const val REFLEX_T = "reflexT"
    const val REFLEX_E = "reflexE"
    const val REFLEX_SKIPPED = "reflexSkippedForEnemy"
    const val CAN_ATTACK = "canAttack"
    const val SAFE_TO_ATTACK = "safeToAttack"
    const val BFS_MODE = "bfsMode"
    const val PATH_SIZE = "pathSize"
    const val ITERATIONS = "iterations"
    const val FIRST_STEP_X = "firstStepX"
    const val FIRST_STEP_Y = "firstStepY"
    const val FIRST_STEP_DIR = "firstStepDir"
    const val PATH_END_X = "pathEndX"
    const val PATH_END_Y = "pathEndY"
    const val BEST_COST = "bestCost"
    const val SECOND_COST = "secondCost"
    const val SECOND_STEP_X = "secondStepX"
    const val SECOND_STEP_Y = "secondStepY"
    const val PATH_COUNT = "pathCount"
    const val DANGER_HERE = "dangerHere"
    const val DANGER_FIRST_STEP = "dangerFirstStep"
    const val ATTACK_COMMITTED = "attackCommitted"
    const val BOOMERANG_HIT = "boomerangHit"
    const val BOOMERANG_BLOCKER_TILE = "boomerangBlockerTile"
    const val BOOMERANG_BLOCKER_TYPE = "boomerangBlockerType"
    const val BOOMERANG_BLOCKER_STUN = "boomerangBlockerStun"
    const val BOOMERANG_TARGET_BEHIND = "boomerangTargetBehind"

    private const val FLUSH_EVERY = 100

    private val noted = listOf(
        ACTION, REFLEX, REFLEX_SLOT, REFLEX_T, REFLEX_E, REFLEX_SKIPPED, CAN_ATTACK, SAFE_TO_ATTACK,
        BFS_MODE, PATH_SIZE, ITERATIONS, FIRST_STEP_X, FIRST_STEP_Y, FIRST_STEP_DIR, PATH_END_X, PATH_END_Y,
        BEST_COST, SECOND_COST, SECOND_STEP_X, SECOND_STEP_Y, PATH_COUNT, DANGER_HERE, DANGER_FIRST_STEP,
        ATTACK_COMMITTED, BOOMERANG_HIT, BOOMERANG_BLOCKER_TILE, BOOMERANG_BLOCKER_TYPE, BOOMERANG_BLOCKER_STUN,
        BOOMERANG_TARGET_BEHIND
    )

    private val header = listOf(
        "frame", "level", "mapLoc", "linkX", "linkY", "linkDir", "linkDx", "linkDy", "pad", "flip"
    ) + noted + listOf("nearestType", "nearestDist", "nearestStunned", "linkAttackByte", "swordStateByte", "canUseSword")

    private val values = HashMap<String, Any>()
    private var previousPad: GamePad = GamePad.None
    private var writer: BufferedWriter? = null
    private var rowsSinceFlush = 0

    fun note(name: String, value: Any?) {
        if (!enabled || value == null) return
        values[name] = value
    }

    fun frame(state: MapLocationState, pad: GamePad) {
        if (!enabled || !DirectoryConstants.enableInfo || state.frameState.gameMode != 5) {
            values.clear()
            previousPad = pad
            return
        }
        val frameState = state.frameState
        val link = frameState.link.point
        val previous = state.previousLocation
        val nearest = state.aliveEnemies.minByOrNull { it.point.distTo(link) }
        val row = listOf<Any>(
            frameState.currentFrame, frameState.level, frameState.mapLoc,
            link.x, link.y, frameState.link.dir, link.x - previous.x, link.y - previous.y,
            pad, isFlip(previousPad, pad)
        ) + noted.map { values[it] ?: "" } + listOf(
            nearest?.type?.toString(16) ?: "", nearest?.point?.distTo(link) ?: "", nearest?.stunnedLeft ?: "",
            (frameState.api.readCPU(Addresses.linkDoingAnAttack) and 0xFF).toString(16),
            (frameState.api.readCPU(Addresses.More.swordState) and 0xFF).toString(16),
            frameState.canUseSword
        )
        val out = writer ?: open()
        out.write(row.joinToString(","))
        out.newLine()
        if (++rowsSinceFlush >= FLUSH_EVERY) {
            out.flush()
            rowsSinceFlush = 0
        }
        values.clear()
        previousPad = pad
    }

    private fun isFlip(previous: GamePad, current: GamePad): Boolean =
        (previous == GamePad.MoveUp && current == GamePad.MoveDown) ||
            (previous == GamePad.MoveDown && current == GamePad.MoveUp) ||
            (previous == GamePad.MoveLeft && current == GamePad.MoveRight) ||
            (previous == GamePad.MoveRight && current == GamePad.MoveLeft)

    private fun open(): BufferedWriter {
        val file = File(DirectoryConstants.file("timing", "decisionLog_${System.currentTimeMillis()}.csv"))
        return file.bufferedWriter().also { out ->
            out.write(header.joinToString(","))
            out.newLine()
            writer = out
            Runtime.getRuntime().addShutdownHook(Thread { out.flush() })
        }
    }
}
