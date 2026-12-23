package bot.plan.action

import HandFight
import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.map.Direction
import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.shouldBe
import org.junit.Test

class HandFightTest {
    private val closedHandTile = 0x9E

    private fun hand(x: Int, y: Int, tile: Int = 0xAC, state: EnemyState = EnemyState.Alive, type: Int = EnemyObjectTypes.wallmaster) =
        Agent(point = FramePoint(x, y), tile = tile, state = state, type = type)

    private fun link(x: Int, y: Int, dir: Direction = Direction.Left) =
        Agent(point = FramePoint(x, y, dir), dir = dir, state = EnemyState.Alive)

    private fun closest(vararg enemies: Agent) = HandFight.closestHand(enemies.toList(), FramePoint(48, 96))

    @Test
    fun `a hand counts in both animation pictures and while flashing`() {
        closest(hand(32, 90, tile = closedHandTile))?.tile shouldBe closedHandTile
        closest(hand(32, 90, state = EnemyState.Projectile))?.point shouldBe FramePoint(32, 90)
    }

    @Test
    fun `bubbles and dead hands are not hands`() {
        closest(
            hand(80, 32, tile = 0x8E, type = EnemyObjectTypes.bubbleFlashing),
            hand(32, 90, state = EnemyState.Dead)
        ) shouldBe null
    }

    @Test
    fun `the closest of two hands is fought first`() {
        closest(hand(32, 132), hand(32, 100))?.point shouldBe FramePoint(32, 100)
    }

    @Test
    fun `link stands beside the hand but never in its column or in a wall`() {
        HandFight.standFor(FramePoint(32, 80)) shouldBe FramePoint(48, 80)
        HandFight.standFor(FramePoint(32, 146)) shouldBe FramePoint(48, 96)
        HandFight.standFor(FramePoint(32, 20)) shouldBe FramePoint(48, 64)
    }

    @Test
    fun `link leaves the column of the hands first`() {
        HandFight.nextMove(link(32, 64), FramePoint(24, 100)) shouldBe HandFight.Move.GoToStand
        HandFight.nextMove(link(32, 96), FramePoint(32, 100)) shouldBe HandFight.Move.GoToStand
    }

    @Test
    fun `link faces the wall before swinging`() {
        HandFight.nextMove(link(48, 96, Direction.Right), FramePoint(32, 100)) shouldBe HandFight.Move.FaceWall
    }

    @Test
    fun `link stands still and swings at a hand in reach`() {
        for (x in 44..50) {
            HandFight.nextMove(link(x, 96), FramePoint(32, 100)) shouldBe HandFight.Move.Swing
        }
    }

    @Test
    fun `link waits for a hand that is still too far away`() {
        HandFight.nextMove(link(48, 96), FramePoint(32, 125)) shouldBe HandFight.Move.Wait
        HandFight.nextMove(link(48, 96), FramePoint(8, 96)) shouldBe HandFight.Move.Wait
    }

    private val attract = FramePoint(32, 64)

    @Test
    fun `link goes around the doorway to the attract spot`() {
        HandFight.avoidDoorway(FramePoint(48, 96), attract) shouldBe FramePoint(48, 64)
        HandFight.avoidDoorway(FramePoint(48, 64), attract) shouldBe attract
        HandFight.avoidDoorway(FramePoint(32, 110), attract) shouldBe FramePoint(48, 96)
    }

    @Test
    fun `link goes around the doorway to fight a hand`() {
        HandFight.avoidDoorway(FramePoint(32, 64), FramePoint(48, 96)) shouldBe FramePoint(48, 64)
        HandFight.avoidDoorway(FramePoint(46, 64), FramePoint(48, 96)) shouldBe FramePoint(48, 96)
        HandFight.avoidDoorway(FramePoint(32, 88), FramePoint(48, 80)) shouldBe FramePoint(48, 96)
    }

    @Test
    fun `only a hand still in the wall is remembered`() {
        HandFight.isInWall(hand(26, 122)) shouldBe true
        HandFight.isInWall(hand(32, 122)) shouldBe false
        HandFight.isInWall(null) shouldBe false
    }
}
