package bot.plan.action

import bot.state.DirectionByMemoryLinkProjectileLookup.LinkProjectile
import bot.state.FramePoint
import bot.state.map.Direction
import kotlin.math.abs
import kotlin.math.max

// the game asks for less than 24 pixels, and allows the next bomb when this one has left these two states
private const val FARTHEST_THAT_OPENS = 23
private val FUSE_BURNING = 0x11..0x12

internal fun fromDoorway(wall: Direction, bomb: FramePoint): Int {
    val doorway = when (wall) {
        Direction.Up -> FramePoint(120, 32)
        Direction.Down -> FramePoint(120, 128)
        Direction.Left -> FramePoint(32, 80)
        Direction.Right -> FramePoint(208, 80)
        Direction.None -> return Int.MAX_VALUE
    }
    return max(abs(bomb.x - doorway.x), abs(bomb.y - doorway.y))
}

internal fun fuseBurning(bombs: List<LinkProjectile>): Boolean = bombs.any { it.state in FUSE_BURNING }

/** link can be hit while he drops the bomb, and then it lands somewhere else */
internal fun bombMissedWall(wall: Direction, bombs: List<LinkProjectile>): Boolean =
    fuseBurning(bombs) && bombs.none { it.state in FUSE_BURNING && fromDoorway(wall, it.point) <= FARTHEST_THAT_OPENS }
