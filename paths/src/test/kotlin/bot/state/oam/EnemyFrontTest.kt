package bot.state.oam

import bot.plan.action.routeto.RouteToGetInFrontOf
import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import org.junit.Test

class EnemyFrontTest {
    private fun enemy(type: Int, tile: Int, dir: Direction) =
        Agent(point = FramePoint(96, 80, dir), dir = dir, state = EnemyState.Alive, tile = tile, type = type)

    private fun dangerInFrontOf(enemy: Agent) =
        RouteToGetInFrontOf.getInFrontOfGrids(listOf(enemy), emptyList()).map { it.x to it.y }

    @Test
    fun `both pictures of a wizzrobe have the same front`() {
        for ((dir, tiles) in mapOf(
            Direction.Right to listOf(0xb4, 0xb8),
            Direction.Left to listOf(0xb6, 0xba),
            Direction.Down to listOf(0xb4, 0xb8),
            Direction.Up to listOf(0xbc, 0xbe)
        )) {
            for (type in EnemyObjectTypes.wizzrobes) {
                tiles.map { swordDir.dirFront(enemy(type, it, dir)) } shouldBe listOf(dir, dir)
            }
        }
    }

    @Test
    fun `the danger in front of a wizzrobe stays where it looks`() {
        val first = dangerInFrontOf(enemy(EnemyObjectTypes.wizzrobeRed, 0xb4, Direction.Right))
        first shouldBe dangerInFrontOf(enemy(EnemyObjectTypes.wizzrobeRed, 0xb8, Direction.Right))
        first shouldBe listOf(112 to 80, 128 to 80, 112 to 72)
    }

    @Test
    fun `a darknut still looks where its tile says`() {
        swordDir.dirFront(enemy(EnemyObjectTypes.darknutBlue, 0xb4, Direction.Right)) shouldBe Direction.Up
        swordDir.dirFront(enemy(EnemyObjectTypes.darknutBlue, 0xac, Direction.Down)) shouldBe Direction.Down
    }

    @Test
    fun `an enemy without a shield has no front`() {
        swordDir.dirFront(enemy(EnemyObjectTypes.stalfos, 0xa8, Direction.Right)) shouldBe null
    }
}
