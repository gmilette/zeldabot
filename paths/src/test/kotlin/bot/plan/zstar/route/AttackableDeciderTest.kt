package bot.plan.zstar.route

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.FrameState
import bot.state.Inventory
import bot.state.MapLocationState
import bot.state.map.Direction
import bot.state.map.Hyrule
import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.shouldBe
import nintaco.api.API
import org.junit.Test
import java.lang.reflect.Proxy

class AttackableDeciderTest {
    private val sharedTile = 0xb4
    private val sides = listOf(Direction.Up, Direction.Down, Direction.Left, Direction.Right)

    private val api = Proxy.newProxyInstance(API::class.java.classLoader, arrayOf(API::class.java)) { _, method, _ ->
        when (method.returnType) {
            Int::class.javaPrimitiveType -> 0
            Boolean::class.javaPrimitiveType -> false
            else -> null
        }
    } as API

    /** the directions in which link may strike at the enemy */
    private fun attackDirections(level: Int, type: Int, enemyDir: Direction, link: FramePoint): List<Direction> {
        val enemy = Agent(
            index = 1, slot = 1, point = FramePoint(96, 80, enemyDir), dir = enemyDir,
            state = EnemyState.Alive, tile = sharedTile, hp = 1, maxHp = 1, type = type
        )
        val state = MapLocationState(
            hyrule = hyrule,
            frameState = FrameState(api, 1, listOf(enemy), emptyList(), emptyList(), level, 7,
                Agent(point = link, dir = Direction.Right), null, Inventory(api))
        )
        val attackable = AttackableDecider.aliveEnemiesCanAttack(state)
        return sides.filter { attackable.getValue(it).isNotEmpty() }
    }

    @Test
    fun `a wizzrobe has no shield on any side`() {
        for (type in EnemyObjectTypes.wizzrobes) {
            for (dir in sides) {
                for (link in listOf(FramePoint(80, 80), FramePoint(96, 64), FramePoint(72, 48))) {
                    attackDirections(level = 9, type, dir, link) shouldBe sides
                }
            }
        }
    }

    @Test
    fun `a goriya has no shield on any side`() {
        for (type in EnemyObjectTypes.goriyas) {
            attackDirections(level = 2, type, Direction.Down, FramePoint(80, 80)) shouldBe sides
        }
    }

    @Test
    fun `does not strike at the shield of a darknut`() {
        for (type in EnemyObjectTypes.darknuts) {
            attackDirections(level = 5, type, Direction.Left, FramePoint(80, 80)) shouldBe sides - Direction.Right
            attackDirections(level = 5, type, Direction.Up, FramePoint(96, 96)) shouldBe sides - Direction.Down
        }
    }

    companion object {
        private val hyrule by lazy { Hyrule() }
    }
}
