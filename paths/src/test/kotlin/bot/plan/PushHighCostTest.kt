package bot.plan

import bot.plan.InLocations.Push
import bot.state.rightOneGrid
import bot.state.upOneGrid
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.Test

class PushHighCostTest {
    @Test
    fun `the way up to the corner stairs is free after pushing the right block`() {
        val besideTheBlock = Push.right.point.rightOneGrid

        Push.right.highCostAfterPush shouldNotContain besideTheBlock
        Push.right.highCostAfterPush shouldNotContain besideTheBlock.upOneGrid
    }

    @Test
    fun `the other blocks keep their costly squares`() {
        Push.entries.filter { it != Push.right }.forEach { it.highCostAfterPush shouldBe it.highCost }
    }
}
