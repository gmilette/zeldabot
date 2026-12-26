package bot.plan.action

import bot.plan.action.NavUtil.directionToDir
import bot.plan.zstar.FrameRoute
import bot.state.*
import bot.state.map.*
import bot.state.oam.*
import util.d

class CompleteIfAction(
    private val action: Action,
    private val completeIf: (state: MapLocationState) -> Boolean = { false },
) : Action {
    override fun complete(state: MapLocationState): Boolean =
        completeIf(state) || (action.complete(state))

    override fun nextStep(state: MapLocationState): GamePad {
        return action.nextStep(state)
    }

    override val name: String
        get() = action.name
}

class CompleteWhenExitShop(wrapped: Action) : WrappedAction(wrapped) {
    override fun complete(state: MapLocationState): Boolean {
        d { " state game mode ${state.frameState.gameMode}"}
        return wrapped.complete(state) || state.frameState.gameMode != 11
    }
}

class CompleteIfChangeShopOwner(private val changeTo: Boolean, private val wrapped: Action) : Action {
    private var initial: Boolean? = null
    private var completeCt: Int = 0

    private fun changedOwnerAppearance(state: MapLocationState): Boolean =
        initial != null && (inShop(state) == changeTo)

    // incave is all we need I think
    private fun inShop(state: MapLocationState): Boolean = state.frameState.isInCave || state.frameState.enemiesRaw.any {
            (it == shopkeeperAndBat.first) || (it == wizard)
    }

    override fun reset() {
        completeCt = 0
        initial = null
    }

    override fun complete(state: MapLocationState): Boolean =
        completeCt > 100 || wrapped.complete(state)

    override fun nextStep(state: MapLocationState): GamePad {
        d { " CompleteIfChangeShopOwner initial $initial current ${inShop(state)} shouldBe $changeTo" }
        state.frameState.logEnemies()
        if (initial == null) {
            initial = inShop(state)
        }
        if (changedOwnerAppearance(state)) {
            completeCt++
        } else {
            completeCt = 0
        }
        return wrapped.nextStep(state)
    }

    override val name: String
        get() = "Until Change Shop ${wrapped.name} count=$completeCt"
}

class CompleteIfMapChanges(private val wrapped: Action, initial: MapLoc = -1) : Action {
    private var initialMapLoc: MapLoc = initial

    override val actionLoc: MapLoc
        get() = wrapped.actionLoc

    override val levelLoc: MapLoc
        get() = wrapped.levelLoc

    private fun changedMapLoc(state: MapLocationState): Boolean =
        initialMapLoc > 0 && state.frameState.mapLoc != initialMapLoc

    override fun complete(state: MapLocationState): Boolean =
        changedMapLoc(state) || wrapped.complete(state)

    override fun nextStep(state: MapLocationState): GamePad {
        d { " CompleteIfMapChanges initial $initialMapLoc current ${state.frameState.mapLoc}" }
        if (initialMapLoc == -1) {
            initialMapLoc = state.frameState.mapLoc
        }
        return wrapped.nextStep(state)
    }

    override val name: String
        get() = "Until Change Map from $initialMapLoc ${wrapped.name}"
}

class CompleteIfMapChangesTo(private val wrapped: Action, val to: MapLoc) : Action {
    private var initialMapLoc: MapLoc = -1;

    private fun changedMapLoc(state: MapLocationState): Boolean =
        initialMapLoc > 0 && state.frameState.mapLoc == to

    override fun complete(state: MapLocationState): Boolean =
        changedMapLoc(state) || wrapped.complete(state)

    override fun nextStep(state: MapLocationState): GamePad {
        d { " CompleteIfMapChanges initial $initialMapLoc current ${state.frameState.mapLoc}" }
        if (initialMapLoc == -1) {
            initialMapLoc = state.frameState.mapLoc
        }
        return wrapped.nextStep(state)
    }

