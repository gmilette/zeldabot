package bot.plan.action.routeto

import bot.plan.action.aliveEnemies
import bot.plan.action.projectiles
import bot.state.*
import bot.state.map.MapConstants
import bot.state.map.MovingDirection
import bot.state.map.horizontal
import bot.state.map.pointModifier
import bot.state.oam.swordDir
import util.d

object RouteToGetInFrontOf {
    fun getInFrontOfGridsForProjectiles(state: MapLocationState): List<FramePoint> =
        getInFrontOfGridsForProjectilesPoints(state.projectiles)

    fun getInFrontOfGridsForProjectilesPoints(projectiles: List<Agent>): List<FramePoint> {
        // 2 grids is the longest
        d { "num projectiles points: ${projectiles.size}" }
//        projectiles.forEach {
//            d { "grid for $it --> ${it.moving}" }
//        }
        return projectiles.flatMap { agent ->
            when (agent.moving) {
                MovingDirection.Left -> listOf(
                    agent.point.leftTwoGrid.right2,
                    agent.point.leftTwoGrid.right2.upOneGrid
                )

                MovingDirection.Right -> listOf(agent.point.rightOneGrid.left2)
                MovingDirection.Down -> listOf(agent.point.downOneGrid.up2)
                MovingDirection.Up -> listOf(agent.point.upTwoGrid.down2)
                is MovingDirection.Diagonal -> listOf(agent.point.relativeTo(agent.moving.slope, MapConstants.oneGrid))
                else -> emptyList()
            }.also {
                if (it.isNotEmpty()) {
                    d { "${agent.point} is moving ${agent.moving.javaClass.simpleName} in front --> $it" }
                }
            }
        }.also {
            d { "DDDD agent points ${it}" }
        }
    }

    fun getInFrontOfGrids(enemies: List<Agent>, projectiles: List<Agent>): List<FramePoint> =
        (getInFrontOfGridsSwordPoints(enemies) + getInFrontOfGridsForProjectilesPoints(projectiles)).also {
            for (point in it) {
                d { "in front grid point $point ${point.agent?.state}"}
            }
        }

    fun getInFrontOfGrids(state: MapLocationState): List<FramePoint> =
        (getInFrontOfGridsSword(state) + getInFrontOfGridsForProjectiles(state)).also {
            for (point in it) {
                d { "in front grid $point  ${point.agent?.state}"}
            }
        }

    fun getInFrontOfGridsSword(state: MapLocationState): List<FramePoint> =
        getInFrontOfGridsSwordPoints(state.aliveEnemies)

    private fun getInFrontOfGridsSwordPoints(agents: List<Agent>): List<FramePoint> =
        agents.flatMap { agent: Agent ->
            // sames as just agent.dir
            d { " sword agent at ${agent.point} dir ${agent.dir} calc ${swordDir.dirFront(agent)}"}
            swordDir.dirFront(agent)?.let { dir ->
                val pt = dir.pointModifier(MapConstants.oneGrid)(agent.point)
                val ptOutMore = dir.pointModifier(MapConstants.twoGrid)(agent.point)
                listOf(
                    pt,
                    ptOutMore,
                    // ok to be next to the enemy, just not half on top of the enemy
                    if (dir.horizontal) pt.upHalfGrid else pt.leftHalfGrid
                )
            } ?: emptyList()
        }

    fun getInFrontOfGridsGhosts(state: MapLocationState): List<FramePoint> =
        // all the frames in front of the ghost are dangerous
        state.frameState.enemies.flatMap { agent: Agent ->
            swordDir.dirFront(agent)?.let { dir ->
                val pt = dir.pointModifier(MapConstants.oneGrid)(agent.point)
                listOf(
                    pt,
                    if (dir.horizontal) pt.upOneGrid else pt.leftOneGrid
                )
            } ?: emptyList()
        }

}