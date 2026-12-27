package bot.plan.action

import bot.state.Agent
import bot.state.FramePoint
import io.kotest.matchers.shouldBe
import org.junit.Test

class LootAndMoveTest {
    private val priceSign = listOf(Agent(point = FramePoint(52, 110)))

    @Test
    fun `collects loot before moving on`() {
        shouldLootBeforeMove(arrived = false, inCave = false) { priceSign } shouldBe true
    }

    @Test
    fun `leaves a shop without collecting the price signs`() {
        shouldLootBeforeMove(arrived = false, inCave = true) { priceSign } shouldBe false
    }

    @Test
    fun `moves on when there is no loot or the move is done`() {
        shouldLootBeforeMove(arrived = false, inCave = false) { emptyList() } shouldBe false
        shouldLootBeforeMove(arrived = true, inCave = false) { priceSign } shouldBe false
    }
}
