package bot.plan.zstar.route

import bot.plan.action.aliveEnemies
import bot.state.Agent
import bot.state.MapLocationState
import bot.state.map.Direction
import bot.state.map.MapCellAttribute
import bot.state.map.opposite
import bot.state.oam.EnemyGroup
import bot.state.oam.EnemyObjectTypes
import bot.state.oam.circleMonsterCenters
import util.d

object AttackableDecider {
    /**
     * it's annoying to watch link attack the spin guys, ignore those
     */
    fun aliveEnemiesCanAttack(state: MapLocationState): Map<Direction, List<Agent>> {
        val enemiesPerDirection: MutableMap<Direction, List<Agent>> = mutableMapOf()

        for (direction in Direction.entries) {
            enemiesPerDirection[direction] = aliveEnemiesCanAttack(state, direction.opposite())
        }

        return enemiesPerDirection
    }

    private fun aliveEnemiesCanAttack(state: MapLocationState, oppositeFrom: Direction): List<Agent> {
        val enemies = state.aliveEnemies.toMutableList()
        return if (state.frameState.isLevel) {
            forLevel(state, enemies, oppositeFrom)
        } else {
            forOverworld(state, enemies)
        }
    }

    private fun forOverworld(
        state: MapLocationState,
        enemies: MutableList<Agent>
    ): List<Agent> = if (state.currentMapCell.mapData.attributes.contains(MapCellAttribute.NoAttack)) {
        // don't attack anything
        emptyList()
    } else {
        enemies.filter { it.tile !in EnemyGroup.enemiesToNotAttackInOverworld }
    }

    private fun forLevel(
        state: MapLocationState,
        enemies: MutableList<Agent>,
        oppositeFrom: Direction
    ): List<Agent> = if (state.frameState.level == 1 && state.frameState.mapLoc == 53) {
        enemies.filter { it.tile in EnemyGroup.dragon1 }
    } else {
        // doesnt really work
        if (state.frameState.level == 9) {
            if (state.frameState.mapLoc != 97 && state.frameState.mapLoc != 82) {
    //                        enemies = enemies.filter { it.tile !in circleMonsterCenters }
                if (enemies.any { it.tile !in circleMonsterCenters }) {
                    d { " ignore only have other monsters remove center" }
                    // disable until this works
                    enemies.removeIf { it.tile in circleMonsterCenters }
                } else {
                    d { " ignore only its just the center" }
                }
            }
            // it's not an enemy
    //                    if (state.frameState.mapLoc == 66) {
    //                        enemies.removeIf { it.tile in EnemyGroup.triforceTiles }
    //                    }
        }
        // goriyas and wizzrobes use the same tiles, but only darknuts block a hit from the front
        enemies.filter { it.type !in EnemyObjectTypes.darknuts || it.dir != oppositeFrom }
    }
}