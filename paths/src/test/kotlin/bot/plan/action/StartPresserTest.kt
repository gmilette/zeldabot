package bot.plan.action

import bot.state.GamePad
import io.kotest.matchers.shouldBe
import org.junit.Test

class StartPresserTest {
    private fun StartPresser.pads(itemMenu: Int, frames: Int) = (1..frames).map { next(itemMenu) }

    private val pressTwice = List(2) { GamePad.Start } + List(8) { GamePad.None }

    @Test
    fun `opens a closed menu and tries again when a press was missed`() {
        StartPresser(StartPresser.menuClosed).pads(itemMenu = 0, frames = 20) shouldBe pressTwice + pressTwice
    }

    @Test
    fun `closes an open menu and tries again when a press was missed`() {
        StartPresser(StartPresser.menuOpen).pads(itemMenu = 7, frames = 20) shouldBe pressTwice + pressTwice
    }

    @Test
    fun `does not press start while the menu is moving`() {
        (1..6).forEach { StartPresser(StartPresser.menuClosed).next(it) shouldBe GamePad.None }
        StartPresser(StartPresser.menuOpen).next(8) shouldBe GamePad.None
    }

    @Test
    fun `starts over after the menu moved`() {
        val start = StartPresser(StartPresser.menuClosed)
        start.pads(itemMenu = 0, frames = 5)
        start.next(3)
        start.next(0) shouldBe GamePad.Start
    }
}
