package bot.plan.action

import bot.plan.runner.Experiment
import bot.plan.zstar.ZStar
import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapCell
import bot.state.map.MapConstants
import bot.state.map.grid
import bot.state.map.toGamePad
import bot.state.oam.*
import nintaco.api.ApiSource
import util.d
import util.i
import util.ZRandom
import bot.state.map.pointModifier
import kotlin.math.abs

interface Action {
    /**
     * where this action should take place
     */
    val actionLoc: MapLoc
        get() = -1

    val levelLoc: MapLoc
        get() = -1

    val escapeActionEnabled: Boolean
        get() = true
    val monitorEnabled: Boolean
        get() = true

    fun reset() {
        // empty
    }

    fun complete(state: MapLocationState): Boolean

    fun nextStep(state: MapLocationState): GamePad {
        return GamePad.MoveUp
    }

    fun target() = FramePoint(0, 0)

    fun targets() = listOf(target())

    fun path(): List<FramePoint> {
        d { " default no path" }
        return emptyList()
    }

    fun zstar(): ZStar? = null

    val name: String
        get() = this.javaClass.simpleName
}

abstract class WrappedAction(val wrapped: Action) : Action {
    override val actionLoc: MapLoc
        get() = wrapped.actionLoc

    override val levelLoc: MapLoc
        get() = wrapped.levelLoc

    override fun reset() {
        wrapped.reset()
    }

    override fun nextStep(state: MapLocationState): GamePad {
        return wrapped.nextStep(state)
    }

    override fun complete(state: MapLocationState): Boolean = wrapped.complete(state)

    override fun target() = wrapped.target()

    override fun targets() = wrapped.targets()

    override fun path(): List<FramePoint> = wrapped.path()

    override fun zstar(): ZStar? = wrapped.zstar()

    override val name: String
        get() = wrapped.name
}

interface MapAwareAction : Action {
    val from: MapLoc
    val to: MapLoc
}

class OrderActionBuilder() {
    fun build(block: OrderActionBuilder.() -> Unit) {

    }

    // plan builder?
//    fun untilMapChange() {
//
//    }
    fun untilMapChange(vararg actions: Action) {

    }
}

fun make() {
    OrderActionBuilder().build {
        untilMapChange(

        )
    }
}

/**
 * maintains a stack of actions, and moves to the next, once one is complete
 */
class OrderedActionSequence(
    private val actions: List<Action>,
    private val restartWhenDone: Boolean = true,
    private val shouldComplete: Boolean = false,
    private val tag: String = ""
) : Action {
    private var lastComplete = -1
    var stepName: String = ""

    override val actionLoc: MapLoc
        get() = moving?.actionLoc ?: -3

    override val levelLoc: MapLoc
        get() = moving?.levelLoc ?: -3

    private val moving: Action?
        get() = currentAction?.takeIf { it.actionLoc >= 0 } ?: actions.firstOrNull { it.actionLoc >= 0 }

    // keep popping the stack
//    private var stack = action
    private var stack = actions.toMutableList()

    var currentAction: Action? = null
    val lastNull: Boolean
        get() = currentAction == null

    val done: Boolean
        get() = hasBegun && stack.isEmpty()
    val tasksLeft: Int
        get() = stack.size

    private fun pop(): Action? = stack.removeFirstOrNull().also {
        currentAction = it
    }

    override fun reset() {
        restart()
    }

    fun restart(): Action? {
        return if (restartWhenDone) {
            stack = actions.toMutableList()
            for (action in actions) {
                d { " reset ${action.name}" }
                action.reset()
            }
            d { " restart ${stack.size}" }
            pop()
        } else {
            null
        }
    }

    // never complete
    override fun complete(state: MapLocationState): Boolean =
        shouldComplete && done && currentAction?.complete(state) == true

    private var target: FramePoint = actions.first().target()
    private var path: List<FramePoint> = emptyList()

    override fun target(): FramePoint {
        return currentAction?.target() ?: stack.firstOrNull()?.target() ?: target
    }

    override fun path(): List<FramePoint> {
        d { " current action ${currentAction?.name ?: ""}" }
        return currentAction?.path() ?: emptyList()
    }

    var hasBegun = false

    override fun nextStep(state: MapLocationState): GamePad {
        hasBegun = true
        d { "OrderedActionSequence begin ${currentAction?.name ?: "none"}" }
        val current = currentAction ?: pop() ?: restart() ?: return GamePad.randomDirection(state.link)
        // check all complete to prevent infinite loop
        if (current.complete(state)) { // causes bomb one to fail && !allComplete(state)
            d { " sequence complete ${stack.size}" }
//            for (action in stack) {
//                d { "is complete ${action.name} = ${action.complete(state)}" }
//            }
            pop()
            // recur
            return nextStep(state)
        }
        d { " DO --> ${current.name}" }
        stepName = current.name
        return current.nextStep(state)
    }

    private fun allComplete(state: MapLocationState): Boolean =
        actions.all { it.complete(state) }

    override val name: String
        get() = "oSeq: $tag doing ${currentAction?.name}"
}

