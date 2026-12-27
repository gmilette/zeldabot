package bot.plan.action

import bot.state.GamePad
import bot.state.MapLocationState
import bot.state.map.Direction
import bot.state.map.toGamePad

/** faces [direction] and presses the item button until the candle fire is there: a press can be lost, or a dodge can turn link */
class LightFire(private val direction: Direction) : Action {
    private var frames = 0
    private var held = 0

    override fun reset() {
        frames = 0
        held = 0
    }

    override fun complete(state: MapLocationState): Boolean =
        state.frameState.inventory.isCandleFireLit || frames >= GIVE_UP

    override fun nextStep(state: MapLocationState): GamePad = next(state.frameState.link.dir)

    internal fun next(linkDir: Direction): GamePad {
        frames++
        if (linkDir != direction) {
            held = 0
            return direction.toGamePad()
        }
        return if (held++ % (HOLD + RELEASE) < HOLD) GamePad.B else GamePad.None
    }

    override val name = "LightFire $direction"

    private companion object {
        const val HOLD = 2
        const val RELEASE = 2
        const val GIVE_UP = 60
    }
}
