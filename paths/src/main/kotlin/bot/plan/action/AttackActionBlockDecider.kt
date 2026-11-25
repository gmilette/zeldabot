package bot.plan.action

import bot.state.*
import bot.state.map.*
import bot.state.oam.ProjectileDirectionLookup
import util.d

object AttackActionBlockDecider {
    private val DEBUG = false
    /**
     * return null if no action should be taken
     */
    fun blockReflex(state: MapLocationState): GamePad? {
        val hasMagicShield = state.frameState.inventory.inventoryItems.hasMagicShield
        val blockableProjectiles = state.projectiles.filter { blockable(hasMagicShield, it) }
        for (projectile in blockableProjectiles) {
            val reflexAction = if (ProjectileDirectionLookup.hasKnownDirection(projectile.tileAttrib)) {
                check(state.frameState.link, projectile)
            } else {
                // we don't know which direction this is traveling, check all the directions it could be
                d(DEBUG) { " check all dir ${state.frameState.link.point.distTo(projectile.point)}"}
                checkAllDirections(state.frameState.link, projectile)
            }
            if (reflexAction != null) {
                return reflexAction
            }
        }
        return null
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

    private fun check(link: Agent, projectile: Agent): GamePad? {
        if (projectile.dir == Direction.None) return null

        val modifier = projectile.dir.pointModifier(MapConstants.halfGrid)
        val projectileTarget = modifier(projectile.point).toRect()
        val facingProjectileDirection = projectile.dir.opposite()

        if (!projectileTarget.intersect(link.point.toRect())) {
            return null
        }

        // it's going to hit us!
        d(DEBUG) { "Block reflex: about to get hit by ${projectile.point} moving ${projectile.dir}"}
        return if (link.dir == facingProjectileDirection) {
            d(DEBUG) { "Block reflex: wait and block"}
            GamePad.None
        } else {
            d(DEBUG) { "Block reflex: face $facingProjectileDirection"}
            facingProjectileDirection.toGamePad()
        }
    }

    private fun checkAllDirections(link: Agent, projectile: Agent): GamePad? {
        val allDirs = Direction.all

        for (dir in allDirs) {
            val modifier = dir.pointModifier(MapConstants.halfGrid)
            val projectileTarget = modifier(projectile.point).toRect()
            val facingProjectileDirection = dir.opposite()

            // todo
            // if it is inside two more directions pick the closest one
            if (projectileTarget.intersect(link.point.toRect())) {
                // it's going to hit us!
                d(DEBUG) { "Block reflex: about to get hit by ${projectile.point}" }
                return if (link.dir == facingProjectileDirection) {
                    d(DEBUG) { "Block reflex: wait and block" }
                    GamePad.None
                } else {
                    d(DEBUG) { "Block reflex: face $facingProjectileDirection" }
                    facingProjectileDirection.toGamePad()
                }
            } else {
                d(DEBUG) { "Block reflex: not in direction $dir"}
            }
        }

        return null
    }

}
