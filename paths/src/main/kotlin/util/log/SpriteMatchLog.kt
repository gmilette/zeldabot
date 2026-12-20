package util.log

import bot.DirectoryConstants
import bot.state.DirectionByMemoryLookup.PointAndDamage
import bot.state.FramePoint
import bot.state.distTo
import bot.state.oam.EnemyObjectTypes
import bot.state.oam.SpriteData
import java.io.BufferedWriter
import java.io.File

object SpriteMatchLog {
    val enabled: Boolean
        get() = AnalysisLogs.enabled

    private const val FLUSH_EVERY = 200

    private val header = listOf(
        "frame", "level", "mapLoc", "tile", "spriteX", "spriteY", "matched", "matchedType", "matchedDx", "matchedDy",
        "nearestType", "nearestDx", "nearestDy", "nearestDist", "nearestMoving",
        "nearestShotType", "nearestShotDx", "nearestShotDy", "nearestShotDist", "nearestShotMoving", "slotCount"
    )

    private val pending = mutableListOf<List<Any>>()
    private var writer: BufferedWriter? = null
    private var rowsSinceFlush = 0

    fun note(sprite: SpriteData, matched: PointAndDamage?, slots: List<PointAndDamage>) {
        if (!enabled) return
        val point = sprite.point
        val nearest = slots.minByOrNull { it.point.distTo(point) }
        val nearestShot = slots.filter { it.type in EnemyObjectTypes.projectiles }.minByOrNull { it.point.distTo(point) }
        pending.add(
            listOf(sprite.tile.toString(16), point.x, point.y, matched != null, matched?.type?.toString(16) ?: "",
                matched?.let { it.point.x - point.x } ?: "", matched?.let { it.point.y - point.y } ?: "") +
                slotColumns(nearest, point) + slotColumns(nearestShot, point) + listOf(slots.size)
        )
    }

    private fun slotColumns(slot: PointAndDamage?, point: FramePoint): List<Any> =
        if (slot == null) List(5) { "" } else listOf(
            slot.type.toString(16), slot.point.x - point.x, slot.point.y - point.y,
            slot.point.distTo(point), slot.move.javaClass.simpleName
        )

    fun frame(frame: Int, level: Int, mapLoc: Int) {
        if (!enabled || !DirectoryConstants.enableInfo) {
            pending.clear()
            return
        }
        if (pending.isEmpty()) return
        val out = writer ?: open()
        for (row in pending) {
            out.write((listOf<Any>(frame, level, mapLoc) + row).joinToString(","))
            out.newLine()
            rowsSinceFlush++
        }
        pending.clear()
        if (rowsSinceFlush >= FLUSH_EVERY) {
            out.flush()
            rowsSinceFlush = 0
        }
    }

    private fun open(): BufferedWriter {
        val file = File(DirectoryConstants.file("timing", "spriteMatch_${System.currentTimeMillis()}.csv"))
        return file.bufferedWriter().also { out ->
            out.write(header.joinToString(","))
            out.newLine()
            writer = out
            Runtime.getRuntime().addShutdownHook(Thread { out.flush() })
        }
    }
}
