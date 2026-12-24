package bot.plan.action

import bot.state.Agent
import bot.state.FramePoint
import bot.state.map.Hyrule
import bot.state.oam.EnemyObjectTypes
import bot.state.oam.bigCoin
import bot.state.oam.bomb
import bot.state.oam.fairy
import bot.state.oam.key
import io.kotest.matchers.shouldBe
import org.junit.Test

class LootReachTest {
    private val walking = Hyrule().levelMap.cell(8, 31).walking
    private val outside = FramePoint(112, 120)

    private fun canTake(item: FramePoint, link: FramePoint = outside) = LootReach.canTake(walking, link, item)

    @Test
    fun `an item inside the closed ring of blocks cannot be taken from outside`() {
        canTake(FramePoint(128, 104)) shouldBe false
        canTake(FramePoint(128, 80)) shouldBe false
    }

    @Test
    fun `it can be taken when link is inside the ring`() {
        canTake(FramePoint(128, 104), link = FramePoint(128, 80)) shouldBe true
    }

    @Test
    fun `items in the open part of the room can be taken from anywhere`() {
        canTake(FramePoint(181, 53)) shouldBe true
        canTake(FramePoint(43, 125), link = FramePoint(203, 37)) shouldBe true
    }

    @Test
    fun `an item over the edge of a block can be taken from beside it`() {
        canTake(FramePoint(120, 120)) shouldBe true
    }

    @Test
    fun `when the map says link stands inside a wall nothing is ruled out`() {
        canTake(FramePoint(128, 104), link = FramePoint(8, 8)) shouldBe true
    }

    private fun loot(tile: Int, type: Int) = Agent(point = FramePoint(112, 48), tile = tile, type = type)

    @Test
    fun `an item carried by a living gibdo or a cloud of smoke belongs to the enemy`() {
        LootReach.belongsToEnemy(loot(bomb, EnemyObjectTypes.gibdo)) shouldBe true
        LootReach.belongsToEnemy(loot(0x74, EnemyObjectTypes.rope)) shouldBe true
    }

    @Test
    fun `dropped items, room items, a rupee stash and fairies do not`() {
        LootReach.belongsToEnemy(loot(bomb, EnemyObjectTypes.item)) shouldBe false
        LootReach.belongsToEnemy(loot(key, 0)) shouldBe false
        LootReach.belongsToEnemy(loot(bigCoin, EnemyObjectTypes.rupeeStash)) shouldBe false
        LootReach.belongsToEnemy(loot(fairy, EnemyObjectTypes.pondFairy)) shouldBe false
    }
}
