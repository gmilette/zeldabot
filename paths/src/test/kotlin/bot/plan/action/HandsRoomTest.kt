package bot.plan.action

import HandsRoom
import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.shouldBe
import org.junit.Test

class HandsRoomTest {
    private val closedHandTile = 0x9E

    private fun hand(x: Int, y: Int, tile: Int = 0xAC, state: EnemyState = EnemyState.Alive, type: Int = EnemyObjectTypes.wallmaster) =
        Agent(point = FramePoint(x, y), tile = tile, state = state, type = type)

    private fun closest(vararg enemies: Agent) = HandsRoom.closestHand(enemies.toList(), FramePoint(48, 96))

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
    fun `the closest of two hands counts`() {
        closest(hand(32, 132), hand(32, 100))?.point shouldBe FramePoint(32, 100)
    }

    @Test
    fun `the safe spot is beside the column of the hands but never in a wall`() {
        HandsRoom.safeSpotFor(FramePoint(32, 80)) shouldBe FramePoint(48, 80)
        HandsRoom.safeSpotFor(FramePoint(32, 146)) shouldBe FramePoint(48, 96)
        HandsRoom.safeSpotFor(FramePoint(32, 20)) shouldBe FramePoint(48, 64)
    }

    private val attract = FramePoint(32, 64)

    @Test
    fun `link goes around the doorway to the attract spot`() {
        HandsRoom.avoidDoorway(FramePoint(48, 96), attract) shouldBe FramePoint(48, 64)
        HandsRoom.avoidDoorway(FramePoint(48, 64), attract) shouldBe attract
        HandsRoom.avoidDoorway(FramePoint(32, 110), attract) shouldBe FramePoint(48, 96)
    }

    @Test
    fun `link goes around the doorway to the safe spot`() {
        HandsRoom.avoidDoorway(FramePoint(32, 64), FramePoint(48, 96)) shouldBe FramePoint(48, 64)
        HandsRoom.avoidDoorway(FramePoint(46, 64), FramePoint(48, 96)) shouldBe FramePoint(48, 96)
        HandsRoom.avoidDoorway(FramePoint(32, 88), FramePoint(48, 80)) shouldBe FramePoint(48, 96)
    }

    @Test
    fun `only a hand still in the wall is remembered`() {
        HandsRoom.isInWall(hand(26, 122)) shouldBe true
        HandsRoom.isInWall(hand(32, 122)) shouldBe false
        HandsRoom.isInWall(null) shouldBe false
    }
}
