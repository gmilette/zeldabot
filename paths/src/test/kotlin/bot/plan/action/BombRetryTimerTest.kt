package bot.plan.action

import io.kotest.matchers.shouldBe
import org.junit.Test

class BombRetryTimerTest {
    private fun BombRetryTimer.restarts(frames: Int, placingBomb: Boolean) =
        (1..frames).count { shouldRestart(placingBomb) }

    @Test
    fun `a slow walk to the wall does not shorten the time to go through it`() {
        val timer = BombRetryTimer(limit = 500)
        timer.restarts(490, placingBomb = true) shouldBe 0
        timer.restarts(500, placingBomb = false) shouldBe 0
    }

    @Test
    fun `bombs again when the wall is still closed after the limit`() {
        val timer = BombRetryTimer(limit = 500)
        timer.restarts(50, placingBomb = true) shouldBe 0
        timer.restarts(500, placingBomb = false) shouldBe 0
        timer.shouldRestart(placingBomb = false) shouldBe true
    }

    @Test
    fun `starts over when the bomb is never placed`() {
        BombRetryTimer(limit = 500).restarts(501, placingBomb = true) shouldBe 1
    }
}
