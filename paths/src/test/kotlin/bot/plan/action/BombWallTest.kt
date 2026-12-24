package bot.plan.action

import bot.state.FramePoint
import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import org.junit.Test

class BombWallTest {
    @Test
    fun `link drops the bomb on the way to the wall`() {
        bombOpensWall(Direction.Up, FramePoint(120, 70), Direction.Up) shouldBe true
        bombOpensWall(Direction.Down, FramePoint(120, 90), Direction.Down) shouldBe true
        bombOpensWall(Direction.Left, FramePoint(70, 80), Direction.Left) shouldBe true
        bombOpensWall(Direction.Right, FramePoint(170, 80), Direction.Right) shouldBe true
    }

    @Test
    fun `a bomb too far from the doorway does not open the wall`() {
        bombOpensWall(Direction.Up, FramePoint(120, 71), Direction.Up) shouldBe false
        bombOpensWall(Direction.Right, FramePoint(169, 80), Direction.Right) shouldBe false
        bombOpensWall(Direction.Up, FramePoint(152, 48), Direction.Up) shouldBe false
    }

    @Test
    fun `coming from the side the bomb lands in front of link`() {
        bombOpensWall(Direction.Up, FramePoint(158, 32), Direction.Left) shouldBe true
        bombOpensWall(Direction.Up, FramePoint(128, 32), Direction.Right) shouldBe false
        bombOpensWall(Direction.Right, FramePoint(208, 118), Direction.Up) shouldBe true
    }
}