    override val name: String
        get() = "Until Change Map from $initialMapLoc to $to ${wrapped.name}"
}

fun completeIfHaveEnoughBombs(wrapped: Action) = completeIfHaveBombs(wrapped, 6)

fun completeIfHaveBombs(wrapped: Action, minBombs: Int = 1): Action = CompleteIf(wrapped) {
    frameState.inventory.numBombs >= minBombs
}

fun completeIfHaveEnemies(wrapped: Action): Action = CompleteIf(wrapped, "have enemies") { hasEnemies }

fun completeIfBombsLikely(wrapped: Action): Action = CompleteIf(wrapped, "Bombs likely") {
    ItemDropPrediction().bombsLikely()
}

fun completeIfPushed(wrapped: Action) = CompleteIf(wrapped, "completeIfPushed") {
   frameState.trigger.hasBeenPushed().also {
        frameState.trigger.log()
    }
}

class CompleteIf(wrapped: Action, private val conditionName: String = "", private val condition: MapLocationState.() -> Boolean) : WrappedAction(wrapped) {
    override fun complete(state: MapLocationState): Boolean =
        state.condition() || super.complete(state)

    override val name: String
        get() = if (conditionName.isEmpty()) wrapped.name else "CompleteIf $conditionName: ${wrapped.name}"
}

// move to this location then complete
class InsideNav(
    private val point: FramePoint,
    ignoreProjectiles: Boolean = false,
    private val makePassable: FramePoint? = null,
    private val tag: String = "",
    private val highCost: List<FramePoint> = emptyList(),
    private val addPushed: Boolean = true, // just always check for it
    private val allowAttack: Boolean = true,
    private val pushedFrom: FramePoint? = null,
) : Action {
    private val routeTo = RouteTo.hardlyReplan(ignoreProjectiles = ignoreProjectiles)
    override fun complete(state: MapLocationState): Boolean =
        state.frameState.link.point == point

    override fun nextStep(state: MapLocationState): GamePad {
        val movedBlock = if (addPushed) state.frameState.trigger.movedBlock(pushedFrom) else null
        return routeTo.routeTo(state, listOf(point),
            RouteTo.RouteParam(
                allowAttack = allowAttack,
                rParam = RouteTo.RoutingParamCommon(
                    forcePassable = makePassable?.let { listOf(makePassable) } ?: emptyList(),
                    forceImpassable = listOfNotNull(movedBlock),
                    forceHighCost = highCost)
            )
        )
    }

    override fun target(): FramePoint {
        return point
    }

    override fun path(): List<FramePoint> = routeTo.route?.path ?: emptyList()

    override val name: String
        get() = "Nav to inside $point $tag"
}

fun eitherPoint(point1: FramePoint, point2: FramePoint, chooseAction1: (state: MapLocationState) -> Boolean) =
    DecisionAction(
        InsideNavAbout(
            point1, 4, 2, 1,
            shop = true
        ),
        InsideNavAbout(
            point2, 4, 2, 1,
            shop = true
        ),
        chooseAction1 = chooseAction1
    )

