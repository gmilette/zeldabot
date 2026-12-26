package bot.plan.action

import io.kotest.matchers.shouldBe
import org.junit.Test

class BombThenMoveTest {
    @Test
    fun `stepping back out of the room before bombing is a slip`() {
        slippedInto(at = 39, room = 23, next = 7) shouldBe true
    }

    @Test
    fun `being in the room to bomb or in the room behind the wall is not`() {
        slippedInto(at = 23, room = 23, next = 7) shouldBe false
        slippedInto(at = 7, room = 23, next = 7) shouldBe false
    }

    @Test
    fun `a room that is no neighbour, like the entrance after a wallmaster, is not`() {
        slippedInto(at = 118, room = 23, next = 7) shouldBe false
        slippedInto(at = 39, room = null, next = 7) shouldBe false
    }
}
