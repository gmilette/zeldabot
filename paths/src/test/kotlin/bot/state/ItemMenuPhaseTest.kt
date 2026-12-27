package bot.state

import io.kotest.matchers.shouldBe
import org.junit.Test

class ItemMenuPhaseTest {
    @Test
    fun `is open in state 7 in a level and closes in state 8`() {
        ItemMenuPhase.of(0, isOverworld = false) shouldBe ItemMenuPhase.Closed
        (1..6).forEach { ItemMenuPhase.of(it, isOverworld = false) shouldBe ItemMenuPhase.Moving }
        ItemMenuPhase.of(7, isOverworld = false) shouldBe ItemMenuPhase.Open
        ItemMenuPhase.of(8, isOverworld = false) shouldBe ItemMenuPhase.Moving
    }

    @Test
    fun `still opens in state 7 in the overworld and is open in state 8`() {
        ItemMenuPhase.of(0, isOverworld = true) shouldBe ItemMenuPhase.Closed
        (1..7).forEach { ItemMenuPhase.of(it, isOverworld = true) shouldBe ItemMenuPhase.Moving }
        ItemMenuPhase.of(8, isOverworld = true) shouldBe ItemMenuPhase.Open
        ItemMenuPhase.of(9, isOverworld = true) shouldBe ItemMenuPhase.Moving
    }
}
