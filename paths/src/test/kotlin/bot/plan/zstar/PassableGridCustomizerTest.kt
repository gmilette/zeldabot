package bot.plan.zstar

import bot.plan.action.RouteTo
import bot.state.FramePoint
import io.kotest.matchers.shouldBe
import org.junit.Test
import util.Map2d

class PassableGridCustomizerTest {
    private val block = FramePoint(208, 80)

    private fun finderFor(start: FramePoint, blocks: List<FramePoint> = listOf(block)): NeighborFinder {
        val open = Map2d((0 until 168).map { MutableList(256) { true } })
        val finder = NeighborFinder(open)
        val param = ZStar.ZRouteParam(
            start = start,
            targets = emptyList(),
            rParam = RouteTo.RoutingParamCommon(forceImpassable = blocks)
        )
        finder.passable = PassableGridCustomizer(open, finder).customizePassable(param)
        return finder
    }

    @Test
    fun `a moved block stops link from the side and from above`() {
        val finder = finderFor(FramePoint(185, 80))

        finder.passableAndWithin(FramePoint(192, 72)) shouldBe true
        finder.passableAndWithin(FramePoint(193, 72)) shouldBe false
        finder.passableAndWithin(FramePoint(208, 64)) shouldBe true
        finder.passableAndWithin(FramePoint(208, 65)) shouldBe false
    }

    @Test
    fun `link can still stand half a grid into the block from below`() {
        val finder = finderFor(FramePoint(208, 88))

        finder.passableAndWithin(FramePoint(208, 88)) shouldBe true
        finder.passableAndWithin(FramePoint(208, 87)) shouldBe false
    }

    @Test
    fun `link can walk out when he overlaps the block`() {
        finderFor(FramePoint(200, 80)).passableAndWithin(FramePoint(200, 80)) shouldBe true
    }

    @Test
    fun `nothing is blocked without a moved block`() {
        finderFor(FramePoint(185, 80), blocks = emptyList()).passableAndWithin(FramePoint(200, 80)) shouldBe true
    }
}
