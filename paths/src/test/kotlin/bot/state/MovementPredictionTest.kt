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
}
