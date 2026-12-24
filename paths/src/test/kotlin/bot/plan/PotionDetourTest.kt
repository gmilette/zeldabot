package bot.plan

import bot.plan.action.Action
import bot.plan.action.DetourStep
import bot.state.GamePad
import bot.state.MapLocationState
import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.mockito.kotlin.mock
import kotlin.math.abs

class PotionDetourTest {
    private val steps by lazy {
        val hyrule = Hyrule()
        ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }
    }

    private val detours by lazy {
        steps.indices.filter { steps[it].name == "decide on detour" }
            .map { at -> at to steps.drop(at + 1).takeWhile { it is DetourStep } }
    }

    private fun List<Action>.rooms() = map { it.actionLoc }.filter { it >= 0 }

    private fun turnOff(at: Int) = steps.take(at).rooms().last()

    private fun nextTo(a: Int, b: Int) = a == b || abs(a - b) == 1 || abs(a - b) == 16

    @Test
    fun `the potion is refilled at five places, each time from the last turn off`() {
        detours.map { (at, _) -> turnOff(at) } shouldBe listOf(100, 101, 93, 84, 100)
        detours.map { (_, detour) -> detour.rooms().distinct() } shouldBe
            listOf(emptyList(), listOf(100, 101), listOf(92, 91, 75, 93), listOf(100, 84), emptyList())
    }

    @Test
    fun `the route goes on without a gap with and without the detour`() {
        for ((at, detour) in detours) {
            val turnOff = turnOff(at)
            val after = steps.drop(at + 1 + detour.size).rooms().first()
            (listOf(turnOff) + detour.rooms()).zipWithNext().filterNot { (a, b) -> nextTo(a, b) } shouldBe emptyList()
            (listOf(turnOff) + detour.rooms()).last() shouldBe turnOff
            listOf(turnOff to after).filterNot { (a, b) -> nextTo(a, b) } shouldBe emptyList()
        }
    }

    @Test
    fun `a step keeps its settings inside a detour`() {
        val quiet = object : Action {
            override val monitorEnabled = false
            override val escapeActionEnabled = false
            override fun complete(state: MapLocationState) = false
        }
        DetourStep(quiet) { false }.monitorEnabled shouldBe false
        DetourStep(quiet) { false }.escapeActionEnabled shouldBe false
    }

    @Test
    fun `a skipped step presses nothing`() {
        val opensMenu = object : Action {
            override fun complete(state: MapLocationState) = false
            override fun nextStep(state: MapLocationState) = GamePad.Start
        }
        val state = mock<MapLocationState>()
        DetourStep(opensMenu) { true }.nextStep(state) shouldBe GamePad.None
        DetourStep(opensMenu) { true }.complete(state) shouldBe true
        DetourStep(opensMenu) { false }.nextStep(state) shouldBe GamePad.Start
    }
}
