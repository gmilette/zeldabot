package bot.state.oam

import bot.state.Addresses
import bot.state.Agent
import bot.state.EnemyState
import io.kotest.matchers.shouldBe
import nintaco.api.API
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class UndrawnWizzrobeTest {
    private val slot = 2
    private val noSprites = (0 until 64).associate { 0x0200 + it * 4 to 0xF8 }

    private fun game(type: Int, state: Int = 0, metastate: Int = 0, sprites: Map<Int, Int> = noSprites): API {
        val memory = sprites + mapOf(
            Addresses.More.objType[slot] to type,
            Addresses.ememiesX[slot] to 96,
            Addresses.ememiesY[slot] to 141,
            Addresses.More.objState + 1 + slot to state,
            Addresses.More.objMetastate.first() + 1 + slot to metastate
        )
        return mock { on { readCPU(any()) } doAnswer { memory[it.getArgument<Int>(0)] ?: 0 } }
    }

    private fun wizzrobes(api: API): List<Agent> =
        OamStateReasoner(isOverworld = false, api = api).agents().filter { it.type in EnemyObjectTypes.wizzrobes }

    @Test
    fun `a wizzrobe that appears stays an enemy on the frames it is not drawn`() {
        val found = wizzrobes(game(EnemyObjectTypes.wizzrobeRed, state = 0xE0))
        found.size shouldBe 1
        found.first().state shouldBe EnemyState.Alive
        found.first().x shouldBe 96
        found.first().slot shouldBe slot
    }

    @Test
    fun `a wizzrobe that teleported away is not an enemy`() {
        wizzrobes(game(EnemyObjectTypes.wizzrobeRed, state = 0x3F)).size shouldBe 0
        wizzrobes(game(EnemyObjectTypes.wizzrobeRed, state = 0)).size shouldBe 0
        wizzrobes(game(EnemyObjectTypes.wizzrobeRed, state = 0x40)).size shouldBe 1
    }

    @Test
    fun `the walking wizzrobe is never gone`() {
        wizzrobes(game(EnemyObjectTypes.wizzrobeBlue)).size shouldBe 1
    }

    @Test
    fun `a dying wizzrobe is not an enemy`() {
        wizzrobes(game(EnemyObjectTypes.wizzrobeRed, state = 0xE0, metastate = 0x11)).size shouldBe 0
        wizzrobes(game(EnemyObjectTypes.wizzrobeBlue, metastate = 0x11)).size shouldBe 0
    }

    @Test
    fun `a drawn wizzrobe is counted once and costs no extra read`() {
        val drawn = noSprites + mapOf(0x0200 to 141, 0x0201 to 0xb4, 0x0202 to 2, 0x0203 to 96)
        val api = game(EnemyObjectTypes.wizzrobeRed, state = 0xE0, sprites = drawn)
        wizzrobes(api).size shouldBe 1
        verify(api, never()).readCPU(Addresses.More.objMetastate.first() + 1 + slot)
        verify(api, never()).readCPU(Addresses.More.objState + 1 + slot)
    }

    @Test
    fun `other enemies that are not drawn are left out`() {
        val api = game(EnemyObjectTypes.keeseBlue, state = 0xE0)
        OamStateReasoner(isOverworld = false, api = api).agents().size shouldBe 0
        verify(api, never()).readCPU(Addresses.More.objMetastate.first() + 1 + slot)
    }
}
