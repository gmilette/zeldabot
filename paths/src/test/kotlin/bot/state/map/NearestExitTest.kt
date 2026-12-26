package bot.state.map

import bot.state.FramePoint
import io.kotest.matchers.shouldBe
import org.junit.Test

class NearestExitTest {
    private val split by lazy { Hyrule().getMapCell(98) }

    @Test
    fun `an exit behind a wall is not taken`() {
        split.hasExit(Direction.Left) shouldBe true
        split.nearestExit(FramePoint(160, 32)) shouldBe Direction.Up
        split.nearestExit(FramePoint(208, 80)) shouldBe Direction.Right
    }

    @Test
    fun `the same exit is taken from its side of the wall`() {
        split.nearestExit(FramePoint(16, 80)) shouldBe Direction.Left
    }
}