/**
 * maintains a stack of actions, and moves to the next, once one is complete
 */
class OneTimeActionSequence(
    private val actions: List<Action>,
    private val tag: String = ""
) : Action {
    var stepName: String = ""

    private var stack = actions.toMutableList()

    var currentAction: Action? = null

    val done: Boolean
        get() = hasBegun && stack.isEmpty()

    private fun pop(): Action? = stack.removeFirstOrNull().also {
        currentAction = it
    }

    // never complete
    override fun complete(state: MapLocationState): Boolean = done && currentAction?.complete(state) == true

    private var target: FramePoint = actions.first().target()

    override fun target(): FramePoint {
        return currentAction?.target() ?: stack.firstOrNull()?.target() ?: target
    }

    override fun path(): List<FramePoint> {
        d { " current action ${currentAction?.name ?: ""}" }
        return currentAction?.path() ?: emptyList()
    }

    var hasBegun = false

    override fun nextStep(state: MapLocationState): GamePad {
        hasBegun = true
        d { "OneTimeActionSequence begin ${currentAction?.name ?: "none"}" }
        d { " current: ${currentAction?.name} complete = ${currentAction?.complete(state)}"}
        val current = currentAction ?: pop() ?: return GamePad.None
        // check all complete to prevent infinite loop
        if (current.complete(state)) { // causes bomb one to fail && !allComplete(state)
            d { " onetime sequence complete ${stack.size}" }
            pop()
            return nextStep(state)
        }
        d { " DO --> ${current.name}" }
        stepName = current.name
        return current.nextStep(state)
    }

    override val name: String
        get() = "oneSeq: $tag doing ${currentAction?.name}"
}

class CompleteIfGetItem(
    action: Action,
    val select: Inventory.() -> Int = { this.numKeys }
) : WrappedAction(action) {
    private var frameCt = 0
    private var startingQuantity = -1
    override fun complete(state: MapLocationState): Boolean {
        return (frameCt > 10 && (startingQuantity >= 0) && (quantity(state) > startingQuantity)) ||
                super.complete(state)
    }

    private fun quantity(state: MapLocationState) =
        state.frameState.inventory.select()

    override fun nextStep(state: MapLocationState): GamePad {
        d { " CompleteIfGetItem starting=$startingQuantity now: ${quantity(state)}" }
        if (startingQuantity < 0) {
            startingQuantity = quantity(state)
            d { " CompleteIfGetItem starting with $startingQuantity" }
        }
        frameCt++
        return super.nextStep(state)
    }

    override val name: String
        get() = "CompleteIfGetItem ${wrapped.name}"
}

class DecisionAction(
    private val action1: Action,
    private val action2: Action, // also use only action 2 for complete
    private val completeIf: (state: MapLocationState) -> Boolean = { false },
    private val chooseAction1: (state: MapLocationState) -> Boolean,
) : Action {
    override val escapeActionEnabled: Boolean
        get() = action1.escapeActionEnabled && action2.escapeActionEnabled

    override val actionLoc: MapLoc
        get() = if (action1 is MoveTo) action1.to else if (action2 is MoveTo) action2.to else -2

    override val levelLoc: MapLoc
        get() = if (action1 is MoveTo) action1.levelLoc else if (action2 is MoveTo) action2.levelLoc else -2

    override fun complete(state: MapLocationState): Boolean {
        val completeIf = completeIf(state)
        val complete1 = action1.complete(state)
        val complete2 = action2.complete(state)
        d { " decision complete act1: ${action1.complete(state)} act2: ${action2.complete(state)}"}
        return completeIf || (complete1 && complete2)
    }

    private var target: FramePoint = FramePoint(0, 0)
    private var path: List<FramePoint> = emptyList()

    override fun target(): FramePoint {
        return target
    }

    override fun path(): List<FramePoint> = path

    override fun zstar(): ZStar? = action1.zstar()

    override fun nextStep(state: MapLocationState): GamePad {
        val choose1 = chooseAction1(state)
        val action: Action = if (choose1) {
            action1
        } else {
            action2
        }
        d { "Decision Action -> ${action.name}" }
        val gamePad = action.nextStep(state)
        target = action.target()
        path = action.path()
        return gamePad
    }

    override val name: String
        get() = "${action1.name}${if (action1.name.isEmpty()) "" else " or "}${action2.name}"
}


