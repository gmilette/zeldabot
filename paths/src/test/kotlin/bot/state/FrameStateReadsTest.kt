package bot.state

import bot.state.map.Direction
import nintaco.api.API
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

class FrameStateReadsTest {
    private val api = mock<API> { on { readCPU(any()) } doReturn 0 }

    private fun frame() = FrameState(
        api = api, currentFrame = 1, enemies = emptyList(), enemiesUncombined = emptyList(), enemiesRaw = emptyList(),
        level = 0, mapLoc = 103, link = Agent(point = FramePoint(64, 64), dir = Direction.Down), ladder = null, inventory = Inventory(api)
    )

    @Test
    fun `everything that asks about the swing shares one read of each byte`() {
        val frame = frame()
        repeat(3) {
            frame.linkDoingAnAttack()
            frame.canWalkAfterSwing
            frame.standsStillToSwing
        }
        verify(api, times(1)).readCPU(Addresses.More.swordState)
    }

    @Test
    fun `the cave flag is read only when asked for, and once`() {
        val frame = frame()
        verify(api, never()).readCPU(Addresses.overworldFlags + 103)
        repeat(3) { frame.isCaveEmpty }
        verify(api, times(1)).readCPU(Addresses.overworldFlags + 103)
    }
}
