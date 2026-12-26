package bot.plan.action

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.GamePad
import bot.state.StunCycleDetector
import bot.state.map.Direction
import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.shouldBe
import org.junit.Test
import kotlin.math.abs

/** an enemy that stands still, so that only the reach of the sword counts */
class SwordReachTest {
    private val link = FramePoint(120, 80)
    private val clock = StunCycleDetector.UNKNOWN.copy(clockActive = true)

    // CheckMonsterSwordCollision in the game: offset of the sword to link, middle of the sword, distance allowed
    private fun hitsInGame(dir: Direction, dx: Int, dy: Int, halfWidth: Boolean): Boolean {
        val enemyX = dx + if (halfWidth) 4 else 8
        val enemyY = dy + 8
        return when (dir) {
            Direction.Up -> abs(enemyX - (-1 + 6)) < 12 && abs(enemyY - (-10 + 8)) < 16
            Direction.Down -> abs(enemyX - (1 + 6)) < 12 && abs(enemyY - (13 + 8)) < 16
            Direction.Left -> abs(enemyX - (-11 + 8)) < 16 && abs(enemyY - (3 + 6)) < 12
            Direction.Right -> abs(enemyX - (11 + 8)) < 16 && abs(enemyY - (3 + 6)) < 12
            Direction.None -> false
        }
    }

    private fun swings(dir: Direction, dx: Int, dy: Int, halfWidth: Boolean): Boolean {
        val enemy = Agent(
            point = FramePoint(link.x + dx, link.y + dy, Direction.Down), dir = Direction.Down,
            state = EnemyState.Alive, type = EnemyObjectTypes.stalfos, isHalfWidth = halfWidth
        )
        return AttackActionDecider.inRangeOf(dir, link, listOf(enemy), useB = false, stunCycle = clock, faceEnemy = false) == GamePad.A
    }

    private fun wastedSwings(halfWidth: Boolean) =
        Direction.entries.filter { it != Direction.None }.flatMap { dir ->
            (-32..32).flatMap { dx -> (-32..32).map { dy -> Triple(dir, dx, dy) } }
        }.filter { (dir, dx, dy) -> swings(dir, dx, dy, halfWidth) && !hitsInGame(dir, dx, dy, halfWidth) }

    @Test
    fun `every swing at a standing enemy hits it`() {
        wastedSwings(halfWidth = false) shouldBe emptyList()
    }

    @Test
    fun `every swing at a standing narrow enemy hits it`() {
        wastedSwings(halfWidth = true) shouldBe emptyList()
    }

    @Test
    fun `upwards the sword reaches further to the left than to the right`() {
        swings(Direction.Up, 8, -14, halfWidth = false) shouldBe true
        swings(Direction.Up, 10, -14, halfWidth = false) shouldBe false
        swings(Direction.Up, -14, -14, halfWidth = false) shouldBe true
        swings(Direction.Up, -15, -14, halfWidth = false) shouldBe false
    }
}
