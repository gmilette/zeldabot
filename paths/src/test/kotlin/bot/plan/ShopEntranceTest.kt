package bot.plan

import bot.plan.action.Action
import bot.plan.action.ReturnFrom
import bot.plan.action.WrappedAction
import bot.state.FrameState
import bot.state.GamePad
import bot.state.MapLoc
import bot.state.MapLocationState
import bot.state.map.Hyrule
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class ShopEntranceTest {
    private val hyrule = Hyrule()

    private fun Action.returnsWhenPushedOut(): Boolean =
        this is ReturnFrom || (this is WrappedAction && wrapped.returnsWhenPushedOut())

    @Test
    fun `every walk to a shop entrance comes back when a fight pushes link out of the room`() {
        val steps = ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }
        val entrances = steps.zipWithNext()
            .filter { (step, next) -> step.name.startsWith("Nav to about") && next.name.startsWith("Go In Consume MoveUp (0 of 5)") }
            .map { it.first }

        entrances.shouldNotBeEmpty()
        entrances.filterNot { it.returnsWhenPushedOut() }.map { it.name } shouldBe emptyList()
        entrances.map { it.monitorEnabled }.distinct() shouldBe listOf(false)
    }

    private fun linkIn(room: MapLoc, level: Int = 0): MapLocationState {
        val frame = mock<FrameState> {
            on { mapLoc } doReturn room
            on { this.level } doReturn level
        }
        return mock { on { frameState } doReturn frame }
    }

    @Test
    fun `reaching the same spot in the room next door does not count`() {
        val arrived = object : Action {
            override fun complete(state: MapLocationState) = true
            override fun nextStep(state: MapLocationState) = GamePad.None
        }
        val walk = ReturnFrom(setOf(95, 127, 110, 112), hyrule.getMapCell(111), 0, arrived)

        walk.complete(linkIn(110)) shouldBe false
        walk.complete(linkIn(111)) shouldBe true
        walk.complete(linkIn(110, level = 5)) shouldBe true
    }
}
