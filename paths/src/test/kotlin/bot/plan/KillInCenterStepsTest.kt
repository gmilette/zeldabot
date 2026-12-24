package bot.plan

import bot.plan.action.DetourStep
import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import org.junit.Test

class KillInCenterStepsTest {
    private val steps by lazy {
        val hyrule = Hyrule()
        ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }
    }

    @Test
    fun `taking position for the center fight can be left out as a whole`() {
        val fights = steps.indices.filter { steps[it].name.contains("KillInCenter") }
        fights.size shouldBe 2
        fights.forEach { at ->
            val decide = steps.take(at).indexOfLast { it.name == "decide on detour" }
            steps.subList(decide + 1, at + 1).all { it is DetourStep } shouldBe true
            steps[decide - 1].name.contains("KILL ALL") shouldBe true
            (steps[at + 1] is DetourStep) shouldBe false
        }
    }

    @Test
    fun `when a clock froze the enemies in the center he goes out and comes back`() {
        val fights = steps.indices.filter { steps[it].name.contains("KillInCenter") }
        fights.map { at ->
            val decide = steps.take(at).withIndex().filter { it.value.name == "decide on detour" }.map { it.index }.takeLast(2).first()
            val room = steps.take(decide).last { it.actionLoc >= 0 }.actionLoc
            steps.drop(decide + 1).takeWhile { it is DetourStep }.map { it.actionLoc }.filter { it >= 0 }.map { it - room }
        } shouldBe listOf(listOf(-1, 0), listOf(-1, 0))
    }
}
