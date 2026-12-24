package bot.plan.action

import bot.state.GamePad
import bot.state.MapLocationState

/** steps that are all skipped or all done, decided once at the start: halfway through, the reason to go may be gone */
class Detour(private val worthIt: (MapLocationState) -> Boolean) {
    private var skip = false

    val decide: Action = object : Action {
        private var decided = false

        override val monitorEnabled = false

        override fun reset() {
            decided = false
        }

        override fun complete(state: MapLocationState): Boolean = decided

        override fun nextStep(state: MapLocationState): GamePad {
            skip = !worthIt(state)
            decided = true
            return GamePad.None
        }

        override val name = "decide on detour"
    }

    fun step(action: Action): Action = DetourStep(action) { skip }
}

class DetourStep(private val step: Action, private val skip: () -> Boolean) : WrappedAction(step) {
    override val monitorEnabled: Boolean
        get() = step.monitorEnabled

    override val escapeActionEnabled: Boolean
        get() = step.escapeActionEnabled

    override fun complete(state: MapLocationState): Boolean = skip() || super.complete(state)

    // the plan asks a step for one move before it checks whether it is complete, and that could open the item menu
    override fun nextStep(state: MapLocationState): GamePad =
        if (skip()) GamePad.None else super.nextStep(state)
}
