package bot.state

import bot.state.map.MapConstants

object LevelObjectBounds {
    private const val LEFT = 33
    private const val RIGHT = 208
    private const val TOP = 94 - MapConstants.yAdjust
    private const val BOTTOM = 189 - MapConstants.yAdjust

    private const val MAX_STEP_PAST_BOUND = 3
    private const val CONTACT_RANGE = 9
    private const val MIDPOINT = 8
    private const val HALF_WIDTH_MIDPOINT = 4

    const val SAFE_MAX_X = LEFT - MAX_STEP_PAST_BOUND + HALF_WIDTH_MIDPOINT - CONTACT_RANGE - MIDPOINT
    const val SAFE_MIN_X = RIGHT + MAX_STEP_PAST_BOUND + CONTACT_RANGE
    const val SAFE_MAX_Y = TOP - MAX_STEP_PAST_BOUND - CONTACT_RANGE
    const val SAFE_MIN_Y = BOTTOM + MAX_STEP_PAST_BOUND + CONTACT_RANGE
}

fun FramePoint.safeInLevelDoorway(): Boolean =
    x <= LevelObjectBounds.SAFE_MAX_X ||
        x >= LevelObjectBounds.SAFE_MIN_X ||
        y <= LevelObjectBounds.SAFE_MAX_Y ||
        y >= LevelObjectBounds.SAFE_MIN_Y
