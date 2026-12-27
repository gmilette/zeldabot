package bot.state.map

import io.kotest.matchers.shouldBe
import org.junit.Test

class BurnableTreeTest {
    @Test
    fun `only the tree over the stairs opens in the row that hides the heart`() {
        val room = Hyrule().getMapCell(71)
        (0 until 16).filter { room.passable.get(it.grid, 7.grid) } shouldBe listOf(11)
    }
}
