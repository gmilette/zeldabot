package bot.plan.action

import bot.state.GamePad
import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import org.junit.Test

class TurnBeforeBombTest {
    @Test
    fun `turns to the wall when link came in from the side`() {
        turnBeforeBomb(Direction.Up, facing = Direction.Right) shouldBe GamePad.MoveUp
        turnBeforeBomb(Direction.Up, facing = Direction.Left) shouldBe GamePad.MoveUp
    }

    @Test
    fun `places the bomb at once when link already faces the wall`() {
        turnBeforeBomb(Direction.Up, facing = Direction.Up) shouldBe null
    }

    @Test
    fun `does not turn when no side is asked for`() {
        turnBeforeBomb(null, facing = Direction.Right) shouldBe null
    }
}
