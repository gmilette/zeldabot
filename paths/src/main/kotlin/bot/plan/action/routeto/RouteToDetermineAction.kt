package bot.plan.action.routeto

import bot.plan.action.*
import bot.plan.action.RouteTo.WhatToAvoid
import bot.plan.zstar.isSafe
import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapConstants
import bot.state.map.pointModifier
import bot.state.map.toGamePad
import util.*
import util.log.BlockLog
import util.log.DecisionLog
import util.log.RouteTimings

class RouteToDetermineAction(val preparation: RoutePreparation) {
    private val ladderDecider = LadderActionDecider()
    private val DEBUG = false

    fun nextAttackAction(
        state: MapLocationState,
        to: List<FramePoint>,
        enemies: List<Agent> = emptyList(), // should probably come from preparation so it can be filtered
        param: RouteTo.RouteParam = RouteTo.RouteParam(),
        boomerangCt: Int,
        isAttacking: Boolean,
        faceEnemy: Boolean, // note only for nextAttackAction right now, I dont know how to compute it
        framesProgressed: Int, // how far in the future
        linkDir: Direction = state.frameState.link.dir,
        link: FramePoint = state.link
    ): PointMoveAction {
        val clockActive = state.frameState.clockActivated
        val attackPossible = preparation.attackPossible
        val considerAttacks = RouteTo.allowAttack && attackPossible
        d(DEBUG) { " Determine route action consider=$considerAttacks "}

        if (!considerAttacks) {
            d(DEBUG) { " Route Action -> Route (consider)" }
            return PointMoveAction.Route
        }

        if (isAttacking) {
            return PointMoveAction.ContinueAttack
        }

        val safeToAttack = clockActive || AttackActionBlockDecider.safeToAttack(link, MovementPrediction.progress(enemies, framesProgressed))
        if (!safeToAttack) {
            d(DEBUG) { " Unsafe to attack! (decision) "}
        }
        val canAttack = preparation.canAttack && safeToAttack
        val enemiesProgressed = MovementPrediction.progress(preparation.boomerangableBlockers, framesProgressed, clockActive)
        val shouldLongBoomerang by lazy { preparation.canLongAttack && param.allowRangedAttack && boomerangCt <= 0 && AttackLongActionDecider.shouldBoomerang(state,
            MovementPrediction.progress(preparation.boomerangableAgents, framesProgressed, clockActive), enemiesProgressed, link, linkDir) }
        val attackableAgents by lazy {
            MovementPrediction.progress(preparation.attackable(linkDir), framesProgressed, clockActive)
                .filter { clockActive || !WizzrobeAim.hits(it, link) }
        }
        val shouldLongAttack by lazy { canAttack && param.allowRangedAttack && AttackLongActionDecider.shouldShootSword(state, attackableAgents, link, linkDir) }
        val inRangeOf by lazy {
            AttackActionDecider.inRangeOf(linkDir, link, enemies = attackableAgents, param.useB, faceEnemy = faceEnemy,
                stunCycle = StunCycleDetector.UNKNOWN.copy(clockActive = clockActive))
        }
        val shouldShortAttack by lazy { canAttack && inRangeOf.isAttack }
        val facePoint by lazy { inRangeOf.toDirection().pointModifier(2)(link) }
        val faceStepSafe by lazy {
            AttackActionBlockDecider.safeToAttack(facePoint, enemies) &&
                    state.currentMapCell.zstar.costsF.isSafe(facePoint)
        }
        val shouldFace by lazy { canAttack && inRangeOf.isDirection && faceStepSafe }

        if (RouteTimings.enabled && !safeToAttack && preparation.canAttack && inRangeOf.isAttack) {
            RouteTimings.count(RouteTimings.SAFE_TO_ATTACK_BLOCKED)
        }

        return when {
            shouldLongAttack -> {
                d(DEBUG) { " Route Action -> Long" }
                PointMoveAction.LongAttack
            }
            shouldShortAttack -> {
                d(DEBUG) { " Route Action -> Short" }
                PointMoveAction.ShortAttack
            }
            shouldLongBoomerang -> {
                d(DEBUG) { " Route Action -> Boomerang" }
                PointMoveAction.BoomerangAttack
            }
            shouldFace -> {
                d(DEBUG) { " Route Action -> Face $inRangeOf" }
                PointMoveAction.ForceAction.FaceEnemyForAttack(inRangeOf)
            }
            else -> {
                d(DEBUG) { " Route Action -> Route" }
                PointMoveAction.Route
            }
        }
    }

