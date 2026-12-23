package bot.plan.action

import bot.state.GamePad
import io.kotest.matchers.shouldBe
import org.junit.Test

class ItemMenuOpenerTest {
    @Test
    fun `presses start when the menu is closed`() {
        ItemMenuOpener.press(itemMenu = 0, framesClosed = 1) shouldBe GamePad.Start
        ItemMenuOpener.press(itemMenu = 0, framesClosed = 2) shouldBe GamePad.Start
    }

    @Test
    fun `releases start between presses`() {
        (3..10).forEach { ItemMenuOpener.press(itemMenu = 0, framesClosed = it) shouldBe GamePad.None }
    }

    @Test
    fun `presses start again when the first press was missed`() {
        ItemMenuOpener.press(itemMenu = 0, framesClosed = 11) shouldBe GamePad.Start
    }

    @Test
    fun `does not press start while the menu is moving`() {
        ((1..6) + 8).forEach { ItemMenuOpener.press(itemMenu = it, framesClosed = 1) shouldBe GamePad.None }
    }
}
