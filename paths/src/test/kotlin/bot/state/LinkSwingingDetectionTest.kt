package bot.state

import io.kotest.matchers.shouldBe
import org.junit.Test

class LinkSwingingDetectionTest {
    @Test
    fun `link can walk while the sword is put away`() {
        LinkSwingingDetection.canWalkAgain(linkState = 0, swordState = 4) shouldBe true
        LinkSwingingDetection.canWalkAgain(linkState = 0, swordState = 5) shouldBe true
    }

    @Test
    fun `link cannot walk during the swing`() {
        LinkSwingingDetection.canWalkAgain(linkState = 0x11, swordState = 2) shouldBe false
        LinkSwingingDetection.canWalkAgain(linkState = 0x31, swordState = 3) shouldBe false
    }

    @Test
    fun `without a swing there is nothing to walk away from`() {
        LinkSwingingDetection.canWalkAgain(linkState = 0, swordState = 0) shouldBe false
    }
}
