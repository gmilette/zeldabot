package util.log

import util.Geom
import bot.DirectoryConstants
import bot.plan.action.aliveEnemies
import bot.plan.action.projectiles
import bot.state.Agent
import bot.state.FramePoint
import bot.state.GamePad
import bot.state.MapLocationState
import bot.state.MovementPrediction
import bot.state.map.Direction
import bot.state.map.MovingDirection
import bot.state.map.opposite
import bot.state.distTo
import bot.state.toRect
import bot.state.Addresses
import bot.state.EnemyState
import bot.state.oam.EnemyObjectTypes
import java.io.BufferedWriter
import java.io.File
import kotlin.math.abs
import kotlin.math.max

object BlockLog {
    val enabled: Boolean
        get() = AnalysisLogs.enabled

    private const val RANGE = 40
    private const val FLUSH_EVERY = 200

    private val header = listOf(
        "frame", "level", "mapLoc", "hitNext", "lifeDrop",
        "slot", "type", "tile", "blockable", "projX", "projY", "dist", "overlap",
        "memDir", "moving", "obsDx", "obsDy", "travelDir", "expectedFace", "sideOfLink",
        "linkX", "linkY", "linkDir", "facingTravel", "facingSide", "facingEitherAxis",
        "linkAttacking", "magicShield", "pad", "reflexCalled", "reflex", "allowBlock", "whatToAvoid",
        "prevDist", "closing", "triggeredReflex", "reflexPath",
        "gameMode", "linkDx", "linkDy", "movingAgrees", "speedPx", "contactByMoving", "contactByObserved",
        "enemyType", "enemyTile", "enemyX", "enemyY", "enemyDist", "enemyOverlap", "enemiesWithin24",
        "enemiesNear", "touchingTypes", "likeLikeHolding", "swordBlocked"
    )

    private const val ENEMY_COLUMNS = 11
    private const val NEAR_OFFSET = 24
    private var previousEnemyColumns: List<Any> = List(ENEMY_COLUMNS) { "" }

    private const val CONTACT_HORIZON = 60
    private val movingTally = HashMap<String, Int>()

    private var writer: BufferedWriter? = null
    private var rowsSinceFlush = 0
    private var pending: List<MutableList<Any>> = emptyList()
    private var previousBySlot: Map<Int, Agent> = emptyMap()

    private var reflexCalled = false
    private var reflex: GamePad? = null
    private var allowBlock: Boolean? = null
    private var whatToAvoid: String = ""
    private var triggerSlot: Int? = null
    private var triggerPath: String = ""

    fun noteTrigger(slot: Int, knownDirection: Boolean) {
        if (!enabled) return
        triggerSlot = slot
        triggerPath = if (knownDirection) "known" else "allDirections"
    }

    fun noteReflex(allowed: Boolean, avoid: String, result: GamePad?) {
        if (!enabled) return
        reflexCalled = true
        allowBlock = allowed
        whatToAvoid = avoid
        reflex = result
    }

    fun frame(state: MapLocationState, pad: GamePad) {
        SpriteMatchLog.frame(state.frameState.currentFrame, state.frameState.level, state.frameState.mapLoc)
        if (!enabled || !DirectoryConstants.enableInfo) return
        val frameState = state.frameState
        val lifeDrop = if (state.previousHeart >= 0) state.previousHeart - frameState.life else 0.0
        val hit = lifeDrop > 0

        if (pending.isNotEmpty()) {
            pending.forEach { it[3] = hit; it[4] = lifeDrop }
            pending.forEach { write(it) }
        } else if (hit) {
            write(mutableListOf<Any>(frameState.currentFrame - 1, frameState.level, frameState.mapLoc, true, lifeDrop) +
                    List(header.size - 5 - ENEMY_COLUMNS) { "" } + previousEnemyColumns)
        }

        val link = frameState.link
        val projectiles = state.projectiles
        if (frameState.gameMode == 5) {
            for (p in projectiles) {
                val prev = previousBySlot[p.slot]?.takeIf { it.type == p.type }
                val agrees = prev?.let { movingAgrees(p.moving, p.point.x - it.point.x, p.point.y - it.point.y) } ?: ""
                val key = "${p.type.toString(16)},${p.tile.toString(16)},${p.moving.javaClass.simpleName},$agrees"
                movingTally[key] = (movingTally[key] ?: 0) + 1
            }
        }
        val enemyColumns = enemyColumns(state)
        pending = projectiles
            .filter { abs(it.point.x - link.point.x) <= RANGE && abs(it.point.y - link.point.y) <= RANGE }
            .map { row(state, it, pad).apply { addAll(enemyColumns) } }
        previousEnemyColumns = enemyColumns

        previousBySlot = projectiles.associateBy { it.slot }
        reflexCalled = false
        reflex = null
        allowBlock = null
        whatToAvoid = ""
        triggerSlot = null
        triggerPath = ""
    }

