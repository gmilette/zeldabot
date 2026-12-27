package bot.plan.action

import KillHandsLevel7Data
import bot.state.*
import bot.state.map.Direction
import bot.plan.action.NavUtil.directionToDir
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Test

class RoomTrailTest {
    private val trail = KillHandsLevel7Data.trail

    @Test
    fun `leads from the entrance to the hands`() {
        generateSequence(121) { trail.nextAfter(it) }.last() shouldBe KillHandsLevel7Data.mapLoc
    }

    @Test
    fun `every step goes to a neighbouring room`() {
        generateSequence(121) { trail.nextAfter(it) }.zipWithNext().forEach { (from, to) ->
            from.directionToDir(to) shouldNotBe Direction.None
        }
    }

    @Test
    fun `goes back in from the room next door`() {
        trail.nextAfter(KillHandsLevel7Data.leftMap) shouldBe KillHandsLevel7Data.mapLoc
    }

    @Test
    fun `has no next room at the end or off the trail`() {
        trail.nextAfter(KillHandsLevel7Data.mapLoc) shouldBe null
        trail.nextAfter(41) shouldBe null
        (KillHandsLevel7Data.mapLoc in trail) shouldBe false
    }
}
