package bot.plan.action

import bot.state.Agent
import bot.state.FramePoint
import io.kotest.matchers.shouldBe
import org.junit.Test

class BoomerangWouldStunOrKillTest {
    private val stalfos = Agent(point = FramePoint(192, 108), hp = 0x20)
    private val keese = Agent(point = FramePoint(192, 108), hp = 0)

    @Test
    fun `does not freeze an enemy that the clock already froze`() {
        stalfos.boomerangWouldStunOrKill(clockActive = true) shouldBe false
        stalfos.boomerangWouldStunOrKill(clockActive = false) shouldBe true
    }

    @Test
    fun `still kills an enemy without hp while the clock is active`() {
        keese.boomerangWouldStunOrKill(clockActive = true) shouldBe true
    }
}
