package bot.state.oam

import io.kotest.matchers.shouldBe
import org.junit.Test

class BouncedShotTest {
    @Test
    fun `a shot bouncing off the shield is harmless`() {
        EnemyObjectTypes.isBouncedShot(EnemyObjectTypes.monsterShot58, 0x30) shouldBe true
        EnemyObjectTypes.isBouncedShot(EnemyObjectTypes.flyingRock, 0x30) shouldBe true
        EnemyObjectTypes.isBouncedShot(EnemyObjectTypes.arrow, 0x30) shouldBe true
    }

    @Test
    fun `a flying shot still counts`() {
        EnemyObjectTypes.isBouncedShot(EnemyObjectTypes.monsterShot58, 0x10) shouldBe false
        EnemyObjectTypes.isBouncedShot(EnemyObjectTypes.arrow, 0x10) shouldBe false
    }

    @Test
    fun `boomerangs and enemies in the same state are not shots that bounced`() {
        EnemyObjectTypes.isBouncedShot(EnemyObjectTypes.boomerang, 0x30) shouldBe false
        EnemyObjectTypes.isBouncedShot(EnemyObjectTypes.wizzrobeRed, 0x30) shouldBe false
    }
}