    private fun row(state: MapLocationState, p: Agent, pad: GamePad): MutableList<Any> {
        val frameState = state.frameState
        val link = frameState.link
        val prev = previousBySlot[p.slot]?.takeIf { it.type == p.type }
        val dx = prev?.let { p.point.x - it.point.x }
        val dy = prev?.let { p.point.y - it.point.y }
        val travel = if (dx != null && dy != null) dominant(dx, dy) else Direction.None
        val travelX = if (dx != null && dx != 0) dominant(dx, 0) else Direction.None
        val travelY = if (dy != null && dy != 0) dominant(0, dy) else Direction.None
        val expectedFace = if (travel == Direction.None) Direction.None else travel.opposite()
        val side = dominant(p.point.x - link.point.x, p.point.y - link.point.y)
        val dist = p.point.distTo(link.point)
        val prevDist = prev?.point?.distTo(link.point)
        val speed = MovementPrediction.SwingMotionTable.PrecomputedSwingMotions.byType[p.type]?.pxPerFrame
        val linkRect = link.point.toRect()
        val movingStep = stepFor(p.moving)
        val contactByMoving = if (speed != null && movingStep != null) {
            contactFrames(p.point.x.toDouble(), p.point.y.toDouble(), movingStep.first * speed, movingStep.second * speed, linkRect)
        } else null
        val contactByObserved = if (dx != null && dy != null && (dx != 0 || dy != 0)) {
            contactFrames(p.point.x.toDouble(), p.point.y.toDouble(), dx.toDouble(), dy.toDouble(), linkRect)
        } else null
        val linkPrev = state.previousLocation
        val eitherAxis = listOf(travelX, travelY).filter { it != Direction.None }.any { link.dir == it.opposite() }

        return mutableListOf(
            frameState.currentFrame, frameState.level, frameState.mapLoc, "", "",
            p.slot, p.type.toString(16), p.tile.toString(16), p.blockable.javaClass.simpleName,
            p.point.x, p.point.y, dist, p.point.toRect().intersect(link.point.toRect()),
            p.dir, p.moving.javaClass.simpleName, dx ?: "", dy ?: "", travel, expectedFace, side,
            link.point.x, link.point.y, link.dir,
            travel != Direction.None && link.dir == expectedFace,
            link.dir == side,
            eitherAxis,
            frameState.linkDoingAnAttack(), frameState.inventory.inventoryItems.hasMagicShield, pad,
            reflexCalled, reflex ?: "", allowBlock ?: "", whatToAvoid,
            prevDist ?: "", prevDist?.let { dist < it } ?: "", triggerSlot == p.slot,
            if (triggerSlot == p.slot) triggerPath else "",
            frameState.gameMode, link.point.x - linkPrev.x, link.point.y - linkPrev.y,
            if (dx != null && dy != null) movingAgrees(p.moving, dx, dy) else "",
            speed ?: "", contactByMoving ?: "", contactByObserved ?: ""
        )
    }