class InsideNavAbout(
    private val point: FramePoint, about: Int, vertical: Int = 1, negVertical: Int = 0,
    val shop: Boolean = false,
    private val ignoreProjectiles: Boolean = false,
    private val makePassable: FramePoint? = null,
    orPoints: List<FramePoint> = emptyList(),
    private val setMonitorEnabled: Boolean = true,
    private val tag: String = "",
    private val highCost: List<FramePoint> = emptyList()
) : Action {
    private val routeTo = RouteTo.hardlyReplan(dodgeEnemies = !shop, ignoreProjectiles)
    private val points: List<FramePoint>

    override val monitorEnabled: Boolean
        get() = setMonitorEnabled

    init {
        val pts = mutableListOf<FramePoint>()
        repeat(negVertical) {
            pts.addAll(point.copy(y = point.y - it).toLineOf(about))
        }
        repeat(vertical) {
            pts.addAll(point.copy(y = point.y + it).toLineOf(about))
        }
        for (orPoint in orPoints) {
            repeat(negVertical) {
                pts.addAll(orPoint.copy(y = orPoint.y - it).toLineOf(about))
            }
            repeat(vertical) {
                pts.addAll(orPoint.copy(y = orPoint.y + it).toLineOf(about))
            }
        }
        points = pts
    }

    override fun complete(state: MapLocationState): Boolean =
        (state.link.minDistToAny(points) < 2).also {
            d { "MoveAction! ${state.link} in $points isComplete=$it" }
        }
//        points.contains(state.frameState.link.point).also {
//            d { "! ${state.link} not in ${points} "}
//        }

    override fun nextStep(state: MapLocationState): GamePad =
        routeTo.routeTo(
            state,
            to = points,
            RouteTo.RouteParam(
                overrideMapCell = if (shop) state.hyrule.shopMapCell else null,
                allowBlock = !shop && !ignoreProjectiles,
                rParam = RouteTo.RoutingParamCommon(
                    makePassable?.let { listOf(makePassable) } ?: emptyList(),
                    forceHighCost = highCost
                ),
                allowAttack = !shop
            )
        )

    override fun target(): FramePoint {
        return point
    }

    override fun targets(): List<FramePoint> {
        return listOf(point)
    }

    override fun path(): List<FramePoint> = routeTo.route?.path ?: emptyList()

    override val name: String
        get() = "Nav to about $point $tag avoid ${routeTo.params.whatToAvoid}"
}

/** walks back when link slips into one of [neighbors] during an action that belongs in [room] */
class ReturnFrom(private val neighbors: Set<MapLoc>, private val room: MapCell, private val level: Int, wrapped: Action) : WrappedAction(wrapped) {
    private var wayBack: MoveTo? = null

    override val monitorEnabled: Boolean
        get() = wrapped.monitorEnabled

    private fun slippedOut(state: MapLocationState) =
        state.frameState.level == level && state.frameState.mapLoc in neighbors

    override fun complete(state: MapLocationState): Boolean =
        !slippedOut(state) && super.complete(state)

    override fun nextStep(state: MapLocationState): GamePad {
        if (!slippedOut(state)) {
            wayBack = null
            return super.nextStep(state)
        }
        val neighbor = state.frameState.mapLoc
        val back = wayBack?.takeIf { it.from == neighbor } ?: MoveTo(neighbor, room, level).also { wayBack = it }
        return back.nextStep(state)
    }

    override val name: String
        get() = if (wayBack != null) "Return from ${wayBack?.from} to ${room.mapLoc}" else super.name
}

class StartAtAction(val at: MapLoc = 0, val atLevel: Int = -1) : Action {
    override fun complete(state: MapLocationState): Boolean =
        true.also {
            d { "set start to $at" }
            state.movedTo = at
            state.levelTo = atLevel
        }
}

class Leave(ignoreProjectiles: Boolean = false) : Action {
    private val routeTo = RouteTo(params = RouteTo.Param(
        whatToAvoid = RouteTo.Param.makeIgnoreProjectiles(ignoreProjectiles)))

    private val leaveParam = RouteTo.RouteParam(
        allowAttack = false,
        allowRangedAttack = false,
        allowBlock = false,
        rParam = RouteTo.RoutingParamCommon(findNearestSafeIfCurrentlyNotSafe = false)
    )

    private var startLoc: MapLoc = -1
    private var exitDir: Direction? = null
    private var targets = listOf<FramePoint>()
    private var pushing = false

    override fun reset() {
        startLoc = -1
        exitDir = null
        targets = emptyList()
        pushing = false
    }

    override fun complete(state: MapLocationState): Boolean =
        (startLoc != -1 && state.frameState.mapLoc != startLoc)

