package bot.plan.action

import bot.state.Addresses
import bot.state.Agent
import bot.state.DirectionByMemoryLinkProjectileLookup.LinkProjectile
import bot.state.FramePoint
import bot.state.FrameState
import bot.state.GamePad
import bot.state.Inventory
import bot.state.MapLocationState
import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import nintaco.api.API
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class BombLandingTest {
    private fun bomb(x: Int, y: Int, state: Int = 0x12) = LinkProjectile(3, FramePoint(x, y), state)
    private val none = LinkProjectile(4, FramePoint(0, 0), 0)

    @Test
    fun `link was hit while he dropped the bomb so it lies too far away`() {
        bombMissedWall(Direction.Right, listOf(bomb(192, 110), none)) shouldBe true
        bombMissedWall(Direction.Right, listOf(bomb(192, 102), none)) shouldBe false
    }

    @Test
    fun `the wall opens up to 23 pixels away`() {
        bombMissedWall(Direction.Up, listOf(bomb(120, 55), none)) shouldBe false
        bombMissedWall(Direction.Up, listOf(bomb(120, 56), none)) shouldBe true
    }

    @Test
    fun `a bomb that has exploded, or none at all, says nothing`() {
        bombMissedWall(Direction.Right, listOf(bomb(100, 80, state = 0x13), none)) shouldBe false
        bombMissedWall(Direction.Right, listOf(none, none)) shouldBe false
    }

    @Test
    fun `one bomb in reach is enough`() {
        bombMissedWall(Direction.Left, listOf(bomb(100, 80), bomb(40, 80, state = 0x11))) shouldBe false
    }

    private val ram = mutableMapOf<Int, Int>()
    private val api = mock<API> { on { readCPU(any()) } doAnswer { ram[it.getArgument<Int>(0)] ?: 0 } }

    private fun at(link: FramePoint, dir: Direction, bombs: Int) = MapLocationState(
        hyrule = mock(),
        frameState = FrameState(
            api = api, currentFrame = 1, enemies = emptyList(), enemiesUncombined = emptyList(), enemiesRaw = emptyList(),
            level = 4, mapLoc = 16, link = Agent(point = link, dir = dir), ladder = null,
            inventory = Inventory(api.also { ram[Addresses.numBombs] = bombs })
        )
    )

    private fun lay(x: Int, y: Int, state: Int) {
        ram[Addresses.LinkProjectileAddr.x + 3] = x
        ram[Addresses.LinkProjectileAddr.y + 3] = y + 61
        ram[Addresses.LinkProjectileAddr.state + 3] = state
    }

    private fun step() = Bomb(FramePoint(208, 80), dungeonWall = Direction.Right)

    @Test
    fun `a bomb in reach ends the step`() {
        val step = step()
        step.nextStep(at(FramePoint(192, 118), Direction.Up, bombs = 8)) shouldBe GamePad.B
        lay(192, 102, 0x11)
        step.complete(at(FramePoint(192, 118), Direction.Up, bombs = 7)) shouldBe true
    }

    @Test
    fun `after a miss he drops one more when the first fuse has burnt down, and only one`() {
        val step = step()
        step.nextStep(at(FramePoint(192, 118), Direction.Up, bombs = 8)) shouldBe GamePad.B
        lay(192, 110, 0x11)
        val missed = at(FramePoint(200, 80), Direction.Right, bombs = 7)
        step.complete(missed) shouldBe false
        step.nextStep(missed) shouldBe GamePad.MoveRight
        lay(192, 110, 0x13)
        step.nextStep(at(FramePoint(200, 80), Direction.Right, bombs = 7)) shouldBe GamePad.B
        lay(192, 110, 0x11)
        step.complete(at(FramePoint(200, 80), Direction.Right, bombs = 6)) shouldBe true
    }

    @Test
    fun `where the bomb lies is only read after a drop`() {
        val step = step()
        val before = at(FramePoint(192, 118), Direction.Up, bombs = 8)
        step.complete(before) shouldBe false
        step.nextStep(before) shouldBe GamePad.B
        verify(api, never()).readCPU(Addresses.LinkProjectileAddr.x + 3)
    }
}
