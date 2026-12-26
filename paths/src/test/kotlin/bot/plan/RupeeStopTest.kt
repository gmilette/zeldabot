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

    @Test
    fun `on the way to the arrow shop he opens the cave he passes`() {
        val at = steps.indices.filter { steps[it].name == "decide on detour" }.first { steps[it - 1].name.contains("Move from 102 to 103") }
        val stop = steps.drop(at + 1).takeWhile { it is DetourStep }
        stop.map { it.actionLoc }.filter { it >= 0 } shouldBe emptyList()
        steps.drop(at + 1 + stop.size).map { it.actionLoc }.filter { it >= 0 }.distinct().take(10) shouldBe
            listOf(119, 120, 121, 122, 123, 124, 125, 126, 127, 111)
    }
}