    override fun nextStep(state: MapLocationState): GamePad {
        if (startLoc == -1) {
            startLoc = state.frameState.mapLoc
        }
        val cell = state.currentMapCell
        // chosen once, so Link does not flip between two doors at similar distances
        val dir = exitDir ?: nearestExitDir(cell, state.link)?.also {
            exitDir = it
            targets = cell.exitsFor(it).orEmpty()
        } ?: return GamePad.None

        // once at the edge just keep walking: the route ends on the exit point and an empty route
        // presses nothing for the bottom and right edges (getActionFromRoute only handles x==0 / y==0)
        if (!pushing && targets.any { it.distTo(state.link) <= DOORWAY_REACHED }) {
            pushing = true
        }
        return if (pushing || targets.isEmpty()) {
            dir.toGamePad()
        } else {
            routeTo.routeTo(state, targets, leaveParam)
        }
    }

    private fun nearestExitDir(cell: MapCell, link: FramePoint): Direction? =
        cell.exits
            .filterValues { it.isNotEmpty() }
            .minByOrNull { (_, points) -> points.minOf { it.distTo(link) } }
            ?.key

    override fun target(): FramePoint = targets.firstOrNull() ?: FramePoint()

    override fun targets(): List<FramePoint> = targets

    override fun path(): List<FramePoint> = routeTo.route?.path ?: emptyList()

    override val name: String
        get() = "Leave by ${exitDir ?: "nearest exit"}"

    companion object {
        private const val DOORWAY_REACHED = 4
    }
}

