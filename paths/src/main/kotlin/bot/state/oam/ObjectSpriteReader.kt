package bot.state.oam

import nintaco.api.API

data class OamSprite(val index: Int, val y: Int, val tile: Int, val attr: Int, val x: Int)

object ObjectSpriteReader {
    const val OBJECT_SPRITES_START = 0
    const val SPRITE_COUNT = 64
    const val HIDDEN_Y = 0xF8

    fun readObjectSprites(api: API) : List<OamSprite> =
        (OBJECT_SPRITES_START until SPRITE_COUNT).map { i ->
            val base = 0x0200 + i * 4
            OamSprite(
                index = i,
                y = api.readCPU(base) and 0xFF,
                tile = api.readCPU(base + 1) and 0xFF,
                attr = api.readCPU(base + 2) and 0xFF,
                x = api.readCPU(base + 3) and 0xFF
            )
        }.filter { it.y != HIDDEN_Y }
}