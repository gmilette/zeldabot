package bot.plan

import bot.plan.action.DetourStep
import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import org.junit.Test

class RupeeStopTest {
    private val steps by lazy {
        val hyrule = Hyrule()
        ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }
    }

    private val stops by lazy {
        steps.indices.filter { steps[it].name == "decide on detour" }.slice(1..3)
    }

    @Test
    fun `short for the ring only if the next secret does not cover the potion and the ring`() {
        ZeldaPlan.shortForRing(218, hasFullPotion = false) shouldBe false
        ZeldaPlan.shortForRing(217, hasFullPotion = false) shouldBe true
        ZeldaPlan.shortForRing(150, hasFullPotion = true) shouldBe false
        ZeldaPlan.shortForRing(149, hasFullPotion = true) shouldBe true
    }

    @Test
    fun `the three stops that may be left out are where he passes anyway`() {
        stops.map { at -> steps.take(at).last { it.actionLoc >= 0 }.actionLoc } shouldBe listOf(91, 86, 101)
        stops.map { at -> steps.drop(at + 1).takeWhile { it is DetourStep }.map { it.actionLoc }.filter { it >= 0 }.distinct() } shouldBe
            listOf(emptyList(), emptyList(), listOf(102, 103, 101))
        stops.map { at -> steps.drop(at + 1).dropWhile { it is DetourStep }.first { it.actionLoc >= 0 }.actionLoc } shouldBe
            listOf(107, 85, 100)
    }
}
