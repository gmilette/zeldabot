package bot.plan.runner

import bot.plan.Phases
import bot.plan.ZeldaPlan
import bot.plan.action.EndAction
import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test

class ExperimentsTest {

    companion object {
        private val hyrule by lazy { Hyrule() }
        private val experiments by lazy {
            Experiments { ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap) }
        }
    }

    private fun planFor(name: String) = experiments.evaluation.getValue(name).plan()

    @Test
    fun `each level plan holds only its own phase`() {
        for (level in 1..9) {
            planFor("level${level}plan").segments.map { it.phase }.distinct() shouldBe listOf(Phases.lev(level))
        }
    }

    @Test
    fun `no level plan goes on through the overworld`() {
        for (level in 1..9) {
            planFor("level${level}plan").segments.flatMap { it.plan }
                .filter { it.levelLoc == 0 }.map { "$level: ${it.name}" } shouldBe emptyList()
        }
    }

    @Test
    fun `the full plan still has every step after each level`() {
        val phases = experiments.default.plan().segments.map { it.phase }.distinct()
        listOf(1, 6, 7).forEach { phases.contains("after level $it") shouldBe true }
    }

    @Test
    fun `level 9 ends at the ending instead of trying to leave the level`() {
        planFor("level9plan").segments.last().plan.last().shouldBeInstanceOf<EndAction>()
    }

    @Test
    fun `level 3 still walks out of the level`() {
        planFor("level3plan").segments.last().plan.last().name.contains("Until Change Map") shouldBe true
    }
}