class ActionSequence(
    private vararg val actions: Action
) : Action {
    var stepName: String = ""
    var currentAction: Action? = null

    // never complete
    override fun complete(state: MapLocationState): Boolean =
        false

    private var target: FramePoint = actions.first().target()
    private var path: List<FramePoint> = actions.first().path()

    override fun target(): FramePoint {
        return currentAction?.target() ?: FramePoint()
    }

    override fun path(): List<FramePoint> {
        d { " current action ${currentAction?.name ?: ""}" }
        return currentAction?.path() ?: emptyList()
    }

    override fun zstar(): ZStar? = currentAction?.zstar()

    override fun nextStep(state: MapLocationState): GamePad {
        d { " DO --> next step" }
        val action = actions.firstOrNull { !it.complete(state) }
        currentAction = action
        stepName = action?.name ?: "none"
        d { " DO --> $stepName" }
        return action?.nextStep(state) ?: GamePad.None // GamePad.randomDirection(state.link)
    }

    override val name: String
        get() = "Action Sequence ${actions.size} ${currentAction?.name ?: ""}"
}

class EndAction : Action {
    override fun complete(state: MapLocationState): Boolean =
        true

    override fun nextStep(state: MapLocationState): GamePad {
        d { " DONE! " }
        return GamePad.None
    }
}

class DoNothing : Action {
    override fun complete(state: MapLocationState): Boolean =
        false

    override fun nextStep(state: MapLocationState): GamePad {
        return GamePad.None
    }
}

class CompleteAction : Action {
    override fun complete(state: MapLocationState): Boolean =
        true

    override fun nextStep(state: MapLocationState): GamePad {
        return GamePad.None
    }
}


class Optional(val action: Action, private val must: Boolean = true) : Action {
    override fun reset() {
        action.reset()
    }

    override fun nextStep(state: MapLocationState): GamePad {
        return action.nextStep(state)
    }

    override fun path(): List<FramePoint> =
        action.path()

    override val name: String
        get() = "O(${action.name})"

    override fun target() = action.target()
    override fun complete(state: MapLocationState): Boolean =
        true
}

val moveToKillAllInCenterSpot = DecisionAction(
    InsideNavAbout(FramePoint(5.grid, 5.grid), 2),
    KillAllInCenter()
) { state ->
    state.numEnemies <= state.numEnemiesAliveInCenter()
}

fun lootAndKill(kill: Action) = DecisionAction(GetLoot(), kill) { state ->
    neededReachableLoot(state).isNotEmpty()
}

val lootOrKill = DecisionAction(Optional(GetLoot()), Optional(KillAll())) { state ->
    neededReachableLoot(state).isNotEmpty()
}

fun killUntilBombsLikely() = completeIfBombsLikely(KillAll())

/**
 * for decision actions where you do not want to continue selecting an action after
 * the map has changed, this caused some actions to carry on into the next mapLoc
 */
private fun inCorrectMap(state: MapLocationState, action: Action): Boolean =
    (state.frameState.mapLoc != action.actionLoc)

fun lootAndMove(moveTo: Action) =
    DecisionAction(Optional(GetLoot()), moveTo) { state ->
        shouldLootBeforeMove(
            arrived = !inCorrectMap(state, moveTo),
            inCave = state.frameState.isInCave,
        ) { neededReachableLoot(state) }.also {
            d { " do I need loot? $it loc=${state.frameState.mapLoc} moveLoc=${moveTo.actionLoc}" }
            for (agent in state.loot) {
                d { " all loot $agent" }
            }
            for (agent in state.neededLoot) {
                d { " needed loot $agent reach ${agent.reachableLoot(state)}" }
            }
        }
    }

