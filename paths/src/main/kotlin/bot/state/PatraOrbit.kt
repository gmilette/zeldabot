package bot.state

import bot.state.oam.EnemyObjectTypes

/**
 * The track on which Patra's small eyes circle, with the arithmetic of DecreaseObjectAngle and RotateObjectLocation in
 * the game. The angle runs from 0 to 32 and counts down, 24 is above Patra, and the eye moves up to 4 pixels per frame.
 */
class PatraOrbit private constructor(private val track: List<Moved>, private val at: Int) {
    /** distance from the start, in 256ths of a pixel */
    private data class Moved(val x: Int, val y: Int)

    /**
     * @param angle in 256ths
     * @param wide Patra changes between two shapes: a round and a flat ring, or a large and a small ring
     */
    constructor(type: Int, angle: Int, wide: Boolean) : this(track(type, angle, wide), 0)

    fun after(frames: Int): PatraOrbit = PatraOrbit(track, at + frames)

    fun move(from: FramePoint, frames: Int): FramePoint {
        val start = movedAfter(at)
        val end = movedAfter(at + frames)
        return FramePoint(from.x + (end.x - start.x) / FRACTION, from.y + (end.y - start.y) / FRACTION, from.direction)
    }

    private fun movedAfter(frame: Int): Moved = track[frame.coerceIn(0, FRAMES_AHEAD)]

    private companion object {
        const val FRACTION = 256
        const val FULL_TURN = 32 * FRACTION
        const val FRAMES_AHEAD = 128
        const val SPEED = 0x20
        const val FAST_BITS = 6
        const val SLOW_BITS = 5
        val sines = intArrayOf(0x00, 0x18, 0x30, 0x47, 0x5A, 0x6A, 0x76, 0x7D, 0x80, 0x7D, 0x76, 0x6A, 0x5A, 0x47, 0x30, 0x18)

        /** how far the eye has moved after each frame */
        fun track(type: Int, startAngle: Int, wide: Boolean): List<Moved> {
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
                Moved(x, y)
            }
        }

        private fun step(angle: Int, bits: Int): Int = (sines[angle and 0xF] shr (8 - bits)) * SPEED
    }
}
