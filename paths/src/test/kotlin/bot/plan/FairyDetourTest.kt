package bot.plan

import bot.plan.action.DetourStep
import bot.state.Inventory
import bot.state.HeartsStateCalculator
import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import kotlin.math.abs

class FairyDetourTest {
    private val steps by lazy {
        val hyrule = Hyrule()
        ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }
    }

    private fun roomsOfDetour(at: Int) =
        steps.drop(at + 1).takeWhile { it is DetourStep }.map { it.actionLoc }.filter { it >= 0 }

    private val visits by lazy {
        steps.indices.filter { steps[it].name == "decide on detour" && steps[it] !is DetourStep }
            .filter { at -> roomsOfDetour(at).any { it == 57 || it == 67 } }
    }

    private fun turnOff(at: Int) = steps.take(at).map { it.actionLoc }.last { it >= 0 }

    private fun roomAfter(at: Int) =
        steps.drop(at + 1).dropWhile { it is DetourStep }.map { it.actionLoc }.first { it >= 0 && it != turnOff(at) }

    @Test
    fun `without the fairy he still looks for bombs before level 3`() {
        steps.drop(visits[2] + 1).dropWhile { it is DetourStep }.take(2).any { it.name.contains("KILL ALL") } shouldBe true
    }

    @Test
    fun `he leaves the direct way for a fairy and comes back to it`() {
        visits.map { turnOff(it) } shouldBe listOf(56, 83, 115, 83)
        visits.map { roomsOfDetour(it).last() } shouldBe listOf(56, 83, 115, 83)
        visits.map { roomAfter(it) } shouldBe listOf(55, 84, 116, 82)
    }

    @Test
    fun `the way to the fairy has no gap`() {
        for (at in visits) {
            val walk = (listOf(turnOff(at)) + roomsOfDetour(at)).zipWithNext().filter { (a, b) -> a != b }
            walk.filterNot { (a, b) -> abs(a - b) == 1 || abs(a - b) == 16 } shouldBe emptyList()
        }
    }

    private fun missing(hearts: Int, damage: Int): Double {
        val inventory = mock<Inventory> {
            on { this.hearts } doReturn hearts
            on { this.damage } doReturn damage
        }
        return HeartsStateCalculator(inventory).missingHearts()
    }

    @Test
    fun `missing hearts`() {
        missing(0x44, 0xFF) shouldBe 0.0
        missing(0xEE, 0xFF) shouldBe 0.0
        missing(0x77, 0xBF) shouldBe 0.25
        missing(0x44, 0x7F) shouldBe 0.5
        missing(0x43, 0xFF) shouldBe 1.0
        missing(0x42, 0x7F) shouldBe 2.5
    }
}
