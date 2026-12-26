package bot.state

import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import org.junit.Test

class MovementPredictionTest {
    private val stalfos = Agent(point = FramePoint(192, 108, Direction.Down), dir = Direction.Down, state = EnemyState.Alive, type = 0x2A)

    @Test
    fun `an enemy walks on in the direction it faces`() {
        MovementPrediction.progress(listOf(stalfos), 20).first().point.y shouldBe 118
    }

    @Test
    fun `an enemy stays where it is while the clock is active`() {
        MovementPrediction.progress(listOf(stalfos), 276, clockActive = true) shouldBe listOf(stalfos)
    }

    @Test
    fun `a stunned enemy stays where it is until the stun ends`() {
        val stunned = stalfos.copy(stunnedLeft = 3)
        MovementPrediction.progress(stunned, 20).point shouldBe stunned.point
        MovementPrediction.progress(stunned, 40).point.y shouldBe 118
    }

    @Test
    fun `an enemy with a long stun is still there after a long walk`() {
        val stunned = stalfos.copy(stunnedLeft = 8)
        MovementPrediction.progress(stunned, 140).point shouldBe stunned.point
    }

    @Test
    fun `a darknut walks on because it cannot be stunned`() {
        val darknut = stalfos.copy(type = 0x0B, stunnedLeft = 3)
        MovementPrediction.progress(listOf(darknut), 20).first().point.y shouldBe 118
    }

    @Test
    fun `the stun runs down on the way there`() {
        val stunned = stalfos.copy(stunnedLeft = 3)
        MovementPrediction.harmlessFor(MovementPrediction.progress(stunned, 5), 10) shouldBe true
        MovementPrediction.harmlessFor(MovementPrediction.progress(stunned, 15), 10) shouldBe false
        MovementPrediction.harmlessFor(stalfos, 1) shouldBe false
    }
}
