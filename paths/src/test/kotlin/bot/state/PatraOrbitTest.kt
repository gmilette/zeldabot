package bot.state

import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test
import kotlin.math.abs

class PatraOrbitTest {
    /** RotateObjectLocation and DecreaseObjectAngle, with the bytes of the game */
    private class Eye(val type: Int, var x: Int, var y: Int, private var fine: Int, val bitsX: Int, val bitsY: Int) {
        private val sines = intArrayOf(0x00, 0x18, 0x30, 0x47, 0x5A, 0x6A, 0x76, 0x7D, 0x80, 0x7D, 0x76, 0x6A, 0x5A, 0x47, 0x30, 0x18)
        private var fineX = x * 256
        private var fineY = y * 256
        private val angle: Int get() = fine / 256

        private fun step(sine: Int, bits: Int) = (sine shr (8 - bits)) * 0x20

        fun frame() {
            fine = (fine - if (type == EnemyObjectTypes.patraChild1) 0x70 else 0x60).mod(32 * 256)
            val stepX = step(sines[angle and 0xF], bitsX)
            fineX += if (angle and 0x18 >= 0x10) -stepX else stepX
            val stepY = step(sines[(angle + 8) and 0xF], bitsY)
            fineY += if ((angle - 8) and 0x18 >= 0x10) -stepY else stepY
            x = fineX / 256
            y = fineY / 256
        }
    }

    private fun largestError(type: Int, wide: Boolean, bitsX: Int, bitsY: Int, frames: Int): Int =
        (0 until 32 * 256 step 64).maxOf { angle ->
            val eye = Eye(type, 128, 96, angle, bitsX, bitsY)
            val orbit = PatraOrbit(type, { angle }, lazy { wide })
            val predicted = orbit.move(FramePoint(128, 96), frames)
            repeat(frames) { eye.frame() }
            maxOf(abs(predicted.x - eye.x), abs(predicted.y - eye.y))
        }

    @Test
    fun `small eyes are predicted on all four rings of the game`() {
        for (frames in listOf(5, 11, 24, 48)) {
            largestError(EnemyObjectTypes.patraChild1, wide = true, bitsX = 6, bitsY = 6, frames) shouldBeLessThanOrEqual 1
            largestError(EnemyObjectTypes.patraChild1, wide = false, bitsX = 6, bitsY = 5, frames) shouldBeLessThanOrEqual 1
            largestError(EnemyObjectTypes.patraChild2, wide = false, bitsX = 5, bitsY = 5, frames) shouldBeLessThanOrEqual 1
            largestError(EnemyObjectTypes.patraChild2, wide = true, bitsX = 6, bitsY = 6, frames) shouldBeLessThanOrEqual 1
        }
    }

    @Test
    fun `the eye above patra goes left and is back after one turn`() {
        val orbit = PatraOrbit(EnemyObjectTypes.patraChild1, { 24 * 256 }, lazy { true })
        val top = FramePoint(128, 52)
        (orbit.move(top, 6).x < 110) shouldBe true
        val round = orbit.move(top, 73)
        maxOf(abs(round.x - top.x), abs(round.y - top.y)) shouldBeLessThanOrEqual 2
    }

    @Test
    fun `two short predictions are as good as a long one`() {
        val eye = Agent(point = FramePoint(128, 52), type = EnemyObjectTypes.patraChild1, orbit = PatraOrbit(EnemyObjectTypes.patraChild1, { 24 * 256 }, lazy { true }))
        val once = MovementPrediction.progress(eye, 20).point
        val twice = MovementPrediction.progress(MovementPrediction.progress(eye, 12), 8).point
        maxOf(abs(once.x - twice.x), abs(once.y - twice.y)) shouldBeLessThanOrEqual 1
    }

    @Test
    fun `the angle is only read when it is needed`() {
        var reads = 0
        val orbit = PatraOrbit(EnemyObjectTypes.patraChild1, { reads++; 24 * 256 }, lazy { true })
        reads shouldBe 0
        repeat(5) { orbit.after(it).move(FramePoint(128, 52), 5) }
        reads shouldBe 1
    }

    @Test
    fun `other enemies are predicted as before`() {
        val stalfos = Agent(point = FramePoint(100, 80, bot.state.map.Direction.Right), dir = bot.state.map.Direction.Right, type = EnemyObjectTypes.stalfos, state = EnemyState.Alive)
        MovementPrediction.pointsWhileSwordOut(stalfos, StunCycleDetector.UNKNOWN).size shouldBe 1
        MovementPrediction.progress(stalfos, 10).point shouldBe FramePoint(105, 80)
    }
}
