import bot.plan.action.*
import bot.state.*
import bot.state.map.Direction
import bot.state.map.grid
import bot.state.oam.EnemyObjectTypes
import bot.state.oam.grabbyHands
import bot.state.oam.grabbyHands2
import util.d
import kotlin.math.abs

class KillHandsInLevel7 : Action {
    private val exitAction: Action? = null
    private val walkBack = WalkBack(KillHandsLevel7Data.trail, KillHandsLevel7Data.level)

    private fun exit(state: MapLocationState) = exitAction ?: MoveTo(
        KillHandsLevel7Data.mapLoc,
        state.hyrule.getMapCell(KillHandsLevel7Data.leftMap),
        7
    )

    // dodging enemies or attacking on the way can pull link into the column of the hands
    private val walk = RouteTo.hardlyReplan(dodgeEnemies = false)
    private val swing = AlwaysAttack()
    private var lastHand: Agent? = null
    private var framesSinceHand = 0

    private var lastAction = ""
    private var lastTarget = FramePoint(0, 0)

    private val criteria = DeadForAWhile(limit = 50) {
//        lastAction != "SAFE" && it.clearedWithMinIgnoreLoot(0) // leave no enemies
        lastAction != "SAFE" && it.frameState.enemiesLeftCalculator.allDead(it.frameState.enemies, level = it.frameState.level)
    }

    // need to wait to make sure they are killed maybe
    override fun complete(state: MapLocationState): Boolean =
        state.frameState.isOverworld || (state.inHandsRoom && criteria(state))

    private val MapLocationState.inHandsRoom: Boolean
        get() = frameState.level == KillHandsLevel7Data.level && frameState.mapLoc == KillHandsLevel7Data.mapLoc

    // the sprite is missing for a few frames while the hand closes inside the wall
    private fun findHand(state: MapLocationState): Agent? {
        val hand = HandFight.closestHand(state.frameState.enemies, state.link)
        if (hand != null) {
            lastHand = hand
            framesSinceHand = 0
        } else if (++framesSinceHand > HandFight.rememberFrames || !HandFight.isInWall(lastHand)) {
            lastHand = null
        }
        return lastHand
    }

    private fun attract(state: MapLocationState): GamePad {
        val point = KillHandsLevel7Data.attractFrom
        lastTarget = point
        return when {
            abs(state.link.y - point.y) > 1 || state.link.x > HandFight.standLeft -> walkTo(state, point)
            state.link.x > point.x -> GamePad.MoveLeft
            else -> GamePad.None
        }
    }

    private fun staySafe(state: MapLocationState): GamePad {
        val stand = HandFight.standFor(state.link)
        lastTarget = stand
        return if (state.link.x >= HandFight.standLeft) GamePad.None else walkTo(state, stand)
    }

    private fun walkTo(state: MapLocationState, point: FramePoint): GamePad =
        walk.routeTo(
            state, listOf(HandFight.avoidDoorway(state.link, point)),
            RouteTo.RouteParam(allowBlock = false, allowAttack = false)
        )

    private fun attack(state: MapLocationState, hand: Agent): GamePad {
        val stand = HandFight.standFor(hand.point)
        lastTarget = stand
        return when (HandFight.nextMove(state.frameState.link, hand.point)) {
            HandFight.Move.GoToStand -> walkTo(state, stand)
            HandFight.Move.FaceWall -> GamePad.MoveLeft
            HandFight.Move.Swing -> swing.nextStep(state)
            HandFight.Move.Wait -> GamePad.None
        }
    }

    override fun target(): FramePoint {
        return lastTarget
    }

