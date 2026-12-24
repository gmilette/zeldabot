package bot.plan.zstar

import bot.plan.InLocations.Push
import bot.plan.InLocations.StairsLocation
import bot.plan.action.RouteTo
import bot.state.FramePoint
import bot.state.map.Hyrule
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Test

class MovedBlockRouteTest {
    private val cell = Hyrule().levelMap.cell(7, 13)
    private val stairs = StairsLocation.corner.point

    private fun route(start: FramePoint, block: FramePoint): List<FramePoint> =
        cell.zstar.route(
            ZStar.ZRouteParam(
                start = start,
                targets = listOf(stairs),
                rParam = RouteTo.RoutingParamCommon(
                    forcePassable = listOf(Push.right.point),
                    forceImpassable = listOf(block)
                )
            )
        )

    @Test
    fun `link walks around the room when the block closes the way to the stairs`() {
        val route = route(start = FramePoint(185, 80), block = FramePoint(208, 80))

        route.last() shouldBe stairs
        route.size shouldBeGreaterThan 300
    }

    @Test
    fun `link walks straight up when the block went the other way`() {
        val route = route(start = FramePoint(197, 80), block = FramePoint(176, 80))

        route.last() shouldBe stairs
        route.size shouldBeLessThan 80
    }
}
