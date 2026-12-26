package bot.plan

import bot.plan.action.Action
import bot.plan.action.BombThenMove
import bot.plan.action.InsideNavAbout
import bot.plan.action.StartAtAction
import bot.plan.action.WrappedAction
import bot.state.MapLoc
import bot.state.map.Hyrule
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test

/** the room monitor only brings link back when the plan has said which room he should be in */
class StayHereTest {
    private val hyrule = Hyrule()
    private val steps = ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }

    private fun Action.unwrapped(): Action = if (this is WrappedAction && this !is BombThenMove) wrapped.unwrapped() else this

    private fun roomSetBefore(index: Int): MapLoc? = (steps[index - 1].unwrapped() as? StartAtAction)?.at?.takeIf { it > 0 }

    private val entrances = steps.indices.filter { i ->
        steps[i].unwrapped() is InsideNavAbout && steps.getOrNull(i + 2)?.name?.startsWith("Go In Consume MoveUp (0 of 5)") == true
    }

    @Test
    fun `every walk to a shop entrance has a room to come back to`() {
        entrances.shouldNotBeEmpty()
        entrances.filter { roomSetBefore(it) == null }.map { steps[it].name }.shouldBeEmpty()
        entrances.map { steps[it].monitorEnabled }.distinct() shouldBe listOf(true)
        entrances.map { steps[it].escapeActionEnabled }.distinct() shouldBe listOf(false)
    }

    @Test
    fun `at the entrance the room is cleared again, he may be going into a level`() {
        entrances.map { (steps[it + 1].unwrapped() as? StartAtAction)?.at }.distinct() shouldBe listOf(0)
    }

    @Test
    fun `every wall bomb has a room to come back to`() {
        val bombs = steps.indices.filter { steps[it].unwrapped() is BombThenMove }
        bombs.shouldNotBeEmpty()
        bombs.filter { roomSetBefore(it) == null }.map { steps[it].name }.shouldBeEmpty()
    }

    @Test
    fun `the push in the hands room has a room to come back to`() {
        val push = steps.indices.single { steps[it].actionLoc == 41 && steps[it].levelLoc == 7 && steps[it - 1].unwrapped() is StartAtAction }
        roomSetBefore(push) shouldBe 13
    }
}
