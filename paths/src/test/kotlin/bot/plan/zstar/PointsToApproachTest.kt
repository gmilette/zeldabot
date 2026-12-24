package bot.plan.zstar

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.oam.EnemyObjectTypes
import bot.state.pointsWithAgent
import io.kotest.matchers.shouldBe
import org.junit.Test

class PointsToApproachTest {
    private val door = FramePoint(120, 32)
    private val wizzrobe = agent(EnemyObjectTypes.wizzrobeBlue, 40, EnemyState.Alive)
    private val bubble = agent(EnemyObjectTypes.bubbleFlashing, 80, EnemyState.Projectile)
    private val shot = agent(EnemyObjectTypes.monsterShot58, 96, EnemyState.Projectile)

    private fun agent(type: Int, x: Int, state: EnemyState, damaged: Boolean = false) =
        Agent(point = FramePoint(x, 64), state = state, type = type, damaged = damaged)

    private fun approach(vararg agents: Agent, targets: List<FramePoint> = listOf(door)): List<Int> =
        ZStar.ZRouteParam(start = FramePoint(8, 8), targets = targets, enemies = agents.toList().pointsWithAgent)
            .pointsToApproach().map { it.x }

    @Test
    fun `a bubble or a shot is not approached while an enemy is alive`() {
        approach(bubble, wizzrobe, shot) shouldBe listOf(40)
    }

    @Test
    fun `an enemy that was just hit is still approached`() {
        approach(bubble, wizzrobe.copy(state = EnemyState.Projectile, damaged = true)) shouldBe listOf(40)
    }

    @Test
    fun `with only bubbles left it goes to the destination of the route`() {
        approach(bubble) shouldBe listOf(120)
    }

    @Test
    fun `without a destination the old list is used`() {
        approach(bubble, targets = emptyList()) shouldBe listOf(80)
        approach(bubble, targets = listOf(FramePoint())) shouldBe listOf(80)
    }
}
