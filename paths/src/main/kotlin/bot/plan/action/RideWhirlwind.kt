package bot.plan.action

import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapConstants
import util.d

/**
 * what link should press to be carried by the whirlwind to [level], one frame at a time. Each song moves the
 * whirlwind one level on, up when link faces right and down when he faces left, also when it is on its way already
 */
class WhistleTimer(private val level: Int) {
    enum class Move { Right, Left, Play, Wait, WalkOn }

    private var framesSincePlay = NOT_PLAYED
    private var plays = 0

    fun newRoom() {
        framesSincePlay = NOT_PLAYED
        plays = 0
    }

    fun next(linkDir: Direction, linkX: Int, whirlwindLevel: Int, busy: Boolean): Move {
        framesSincePlay++
        val onItsWay = plays > 0 && whirlwindLevel == level
        return when {
            busy -> Move.Wait
            framesSincePlay < HOLD -> Move.Play
            onItsWay && framesSincePlay < FRAMES_FOR_WHIRLWIND -> Move.Wait
            onItsWay || plays >= PLAYS_PER_ROOM -> Move.WalkOn
            framesSincePlay < FRAMES_BETWEEN_SONGS -> Move.Wait
            else -> turnOrPlay(linkDir, linkX, whirlwindLevel)
        }
    }

    private fun turnOrPlay(linkDir: Direction, linkX: Int, whirlwindLevel: Int): Move {
        val up = (level - whirlwindLevel).mod(LEVELS)
        val towards = if (up <= LEVELS / 2) Direction.Right else Direction.Left
        if (linkDir != towards || linkX !in ITEM_X) {
            return when {
                linkX < ITEM_X.first + ROOM_TO_TURN -> Move.Right
                linkX > ITEM_X.last - ROOM_TO_TURN -> Move.Left
                towards == Direction.Right -> Move.Right
                else -> Move.Left
            }
        }
        framesSincePlay = 0
        plays++
        return Move.Play
    }

    private companion object {
        const val NOT_PLAYED = 1000
        const val HOLD = 3
        const val FRAMES_BETWEEN_SONGS = 6
        const val FRAMES_FOR_WHIRLWIND = 400
        const val PLAYS_PER_ROOM = 6
        const val LEVELS = 8

        // the game ignores the item button outside of this if link faces the edge he is close to
        val ITEM_X = 0x1F until 0xD1
        const val ROOM_TO_TURN = 5
    }
}

/**
 * Plays the selected whistle until the whirlwind drops link at the [entrance] of [level], which he must have the
 * triforce of. The game allows one whirlwind per visit to a room, so if link missed it he walks to [thenFrom] and
 * plays there
 */
class RideWhirlwind(level: Int, private val entrance: MapLoc, private val thenFrom: MapLoc) : Action {
    private val whistle = WhistleTimer(level)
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
        return when (whistle.next(state.frameState.link.dir, state.frameState.link.x, flute.whirlwindLevel, busy)) {
            WhistleTimer.Move.Right -> GamePad.MoveRight
            WhistleTimer.Move.Left -> GamePad.MoveLeft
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
