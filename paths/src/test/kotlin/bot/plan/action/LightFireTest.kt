package bot.plan.action

import bot.state.GamePad
import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import org.junit.Test

class LightFireTest {
    private val light = LightFire(Direction.Left)

    @Test
    fun `presses again when nothing burns`() {
        List(6) { light.next(Direction.Left) } shouldBe
            listOf(GamePad.B, GamePad.B, GamePad.None, GamePad.None, GamePad.B, GamePad.B)
    }

    @Test
    fun `turns back before it presses`() {
        light.next(Direction.Right) shouldBe GamePad.MoveLeft
        light.next(Direction.Left) shouldBe GamePad.B
    }

    @Test
    fun `a turn in between starts a new press`() {
        light.next(Direction.Left) shouldBe GamePad.B
        light.next(Direction.Up) shouldBe GamePad.MoveLeft
        List(2) { light.next(Direction.Left) } shouldBe listOf(GamePad.B, GamePad.B)
    }
}
