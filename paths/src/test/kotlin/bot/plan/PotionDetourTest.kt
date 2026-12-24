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

    private val rupeeStops = setOf(0, 1, 2, 5)
    private val centerFights = setOf(26, 31)

    private val detours by lazy {
        steps.indices.filter { steps[it].name == "decide on detour" && steps[it] !is DetourStep }
            .map { at -> at to steps.drop(at + 1).takeWhile { it is DetourStep } }
            .filterNot { (at, _) -> turnOff(at) in centerFights }
            .filterNot { (_, detour) -> detour.any { it.actionLoc == 57 || it.actionLoc == 67 } }
            .filterIndexed { index, _ -> index !in rupeeStops }
    }

    private fun List<Action>.rooms() = map { it.actionLoc }.filter { it >= 0 }

    private fun turnOff(at: Int) = steps.take(at).rooms().last()

    private fun nextTo(a: Int, b: Int) = a == b || abs(a - b) == 1 || abs(a - b) == 16

    private fun afterDetour(index: Int) = detours[index].let { (at, detour) -> steps.drop(at + 1 + detour.size) }

    @Test
    fun `the potion is refilled at six places, each time from the last turn off`() {
        detours.map { (at, _) -> turnOff(at) } shouldBe listOf(100, 101, 51, 93, 84, 82, 56)
        detours.map { (_, detour) -> detour.rooms().distinct() } shouldBe
            listOf(
                emptyList(), listOf(100, 101), emptyList(), listOf(92, 91, 75, 93), listOf(100, 84),
                listOf(83, 84, 100, 101, 102, 103, 104, 88, 72, 56), emptyList()
            )
    }

    @Test
    fun `the route goes on without a gap with and without the detour`() {
        for ((at, detour) in detours.dropLast(1)) {
            val walked = listOf(turnOff(at)) + detour.rooms()
            walked.zipWithNext().filterNot { (a, b) -> nextTo(a, b) } shouldBe emptyList()
        }
        for (index in 0..4) {
            val turnOff = turnOff(detours[index].first)
            (listOf(turnOff) + detours[index].second.rooms()).last() shouldBe turnOff
            nextTo(turnOff, afterDetour(index).rooms().first()) shouldBe true
        }
    }

    @Test
    fun `level 9 is reached by whirlwind or on foot`() {
        steps[detours[5].first - 1].name.contains("KILL ALL") shouldBe true
        detours[6].second.last().name shouldBe "RideWhirlwind to 55"
        afterDetour(6).rooms().distinct().take(7) shouldBe listOf(56, 40, 39, 23, 7, 6, 5)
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
