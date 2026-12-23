package bot.state

import bot.state.map.Direction
import bot.state.map.MapConstants
import bot.state.map.MovingDirection
import bot.state.oam.EnemyObjectTypes
import nintaco.api.API
import util.d

class DirectionByMemoryLookup(
    private val api: API
){
    companion object {
        private const val DEBUG = false
    }

    data class PointAndDamage(
        val index: Int, // which array index in the various lists of addresses
        val point: FramePoint,
        val move: MovingDirection = MovingDirection.UnknownOrStationary,
        val damaged: Int = 0,
        val stunned: Int = 0,
        val hp: Int = 0,
        val type: Int = 0,
        val subPixel: Int = 0, // every time it passes 255, the enemy moves 1 pixel
        val qSpeed: Int = 0,
        val shootTimer: Int = 0,
        val wantsToShoot: Int = 0,
        val attr: Int = 0
    ) {
        val isHalfWidth: Boolean
            get() = attr and 0x40 != 0
    }

    private val enemyPoints: Map<String, PointAndDamage>

    val allSlots: List<PointAndDamage>

    init {
        allSlots = readEnemyPointDir()
        enemyPoints = allSlots.filter { it.type != 0 }.associateBy { it.point.oneStr }
        if (DEBUG) {
            d { toString() }
        }
    }

    fun get(index: Int): PointAndDamage? =
        enemyPoints.values.firstOrNull { it.index == index }

    fun closestFixedDistance(point: FramePoint, maxDistance: Int = 5): PointAndDamage? {
        val nearest = enemyPoints.values.minByOrNull { it.point.distTo(point) } ?: return null
        val dist = nearest.point.distTo(point)
        d(DEBUG) { "dist to closest to $point is ${nearest.point} x dist: ${point.x - nearest.point.x} y dist: ${point.y - nearest.point.y} dist: $dist" }
        return nearest.takeIf { dist <= maxDistance }
    }

    private fun drawOffset(slot: PointAndDamage): Pair<Int, Int> {
        val horizontal = slot.move == MovingDirection.Left || slot.move == MovingDirection.Right
        return when (slot.type) {
            EnemyObjectTypes.flyingRock, EnemyObjectTypes.monsterShot54, EnemyObjectTypes.boomerang -> 4 to 0
            EnemyObjectTypes.arrow -> if (horizontal) 0 to 3 else 0 to 0
            EnemyObjectTypes.swordShot -> if (horizontal) 0 to 3 else 4 to 0
            else -> 0 to 0
        }
    }
    private fun expectedSprite(slot: PointAndDamage): FramePoint {
        val (dx, dy) = drawOffset(slot)
        return FramePoint(slot.point.x + dx, slot.point.y + dy)
    }

    fun closest(point: FramePoint, maxDistance: Int = 5): PointAndDamage? {
        val best = enemyPoints.values.minByOrNull { expectedSprite(it).distTo(point) } ?: return null
        return best.takeIf { expectedSprite(it).distTo(point) <= maxDistance }
    }

    private fun readEnemyPointDir(): List<PointAndDamage> {
        val dirs = Addresses.ememyDir.map { api.readCPU(it) }
        val damaged = Addresses.enemyDamaged.map { api.readCPU(it) }
        val hp = Addresses.enemyHp.map { api.readCPU(it) }
        val types = Addresses.More.objType.map { api.readCPU(it) }
        val x = Addresses.ememiesX.map { api.readCPU(it) }
        val y = Addresses.ememiesY.map { api.readCPU(it) }
        val stunned = Addresses.More.objStunTimer.map { api.readCPU(it) }
        val attrs = Addresses.More.objAttr.map { api.readCPU(it) }

        val info = mutableListOf<PointAndDamage>()
        for (i in x.indices) {
            val typeVal = types[i]

            val pt = FramePoint(x[i], y[i] - MapConstants.yAdjust, mapDir(dirs[i]))
            val moveDirection = Direction.fromBitmaskWithDiagonal(dirs[i])
            val damage = damaged[i]
            val hpVal = hp[i]
            val stunned = stunned[i]
            val subPixel = api.readCPU(Addresses.subPixel + 1 + i)
            val qSpeed = api.readCPU(Addresses.objQSpeedFrac + 1 + i)
            val all = PointAndDamage(i, pt, moveDirection, damage, stunned, hpVal, typeVal, subPixel, qSpeed,
                shootTimer = api.readCPU(Addresses.shootTimer + 1 + i),
                wantsToShoot = api.readCPU(Addresses.wantsToShoot + 1 + i),
                attr = attrs[i]
            )
            info.add(all)
            d(DEBUG) { "readEnemyPointDir info: $i: $pt $all" }
        }
        return info
    }

    fun readLinkPointDir(): Direction {
        val dirs = api.readCPU(Addresses.linkDir)
        return mapDir(dirs)
    }

    private fun mapDir(dir: Int) = Direction.fromBitmask(dir)

    override fun toString(): String {
        val builder = StringBuilder()
        for (enemyPoint in enemyPoints.values) {
            builder.append(" enemyPoints: $enemyPoint \n")
        }
        return builder.toString()
    }
}