package bot.plan.action

import bot.plan.ZeldaPlan
import bot.state.FrameState
import bot.state.MapLocationState
import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class WaitUntilGrumbleListensTest {
    private val steps by lazy {
        val hyrule = Hyrule()
        ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }
    }

    private fun room(listening: Boolean): MapLocationState {
        val frame = mock<FrameState> { on { isGrumbleListening } doReturn listening }
        return mock { on { frameState } doReturn frame }
    }

    @Test
    fun `goes on when his text is over`() {
        val wait = WaitUntilGrumbleListens()
        wait.complete(room(listening = false)) shouldBe false
        wait.complete(room(listening = true)) shouldBe true
    }

    @Test
    fun `does not wait forever`() {
        val wait = WaitUntilGrumbleListens()
        val talking = room(listening = false)
        repeat(199) { wait.nextStep(talking) }
        wait.complete(talking) shouldBe false
        wait.nextStep(talking)
        wait.complete(talking) shouldBe true
    }

    @Test
    fun `no item is chosen between the bait and the next bomb`() {
        val at = steps.indexOfFirst { it is WaitUntilGrumbleListens }
        steps.drop(at).first { it.name.contains("SwitchToItem") }.name.contains("Bomb") shouldBe true
    }
}
