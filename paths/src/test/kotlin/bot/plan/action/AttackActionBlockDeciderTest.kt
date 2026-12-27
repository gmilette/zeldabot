package bot.plan.action

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.StunCycle
import bot.state.toRect
import bot.state.map.Direction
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

    private fun framesUntilContact(agent: Agent, cycle: Int = 3): Int =
        AttackActionBlockDecider.framesUntilEnemyContact(listOf(agent), link.toRect(), StunCycle(clockActive = false, stunCycle = cycle))

    @Test
    fun `adjacent enemy that is not stunned makes contact now`() {
        framesUntilContact(enemy(108, 100, MovingDirection.Left)) shouldBe 0
    }

    @Test
    fun `adjacent enemy with a long stun cannot make contact until the stun ends`() {
        framesUntilContact(enemy(108, 100, MovingDirection.Left, stunnedLeft = 16), cycle = 5) shouldBe 155
    }

    @Test
    fun `adjacent enemy with its last stun tick makes contact within the cycle`() {
        framesUntilContact(enemy(108, 100, MovingDirection.Left, stunnedLeft = 1), cycle = 3) shouldBe 3
    }

    @Test
    fun `stun immune enemy with a stun timer makes contact now`() {
        framesUntilContact(enemy(108, 100, MovingDirection.Left, stunnedLeft = 5, type = EnemyObjectTypes.darknutRed)) shouldBe 0
    }

    @Test
    fun `stunned enemy moving toward link is still a threat`() {
        isThreat(enemy(84, 100, MovingDirection.Right, stunnedLeft = 5)) shouldBe true
    }

    @Test
    fun `an enemy facing link is safe to attack only while it stays stunned for the whole swing`() {
        val vire = Agent(point = FramePoint(192, 51, Direction.Down), dir = Direction.Down, state = EnemyState.Alive, type = 0x12)
        val below = FramePoint(192, 67)
        AttackActionBlockDecider.safeToAttack(below, listOf(vire)) shouldBe false
        AttackActionBlockDecider.safeToAttack(below, listOf(vire.copy(stunnedLeft = 8))) shouldBe true
        AttackActionBlockDecider.safeToAttack(below, listOf(vire.copy(stunnedLeft = 1))) shouldBe false
    }
}
