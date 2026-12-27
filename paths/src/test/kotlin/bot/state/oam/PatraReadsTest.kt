package bot.state.oam

import bot.state.Addresses
import io.kotest.matchers.shouldBe
import nintaco.api.API
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

class PatraReadsTest {
    private val noSprites = (0 until 64).associate { 0x0200 + it * 4 to 0xF8 }

    private fun twoEnemies(type: Int): API {
        val memory = noSprites + listOf(1 to 64, 2 to 160).flatMap { (slot, x) ->
            val sprite = 0x0200 + slot * 16
            listOf(
                Addresses.More.objType[slot] to type,
                Addresses.ememiesX[slot] to x,
                Addresses.ememiesY[slot] to 141,
                sprite to 141, sprite + 1 to 0xb4, sprite + 2 to 2, sprite + 3 to x
            )
        }
        return mock { on { readCPU(any()) } doAnswer { memory[it.getArgument<Int>(0)] ?: 0 } }
    }

    @Test
    fun `the shape of the ring is read once for all small eyes`() {
        val api = twoEnemies(EnemyObjectTypes.patraChild1)
        OamStateReasoner(isOverworld = false, api = api).agents().count { it.orbit != null } shouldBe 2
        verify(api, times(1)).readCPU(Addresses.More.patraManeuver)
    }

    @Test
    fun `nothing about patra is read in other rooms`() {
        val api = twoEnemies(EnemyObjectTypes.stalfos)
        OamStateReasoner(isOverworld = false, api = api).agents().count { it.orbit != null } shouldBe 0
        verify(api, never()).readCPU(Addresses.More.patraManeuver)
        verify(api, never()).readCPU(Addresses.More.objAngleWhole + 1 + 1)
    }
}
