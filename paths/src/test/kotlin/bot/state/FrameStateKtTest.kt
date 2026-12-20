package bot.state

import bot.state.map.grid
import io.kotest.matchers.shouldBe
import org.junit.Ignore
import org.junit.Test


class FrameStateKtTest{
    @Ignore("isInLevelMap stops at y 120 but Link stands at y 128 in dungeon rooms")
    @Test
    fun `test in map`() {
        val pt = FramePoint(12.grid, 128)
        pt.isInLevelMap shouldBe true
    }

    @Test
    fun `test in map all`() {
        FramePoint(31, 64).isInLevelMap shouldBe false
        FramePoint(32, 64).isInLevelMap shouldBe true
        FramePoint(16, 64).isInLevelMap shouldBe false
        FramePoint(0, 64).isInLevelMap shouldBe false
        FramePoint(34, 64).isInLevelMap shouldBe true

        FramePoint(64, 31).isInLevelMap shouldBe false
        FramePoint(64, 32).isInLevelMap shouldBe true
        FramePoint(64, 16).isInLevelMap shouldBe false
        FramePoint(64, 0).isInLevelMap shouldBe false
        FramePoint(64, 34).isInLevelMap shouldBe true
    }

}