package bot.plan.action

import bot.state.FrameState
import bot.state.Inventory
import bot.state.MapLocationState
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class ShowLetterConditionallyTest {
    private fun shop(open: Boolean, potion: Boolean = false): MapLocationState {
        val inventory = mock<Inventory> { on { hasPotion } doReturn potion }
        val frame = mock<FrameState> {
            on { isShopOpen } doReturn open
            on { this.inventory } doReturn inventory
        }
        return mock { on { frameState } doReturn frame }
    }

    private val closed = shop(open = false)
    private val showLetter = ShowLetterConditionally(listOf(WaitAtMost(3, "letter is shown") { false }, WaitUntilShopIsOpen()))

    @Test
    fun `waits after the letter until the shop is open`() {
        repeat(100) {
            showLetter.nextStep(closed)
            showLetter.complete(closed) shouldBe false
        }
        showLetter.complete(shop(open = true)) shouldBe true
    }

    @Test
    fun `goes on when the shop never opens`() {
        repeat(400) { if (!showLetter.complete(closed)) showLetter.nextStep(closed) }
        showLetter.complete(closed) shouldBe true
    }

    @Test
    fun `is skipped with a potion`() {
        showLetter.complete(shop(open = false, potion = true)) shouldBe true
    }
}
