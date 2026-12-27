package bot.plan

import bot.state.map.Hyrule
import io.kotest.matchers.shouldBe
import org.junit.Test

class BombedWallTest {
    private val steps by lazy {
        val hyrule = Hyrule()
        ZeldaPlan.makeMasterPlan(hyrule, hyrule.mapCellsObject, hyrule.levelMap).segments.flatMap { it.plan }
    }

    @Test
    fun `every bombed overworld wall is entered right after the bomb`() {
        val walls = steps.indices.filter { steps[it].name.contains("ReBomb") }
        walls.map { steps[it - 1].name.startsWith("Bomb (") }.distinct() shouldBe listOf(true)
        walls.map { at -> steps.take(at).last { it.actionLoc >= 0 }.actionLoc }.toSet() shouldBe
            setOf(123, 44, 45, 103, 113, 51, 5)
    }
}