class MoveTo(
    private val fromLoc: MapLoc = 0,
    val next: MapCell,
    val toLevel: Int,
    private val forceDirection: Direction? = null,
    ignoreProjectiles: Boolean = false,
    private val allowBlocking: Boolean = true,
    private val allowAttack: Boolean = true
) : MapAwareAction {
    private val routeTo = RouteTo(params = RouteTo.Param(
        whatToAvoid = RouteTo.Param.makeIgnoreProjectiles(ignoreProjectiles)))

    init {
        next.zstar.clearAvoid()
    }

    override val from: MapLoc = fromLoc
    override val to: MapLoc = next.mapLoc

    override val actionLoc: MapLoc
        get() = to

    override val levelLoc: Int
        get() = toLevel

    private var arrived = false
    private var movedIn = 0
    private var previousDir: Direction = Direction.None
    private var arrivedDir: Direction = Direction.None

    override fun reset() {
        next.zstar.clearAvoid()
        route = null
        arrived = false
        movedIn = 0
    }

    override fun complete(state: MapLocationState): Boolean =
        (arrived && movedIn >= 5).also {
            if (it) {
                onArrived(state)
                route = null
            }
        }

    private fun onArrived(state: MapLocationState) {
        state.movedTo = to
        state.levelTo = toLevel
    }

    private fun checkArrived(state: MapLocationState, dir: Direction) {
        if (!arrived) {
            arrived = state.frameState.mapLoc == next.mapLoc
            if (arrived) {
                onArrived(state)
                movedIn = 0
                arrivedDir = dir
                d { " arrived! $arrived dir $arrivedDir" }
            } else {
                d { " not arrived! $arrived dir $arrivedDir" }
            }
        }
    }

    override fun target(): FramePoint {
        return targets.firstOrNull() ?: FramePoint()
    }

    override fun path(): List<FramePoint> = routeTo.route?.path ?: emptyList()

    private var targets = listOf<FramePoint>()

    override fun targets(): List<FramePoint> {
        return targets
    }

    private var route: FrameRoute? = null

    private var dir: Direction = Direction.Down

    private var start: MapCell? = null

    override fun nextStep(state: MapLocationState): GamePad {
        d { " DO MOVE TO cell ${next.mapLoc} arrived=${arrived} movedIn=$movedIn" }

        val current = state.currentMapCell
        if (start == null) {
            start = current
        }
        val next = next
        previousDir = dir

        dir = forceDirection ?: current.mapLoc.directionToDir(next.mapLoc)

        if (state.currentMapCell.exitsFor(dir) == null) {
            d { " default move " }
        }
        val secretRoomExit = secretRoomExit(state)
        val exits = secretRoomExit ?: state.currentMapCell.exitsFor(dir) ?: return NavUtil.randomDir()
        val overrideMapCell = if (secretRoomExit != null) {
            if (levelLoc == MapConstants.overworld) {
                state.hyrule.shopMapCell
            } else {
                state.hyrule.level1EntranceCell
            }
        } else {
            null
        }

        targets = exits

        // next.. need an escape plan
        // detect if link is inside a secret room, but somewhere else, in which case, push an escape action
        // also can I start from after first fairy rather than rerunning it
        // two 5e or two 5c tiles indicate it

        checkArrived(state, previousDir)
        d { " arrived! is $arrived"}

        return if (!arrived) {
            routeTo.routeTo(state, exits, RouteTo.RouteParam(allowBlock = allowBlocking,
                allowAttack = allowAttack && !state.frameState.isInCave,
                overrideMapCell = overrideMapCell,
                rParam = RouteTo.RoutingParamCommon(
                    forceImpassable = listOfNotNull(pushedBlock(state)),
                    forceHighCost = doorsToAvoid(state)))
            )
        } else {
            movedIn++
            arrivedDir.toGamePad()
        }
    }

    override val name: String
        get() = "Move from ${this.fromLoc} to ${this.next.mapLoc}"

    private fun doorsToAvoid(state: MapLocationState): List<FramePoint> =
        if (state.frameState.isOverworld && !state.frameState.isInCave) {
            listOfNotNull(state.overworldDoor.inRoom(state.frameState.mapLoc))
        } else {
            emptyList()
        }

    private fun pushedBlock(state: MapLocationState): FramePoint? =
        if (state.frameState.isLevel) state.frameState.trigger.movedBlock(pushedFrom = null) else null

    private fun secretRoomExit(state: MapLocationState): List<FramePoint>? =
        when {
            (state.frameState.isLevel && toLevel == MapConstants.overworld) -> {
                d { " in level but shouldnt be "}
                state.hyrule.level1EntranceCell.exitsFor(Direction.Down)
            }
            (state.frameState.isLevel) -> null
            (state.frameState.enemiesRaw.count { it in EnemyGroup.flame} >= 2) -> {
                d { " in secret room cave=${state.frameState.isInCave}"}
                state.hyrule.shopMapCell.exitsFor(Direction.Down)
            }
            (state.frameState.isInCave) -> {
                d { " in cave, get out "}
                state.hyrule.shopMapCell.exitsFor(Direction.Down)
            }
            else -> null
        }
}

val CycleAction = OrderedActionSequence(
    listOf(
        GoIn(3, GamePad.A, reset = true),
        GoIn(3, GamePad.None, reset = true),
        GoIn(3, GamePad.A, reset = true),
        GoIn(3, GamePad.None, reset = true),
        GoIn(3, GamePad.A, reset = true),
        GoIn(3, GamePad.None, reset = true),
        GoIn(3, GamePad.A, reset = true),
        GoIn(3, GamePad.None, reset = true),
        GoIn(3, GamePad.A, reset = true),
        GoIn(3, GamePad.None, reset = true),
        GoIn(3, GamePad.A, reset = true),
        GoIn(3, GamePad.None, reset = true),
        GoIn(MapConstants.twoGrid, GamePad.MoveDown, reset = true, randomlyMoveHalf = true),
        GoIn(MapConstants.twoGrid, GamePad.MoveRight, reset = true, randomlyMoveHalf = true),
        GoIn(MapConstants.twoGrid, GamePad.MoveLeft, reset = true, randomlyMoveHalf = true),
        GoIn(MapConstants.twoGrid,GamePad.MoveUp, reset = true, randomlyMoveHalf = true)
    )
)

