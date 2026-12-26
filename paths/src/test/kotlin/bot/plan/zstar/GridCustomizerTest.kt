package bot.plan.zstar

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.map.Direction
import bot.state.map.MovingDirection
import bot.state.pointsWithAgent
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.junit.Test
import util.CostMap

class GridCustomizerTest {

    private val baseCost = 1

    private fun flatMap(): CostMap = CostMap((0 until 168).map { IntArray(256) { baseCost } })

    @Test
    fun `projectile in-front cells get enemy cost at every progress step`() {
        val projectile = Agent(
            point = FramePoint(64, 64, Direction.Down),
            dir = Direction.Down,
            state = EnemyState.Projectile,
            moving = MovingDirection.Down
        )
        val param = ZStar.ZRouteParam(
            start = FramePoint(8, 8),
            targets = emptyList(),
            projectiles = listOf(projectile).pointsWithAgent
        )
        val onlyCoveredByInFront = FramePoint(64, 88)

        val sequence = GridCustomizer(flatMap()).progressedGrids(param, maxProgressionFrames = 4)

        sequence.costAt(0).get(onlyCoveredByInFront) shouldBeGreaterThan baseCost
        sequence.costAt(4).get(onlyCoveredByInFront) shouldBeGreaterThan baseCost
    }

    private fun walkingCostAt(enemy: FramePoint, stunnedLeft: Int): Int {
        val agent = Agent(point = enemy, dir = Direction.Down, state = EnemyState.Alive, type = 0x12, stunnedLeft = stunnedLeft)
        val param = ZStar.ZRouteParam(start = FramePoint(64, 32), targets = emptyList(), enemies = listOf(agent).pointsWithAgent)
        return GridCustomizer(flatMap()).customize(param).get(enemy)
    }

    @Test
    fun `link walks past an enemy that stays stunned long enough`() {
        walkingCostAt(FramePoint(64, 64, Direction.Down), stunnedLeft = 16) shouldBe baseCost
    }

    @Test
    fun `link walks around an enemy that wakes up before he has passed it`() {
        walkingCostAt(FramePoint(64, 64, Direction.Down), stunnedLeft = 5) shouldBeGreaterThan baseCost
        walkingCostAt(FramePoint(64, 64, Direction.Down), stunnedLeft = 0) shouldBeGreaterThan baseCost
    }

    private fun attackSearchCostAt(point: FramePoint, stunnedLeft: Int, frame: Int): Int {
        val agent = Agent(point = FramePoint(64, 64, Direction.Down), dir = Direction.Down, state = EnemyState.Alive, type = 0x12, tile = 0xAC, stunnedLeft = stunnedLeft)
        val param = ZStar.ZRouteParam(start = FramePoint(8, 8), targets = emptyList(), enemies = listOf(agent).pointsWithAgent)
        return GridCustomizer(flatMap()).progressedGrids(param, maxProgressionFrames = frame).costAt(frame).get(point)
    }

    private val rightBelow = FramePoint(64, 80)
    private val touching = FramePoint(64, 72)

    @Test
    fun `link may stand right in front of a stunned enemy but not in it`() {
        attackSearchCostAt(rightBelow, stunnedLeft = 6, frame = 20) shouldBe baseCost
        attackSearchCostAt(touching, stunnedLeft = 6, frame = 20) shouldBeGreaterThan baseCost
    }

    @Test
    fun `right in front of an enemy is dangerous once the stun ends`() {
        attackSearchCostAt(rightBelow, stunnedLeft = 2, frame = 20) shouldBeGreaterThan baseCost
        attackSearchCostAt(rightBelow, stunnedLeft = 0, frame = 0) shouldBeGreaterThan baseCost
    }
}
