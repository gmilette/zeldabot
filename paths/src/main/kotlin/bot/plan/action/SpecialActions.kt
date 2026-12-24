package bot.plan.action

import bot.plan.InLocations
import bot.plan.levels.Level2Plan
import bot.state.FramePoint
import bot.state.GamePad
import bot.state.MapLoc
import bot.state.MapLocationState
import bot.state.down
import bot.state.left
import bot.state.right
import bot.state.up
import bot.state.map.Direction
import bot.state.map.MapCell
import bot.state.map.MapConstants
import bot.state.map.grid
import util.d

fun level6TriggerDoorTrapThenDo(action: Action) = Level3SequenceThenDo(
    OrderedActionSequence(
        mutableListOf(
            InsideNavAbout(
                FramePoint(7.grid, 3.grid),
                about = 2
            ),
            InsideNavAbout(
                FramePoint(7.grid, 2.grid),
                about = 2
            ),
            InsideNavAbout(
                FramePoint(7.grid, 5.grid),
                about = 2
            ),
        ), restartWhenDone = false
    ), action
)

fun level3TriggerDoorTrapThenDo(action: Action) = Level3SequenceThenDo(
    OrderedActionSequence(
        mutableListOf(
            // line up correctly so dont come at it from above or below
            InsideNavAbout(
                FramePoint(3.grid, 5.grid),
                about = 2
            ),
            InsideNavAbout(
                FramePoint(2.grid, 5.grid),
                about = 2
            ),
            InsideNavAbout(
                FramePoint(4.grid, 5.grid),
                about = 2
            ),
        ), restartWhenDone = false
    ), action
)
fun level3TriggerBombThenDo(action: Action) = Level3SequenceThenDo(
    OrderedActionSequence(
        mutableListOf(
            Bomb(InLocations.BombDirection.right),
            InsideNavAbout(
                FramePoint(11.grid, 4.grid),
                about = 2,
                vertical = 2
            ),
        ), restartWhenDone = false
    ), action
)

class BombRetryTimer(private val limit: Int = 500) {
    var frames = 0
        private set
    private var wasPlacingBomb = true

    fun shouldRestart(placingBomb: Boolean): Boolean {
        if (wasPlacingBomb && !placingBomb) frames = 0
        wasPlacingBomb = placingBomb
        frames++
        if (frames <= limit) return false
        frames = 0
        wasPlacingBomb = true
        return true
    }
}

class BombThenMove(bombLoc: FramePoint = InLocations.topMiddleBombSpot,
                   private val moveTo: MoveTo,
                   private val room: MapCell? = null,
                   wall: Direction? = null): WrappedAction(moveTo) {
    private var wayBack: MoveTo? = null

    private val retry = BombRetryTimer()
    // keep doing this until moveTo Succeeds
    val sequence = OrderedActionSequence(
        mutableListOf(
            Bomb(bombLoc, dungeonWall = wall),
            moveTo,
        ), restartWhenDone = true
    )

    // the bomb spot of this room can be right behind the door link came in by, so in the wrong room he would bomb there
    private fun wayBack(state: MapLocationState): MoveTo? {
        val at = state.frameState.mapLoc
        wayBack = if (state.frameState.level == moveTo.levelLoc && slippedInto(at, room?.mapLoc, moveTo.to)) {
            wayBack?.takeIf { it.from == at } ?: MoveTo(at, checkNotNull(room), moveTo.levelLoc)
        } else {
            null
        }
        return wayBack
    }

    override fun nextStep(state: MapLocationState): GamePad {
        wayBack(state)?.let { return it.nextStep(state) }
        if (retry.shouldRestart(placingBomb = sequence.currentAction is Bomb)) {
            sequence.restart()
        }
        return sequence.nextStep(state)
    }

    override val name: String
        get() = wayBack?.let { "Return to bomb: ${it.name}" } ?: "Bomb then ${super.name} doing ${sequence.stepName} ${retry.frames}"
}

internal fun slippedInto(at: MapLoc, room: MapLoc?, next: MapLoc): Boolean =
    room != null && at != next && at in listOf(room.up, room.down, room.left, room.right)

class Level3SequenceThenDo(private val sequence: OrderedActionSequence, action: Action) : WrappedAction(action) {
    private var frameCt = 0
    override fun target(): FramePoint {
        return sequence.target()
    }

    private fun orderedComplete(): Boolean =
        sequence.done && sequence.lastNull

    override fun nextStep(state: MapLocationState): GamePad {
        frameCt++
        return if (frameCt > 10 && orderedComplete()) {
            d { "Level3SequenceThenDo done seq ${sequence.done} last ${sequence.lastNull} $frameCt" }
            super.nextStep(state)
        } else {
            d { "Level3SequenceThenDo not done ${sequence.done} last ${sequence.lastNull} $frameCt" }
            sequence.nextStep(state)
        }
    }

    override val name: String
        get() = "Level3SequenceThenDo ${super.name}"
}

fun getTriforce() = CompleteIfMapChanges(
    OrderedActionSequence(
        listOf(
            StartAtAction(0),
            InsideNav(Level2Plan.Loc.triforce),
            StartAtAction(0)
//            GoIn(MapConstants.oneGridPoint5, GamePad.MoveUp),
//            GoIn(MapConstants.halfGrid, GamePad.MoveLeft),
//            GoIn(MapConstants.halfGrid, GamePad.MoveRight)
        ), restartWhenDone = false, shouldComplete = true
    )
)
