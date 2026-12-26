package bot.plan.action

import bot.plan.zstar.NeighborFinder
import bot.state.Agent
import bot.state.FramePoint
import bot.state.MapLocationState
import bot.state.map.Direction
import bot.state.map.MapConstants
import bot.state.map.pointModifier
import bot.state.noDir
import bot.state.oam.EnemyObjectTypes
import bot.state.oam.fairy
import bot.state.oam.fairy2
import kotlin.math.abs

/**
 * An item can drop where link cannot get to it, like in the middle of a closed ring of blocks.
 */
object LootReach {
    private const val PICKUP_SIDE = 8
    private val PICKUP_BELOW_LINK = -5..11

    fun canTake(state: MapLocationState, loot: Agent): Boolean =
        loot.type != EnemyObjectTypes.item || state.frameState.isInCave || canTake(state.currentMapCell.walking, state.link, loot.point)

    /**
     * The sprite of an item can be part of an enemy: one that carries it, or the smoke it appears in.
     */
    fun belongsToEnemy(loot: Agent): Boolean =
        loot.type in EnemyObjectTypes.enemies && loot.tile !in fairies

    private val fairies = setOf(fairy, fairy2)

    internal fun canTake(walking: NeighborFinder, link: FramePoint, item: FramePoint): Boolean {
        val area = walkable(walking, link)
        return area.isEmpty() || area.any { it.takes(item) }
    }

    private fun FramePoint.takes(item: FramePoint): Boolean =
        abs(item.x - x) <= PICKUP_SIDE && item.y - y in PICKUP_BELOW_LINK

    private fun walkable(walking: NeighborFinder, link: FramePoint): Set<FramePoint> {
        val step = MapConstants.halfGrid
        val left = link.x - link.x % step
        val top = link.y - link.y % step
        val area = listOf(left, left + step).flatMap { x -> listOf(top, top + step).map { y -> FramePoint(x, y) } }
            .filter { it.distToEachAxis(link) < step && walking.passableAndWithin(it) }
            .toMutableSet()
        val open = ArrayDeque(area)
        while (open.isNotEmpty()) {
            val from = open.removeFirst()
            for (direction in Direction.all) {
                val next = direction.pointModifier(step)(from).noDir()
                if (next !in area && walking.passableAndWithin(next)) {
                    area.add(next)
                    open.add(next)
                }
            }
        }
        return area
    }

    private fun FramePoint.distToEachAxis(other: FramePoint): Int = maxOf(abs(x - other.x), abs(y - other.y))
}
