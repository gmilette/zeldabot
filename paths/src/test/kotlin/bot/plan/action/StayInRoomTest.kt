package bot.plan.action

import bot.state.*
import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class StayInRoomTest {
    private val hyrule = Hyrule()

    private class Step(private val going: MapLoc = -1) : Action {
        var asked = 0
        override val actionLoc: MapLoc get() = going
        override fun complete(state: MapLocationState) = false
        override fun nextStep(state: MapLocationState): GamePad {
            asked++
            return GamePad.None
        }
    }

    private fun linkIn(room: MapLoc, expected: MapLoc, mode: Int = 5): MapLocationState {
        val agent = mock<Agent> { on { point } doReturn FramePoint(100, 80) }
        val frame = mock<FrameState> {
            on { mapLoc } doReturn room
            on { gameMode } doReturn mode
            on { isNormalPlay } doReturn (mode == 5)
            on { level } doReturn 0
            on { isScrolling } doReturn false
            on { link } doReturn agent
        }
        return mock {
            on { frameState } doReturn frame
            on { movedTo } doReturn expected
            on { levelTo } doReturn 0
            on { currentMapCell } doReturn hyrule.getMapCell(room)
            on { link } doReturn FramePoint(100, 80)
        }
    }

    private fun framesTheStepRuns(step: Step, room: MapLoc, expected: MapLoc, mode: Int = 5): Int {
        val stay = StayInCurrentMapCell(MoveHistoryAction(step, Step()))
        // walking back needs a whole game state, so the first frame of it ends the count
        repeat(100) { runCatching { stay.nextStep(linkIn(room, expected, mode)) }.onFailure { return step.asked } }
        return step.asked
    }

    @Test
    fun `a step runs in its own room`() {
        framesTheStepRuns(Step(going = 95), room = 111, expected = 111) shouldBe 100
    }

    @Test
    fun `a step that goes to the room above does nothing in the room below`() {
        framesTheStepRuns(Step(going = 95), room = 127, expected = 111) shouldBe 0
    }

    @Test
    fun `a step has time to arrive in the room it goes to`() {
        framesTheStepRuns(Step(going = 95), room = 95, expected = 111) shouldBe 69
    }

    @Test
    fun `a step that fetches something from a cellar runs in the cellar`() {
        framesTheStepRuns(Step(going = 50), room = 96, expected = 50, mode = 9) shouldBe 69
        framesTheStepRuns(Step(going = 50), room = 96, expected = 50, mode = 16) shouldBe 69
    }

    @Test
    fun `a step without a destination keeps the wait`() {
        framesTheStepRuns(Step(), room = 127, expected = 111) shouldBe 69
    }

    private class Go(override val actionLoc: MapLoc) : Action {
        var done = false
        override fun complete(state: MapLocationState) = done
        override fun nextStep(state: MapLocationState) = GamePad.None
    }

    @Test
    fun `a sequence there and back goes to the room of the step it is at`() {
        val there = Go(95)
        val sequence = OrderedActionSequence(listOf(there, Go(111)), restartWhenDone = false)

        sequence.actionLoc shouldBe 95
        sequence.nextStep(linkIn(room = 111, expected = 111))
        sequence.actionLoc shouldBe 95
        there.done = true
        sequence.nextStep(linkIn(room = 95, expected = 95))
        sequence.actionLoc shouldBe 111
    }
}
