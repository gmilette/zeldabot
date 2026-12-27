package bot.plan.action

import bot.state.Agent
import bot.state.EnemyState
import bot.state.FramePoint
import bot.state.FrameState
import bot.state.GamePad
import bot.state.Inventory
import bot.state.MapLocationState
import bot.state.map.Direction
import bot.state.map.Hyrule
import bot.state.map.pointModifier
import bot.state.oam.EnemyObjectTypes
import io.kotest.matchers.shouldBe
import nintaco.api.API
import org.junit.Test
import java.lang.reflect.Proxy

/** link walks through a room of the game towards an enemy that the clock has stopped */
class FrozenEnemyTest {
    private val fullHearts = 0x55
    private val hurt = 0x53
    private val clock = 0x066C
    private val hearts = 0x066F
    private val halfHeart = 0x0670
    private val reads = mutableMapOf<Int, Int>()

    private val api = Proxy.newProxyInstance(API::class.java.classLoader, arrayOf(API::class.java)) { _, method, args ->
        val value = (args?.firstOrNull() as? Int)?.let { reads[it] } ?: 0
        when (method.returnType) {
            Int::class.javaPrimitiveType -> value
            Boolean::class.javaPrimitiveType -> value != 0
            else -> null
        }
    } as API

    private fun framesUntilAttack(
        level: Int, room: Int, enemyAt: FramePoint, from: FramePoint, heartByte: Int,
        type: Int = EnemyObjectTypes.stalfos, tile: Int = 0
    ): Int? {
        reads.putAll(mapOf(clock to 1, hearts to heartByte, halfHeart to 0xFF))
        val cell = hyrule.levelMap.cell(level, room)
        val enemy = Agent(
            index = 1, slot = 1, point = enemyAt, dir = enemyAt.direction!!, state = EnemyState.Alive,
            hp = 1, maxHp = 1, type = type, tile = tile
        )
        var link = Agent(point = from, dir = Direction.Up)
        fun frame(number: Int) =
            FrameState(api, number, listOf(enemy), emptyList(), emptyList(), level, room, link, null, Inventory(api))

        val state = MapLocationState(hyrule = hyrule, frameState = frame(0))
        state.currentMapCell = cell
        val routeTo = RouteTo()
        for (number in 0 until 300) {
            state.frameState = frame(number)
            val pad = routeTo.routeTo(state, listOf(enemyAt), RouteTo.RouteParam(breadthFirst = true))
            if (pad == GamePad.A || pad == GamePad.B) return number
            val dir = pad.toDirection()
            val next = dir.pointModifier(1)(link.point)
            val moved = if (cell.walking.passableAndWithin(next)) FramePoint(next.x, next.y) else link.point
            link = link.copy(point = moved, dir = dir)
        }
        return null
    }

    private fun attacks(level: Int, room: Int, enemyAt: FramePoint, from: FramePoint, heartByte: Int) =
        framesUntilAttack(level, room, enemyAt, from, heartByte) != null

    @Test
    fun `link does not count on a frozen enemy walking into his sword`() {
        attacks(2, 30, FramePoint(133, 32, Direction.Right), FramePoint(144, 80), hurt) shouldBe true
        attacks(2, 30, FramePoint(133, 32, Direction.Right), FramePoint(144, 80), fullHearts) shouldBe true
    }

    @Test
    fun `where link stands does not decide from where he can shoot`() {
        attacks(2, 30, FramePoint(73, 32, Direction.Right), FramePoint(128, 128), fullHearts) shouldBe true
        attacks(2, 30, FramePoint(178, 64, Direction.Left), FramePoint(144, 112), fullHearts) shouldBe true
    }

    @Test
    fun `a frozen enemy is never too close to attack`() {
        attacks(4, 49, FramePoint(160, 63, Direction.Up), FramePoint(112, 32), hurt) shouldBe true
        attacks(4, 49, FramePoint(80, 96, Direction.Down), FramePoint(112, 48), hurt) shouldBe true
    }

    @Test
    fun `link can attack a goriya in his row that looks up or down`() {
        for (looks in listOf(Direction.Up, Direction.Down)) {
            for (from in listOf(FramePoint(96, 32), FramePoint(96, 40))) {
                val frames = framesUntilAttack(
                    2, 30, FramePoint(208, 32, looks), from, fullHearts, EnemyObjectTypes.goriyaRed, tile = 0xb4
                )
                (frames != null) shouldBe true
            }
        }
    }

    companion object {
        private val hyrule by lazy { Hyrule() }
    }
}
