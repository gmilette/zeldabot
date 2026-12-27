package bot.plan.action.routeto

import util.log.DecisionLog
import bot.plan.action.AlwaysAttackWhenCan
import bot.plan.action.RouteTo
import bot.plan.action.RouteTo.Param
import bot.plan.action.RouteTo.RouteParam
import bot.plan.action.boomerangActive
import bot.state.*
import bot.state.map.toGamePad
import util.ZRandom
import util.d


sealed class PointMoveAction {
    data class Block(val gamePad: GamePad): PointMoveAction()
    data object ContinueAttack: PointMoveAction()
    data object LongAttack: PointMoveAction()
    data object BoomerangAttack: PointMoveAction()
    data object Route: PointMoveAction()
    sealed class ForceAction(val gamePad: GamePad): PointMoveAction() {
        class ExitAction(gamePad: GamePad): ForceAction(gamePad)
        class LadderAction(gamePad: GamePad): ForceAction(gamePad)
        class RandomAction(gamePad: GamePad): ForceAction(gamePad)
        class FaceEnemyForAttack(gamePad: GamePad): ForceAction(gamePad)
    }
    object ShortAttack: PointMoveAction()
}

/**
 * execute routes one after another keeps state that is relevant
 * between routes to determine what next actions are, for example
 * the [boomerangCt]
 */
class RouteExecution(val params: Param = Param()) {
    companion object {
        /**
         * typical wait time between shooting the boomerang
         */
        private const val WAIT_BETWEEN_BOOMERANG = 15
        private const val ATTACK_COMMIT_FRAMES = 4
        private const val WAIT_BETWEEN_NOT_BOOMERANG = ATTACK_COMMIT_FRAMES + 2
    }

    private val attack = AlwaysAttackWhenCan()
    private val attackB = AlwaysAttackWhenCan(useB = true)
    var boomerangCt = 0
        private set

    private var attackCommitFrames = 0
    private var committedAttack: AlwaysAttackWhenCan = attack

    var theAttack: AlwaysAttackWhenCan = attack
        private set

    fun getDetermine(
        state: MapLocationState,
        param: RouteParam,
        attackableSpec: List<Agent> = emptyList(),
    ): RouteToDetermineAction {
        val prep = RoutePreparation(params)
        prep.prepare(state, param, attackableSpec, isAttacking = state.frameState.standsStillToSwing)
        return RouteToDetermineAction(prep)
    }

    fun route(
        state: MapLocationState,
        to: List<FramePoint>,
        param: RouteParam = RouteParam(),
        // pass in attack targets
        attackableSpec: List<Agent> = emptyList(),
        routeTo: RouteTo,
    ): GamePad {
        val preparation = RoutePreparation(params)
        preparation.prepare(state, param, attackableSpec)
        val determine = RouteToDetermineAction(preparation)

        theAttack = if (determine.preparation.useB) {
            attackB
        } else {
            attack
        }
        boomerangCt = (boomerangCt - 1).coerceAtLeast(0)
        attackCommitFrames = (attackCommitFrames - 1).coerceAtLeast(0)

        val action = determine.nextAction(
            state,
            to,
            state.frameState.enemies,
            param,
            boomerangCt,
             theAttack.isAttacking(state),
            attackCommitFrames = attackCommitFrames,
            stunCycle = state.frameState.stunCycle.stunCycle,
        )

        DecisionLog.note(DecisionLog.ACTION, action.javaClass.simpleName)
        d { " Route Action -> Type is $action" }

        return when (action) {
            is PointMoveAction.Block -> action.gamePad
            PointMoveAction.Route -> {
                attack.reset()
                attackB.reset()
                val nextPoint = routeTo.makeNewRoute(
                    param,
                    state,
                    to,
                    preparation.avoid,
                    preparation.avoidProjectiles,
                    FramePoint(),
                    attackableSpec
                )
                getActionFromRoute(nextPoint, state.link, state)
            }
            PointMoveAction.BoomerangAttack -> {
                boomerangCt = if (state.boomerangActive) {
                    // it's possible to get stuck doing the boomerang over and over never attacking
                    typically()
                } else {
                    WAIT_BETWEEN_NOT_BOOMERANG
                }
                attackCommitFrames = ATTACK_COMMIT_FRAMES
                committedAttack = attackB
                attackB.nextStep(state)
            }
            PointMoveAction.LongAttack -> {
                attackCommitFrames = ATTACK_COMMIT_FRAMES
                committedAttack = theAttack
                theAttack.nextStep(state)
            }
            PointMoveAction.ShortAttack -> {
                attackCommitFrames = ATTACK_COMMIT_FRAMES
                committedAttack = theAttack
                theAttack.nextStep(state)
            }
            PointMoveAction.ContinueAttack -> {
                val continuing = if (attackCommitFrames > 0) committedAttack else theAttack
                if (continuing.isAttacking(state)) {
                    attackCommitFrames = 0
                }
                continuing.nextStep(state)
            }
            is PointMoveAction.ForceAction -> action.gamePad
        }
    }

    fun getActionFromRoute(nextPoint: FramePoint, linkPt: FramePoint, state: MapLocationState): GamePad {
        return when {
            nextPoint.isZero && linkPt.x == 0 -> GamePad.MoveLeft
            nextPoint.isZero && linkPt.y == 0 -> GamePad.MoveUp
            // already in a good spot
            // this is the default action when link does not find a safe or unsafe route
            nextPoint.isZero -> theAttack.nextStep(state)
            else -> nextPoint.direction?.toGamePad() ?: linkPt.directionTo(nextPoint)
        }.also {
            //        writeFile(to, state, it)
            d { " link point $linkPt next point $nextPoint dir: $it ${if (nextPoint.direction != null) "HAS DIR ${nextPoint.direction}" else ""}" }
        }
    }

    private fun typically(typical: Int = WAIT_BETWEEN_BOOMERANG, everySoOften: Int = typical * 2): Int =
        if (ZRandom.nextInt(3) == 1) {
            // get unstuck by waiting much longer sometimes
            everySoOften
        } else {
            typical
        }
}