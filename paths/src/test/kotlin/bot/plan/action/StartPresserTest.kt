package bot.plan.action

import bot.state.GamePad
import io.kotest.matchers.shouldBe
import org.junit.Test

class StartPresserTest {
    private val start = StartPresser()

    @Test
    fun `presses start and tries again when the menu did not react`() {
        val pressOnce = List(2) { GamePad.Start } + List(8) { GamePad.None }
        List(20) { start.next(press = true) } shouldBe pressOnce + pressOnce
    }

    @Test
    fun `does not press start when the menu is moving`() {
        start.next(press = false) shouldBe GamePad.None
    }

    @Test
    fun `starts over after the menu moved`() {
        repeat(5) { start.next(press = true) }
        start.next(press = false)
        start.next(press = true) shouldBe GamePad.Start
    }
}