// the price signs in a shop look like loot
internal fun shouldLootBeforeMove(arrived: Boolean, inCave: Boolean, reachableLoot: () -> List<Agent>): Boolean =
    !arrived && !inCave && reachableLoot().isNotEmpty()

fun escapeCaveAndLootAndMove(moveTo: Action) = DecisionAction(moveTo, lootAndMove(moveTo)) { state ->
    state.frameState.isInCave
}

// do this for all move tasks that are after kill tasks
// in case the kill all didnt work and there are enemies
// around, in that case go back to kill mode

fun killAndMove(moveTo: MoveTo) = DecisionAction(Optional(KillAll()), moveTo) { state ->
    inCorrectMap(state, moveTo) && state.hasEnemies
}

fun killAndLootAndMove(moveTo: MoveTo) = DecisionAction(Optional(KillAll()), lootAndMove(moveTo)) { state ->
    inCorrectMap(state, moveTo) && state.hasEnemies
}

fun killThenMove(moveTo: MoveTo) = CompleteIfMapChanges(
    OrderedActionSequence(
        listOf(
            KillAll(),
            killAndMove(moveTo)          // this allows link to go back to attacking if needed
        ), restartWhenDone = true
    )
)

fun killThenLootThenMove(moveTo: MoveTo) = CompleteIfMapChanges(
    OrderedActionSequence(
        listOf(
            KillAll(),
            Wait(50),
            GetLoot(),
            killAndLootAndMove(moveTo)          // this allows link to go back to attacking if needed
        ), restartWhenDone = true
    )
)

fun opportunityKillOrMove(next: MapCell, level: Int): Action =
    // if it is close kill all will go kill it
    DecisionAction(lootOrKill, MoveTo(0, next, level)) { state ->
        !state.cleared && state.hasEnemies && state.hasNearEnemy()
    }

val still = AlwaysDo(GamePad.None)

class AlwaysDo(private val dir: GamePad = GamePad.MoveUp) : Action {

    override fun complete(state: MapLocationState): Boolean = false

    override fun nextStep(state: MapLocationState): GamePad {
        return dir
    }

    override val name: String
        get() = "AlwaysDo $dir"
}

class WaitUntilCloudIsGone : Action {
    private var frames: Int = 0
    override val escapeActionEnabled: Boolean
        get() = false

    override fun complete(state: MapLocationState): Boolean {
        frames++
        return frames > 500 || (state.frameState.enemiesRaw.firstOrNull { it == bombSmoke } == null &&
                state.frameState.enemiesRaw.firstOrNull { it in EnemyGroup.shopOwners } != null)
    }

    override val name: String
        get() = "WaitUntilCloudIsGone $frames"
}

class WaitUntilFireIsGone : Action {
    private var frames: Int = 0

    override fun reset() {
        frames = 0
    }

    override val escapeActionEnabled: Boolean
        get() = false

    override fun complete(state: MapLocationState): Boolean {
        return frames > 500 || (state.frameState.enemiesRaw.none { it == fire })
    }

    override fun nextStep(state: MapLocationState): GamePad {
        frames++
        return GamePad.None
    }
}

// could try this
class WaitUntilFireAppearsThenIsGone : Action {
    private var sawFire = false

    override fun reset() {
        sawFire = false
    }

    override val escapeActionEnabled: Boolean
        get() = false

    override fun complete(state: MapLocationState): Boolean {
        return sawFire && !hasFire(state)
    }

    override fun nextStep(state: MapLocationState): GamePad {
        if (hasFire(state)) {
            d { "saw fire" }
            sawFire = true
        }
        return GamePad.None
    }

    private fun hasFire(state: MapLocationState) = state.frameState.enemiesRaw.any { it == fire }
}