    override fun nextStep(state: MapLocationState): GamePad {
        val hand = findHand(state)
        d {"KillHandsInLevel7 hand $hand"}
        if (state.inHandsRoom) {
            state.expectRoom(KillHandsLevel7Data.mapLoc, KillHandsLevel7Data.level)
            criteria.nextStep(state)
        }

        state.frameState.logAliveEnemies()

        return when {
            !state.inHandsRoom -> walkBack.nextStep(state).also {
                d {" --> WRONG MAP LOC"}
                lastAction = "RETURN"
            }
            state.frameState.clockActivated -> exit(state).nextStep(state).also {
                d {" --> CLOCK ACTIVATED"}
                lastAction = "LEAVE"
            }
            !state.frameState.canUseSword -> staySafe(state).also {
                d {" --> SAFE"}
                lastAction = "SAFE"
            }
            hand != null -> attack(state, hand).also {
                d {" --> ATTACK"}
                lastAction = "ATTACK"
                criteria.seenEnemy()
            }
            else -> attract(state).also {
                d {" --> ATTRACT"}
                lastAction = "ATTRACT"
            }
        }
    }

    override val name: String
        get() = "killHandsInLevel7 $lastAction ${criteria.frameCount}"
}

class ActionCompleteIfHaveTriforce(action: Action, private val level: Int = 7) : WrappedAction(action) {
    override fun complete(state: MapLocationState): Boolean =
        state.frameState.inventory.hasTriforce(level) || super.complete(state)
}

object KillHandsLevel7Data {
    const val level = 7
    val mapLoc: MapLoc = 13
    val leftMap: MapLoc = mapLoc.left
    val attractFrom = FramePoint(2.grid, 4.grid)
    // a hand drops link at the entrance, the first room here
    val trail = RoomTrail(listOf(121, 105, 89, 73, 57, 56, 40, 24, 25, 26, 27, 28, leftMap, mapLoc))
}

/**
 * hands only come out of the left wall while link is at x = 2.grid, and only travel along that column,
 * so one grid to the right is out of their reach but still within reach of the sword
 */
object HandFight {
    enum class Move { GoToStand, FaceWall, Swing, Wait }

    private val standX = 3.grid
    private val standYs = 4.grid..6.grid
    private val standXs = standX - 4..standX + 2
    private const val standYTolerance = 3
    val standLeft = standXs.first
    private const val swordReachX = 30
    private const val swordReachY = 11
    private val doorwayY = 5.grid
    const val rememberFrames = 10

    fun isInWall(hand: Agent?): Boolean = hand != null && hand.point.x < 2.grid
    private val handTiles = setOf(grabbyHands, grabbyHands2)

    fun closestHand(enemies: List<Agent>, link: FramePoint): Agent? =
        enemies.filter { it.state != EnemyState.Dead && (it.type == EnemyObjectTypes.wallmaster || it.tile in handTiles) }
            .minByOrNull { it.point.distTo(link) }

    fun standFor(hand: FramePoint): FramePoint =
        FramePoint(standX, hand.y.coerceIn(standYs))

    /** walking along the wall past y = 5.grid takes link out through the bombed hole */
    fun avoidDoorway(link: FramePoint, goal: FramePoint): FramePoint {
        val byWall = link.x < standXs.first
        val goalByWall = goal.x < standXs.first
        val top = FramePoint(standX, standYs.first)
        val bottom = FramePoint(standX, standYs.last)
        val belowDoorway = link.y >= doorwayY
        return when {
            byWall && belowDoorway && (!goalByWall || goal.y < doorwayY) -> bottom
            byWall && !goalByWall -> top
            !byWall && goalByWall && abs(link.y - top.y) > standYTolerance -> top
            else -> goal
        }
    }

    fun nextMove(link: Agent, hand: FramePoint): Move {
        val stand = standFor(hand)
        val atStand = link.point.x in standXs && abs(link.point.y - stand.y) <= standYTolerance
        val inReach = link.point.x - hand.x <= swordReachX && abs(link.point.y - hand.y) <= swordReachY
        return when {
            !atStand && !(link.point.x in standXs && inReach) -> Move.GoToStand
            link.dir != Direction.Left -> Move.FaceWall
            inReach -> Move.Swing
            else -> Move.Wait
        }
    }
}