    fun nextAction(
        state: MapLocationState,
        to: List<FramePoint>,
        enemies: List<Agent>,
        param: RouteTo.RouteParam = RouteTo.RouteParam(),
        boomerangCt: Int,
        isAttacking: Boolean,
        isStuckInLikeLike: Boolean = state.frameState.likelike.holding,
        stunCycle: StunCycle = StunCycleDetector.UNKNOWN,
        attackCommitFrames: Int,
        linkDir: Direction = state.frameState.link.dir,
        link: FramePoint = state.link
    ): PointMoveAction {
//        if (to.isEmpty()) {
//            w { " no where to go " }
//            return PointMoveAction.ForceAction.RandomAction(NavUtil.randomDir(state.link))
//        }

        val attackableAgents by lazy {
            preparation.attackable(linkDir).filter { state.frameState.clockActivated || !WizzrobeAim.hits(it, link) }
        }
        val blockReflex: GamePad? = if (param.allowBlock && preparation.params.whatToAvoid != WhatToAvoid.JustEnemies) {
            AttackActionBlockDecider.blockReflex(state, enemies.filter { it.state == EnemyState.Alive })
        } else {
            null
        }
        BlockLog.noteReflex(param.allowBlock, preparation.params.whatToAvoid.name, blockReflex)
        DecisionLog.note(DecisionLog.REFLEX, blockReflex)
        // the clock stops all enemies, and the game then tests no contact with them
        val safeToAttack = state.frameState.clockActivated || AttackActionBlockDecider.safeToAttack(link, enemies)

        // check if link intersects any enemies or dangerzones..?
        val isSafe = state.currentMapCell.zstar.neighborFinder
        val canAttack = preparation.canAttack && safeToAttack
        DecisionLog.note(DecisionLog.CAN_ATTACK, canAttack)
        DecisionLog.note(DecisionLog.SAFE_TO_ATTACK, safeToAttack)
        val shouldLongBoomerang by lazy { preparation.canLongAttack && param.allowRangedAttack && boomerangCt <= 0 && AttackLongActionDecider.shouldBoomerang(state, preparation.boomerangableAgents, preparation.boomerangableBlockers, link, linkDir, logDecision = true) }
        val shouldLongAttack by lazy { canAttack && param.allowRangedAttack && AttackLongActionDecider.shouldShootSword(state, attackableAgents, link, linkDir) }
        val inRangeOf by lazy { AttackActionDecider.inRangeOf(linkDir, link, attackableAgents, param.useB, faceEnemy = true, stunCycle = stunCycle, fromPlan = true) }
        val shouldShortAttack by lazy { canAttack && inRangeOf.isAttack }
        val facePoint by lazy { inRangeOf.toDirection().pointModifier(2)(link) }
        val faceStepSafe by lazy {
            AttackActionBlockDecider.safeToAttack(facePoint, enemies) &&
                    state.currentMapCell.zstar.costsF.isSafe(facePoint)
        }
        val shouldFace by lazy { canAttack && inRangeOf.isDirection && faceStepSafe }

        val ladderAction by lazy { ladderDecider.doLadderAction(state) }
        val exitOffScreenAction by lazy { exitOfScreen(state.frameState.link.point, to) }

        val attackPossible = preparation.attackPossible
//        val canAttack = param.allowAttack && !state.frameState.linkDoingAnAttack() && (param.useB || state.frameState.canUseSword)

        val considerAttacks = RouteTo.allowAttack && attackPossible
        d(DEBUG) { " Determine route action attacking=$isAttacking consider=$considerAttacks "}

        val commitAttack = attackCommitFrames > 0 && !isAttacking

        return when {
            isStuckInLikeLike -> {
                d(DEBUG) { " Route Action -> Attack Likelike" }
                PointMoveAction.ShortAttack
            }
            // don't get stuck attacking emptu space when the clock is activated
            (state.frameState.clockActivated && ZRandom.nextInt(10) == 1) -> {
                d(DEBUG) { " Route Action -> Force Route Clock" }
                PointMoveAction.Route
            }
            blockReflex != null -> {
                d(DEBUG) { " Route Action -> Block Reflex! $blockReflex" }
                PointMoveAction.Block(blockReflex)
            }
            commitAttack -> {
                d(DEBUG) { " Route Action -> Commit to attack" }
                DecisionLog.note(DecisionLog.ATTACK_COMMITTED, true)
                PointMoveAction.ContinueAttack
            }
            // this makes it so that link will keep trying to attack, instead of turning around during it
            isAttacking && !(state.frameState.canWalkAfterSwing && inRangeOf == GamePad.None) -> {
                d(DEBUG) { " Route Action -> Keep Attacking" }
                PointMoveAction.ContinueAttack
            }
            // idea: if sword is flying, do not route in to short attack
            // instead evade until the sword is not flying
            // then after that do normal routing
            considerAttacks && shouldLongAttack -> {
                d(DEBUG) { " Route Action -> LongAttack" }
                PointMoveAction.LongAttack
            }
            // prefer short attack over boomeranging
            considerAttacks && shouldShortAttack -> {
                d(DEBUG) { " Route Action -> Attack" }
                PointMoveAction.ShortAttack
            }
            considerAttacks && shouldLongBoomerang -> {
                d(DEBUG) { " Route Action -> LongAttack Boomerang" }
                PointMoveAction.BoomerangAttack
            }
            considerAttacks && shouldFace -> {
                d(DEBUG) { " Route Action -> Face $inRangeOf" }
                PointMoveAction.ForceAction.FaceEnemyForAttack(inRangeOf)
            }
            // put this lower in the list so that link might
            // attack even if on ladder
            ladderAction != Direction.None -> {
                PointMoveAction.ForceAction.LadderAction(ladderAction.toGamePad())
            }
            exitOffScreenAction != GamePad.None -> {
                d(DEBUG) { " Route Action -> Exit" }
                PointMoveAction.ForceAction.ExitAction(exitOffScreenAction)
            }
            else -> {
                d(DEBUG) { " Route Action -> Route" }
                PointMoveAction.Route
            }
        }
    }

    private fun exitOfScreen(linkPt: FramePoint, to: List<FramePoint>): GamePad {
        if (to.isEmpty()) return GamePad.None
        // why this? let's go without it and see if it's ok
        // it gets stuck almost about to exit some levels
        // i'm not sure if this fixes it
        val closest = to.minBy { it.distTo(linkPt) }
        return if (linkPt.distTo(closest) <= 1) {
            d(DEBUG) { " CLOSE!! $closest" }
            if (closest.y <= 1) {
                d(DEBUG) { " CLOSE!! up" }
                GamePad.MoveUp
            } else if (closest.x <= 1) {
                d(DEBUG) { " CLOSE!! left" }
                GamePad.MoveLeft
            } else if (closest.x >= MapConstants.MAX_X - 2) {
                d(DEBUG) { " CLOSE!! right" }
                GamePad.MoveRight
            } else if (closest.y >= MapConstants.MAX_Y - 2) {
                d(DEBUG) { " CLOSE!! down" }
                GamePad.MoveDown
            } else {
                GamePad.None
            }
        } else {
            GamePad.None
        }
    }
}