class GoInConsume(private val moves: Int = 5, private val dir: GamePad = GamePad.MoveUp) :
    Action {
    private var movements = 0
    // add this so that it doesnt get stuck and moves on
    private var totalFrames = 0

    override val escapeActionEnabled: Boolean
        get() = false

    override val monitorEnabled: Boolean
        get() = false

    override fun complete(state: MapLocationState): Boolean =
        movements >= moves || totalFrames > 360

    override fun nextStep(state: MapLocationState): GamePad {
        totalFrames++
        if (state.previousLocation != state.link) {
            d { " --> Moved" }
            movements++
        } else {
            d { " --> Moved not effective " }
        }
        return dir
    }

    override fun target(): FramePoint {
        return FramePoint()
    }

    override val name: String
        get() = "Go In Consume $dir ($movements of $moves)"
}

class GoIn(
    private val moves: Int = 5,
    private val dir: GamePad = GamePad.MoveUp,
    private val reset: Boolean = false,
    private val setMonitorEnabled: Boolean = true,
    /**
     * dodge if necessary
     */
    private val defensive: Boolean = true,
    private val desiredDirection: Direction? = null,
    private val randomlyMoveHalf: Boolean = false,
    private val condition: (MapLocationState) -> Boolean = { true }
) :
    Action {
    private var movements = 0
    private var numInDesiredDirection = 0

    override fun reset() {
        movements = 0
        numInDesiredDirection = 0
    }

    override val monitorEnabled: Boolean
        get() = setMonitorEnabled

    override fun complete(state: MapLocationState): Boolean {
        val linkInDesiredDirection = state.frameState.link.dir == desiredDirection
        if (linkInDesiredDirection) {
            numInDesiredDirection++
        }
        val linkInDesiredDirectionEnoughTimes = numInDesiredDirection >= 2
        val complete = movements >= moves || linkInDesiredDirectionEnoughTimes
        if (complete && reset) {
//            d { " --> RESET $name $movements"}
            if (randomlyMoveHalf && ZRandom.nextInt(4) > 3) {
                d { " do less"}
                movements = moves / 2
            } else {
                movements = 0
            }
        }
        return complete
    }

    override fun nextStep(state: MapLocationState): GamePad {
//        d { " --> Move $name movements $movements"}
        movements++
        // if about to get hit, go it
        return when (
            val reflex = AttackActionBlockDecider.blockReflex(state, state.aliveEnemies)) {
            null -> if (condition(state)) dir else GamePad.None
            else -> reflex.also { d { "!! Reflex while go in !!" } }
        }
//        return if (condition(state)) dir else GamePad.None
    }

    override fun target(): FramePoint {
        return FramePoint()
    }

    override val name: String
        get() = "Go In $dir ($movements of $moves)"
}

class GoDirection(private val dir: GamePad, private val moves: Int = 10) : Action {
    private var movements = 0

    override fun complete(state: MapLocationState): Boolean =
        movements == moves

    override fun nextStep(state: MapLocationState): GamePad {
        d { " MOVE $movements" }
        movements++
        return dir
    }

    override fun target(): FramePoint {
        return FramePoint()
    }

    override val name: String
        get() = "Go Up $movements of $moves"
}

fun goInward() = GoToward(FramePoint.center, moves = MapConstants.fourGrid)

class GoToward(private val target: FramePoint, private val moves: Int = 10) : Action {
    private var movements = 0

    override fun complete(state: MapLocationState): Boolean =
        movements == moves

    override fun nextStep(state: MapLocationState): GamePad {
        val gamePad = state.link.directionTo(target)
        d { " MOVE $movements" }
        movements++
        return gamePad
    }

    override fun target(): FramePoint {
        return FramePoint()
    }

    override val name: String
        get() = "Go Toward $target $movements of $moves"
}

