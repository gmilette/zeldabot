package bot.state.oam

import io.kotest.matchers.shouldBe
import org.junit.Test
import kotlin.test.assertTrue

class MonstersTest {
    @Test
    fun `test mummy`() {
//        Monsters.damaged(0xa4 to 2) shouldBe true
    }

    @Test
    fun `test moblin`() {
        Monsters.damaged(level = 0, 0xf2 to 43) shouldBe false
    }

    @Test
    // these this
    fun `test mummy in level 1`() {
        val a = Monsters.lookup(9)[circleMonster]?.affectedByBoomerang
        println("AAA $a")
    }

    @Test
    fun `an arrow kills the gohma by its open eye in both levels that have one`() {
        for (level in listOf(6, 8)) {
            for (eye in listOf(spiderHeadOpen, spiderHeadOpening)) {
                Monsters.lookup(level)[eye]?.arrowKillable shouldBe true
                Monsters.lookup(level)[eye]?.affectedByBoomerang shouldBe false
            }
        }
    }

    @Test
    fun `the patra with the same tiles stays immune in level 9`() {
        Monsters.lookup(9)[spiderHeadOpen]?.arrowKillable shouldBe false
        Monsters.lookup(9)[spiderHeadOpen]?.affectedByBoomerang shouldBe false
    }
}
