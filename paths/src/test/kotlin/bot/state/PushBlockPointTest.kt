package bot.state

import bot.state.map.Direction
import bot.state.map.grid
import io.kotest.matchers.shouldBe
import org.junit.Test

class PushBlockPointTest {
    @Test
    fun `a pushed block is on the same grid as link`() {
        SecretTriggeredDetector.blockPointFromRam(0xD0, 0x90) shouldBe FramePoint(13.grid, 5.grid)
    }

    @Test
    fun `a block ends one grid further in the direction it was pushed`() {
        val from = FramePoint(12.grid, 5.grid)

        SecretTriggeredDetector.afterPush(from, Direction.Right) shouldBe FramePoint(13.grid, 5.grid)
        SecretTriggeredDetector.afterPush(from, Direction.Left) shouldBe FramePoint(11.grid, 5.grid)
        SecretTriggeredDetector.afterPush(from, Direction.Up) shouldBe FramePoint(12.grid, 4.grid)
    }
}
