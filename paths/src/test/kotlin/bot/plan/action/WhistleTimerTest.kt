package bot.plan.action

import bot.plan.action.WhistleTimer.Move
import bot.state.map.Direction
import io.kotest.matchers.shouldBe
import org.junit.Test

class WhistleTimerTest {
    private val timer = WhistleTimer()

    private fun moves(frames: Int, dir: Direction = Direction.Right, busy: Boolean = false) =
        List(frames) { timer.next(dir, busy) }

    @Test
    fun `turns right before playing`() {
        timer.next(Direction.Up, busy = false) shouldBe Move.Face
        timer.next(Direction.Right, busy = false) shouldBe Move.Play
    }

    @Test
    fun `plays once and then waits for the whirlwind`() {
        moves(400) shouldBe List(3) { Move.Play } + List(397) { Move.Wait }
    }

    @Test
    fun `presses nothing during the song and the ride`() {
        moves(500, busy = true) shouldBe List(500) { Move.Wait }
    }

    @Test
    fun `walks on after two plays without a whirlwind`() {
        moves(800).last() shouldBe Move.Wait
        moves(1) shouldBe listOf(Move.WalkOn)
    }

    @Test
    fun `plays again in a new room`() {
        moves(801)
        timer.newRoom()
        moves(1) shouldBe listOf(Move.Play)
    }
}
