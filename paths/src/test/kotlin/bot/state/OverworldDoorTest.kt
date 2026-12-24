package bot.state

import io.kotest.matchers.shouldBe
import org.junit.Test

class OverworldDoorTest {
    private val stairs = FramePoint(64, 64)
    private val door = OverworldDoor()

    @Test
    fun `remembers where link went in, for that room only`() {
        door.update(gameMode = 5, room = 52, link = FramePoint(64, 60))
        door.inRoom(52) shouldBe null
        door.update(gameMode = 16, room = 52, link = stairs)
        door.update(gameMode = 11, room = 52, link = FramePoint(112, 146))
        door.inRoom(52) shouldBe stairs
        door.inRoom(68) shouldBe null
    }
}
