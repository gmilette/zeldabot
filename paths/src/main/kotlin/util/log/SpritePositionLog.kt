package util.log

import bot.DirectoryConstants
import bot.state.DirectionByMemoryLookup.PointAndDamage
import bot.state.map.MapConstants
import bot.state.oam.ObjectSpriteReader
import bot.state.oam.OamSprite
import nintaco.api.API
import java.io.BufferedWriter
import java.io.File
import kotlin.math.abs

object SpritePositionLog {
    val enabled: Boolean
        get() = AnalysisLogs.enabled

    private const val FLUSH_EVERY = 500
    private const val HIDDEN_Y = 0xF8

    private val header = listOf(
        "frame", "level", "mapLoc", "slot", "type", "slotX", "slotY", "slotMove",
        "ppuTile", "ppuX", "ppuY", "ppuDx", "ppuDy",
        "shadowTile", "shadowX", "shadowY", "shadowDx", "shadowDy",
        "ppuCount", "shadowCount", "shadowEqualsPpu"
    )

    private var writer: BufferedWriter? = null
    private var rowsSinceFlush = 0

    fun frame(api: API, frame: Int, level: Int, mapLoc: Int, slots: List<PointAndDamage>) {
        if (!enabled || !DirectoryConstants.enableInfo) return
        val live = slots.filter { it.type != 0 }
        if (live.isEmpty()) return

        val ppu = (0 until 64).map { i ->
            OamSprite(
                index = i,
                y = api.readOAM(i * 4),
                tile = api.readOAM(i * 4 + 1),
                attr = api.readOAM(i * 4 + 2),
                x = api.readOAM(i * 4 + 3)
            )
        }.filter { it.y != HIDDEN_Y && it.index >= ObjectSpriteReader.OBJECT_SPRITES_START }
        val shadow = ObjectSpriteReader.readObjectSprites(api)
        val shadowEqualsPpu = ppu.map { Triple(it.x, it.y, it.tile) }.toSet() == shadow.map { Triple(it.x, it.y, it.tile) }.toSet()

        val out = writer ?: open()
        for (slot in live) {
            val ppuNearest = nearest(ppu, slot)
            val shadowNearest = nearest(shadow, slot)
            val row = listOf<Any>(
                frame, level, mapLoc, slot.index, slot.type.toString(16), slot.point.x, slot.point.y, slot.move.javaClass.simpleName
            ) + spriteColumns(ppuNearest, slot) + spriteColumns(shadowNearest, slot) +
                    listOf(ppu.size, shadow.size, shadowEqualsPpu)
            out.write(row.joinToString(","))
            out.newLine()
            rowsSinceFlush++
        }
        if (rowsSinceFlush >= FLUSH_EVERY) {
            out.flush()
            rowsSinceFlush = 0
        }
    }

    private fun spriteY(sprite: OamSprite) = sprite.y - MapConstants.yAdjust

    private fun nearest(sprites: List<OamSprite>, slot: PointAndDamage): OamSprite? =
        sprites.minByOrNull { abs(it.x - slot.point.x) + abs(spriteY(it) - slot.point.y) }

    private fun spriteColumns(sprite: OamSprite?, slot: PointAndDamage): List<Any> =
        if (sprite == null) List(5) { "" } else listOf(
            sprite.tile.toString(16), sprite.x, spriteY(sprite),
            sprite.x - slot.point.x, spriteY(sprite) - slot.point.y
        )

    private fun open(): BufferedWriter {
        val file = File(DirectoryConstants.file("timing", "spritePosition_${System.currentTimeMillis()}.csv"))
        return file.bufferedWriter().also { out ->
            out.write(header.joinToString(","))
            out.newLine()
            writer = out
            Runtime.getRuntime().addShutdownHook(Thread { out.flush() })
        }
    }
}
