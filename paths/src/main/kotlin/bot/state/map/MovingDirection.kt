package bot.state.map

import bot.state.FramePoint
import bot.state.relativeTo

sealed class MovingDirection(val slope: FramePoint) {
    sealed class Diagonal(slope: FramePoint): MovingDirection(slope) {
        object UpRight: Diagonal(FramePoint(1, -1))
        object UpLeft: Diagonal(FramePoint(-1, -1))
        object DownRight: Diagonal(FramePoint(1, 1))
        object DownLeft: Diagonal(FramePoint(-1, 1))
    }
    object Left: MovingDirection(FramePoint(-1, 0))
    object Right: MovingDirection(FramePoint(1, 0))
    object Up: MovingDirection(FramePoint(0, -1))
    object Down: MovingDirection(FramePoint(0, 1))
    object UnknownOrStationary: MovingDirection(FramePoint(0, 0))

    companion object {
        fun from(dir: Direction): MovingDirection =
            when (dir) {
                Direction.Left -> Left
                Direction.Right -> Right
                Direction.Down -> Down
                Direction.Up -> Up
                else -> UnknownOrStationary
            }
    }

    fun toArrow(): String =
        when (this) {
            is Diagonal.UpRight   -> "↗"
            is Diagonal.UpLeft    -> "↖"
            is Diagonal.DownRight -> "↘"
            is Diagonal.DownLeft  -> "↙"
            Left -> "←"
            Right -> "→"
            Up -> "↑"
            Down -> "↓"
            else -> "x"
        }

    fun toDirection(): Direction =
        when (this) {
            is Left -> Direction.Left
            is Right ->Direction.Right
            is Up -> Direction.Up
            is Down -> Direction.Down
            else -> Direction.None
        }

    override fun toString(): String {
        return toArrow()
    }
}

fun MovingDirection.pointModifier(adjustment: Int = 1): (FramePoint) -> FramePoint {
    return when (this) {
        MovingDirection.Up -> Direction.Up.pointModifier(adjustment)
        MovingDirection.Down -> Direction.Down.pointModifier(adjustment)
        MovingDirection.Left -> Direction.Left.pointModifier(adjustment)
        MovingDirection.Right -> Direction.Right.pointModifier(adjustment)
        is MovingDirection.Diagonal -> { p ->
            val pt = p.relativeTo(slope, adjustment) // was 1 grid
            val withAgent = pt.copy(agent = p.agent, direction = p.direction)
            withAgent
        }
        else -> Direction.None.pointModifier(adjustment)
    }
}
