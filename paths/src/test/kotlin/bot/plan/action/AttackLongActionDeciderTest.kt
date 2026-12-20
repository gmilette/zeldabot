package bot.plan.action

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.justRightEndBottom
import bot.state.justRightFourth
import bot.state.map.Direction
import bot.state.map.MapConstants
import io.kotest.matchers.shouldBe
import org.junit.Test
import util.Geom


class AttackLongActionDeciderTest {
    @Test
    fun `long attack right`() {
        val rect = AttackLongActionDecider.swordRectangle(FramePoint(0, 0), FramePoint(200, 0), Direction.Right)
        rect.intersect(FramePoint(100, 0).toRect()) shouldBe true
    }

    @Test
    fun `long attack up`() {
        val enemy = FramePoint(106, 50).justRightFourth
        val rect = AttackLongActionDecider.swordRectangle(FramePoint(100, 100), FramePoint(100, 0), Direction.Up)
        rect.intersect(enemy.toRect()) shouldBe true
    }

    private val link = FramePoint(100, 100)
    private val rayRight = AttackLongActionDecider.swordRectangle(link, FramePoint(240, 100), Direction.Right)
    private val target = Agent(point = FramePoint(180, 100), state = EnemyState.Alive)
    private val stunned = Agent(point = FramePoint(140, 100), state = EnemyState.Alive, stunnedLeft = 10)

    @Test
    fun `nearest hit is the target when nothing is in front of it`() {
        AttackLongActionDecider.nearestHit(rayRight, link, listOf(target)) shouldBe target
    }

    @Test
    fun `stunned enemy in front of the target is hit first`() {
        AttackLongActionDecider.nearestHit(rayRight, link, listOf(target, stunned)) shouldBe stunned
    }

    @Test
    fun `target in front of a stunned enemy is hit first`() {
        val stunnedBehind = stunned.copy(point = FramePoint(220, 100))
        AttackLongActionDecider.nearestHit(rayRight, link, listOf(stunnedBehind, target)) shouldBe target
    }

    @Test
    fun `enemy outside the band does not block`() {
        val offBand = stunned.copy(point = FramePoint(140, 130))
        AttackLongActionDecider.nearestHit(rayRight, link, listOf(offBand, target)) shouldBe target
    }

    @Test
    fun `enemy behind link does not block`() {
        val behindLink = stunned.copy(point = FramePoint(60, 100))
        AttackLongActionDecider.nearestHit(rayRight, link, listOf(behindLink, target)) shouldBe target
    }

    @Test
    fun `nothing in the band is no hit`() {
        val offBand = target.copy(point = FramePoint(180, 130))
        AttackLongActionDecider.nearestHit(rayRight, link, listOf(offBand)) shouldBe null
    }

    private fun FramePoint.toRect(size: Int = MapConstants.oneGrid): Geom.Rectangle =
        Geom.Rectangle(this, this.justRightEndBottom)
}