open class Bomb(
    private val target: FramePoint,
    private val faceFirst: Direction? = null,
    private val dungeonWall: Direction? = null
) : Action {
    private val routeTo = RouteTo()
    private val stretchedTarget: List<FramePoint> = target.toLineOf(3)
    private var triedToDeployBomb = false
    private var initialBombs = -1
    private var repeating = false

    override fun reset() {
        triedToDeployBomb = false
        initialBombs = -1
        repeating = false
    }

    override fun complete(state: MapLocationState): Boolean =
        (state.usedABomb && !missedWall(state)) || state.frameState.inventory.numBombs == 0 // no bombs, just complete this

    // only one quick repeat, so that he never throws all his bombs at a wall that does not open
    private fun missedWall(state: MapLocationState): Boolean =
        !repeating && dungeonWall != null && bombMissedWall(dungeonWall, state.frameState.linkProjectiles.bombs)

    val MapLocationState.usedABomb: Boolean
        get() = initialBombs > 0 && frameState.inventory.numBombs != initialBombs

    override fun nextStep(state: MapLocationState): GamePad {
        if (state.usedABomb && missedWall(state)) {
            reset()
            repeating = true
        }
        if (repeating && dungeonWall != null && !readyToRepeat(dungeonWall, state)) {
            return if (state.frameState.link.point.minDistToAny(stretchedTarget) < 10) dungeonWall.toGamePad() else routeTo.routeTo(state, stretchedTarget)
        }
        // nav to anywhere near the target
        return when {
            (dungeonWall != null && bombOpensWall(dungeonWall, state.frameState.link.point, state.frameState.link.dir)) ||
                (state.frameState.link.point.minDistToAny(stretchedTarget) < 10) -> {
                turnBeforeBomb(faceFirst, state.frameState.link.dir)?.let { return it }
                initialBombs = state.frameState.inventory.numBombs
                triedToDeployBomb = true
                // should be fine for now if all I have is bombs
                GamePad.B
            }
            // didn't use the bomb yet, keep waiting for it
            (triedToDeployBomb && !state.usedABomb) -> GamePad.B
            else -> {
                routeTo.routeTo(state, stretchedTarget)
//                routeTo.routeTo(state, stretchedTarget)
            }
        }
    }

    private fun readyToRepeat(wall: Direction, state: MapLocationState): Boolean =
        bombOpensWall(wall, state.frameState.link.point, state.frameState.link.dir) && !fuseBurning(state.frameState.linkProjectiles.bombs)

    override val name: String
        get() = "Bomb $target $triedToDeployBomb"
}

// the bomb lands one grid in front of link, so facing along the wall can put it out of reach of the secret
internal fun turnBeforeBomb(faceFirst: Direction?, facing: Direction): GamePad? =
    faceFirst?.takeIf { it != facing }?.toGamePad()

// the game asks for less than 24 pixels between the bomb and the doorway
private const val BOMB_REACH = 22

/** the fuse is longer than the walk to the wall, so link drops the bomb as soon as it lands close enough */
internal fun bombOpensWall(wall: Direction, link: FramePoint, facing: Direction): Boolean {
    return fromDoorway(wall, facing.pointModifier(MapConstants.oneGrid)(link)) <= BOMB_REACH
}

class Bomb2(private val target: FramePoint) : Bomb(target) {
    private var sawBombClose = false
    private val stretchedTarget: List<FramePoint> = target.toLineOf(3)
//        private val routeTo = RouteTo()
//        private val attack = AlwaysAttack(useB = true)
//        private var usedBombCt = 0

    override fun complete(state: MapLocationState): Boolean =
        sawBombClose //super.complete(state) &&

    override fun nextStep(state: MapLocationState): GamePad {
//            if (usedBombCt < 5 && state.frameState.link.point.minDistToAny(stretchedTarget) < 10) {
//                attack.nextStep(state)
//                usedBombCt++
//            }
        // once detected, no need to check more
        if (!sawBombClose) {
            val bomb = state.frameState.enemies.firstOrNull { it.tile == bomb && it.y > 0 }
            bomb?.let {
                sawBombClose = (it.point.distTo(target) < MapConstants.oneGridPoint5)
                d { " saw bomb! dist = ${it.point.distTo(target)} CLOSE!=$sawBombClose bomb = $it" }
            }
        }

        return super.nextStep(state)
    }

    override val name: String
        get() = "Bomb2 $target"
}

class ExitShop : Action {
    private val routeTo = RouteTo.hardlyReplan(dodgeEnemies = false)
    override fun complete(state: MapLocationState): Boolean =
        (state.hyrule.shopMapCell.exitsFor(Direction.Down)?.contains(state.frameState.link.point.down7) == true).also {
            if (it) {
                d { " EXIT DONE " }
            }
        }

    override fun target(): FramePoint {
        return super.target()
    }

    override fun nextStep(state: MapLocationState): GamePad {
        val current = state.hyrule.shopMapCell
        val dir = Direction.Down
        val link = state.frameState.link.point
        val exits = current.exitsFor(dir) ?: return NavUtil.randomDir(link)
        return routeTo.routeTo(
            state, exits, RouteTo.RouteParam(
                overrideMapCell = current
            )
        )
    }
}

