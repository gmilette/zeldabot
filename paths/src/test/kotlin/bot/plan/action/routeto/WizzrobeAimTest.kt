package bot.plan.action.routeto

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.map.Direction
import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.shouldBe
import org.junit.Test

class WizzrobeAimTest {
    private fun hits(looks: Direction, linkDx: Int, linkDy: Int, type: Int = EnemyObjectTypes.wizzrobeBlue): Boolean {
        val enemy = Agent(point = FramePoint(96, 80, looks), dir = looks, state = EnemyState.Alive, type = type)
        return WizzrobeAim.hits(enemy, FramePoint(96 + linkDx, 80 + linkDy))
    }

    @Test
    fun `hits link right in front of it`() {
        hits(Direction.Left, -24, 0) shouldBe true
        hits(Direction.Right, 24, 0) shouldBe true
        hits(Direction.Up, 0, -24) shouldBe true
        hits(Direction.Down, 0, 24) shouldBe true
        hits(Direction.Left, -24, 0, EnemyObjectTypes.wizzrobeRed) shouldBe true
    }

    @Test
    fun `does not hit link half a square lower or to either side`() {
        hits(Direction.Left, -24, 8) shouldBe false
        hits(Direction.Right, 24, 8) shouldBe false
        hits(Direction.Up, -8, -24) shouldBe false
        hits(Direction.Up, 8, -24) shouldBe false
    }

    @Test
    fun `half a square higher is still the same row for the game`() {
        hits(Direction.Left, -24, -8) shouldBe true
        hits(Direction.Left, -24, -9) shouldBe false
    }

    @Test
    fun `does not hit link beside or behind it`() {
        hits(Direction.Up, -24, 0) shouldBe false
        hits(Direction.Down, 24, 0) shouldBe false
        hits(Direction.Left, 24, 0) shouldBe false
        hits(Direction.Down, 0, -24) shouldBe false
    }

    @Test
    fun `only wizzrobes aim like this`() {
        hits(Direction.Left, -24, 0, EnemyObjectTypes.goriyaRed) shouldBe false
    }
}
