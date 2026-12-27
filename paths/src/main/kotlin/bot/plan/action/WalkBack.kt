package bot.plan.action

import bot.state.*
import util.d

/** the rooms in the order link first went through them, so every wall and locked door between them is open */
class RoomTrail(private val rooms: List<MapLoc>) {
    fun nextAfter(room: MapLoc): MapLoc? =
        rooms.indexOf(room).takeIf { it >= 0 }?.let { rooms.getOrNull(it + 1) }

    operator fun contains(room: MapLoc) = nextAfter(room) != null
}

/** otherwise the room monitor pulls link toward the last room it was told to expect */
fun MapLocationState.expectRoom(room: MapLoc, level: Int) {
    movedTo = room
    levelTo = level
}

/**
 * walks link back along [trail]. Shutters close again when the enemies come back,
 * so when link can't get out of a room he clears it first
 */
class WalkBack(private val trail: RoomTrail, private val level: Int) : Action {
    private var room: MapLoc = -1
    private var framesInRoom = 0
    private var move: MoveTo? = null
    private var kill: Action? = null

    fun canStartFrom(state: MapLocationState): Boolean =
        state.frameState.level == level && state.frameState.mapLoc in trail

    override fun complete(state: MapLocationState): Boolean = !canStartFrom(state)

    override fun nextStep(state: MapLocationState): GamePad {
        val current = state.frameState.mapLoc
        val next = trail.nextAfter(current) ?: return GamePad.None
        if (current != room) {
            room = current
            framesInRoom = 0
            move = MoveTo(current, state.hyrule.getMapCell(next), level)
            kill = lootAndKill(KillAll())
        }
        state.expectRoom(current, level)

        framesInRoom++
        val clearRoom = kill?.takeIf { framesInRoom > FRAMES_TO_WALK_THROUGH && !it.complete(state) }
        d { "WalkBack $current to $next frames $framesInRoom clear ${clearRoom != null}" }
        return (clearRoom ?: move)?.nextStep(state) ?: GamePad.None
    }

    override fun target(): FramePoint = move?.target() ?: FramePoint()

    override val name: String
        get() = "WalkBack from $room"

    private companion object {
        const val FRAMES_TO_WALK_THROUGH = 400
    }
}
