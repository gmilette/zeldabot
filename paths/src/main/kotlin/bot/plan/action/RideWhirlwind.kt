package bot.plan.action

import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapConstants
import util.d

/** what link should press to be carried by the whirlwind, one frame at a time */
class WhistleTimer {
    enum class Move { Face, Play, Wait, WalkOn }

    private var framesSincePlay = NOT_PLAYED
    private var plays = 0

    fun newRoom() {
        framesSincePlay = NOT_PLAYED
        plays = 0
    }

    fun next(linkDir: Direction, busy: Boolean): Move {
        framesSincePlay++
        return when {
            busy -> Move.Wait
            framesSincePlay < HOLD -> Move.Play
            framesSincePlay < FRAMES_FOR_WHIRLWIND -> Move.Wait
            plays >= PLAYS_PER_ROOM -> Move.WalkOn
            linkDir != Direction.Right -> Move.Face
            else -> {
                framesSincePlay = 0
                plays++
                Move.Play
            }
        }
    }

    private companion object {
        const val NOT_PLAYED = 1000
        const val HOLD = 3
        const val FRAMES_FOR_WHIRLWIND = 400
        const val PLAYS_PER_ROOM = 2
    }
}

/**
 * Plays the selected whistle until the whirlwind drops link at [entrance]. Facing right takes him to the
 * next higher level he has the triforce of. The game allows one whirlwind per visit to a room,
 * so if link missed it he walks to [thenFrom] and plays there
 */
class RideWhirlwind(private val entrance: MapLoc, private val thenFrom: MapLoc) : Action {
    private val whistle = WhistleTimer()
    private var room: MapLoc = -1
    private var walk: MoveTo? = null

    override val monitorEnabled: Boolean
        get() = false

    override val escapeActionEnabled: Boolean
        get() = false

    override fun complete(state: MapLocationState): Boolean =
        state.frameState.isOverworld && state.frameState.mapLoc == entrance &&
            !state.frameState.isScrolling && !state.frameState.whistle.isRidingWhirlwind

    override fun nextStep(state: MapLocationState): GamePad {
        // another press here would call a whirlwind to the level after this one
        if (complete(state)) return GamePad.None
        val current = state.frameState.mapLoc
        if (current != room) {
            room = current
            whistle.newRoom()
            walk = null
        }
        state.expectRoom(current, MapConstants.overworld)
        walk?.let { return it.nextStep(state) }

        val flute = state.frameState.whistle
        val busy = state.frameState.isScrolling || flute.isFlutePlaying || flute.isRidingWhirlwind
        return when (whistle.next(state.frameState.link.dir, busy)) {
            WhistleTimer.Move.Face -> GamePad.MoveRight
            WhistleTimer.Move.Play -> GamePad.B
            WhistleTimer.Move.Wait -> GamePad.None
            WhistleTimer.Move.WalkOn -> {
                d { "RideWhirlwind missed it in $current" }
                whistle.newRoom()
                if (current == thenFrom) GamePad.None
                else MoveTo(current, state.hyrule.getMapCell(thenFrom), MapConstants.overworld)
                    .also { walk = it }.nextStep(state)
            }
        }
    }

    override fun target(): FramePoint = walk?.target() ?: FramePoint()

    override val name: String
        get() = "RideWhirlwind to $entrance"
}