// do both at the same time
class PickupDroppedDungeonItemAndKill : Action {
    private val routeTo = RouteTo()

    private var enemies = mutableListOf<Agent>()

    private var keysNeeded = -1

    private val killAll = KillAll()

    override val name: String
        get() = "pickup dropped item and kill"

    override fun path(): List<FramePoint> = routeTo.route?.path ?: emptyList()

    override fun target(): FramePoint {
        return killAll.target()
    }

    override fun complete(state: MapLocationState): Boolean =
        state.frameState.inventory.numKeys == keysNeeded

    // need to visit all the enemy locations until it is done
    override fun nextStep(state: MapLocationState): GamePad {
        d { " keys needed $keysNeeded keysHave = ${state.frameState.inventory.numKeys}" }
        if (keysNeeded == -1) {
            keysNeeded = state.frameState.inventory.numKeys + 1
        }

        return if (state.hasEnemies) {
            killAll.nextStep(state)
        } else {
            if (enemies.isEmpty()) {
                enemies = state.frameState.enemies.toMutableList()
            }

            enemies = enemies.filter { it.topCenter.distTo(state.frameState.link.topCenter) > 8 }.toMutableList()

            d { " remaining enemies: ${enemies.size} ${state.frameState.inventory.numKeys} need ${keysNeeded}" }
            for (enemy in enemies) {
                d { " remaining enemy $enemy" }
            }

            routeTo.routeTo(state, enemies.map { it.topCenter })
        }
    }
}

val MapLocationState.neededLoot: List<Agent>
    get() = frameState.enemies.filter { it.isLoot }.filter { LootKnowledge.needed(this, it) }

fun neededReachableLoot(state: MapLocationState): List<Agent> {
    return state.neededLoot.filterNot { LootReach.belongsToEnemy(it) }.filter {
        // always get the fairy, it will move into accessible area
        // there isn't a case where the key can appear unreachable
        // sometimes in level 1 in appears over water, but link can always retrieve it
        it.tile == key || it.tile == fairy ||
                (halfInsidePassable(state, it.point, it.tile in LootKnowledge.halfSize) && LootReach.canTake(state, it))
    }
}

fun Agent.reachableLoot(state: MapLocationState): Boolean = tile == fairy || halfInsidePassable(state, point, tile in LootKnowledge.halfSize)

// some items are half sized, like hearts
// should take into account half passable
private fun halfInsidePassable(state: MapLocationState, pt: FramePoint, small: Boolean): Boolean {
    return with(state.currentMapCell) {
        if (passable.empty) return false
        val midPassable = passable.get(pt.downHalf) && passable.get(pt.downHalf.justRightHalf)
        val topPassable = passable.get(pt) && passable.get(pt.justRightHalf)
//        d { " mid pass: $pt mid=$midPassable top=$topPassable small=${small}"}
        if (small) {
            // whole thing needs to be showing
            topPassable && midPassable
        } else {
            // have of it needs to be showing
            val bottomPassable = passable.get(pt.downOneGrid) && passable.get(pt.downOneGrid.justRightHalf)
//            d { "         bottom=$bottomPassable"}
            (topPassable && midPassable && bottomPassable) || bottomPassable && midPassable
        }
    }
}


object LootKnowledge {
    val heartSet = setOf(heart, fairy, fairy2)

    val keepSet = setOf(bomb, bigCoin, clockTile) + heartSet //bigCoin,

    val halfSize = setOf(heart, bomb)

    fun keep(tile: Int): Boolean =
        tile in keepSet

    fun needed(state: MapLocationState, agent: Agent, takeOther: Boolean = true): Boolean =
        when (agent.tile) {
            bomb -> (state.frameState.inventory.numBombs < 8)
            bigCoin -> (state.frameState.inventory.numRupees < 254)
            key -> true // always need it
            fairy,
            fairy2,
//            heart -> !state.frameState.inventory.heartCalc.noDamage()
            heart -> {
                val full = state.frameState.inventory.heartCalc.full(state)
                if (full) {
                    d { " ignore heart because full " }
                }
                !full
            }
            else -> takeOther
        }

