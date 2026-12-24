package bot.plan.action

import util.log.DecisionLog
import bot.state.*
import bot.state.map.*
import bot.state.oam.ProjectileDirectionLookup
import util.log.BlockLog
import util.Geom
import util.d
import kotlin.math.abs

object AttackActionBlockDecider {
    private val DEBUG = false
    private const val DODGE_MARGIN_FRAMES = 4
    private const val DEFAULT_ENEMY_PX_PER_FRAME = 0.5
    private const val CONTACT_RANGE = 9
    private const val REFLEX_HORIZON_FRAMES = 10
    private const val DIAGONAL = 0.7071

    /**
     * return null if no action should be taken
     */
    fun blockReflex(state: MapLocationState, enemies: List<Agent>): GamePad? {
        if (state.frameState.isLevel && state.link.safeInLevelDoorway()) return null

        val hasMagicShield = state.frameState.inventory.inventoryItems.hasMagicShield
        val blockableProjectiles = state.projectiles.filter { blockable(hasMagicShield, it) }
        val framesUntilHit = framesUntilEnemyContact(
            threatsTo(state.link, enemies),
            state.frameState.linkRect,
            state.frameState.stunCycle.stunCycle
        )
        for (projectile in blockableProjectiles) {
            val reflexAction = checkByMovement(state.frameState.link, projectile, framesUntilHit)
            if (reflexAction != null) {
                BlockLog.noteTrigger(projectile.slot, ProjectileDirectionLookup.hasKnownDirection(projectile.tileAttrib))
                return reflexAction
            }
        }
        return null
    }

    internal fun threatsTo(link: FramePoint, enemies: List<Agent>): List<Agent> =
        enemies.filter { !it.movingAwayFrom(link) }

    private fun Agent.movingAwayFrom(link: FramePoint): Boolean {
        val slope = moving.slope
        val behindX = slope.x != 0 && (link.x - point.x) * slope.x <= -CONTACT_RANGE
        val behindY = slope.y != 0 && (link.y - point.y) * slope.y <= -CONTACT_RANGE
        return behindX || behindY
    }

    internal fun framesUntilEnemyContact(enemies: List<Agent>, linkRect: Geom.Rectangle, cycle: StunCycle): Int =
        enemies.minOfOrNull { enemy ->
            val speed = MovementPrediction.SwingMotionTable.PrecomputedSwingMotions.byType[enemy.type]?.pxPerFrame ?: DEFAULT_ENEMY_PX_PER_FRAME
            val stunFrames = with(MovementPrediction) { enemy.stunFramesRemaining(cycle) }
            stunFrames + (linkRect.gapTo(enemy.rect) / speed).toInt()
        } ?: Int.MAX_VALUE

    private fun checkByMovement(link: Agent, projectile: Agent, framesUntilHitByEnemy: Int): GamePad? {
        val linkRect = link.rect
        val framesUntilProjectileImpactsLink = framesUntilProjectileContact(projectile, linkRect) ?: return null

        // it's going to hit us!
        // but maybe so is an enemy
        DecisionLog.note(DecisionLog.REFLEX_SLOT, projectile.slot)
        DecisionLog.note(DecisionLog.REFLEX_T, framesUntilProjectileImpactsLink)
        DecisionLog.note(DecisionLog.REFLEX_E, framesUntilHitByEnemy)
        if (framesUntilHitByEnemy <= framesUntilProjectileImpactsLink + DODGE_MARGIN_FRAMES) {
            DecisionLog.note(DecisionLog.REFLEX_SKIPPED, true)
            d(DEBUG) { "Block reflex M: about to get hit by an enemy"}
            return null
        }
        d(DEBUG) { "Block reflex M: about to get hit by ${projectile.point} moving ${projectile.dir}"}
        val facingProjectileDirection = faceFor(projectile.moving, projectile.point, link.point)
        return if (link.dir == facingProjectileDirection) {
            d(DEBUG) { "Block reflex M: wait and block"}
            GamePad.None
        } else {
            d(DEBUG) { "Block reflex M: face $facingProjectileDirection"}
            facingProjectileDirection.toGamePad()
        }
    }

    private fun blockable(magicShield: Boolean, projectile: Agent) =
        when (projectile.blockable) {
            Blockable.No -> false
            Blockable.WithSmallShield -> true
            Blockable.WithMagicShield -> magicShield
        }

    fun safeToAttack(link: FramePoint, enemy: List<Agent>): Boolean =
        enemy.all { safeToAttack(link, it) }

    private fun safeToAttack(link: FramePoint, agent: Agent): Boolean {
        if (agent.dir == Direction.None) return true
        if (MovementPrediction.harmlessFor(agent, MovementPrediction.FRAMES_FULL_SWING)) return true

        // Idea:
        // if link is about to attack this enemy then it's fine if it is close!
        // don't worry about enemies that you are attacking, if that one is
        // getting close then just attack it to kill it. we are worried
        // about projectiles or enemies that link does not want to attack
        // what about pancake
        val modifier = if (agent.state == EnemyState.Projectile) {
            // fireball speed: 25
            agent.dir.pointModifier(MapConstants.oneGridPoint5)
            // arrow slightly more 28
            // boomerang 35 (2.5 grid = 40)
            // might need to check multiple intersections
        } else {
            // darknut speed and most other enemies
            agent.dir.pointModifier(MapConstants.halfGrid)
        }
        val projectileTarget = modifier(agent.point).toRect()

        return !projectileTarget.intersect(link.toRect())
    }

    private fun framesUntilProjectileContact(projectile: Agent, linkRect: Geom.Rectangle): Int? {
        if (projectile.moving == MovingDirection.UnknownOrStationary) return null
        val speed = MovementPrediction.SwingMotionTable.PrecomputedSwingMotions.byType[projectile.type]?.pxPerFrame ?: return null
        val (sx, sy) = when (val m = projectile.moving) {
            is MovingDirection.Diagonal -> m.slope.x * DIAGONAL to m.slope.y * DIAGONAL
            else -> m.slope.x.toDouble() to m.slope.y.toDouble()
        }
        for (frame in 0..REFLEX_HORIZON_FRAMES) {
            val p = FramePoint(
                projectile.point.x + (sx * speed * frame).toInt(),
                projectile.point.y + (sy * speed * frame).toInt()
            )
            if (p.toRect().intersect(linkRect)) return frame
        }
        return null
    }

    private fun faceFor(moving: MovingDirection, projectile: FramePoint, link: FramePoint): Direction =
        when (moving) {
            is MovingDirection.Diagonal -> {
                val dx = projectile.x - link.x
                val dy = projectile.y - link.y
                if (abs(dx) >= abs(dy)) (if (moving.slope.x > 0) Direction.Left else Direction.Right)
                else (if (moving.slope.y > 0) Direction.Up else Direction.Down)
            }
            else -> moving.toDirection().opposite()
        }
}
