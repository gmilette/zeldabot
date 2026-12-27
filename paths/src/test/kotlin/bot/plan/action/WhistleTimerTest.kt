package bot.plan.action

import bot.plan.action.WhistleTimer.Move
import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import org.junit.Test

class WhistleTimerTest {
    private val timer = WhistleTimer(level = 3)

    private fun moves(frames: Int, whirlwindLevel: Int, dir: Direction = Direction.Right, busy: Boolean = false) =
        List(frames) { timer.next(dir, 120, whirlwindLevel, busy) }

    @Test
    fun `turns right before playing for a higher level`() {
        timer.next(Direction.Up, 120, 2, busy = false) shouldBe Move.Right
        timer.next(Direction.Right, 120, 2, busy = false) shouldBe Move.Play
    }

    @Test
    fun `turns left for a lower level`() {
        timer.next(Direction.Right, 120, 4, busy = false) shouldBe Move.Left
        timer.next(Direction.Left, 120, 4, busy = false) shouldBe Move.Play
    }

    @Test
    fun `takes the shorter way around from level 8 to level 1`() {
        WhistleTimer(level = 1).next(Direction.Right, 120, 8, busy = false) shouldBe Move.Play
    }

    @Test
    fun `plays once and then waits when that calls the right whirlwind`() {
        moves(1, whirlwindLevel = 2) shouldBe listOf(Move.Play)
        moves(399, whirlwindLevel = 3) shouldBe List(2) { Move.Play } + List(397) { Move.Wait }
    }

    @Test
    fun `plays again at once while the whirlwind goes to another level`() {
        moves(1, whirlwindLevel = 5, dir = Direction.Left)
        moves(150, whirlwindLevel = 4, dir = Direction.Left, busy = true) shouldBe List(150) { Move.Wait }
        moves(1, whirlwindLevel = 4, dir = Direction.Left) shouldBe listOf(Move.Play)
        moves(150, whirlwindLevel = 3, dir = Direction.Left, busy = true)
        moves(1, whirlwindLevel = 3, dir = Direction.Left) shouldBe listOf(Move.Wait)
    }

    @Test
    fun `plays when the last ride already went to that level`() {
        moves(1, whirlwindLevel = 3) shouldBe listOf(Move.Play)
    }

    @Test
    fun `walks on when the whirlwind missed him, and plays again in the new room`() {
        moves(1, whirlwindLevel = 2)
        moves(400, whirlwindLevel = 3).last() shouldBe Move.WalkOn
        timer.newRoom()
        moves(1, whirlwindLevel = 3) shouldBe listOf(Move.Play)
    }

    @Test
    fun `walks away from the edge of the screen before playing`() {
        timer.next(Direction.Left, 14, 4, busy = false) shouldBe Move.Right
        timer.next(Direction.Right, 34, 4, busy = false) shouldBe Move.Right
        timer.next(Direction.Right, 36, 4, busy = false) shouldBe Move.Left
        // the turn took him back a little
        timer.next(Direction.Left, 34, 4, busy = false) shouldBe Move.Play
    }

    @Test
    fun `walks in from the right edge while facing the way he will play`() {
        timer.next(Direction.Left, 240, 4, busy = false) shouldBe Move.Left
        timer.next(Direction.Left, 208, 4, busy = false) shouldBe Move.Play
    }
}
