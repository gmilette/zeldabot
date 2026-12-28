package bot.plan.runner

import bot.plan.Phases
import bot.plan.ZeldaPlan
import bot.plan.action.EndAction
import bot.plan.action.StartAtAction
import bot.state.map.Hyrule
import bot.state.map.destination.ZeldaItem
import io.kotest.assertions.throwables.shouldThrow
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

    private fun stretchSteps(level: Int, from: Int, to: Int) =
        experiments.stretch(level, from, to).plan().segments.single().plan

    @Test
    fun `a stretch goes from the first room to the end of the last one`() {
        val steps = stretchSteps(9, from = 98, to = 97)
        steps.first().shouldBeInstanceOf<StartAtAction>()
        steps.filter { it.levelLoc == 9 }.map { it.actionLoc }.distinct() shouldBe listOf(97)
        steps.any { it.name.contains("KILL ALL") } shouldBe true
    }

    @Test
    fun `a stretch in one room holds the steps of that room only`() {
        stretchSteps(7, from = 13, to = 13).drop(1).filter { it.levelLoc == 7 && it.actionLoc !in setOf(-1, 13) } shouldBe emptyList()
    }

    @Test
    fun `rooms of the same number in another level do not count`() {
        stretchSteps(9, from = 98, to = 97).none { it.levelLoc == 0 } shouldBe true
        shouldThrow<IllegalArgumentException> { stretchSteps(9, from = 98, to = 121) }
    }

    @Test
    fun `a stretch starts with what link has in that level`() {
        val stretch = experiments.stretch(9, 98, 97)
        stretch.signature shouldBe experiments.evaluation.getValue("level9plan").signature
        stretch.startSave shouldBe "mapstate/mapstate_9_98.save"
    }

    @Test
    fun `every whole game starts with the wooden sword`() {
        (experiments.experiments.values + experiments.default)
            .filter { it.startSave == "start_nothing.save" }
            .map { it.sword }.distinct() shouldBe listOf(ZeldaItem.WoodenSword)
    }

    @Test
    fun `level 3 still walks out of the level`() {
        planFor("level3plan").segments.last().plan.last().name.contains("Until Change Map") shouldBe true
    }
}
