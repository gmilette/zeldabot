package bot.plan.action.routeto

import bot.state.Agent
import bot.state.FramePoint
import bot.state.map.Direction
import bot.state.oam.EnemyObjectTypes

/**
 * A wizzrobe shoots as soon as link stands in the row or column of squares it looks along.
 * Half a square to the side link can strike at it from the front and the shot does not come or misses.
 */
object WizzrobeAim {
    private const val SQUARE = 16
    // the rows of squares in the game start this much above the ones of the bot
    private const val TOP_OF_MAP = 61
    private const val SHOT_REACH = 8
    private val shotColumn = -12..4

    fun hits(enemy: Agent, link: FramePoint): Boolean {
        if (enemy.type !in EnemyObjectTypes.wizzrobes) return false
        return when {
            row(enemy.y) == row(link.y) ->
                enemy.dir == (if (enemy.x >= link.x) Direction.Left else Direction.Right) &&
                    link.y - enemy.y in -SHOT_REACH..SHOT_REACH
            enemy.x / SQUARE == link.x / SQUARE ->
                enemy.dir == (if (enemy.y >= link.y) Direction.Up else Direction.Down) &&
                    link.x - enemy.x in shotColumn
            else -> false
        }
    }

    private fun row(y: Int) = (y + TOP_OF_MAP) / SQUARE
}
