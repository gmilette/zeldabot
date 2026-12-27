package bot.state

import bot.state.map.Direction
import bot.state.map.MapConstants
import nintaco.api.API

class DirectionByMemoryLinkProjectileLookup(private val api: API) {
    data class LinkProjectile(
        val index: Int, // which array index in the various lists of addresses
        val point: FramePoint,
        val state: Int,
    )

    val sword by lazy { linkProjectileAt(Addresses.LinkProjectileAddr.Index.sword) }
    val boomerang by lazy { linkProjectileAt(Addresses.LinkProjectileAddr.Index.boomerang) }
    val arrow by lazy { linkProjectileAt(Addresses.LinkProjectileAddr.Index.arrow) }
    val beam by lazy { linkProjectileAt(Addresses.LinkProjectileAddr.Index.beam) }
    val bombs by lazy {
        listOf(Addresses.LinkProjectileAddr.Index.bomb, Addresses.LinkProjectileAddr.Index.bomb2).map { linkProjectileAt(it) }
    }

    fun matchesLinkProjectile(other: FramePoint): Boolean =
        boomerang.active(other) || arrow.active(other) || beam.active(other)

    private fun LinkProjectile.active(other: FramePoint): Boolean {
        val active = state != 0 && !(index == Addresses.LinkProjectileAddr.Index.boomerang && state >= 0x80)
        return active && point.distTo(other) <= 8
    }

    private fun linkProjectileAt(index: Int): LinkProjectile {
        val x = api.readCPU(Addresses.LinkProjectileAddr.x + index)
        val y = api.readCPU(Addresses.LinkProjectileAddr.y + index) - MapConstants.yAdjust
        val dir = api.readCPU(Addresses.LinkProjectileAddr.dir + index)
        val state = api.readCPU(Addresses.LinkProjectileAddr.state + index)
        return LinkProjectile(index = index, point = FramePoint(x, y, mapDir(dir)), state)
    }

    private fun mapDir(dir: Int) = Direction.fromBitmask(dir)
}