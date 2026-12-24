package bot.state

import bot.state.oam.EnemyObjectTypes

/**
 * The track on which Patra's small eyes circle, with the arithmetic of DecreaseObjectAngle and RotateObjectLocation in
 * the game. The angle runs from 0 to 32 and counts down, 24 is above Patra, and the eye moves up to 4 pixels per frame.
 */
class PatraOrbit private constructor(private val track: Lazy<List<Pair<Int, Int>>>, private val at: Int) {
    /**
     * @param readAngle in 256ths
     * @param wide Patra changes between two shapes: a round and a flat ring, or a large and a small ring
     */
    constructor(type: Int, readAngle: () -> Int, wide: Lazy<Boolean>) : this(lazy { track(type, readAngle(), wide.value) }, 0)

    fun after(frames: Int): PatraOrbit = PatraOrbit(track, at + frames)

    fun move(from: FramePoint, frames: Int): FramePoint {
        val (startX, startY) = distance(at)
        val (endX, endY) = distance(at + frames)
        return FramePoint(from.x + (endX - startX) / FRACTION, from.y + (endY - startY) / FRACTION, from.direction)
    }

    private fun distance(frame: Int) = track.value[frame.coerceIn(0, FRAMES_AHEAD)]

    private companion object {
        const val FRACTION = 256
        const val FULL_TURN = 32 * FRACTION
        const val FRAMES_AHEAD = 128
        const val SPEED = 0x20
        const val FAST_BITS = 6
        const val SLOW_BITS = 5
        val sines = intArrayOf(0x00, 0x18, 0x30, 0x47, 0x5A, 0x6A, 0x76, 0x7D, 0x80, 0x7D, 0x76, 0x6A, 0x5A, 0x47, 0x30, 0x18)

        /** distance from the start after each frame, in 256ths of a pixel */
        fun track(type: Int, startAngle: Int, wide: Boolean): List<Pair<Int, Int>> {
            val first = type == EnemyObjectTypes.patraChild1
            val turn = if (first) 0x70 else 0x60
            val bitsX = if (first || wide) FAST_BITS else SLOW_BITS
            val bitsY = if (wide) FAST_BITS else SLOW_BITS
            var angle = startAngle
            var x = 0
            var y = 0
            return List(FRAMES_AHEAD + 1) { frame ->
                if (frame > 0) {
                    angle = (angle - turn).mod(FULL_TURN)
                    val whole = angle / FRACTION
                    val goesLeft = whole >= 16
                    val goesUp = whole < 8 || whole >= 24
                    x += step(whole, bitsX) * if (goesLeft) -1 else 1
                    y += step(whole + 8, bitsY) * if (goesUp) -1 else 1
                }
                x to y
            }
        }

        private fun step(angle: Int, bits: Int): Int = (sines[angle and 0xF] shr (8 - bits)) * SPEED
    }
}