    private fun enemyColumns(state: MapLocationState): List<Any> {
        val link = state.frameState.link.point
        val enemies = state.aliveEnemies
        val linkRect = link.toRect()
        val contactAgents = state.frameState.enemies.filter {
            it.type != 0 && it.type !in EnemyObjectTypes.projectiles &&
                it.state != EnemyState.Dead && it.state != EnemyState.Loot
        }
        val near = contactAgents.filter { max(abs(it.point.x - link.x), abs(it.point.y - link.y)) <= NEAR_OFFSET }
        val enemiesNear = near.joinToString(";") {
            "${it.type.toString(16)}:${it.state.name}:${it.point.x - link.x}:${it.point.y - link.y}:${it.point.toRect().intersect(linkRect)}"
        }
        val touchingTypes = contactAgents.filter { it.point.toRect().intersect(linkRect) }
            .joinToString(";") { it.type.toString(16) }
        val likeLikeHolding = state.frameState.likelike.holding
        val swordBlocked = state.frameState.api.readCPU(Addresses.swordBlocked) != 0
        val nearest = enemies.minByOrNull { it.point.distTo(link) }
            ?: return List(ENEMY_COLUMNS - 4) { "" } + listOf(enemiesNear, touchingTypes, likeLikeHolding, swordBlocked)
        return listOf(
            nearest.type.toString(16), nearest.tile.toString(16), nearest.point.x, nearest.point.y,
            nearest.point.distTo(link), nearest.point.toRect().intersect(linkRect),
            enemies.count { it.point.distTo(link) <= 24 },
            enemiesNear, touchingTypes, likeLikeHolding, swordBlocked
        )
    }

    private fun stepFor(moving: MovingDirection): Pair<Double, Double>? = when (moving) {
        is MovingDirection.Diagonal -> moving.slope.x.toDouble() to moving.slope.y.toDouble()
        MovingDirection.Left -> -1.0 to 0.0
        MovingDirection.Right -> 1.0 to 0.0
        MovingDirection.Up -> 0.0 to -1.0
        MovingDirection.Down -> 0.0 to 1.0
        else -> null
    }

    private fun contactFrames(x: Double, y: Double, vx: Double, vy: Double, linkRect: Geom.Rectangle): Int? {
        for (frame in 0..CONTACT_HORIZON) {
            val point = FramePoint((x + vx * frame).toInt(), (y + vy * frame).toInt())
            if (point.toRect().intersect(linkRect)) return frame
        }
        return null
    }

    private fun movingAgrees(moving: MovingDirection, dx: Int, dy: Int): String {
        if (dx == 0 && dy == 0) return "still"
        val step = stepFor(moving) ?: return "unknown"
        val xOk = dx == 0 || Integer.signum(dx) == step.first.toInt()
        val yOk = dy == 0 || Integer.signum(dy) == step.second.toInt()
        return (xOk && yOk).toString()
    }

    private fun dominant(dx: Int, dy: Int): Direction = when {
        dx == 0 && dy == 0 -> Direction.None
        abs(dx) >= abs(dy) -> if (dx > 0) Direction.Right else Direction.Left
        else -> if (dy > 0) Direction.Down else Direction.Up
    }

    private fun write(row: List<Any>) {
        val out = writer ?: open()
        out.write(row.joinToString(","))
        out.newLine()
        if (++rowsSinceFlush >= FLUSH_EVERY) {
            out.flush()
            rowsSinceFlush = 0
        }
    }

    private fun writeMovingTally() {
        val file = File(DirectoryConstants.file("timing", "blockLogMoving_${System.currentTimeMillis()}.csv"))
        file.bufferedWriter().use { out ->
            out.write("type,tile,moving,movingAgrees,count")
            out.newLine()
            movingTally.entries.sortedByDescending { it.value }.forEach { (key, count) ->
                out.write("$key,$count")
                out.newLine()
            }
        }
    }

    private fun open(): BufferedWriter {
        val file = File(DirectoryConstants.file("timing", "blockLog_${System.currentTimeMillis()}.csv"))
        return file.bufferedWriter().also { out ->
            out.write(header.joinToString(","))
            out.newLine()
            writer = out
            Runtime.getRuntime().addShutdownHook(Thread {
                out.flush()
                writeMovingTally()
            })
        }
    }
}
