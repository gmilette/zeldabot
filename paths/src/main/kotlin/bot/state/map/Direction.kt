package bot.state.map

import bot.state.*
import util.Geom
import util.d
import util.ZRandom

enum class Direction {
    Left, Right, Up, Down, None;

    companion object {
        val horizontal: List<Direction> = listOf(Left, Right)
        val vertical: List<Direction> = listOf(Up, Down)
        val horizontalSet: Set<Direction> = setOf(Left, Right)
        val verticalSet: Set<Direction> = setOf(Up, Down)
        val all: List<Direction>
            get() = listOf(Up, Right, Down, Left)
        val allSet: Set<Direction> = all.toSet()
        fun randomDirection(): Direction =
            when (ZRandom.nextInt(4)) {
                0 -> Up
                1 -> Down
                2 -> Left
                3 -> Right
                else -> Down
            }

        /** Decode a NES direction bitmask: $01=East, $02=West, $04=South, $08=North. */
        /**
         *     RIGHT_DOWN(0x05),
         *     LEFT_DOWN (0x06),
         *     RIGHT_UP  (0x09),
         *     LEFT_UP   (0x0A),
         */
        fun fromBitmask(bitmask: Int): Direction = when (bitmask) {
            1 -> Right
            2 -> Left
            4 -> Down
            8 -> Up
            // these are diagonal
            5 -> Right // right-down
            6 -> Left // left-down
            9 -> Right // right-up
            10 -> Left // left-up
            0 -> None.also { d { "direction unset to 0"}}
            else -> None.also { d { "unknown direction bitmask: $bitmask hex value: ${bitmask.toString(16)}" } }
        }

        fun fromBitmaskWithDiagonal(bitmask: Int): MovingDirection = when (bitmask) {
            1 -> MovingDirection.Right
            2 -> MovingDirection.Left
            4 -> MovingDirection.Down
            8 -> MovingDirection.Up
            5 -> MovingDirection.Diagonal.DownRight
            6 -> MovingDirection.Diagonal.DownLeft
            9 -> MovingDirection.Diagonal.UpRight
            10 -> MovingDirection.Diagonal.UpLeft
            0 -> MovingDirection.UnknownOrStationary.also { d { "unknown or stationary"}}
            else -> MovingDirection.UnknownOrStationary.also { d { "unknown direction bitmask: $bitmask hex value: ${bitmask.toString(16)}" } }
        }

        fun isDiagonal(bitmask: Int) = bitmask in listOf(5, 6, 9, 10)
    }

    fun vertical() = this in Companion.vertical

    fun horizontal() = this in Companion.horizontal

    fun toArrow(): String =
        when (this) {
            Left -> "←"
            Right -> "→"
            Up -> "↑"
            Down -> "↓"
            else -> "x"
        }

}

fun Direction.ifHave(message: String): String = if (this != Direction.None) message else ""

private fun FramePoint.isLeftOf(rect: Geom.Rectangle): Boolean =
    x < rect.topLeft.x

val Direction.upOrLeft: Boolean
    get() = this == Direction.Up || this == Direction.Left

fun Direction.opposite(): Direction = when (this) {
    Direction.Left -> Direction.Right
    Direction.Right -> Direction.Left
    Direction.Up -> Direction.Down
    Direction.Down -> Direction.Up
    Direction.None -> Direction.None
}

fun Direction.toGamePad(): GamePad = when (this) {
    Direction.Left -> GamePad.MoveLeft
    Direction.Right -> GamePad.MoveRight
    Direction.Up -> GamePad.MoveUp
    Direction.Down -> GamePad.MoveDown
    Direction.None -> GamePad.None
}

fun Direction.pointModifier(adjustment: Int = 1): (FramePoint) -> FramePoint {
    return when (this) {
        Direction.Up -> { p -> FramePoint(p.x, p.y - adjustment, agent = p.agent?.copy(point = FramePoint(p.x, p.y - adjustment)), direction = p.direction) }
        Direction.Down -> { p -> FramePoint(p.x, p.y + adjustment, agent = p.agent?.copy(point = FramePoint(p.x, p.y + adjustment)), direction = p.direction) }
        Direction.Left -> { p -> FramePoint(p.x - adjustment, p.y, agent = p.agent?.copy(point = FramePoint(p.x - adjustment, p.y)), direction = p.direction) }
        Direction.Right -> { p -> FramePoint(p.x + adjustment, p.y, agent = p.agent?.copy(point = FramePoint(p.x + adjustment, p.y)), direction = p.direction) }
        Direction.None -> { p -> FramePoint(p.x, p.y, agent = p.agent, direction = p.direction) }
    }
}

fun Direction.mapLocModifier(): (MapLoc) -> MapLoc {
    return when (this) {
        Direction.Up -> { p: MapLoc -> p.up }
        Direction.Down -> { p: MapLoc -> p.down }
        Direction.Left -> { p: MapLoc -> p.left }
        Direction.Right -> { p: MapLoc -> p.right }
        Direction.None -> { p: MapLoc -> p }
    }
}

val Direction.isLeftUp: Boolean
    get() = when (this) {
        Direction.Left,
        Direction.Up -> true

        Direction.Right,
        Direction.Down -> false

        else -> false
    }

fun Direction.perpendicularTo(other: Direction) =
    this != Direction.None && other != Direction.None &&
            this.vertical == other.horizontal

fun Direction.paralellTo(other: Direction) =
    this != Direction.None && other != Direction.None &&
            (this.vertical == other.vertical || this.horizontal == other.horizontal)

val Direction.vertical: Boolean
    get() = this == Direction.Up || this == Direction.Down

val Direction.horizontal: Boolean
    get() = this == Direction.Left || this == Direction.Right
