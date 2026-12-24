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
    fun `when a clock froze the enemies in the center he goes out and comes back`() {
        val fights = steps.indices.filter { steps[it].name.contains("KillInCenter") }
        fights.map { at ->
            val decide = steps.take(at).indexOfLast { it.name == "decide on detour" }
            val room = steps.take(decide).last { it.actionLoc >= 0 }.actionLoc
            steps.drop(decide + 1).takeWhile { it is DetourStep }.map { it.actionLoc }.filter { it >= 0 }.map { it - room }
        } shouldBe listOf(listOf(-1, 0), listOf(-1, 0))
    }
}
