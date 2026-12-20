package bot.plan.action

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.map.MovingDirection
import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.shouldBe
import org.junit.Test

class AttackActionBlockDeciderTest {
    private val link = FramePoint(100, 100)

    private fun enemy(x: Int, y: Int, moving: MovingDirection, stunnedLeft: Int = 0, type: Int = 0x03) =
        Agent(point = FramePoint(x, y), state = EnemyState.Alive, moving = moving, stunnedLeft = stunnedLeft, type = type)

    private fun isThreat(agent: Agent): Boolean =
        AttackActionBlockDecider.threatsTo(link, listOf(agent)).isNotEmpty()

    @Test
    fun `enemy past contact range moving away is not a threat`() {
        isThreat(enemy(116, 100, MovingDirection.Right)) shouldBe false
    }

    @Test
    fun `enemy moving away but still within contact range is a threat`() {
        isThreat(enemy(106, 100, MovingDirection.Right)) shouldBe true
    }

    @Test
    fun `enemy exactly at contact range moving away is not a threat`() {
        isThreat(enemy(109, 100, MovingDirection.Right)) shouldBe false
    }

    @Test
    fun `enemy moving toward link is a threat`() {
        isThreat(enemy(84, 100, MovingDirection.Right)) shouldBe true
    }

    @Test
    fun `enemy moving sideways is a threat`() {
        isThreat(enemy(100, 120, MovingDirection.Right)) shouldBe true
    }

    @Test
    fun `diagonal enemy moving away on both axes is not a threat`() {
        isThreat(enemy(116, 116, MovingDirection.Diagonal.DownRight)) shouldBe false
    }

    @Test
    fun `diagonal enemy moving away on one axis is not a threat`() {
        isThreat(enemy(116, 90, MovingDirection.Diagonal.DownRight)) shouldBe false
    }

    @Test
    fun `enemy with unknown direction is a threat`() {
        isThreat(enemy(116, 100, MovingDirection.UnknownOrStationary)) shouldBe true
    }

    @Test
    fun `stunned enemy is not a threat`() {
        isThreat(enemy(84, 100, MovingDirection.Right, stunnedLeft = 5)) shouldBe false
    }

    @Test
    fun `stun immune enemy with a stun timer is a threat`() {
        isThreat(enemy(84, 100, MovingDirection.Right, stunnedLeft = 5, type = EnemyObjectTypes.darknutRed)) shouldBe true
    }
}