    /**
     * if its not something I need take it, otherwise not worth getting
     * won't get things like keys, but that we dont want here
     * we just want to know what to boomerang
     */
    fun neededValuable(state: MapLocationState, agent: Agent) =
        needed(state, agent, false)
}

class GetLoot(
    /**
     * make various adjustments to get the loot after gannon is dead
     */
    private val getGannonLoot: Boolean = false,
    private val onlyIfYouNeedIt: Boolean = false
) : Action {
    // gannon triforce pieces are sometimes projectiles
    // yea but then we are going to route link into the projectiles
    // so now I parameterize this so that it only ignores projectiles when in gannon
    private val routeTo =
        RouteTo(params = RouteTo.Param(whatToAvoid = RouteTo.Param.makeIgnoreProjectiles(getGannonLoot)))

    override fun complete(state: MapLocationState): Boolean =
        neededReachableLoot(state).isEmpty()
//        if (getGannonLoot) hasTriforce(state).isEmpty() else neededReachableLoot(state).isEmpty()

    private fun hasTriforce(state: MapLocationState): List<Agent> =
        state.frameState.enemies.filter { it.tile == triforceTileLeft }

    // it cant be too close to the not passable spot
    // maybe just make sure all of it is passable

    private var target: FramePoint = FramePoint(0, 0)

    override fun path(): List<FramePoint> = routeTo.route?.path ?: emptyList()


    override fun nextStep(state: MapLocationState): GamePad {
        d { " GET LOOT" }
        val lootList = if (getGannonLoot) hasTriforce(state) else neededReachableLoot(state).ifEmpty { state.neededLoot }

        val loot = lootList.sortedBy {
            it.point.distTo(state.link)
        }

        if (loot.isEmpty()) {
            d { " no loot " }
            for (enemy in state.frameState.enemies) {
                d { " enemy ${enemy}" }
            }
            return NavUtil.randomDir(state.link)
        }

        loot.forEach {
            d { "loot to get: loot $it dist ${it.point.distTo(state.frameState.link.point)}" }
        }

        target = loot.first().point

        // the target cannot actually be beyond the bottom two
        // lines that would be obsurd
        // need this only for gannon I think
        if (getGannonLoot && target.y > 8.grid) {
            target = FramePoint(target.x, 8.grid)
        }

        // untested, try to make it easier to navigate to the loot
        // this is the wrong way to target an item, let's try the new way
//        val targets = target.about()
        val targets = target.lootTargets.filter {
            halfInsidePassable(state, it, false)
        }

        // map nearest can cause zelda to get stuck sometimes
        d { " get loot for $target from targets $targets" }
        return routeTo.routeTo(
            state, targets,
            RouteTo.RouteParam(),
        )
    }

    override fun target() = target

    override val name: String
        get() = "Get loot"
}

class Wait(val howLong: Int) : Action {
    private var frames = 0
    override fun complete(state: MapLocationState): Boolean =
        frames > howLong

    override fun nextStep(state: MapLocationState): GamePad {
        frames++
        d { " waiting... $frames until $howLong" }
        return GamePad.None
    }

    override val name: String
        get() = "Wait for $frames of $howLong"
}

class WaitUntil(private val tag: String, private val condition: (MapLocationState) -> Boolean) : Action {
    override fun complete(state: MapLocationState): Boolean =
        condition(state)

    override fun nextStep(state: MapLocationState): GamePad {
        d { " waiting until $tag" }
        return GamePad.None
    }

    override val name: String
        get() = "Wait until $tag"
}

/**
 * just use to mark where the plan should start
 */
class StartHereAction(private val saveSlot: Int? = null) : Action {
    companion object {
        val name = "StartHereAction"
    }

    fun restoreSaveSlot() {
        saveSlot?.let {
            i { " load save slot $saveSlot" }
            ApiSource.getAPI().quickLoadState(saveSlot)
        }
    }

    override fun complete(state: MapLocationState): Boolean {
        return true
    }
}

/**
 * just use to mark where the plan should start
 */
class StartHereByLocationAction(
    val mapCoordinates: MapCoordinates,
    val experiment: Experiment = Experiment()) : Action {
    companion object {
        val name = "StartHereByLocationAction"
    }

    override fun complete(state: MapLocationState): Boolean {
        return true
    }
}
