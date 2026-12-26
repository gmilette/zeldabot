package bot.state.oam

import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapConstants
import bot.state.map.stats.MapStatsTracker
import nintaco.api.API
import nintaco.util.BitUtil
import org.jheaps.annotations.VisibleForTesting
import util.log.SpriteMatchLog
import util.d
import util.e

/**
 * reason about the sprites
 */
class OamStateReasoner(
    private val isOverworld: Boolean,
    private val api: API,
    private val mapStatsTracker: MapStatsTracker = MapStatsTracker(),
    private val combine: Boolean = true,
    private val level: Int = 1,
    private val isGannon: Boolean = false
) {
    companion object {
        const val OBJECT_SPRITES_START = 0
        const val SPRITE_COUNT = 64
        const val HIDDEN_Y = 0xF8
    }

    val lookup = DirectionByMemoryLookup(api)
    val linkProjectileLookup = DirectionByMemoryLinkProjectileLookup(api)
    private val sprites: List<SpriteData>
    private var spritesUncombined: List<SpriteData> = emptyList()
    private var spritesRaw: List<SpriteData> = emptyList()

    var ladderSprite: Agent? = null
        private set

    init {
        sprites = readOam()
    }

    private val DEBUG = false

    fun agents(): List<Agent> {
        val drawn = sprites.map { it.toAgent() }
        return drawn + undrawnWizzrobes(drawnSlots = drawn.filter { it.type != 0 }.map { it.slot }.toSet())
    }

    // a wizzrobe that appears or teleports is drawn only every other frame, but it is there all the time
    private fun undrawnWizzrobes(drawnSlots: Set<Int>): List<Agent> =
        lookup.allSlots
            .filter { it.type in EnemyObjectTypes.wizzrobes && it.index !in drawnSlots }
            .filter { WizzrobeInSlot(it).isThere }
            .map { slot ->
                val color = if (slot.type == EnemyObjectTypes.wizzrobeRed) MonsterColor.red else MonsterColor.blue
                SpriteData(SPRITE_COUNT + slot.index, slot.point, Monsters.wizzrobe.tile.first(), color,
                    color = color, combine = combine, isOverworld = isOverworld).toAgent(slot)
            }

    private inner class WizzrobeInSlot(private val slot: DirectionByMemoryLookup.PointAndDamage) {
        private val state: Int by lazy { api.readCPU(Addresses.More.objState + 1 + slot.index) }
        private val metastate: Int by lazy { api.readCPU(Addresses.More.objMetastate.first() + 1 + slot.index) }

        val isThere: Boolean
            get() = (slot.type != EnemyObjectTypes.wizzrobeRed || !EnemyObjectTypes.isWizzrobeGone(state)) && metastate == 0
    }

    fun tilesUncombined(): List<Tile> =
        spritesUncombined.map { it.tile }

    // but also filter anything that isn'
    fun agentsRaw(): List<Tile> =
        spritesRaw.filter { it.point.y < 248 }.map { it.tile }

    /**
     * contains only oam data
      */
    private fun SpriteData.fromSpriteData(): Agent =
        Agent(
            index = index,
            point = point,
            tile = tile,
            attribute = attribute,
            color = color,
            state = toState(isOverworld = isOverworld, isGannon = isGannon)
        )

    private fun SpriteData.toAgent(): Agent {
        val memory = lookup.closest(point)
        if (tile in EnemyGroup.projectiles) {
            SpriteMatchLog.note(this, memory, lookup.allSlots)
        }
        if (memory == null) {
            val tileIsProjectile = if (isOverworld) isProjectile else isProjectileLevel
            if (tileIsProjectile && linkProjectileLookup.matchesLinkProjectile(point)) {
                return fromSpriteData().copy(state = EnemyState.Dead)
            }
            return fromSpriteData().also { e { "EMPTY AGENT DETECTED, not memory at point $point" } }
        }

        return toAgent(memory)
    }

    private fun SpriteData.toAgent(memory: DirectionByMemoryLookup.PointAndDamage): Agent {
        val tileAttribute = tile to attribute

        d(DEBUG) { "memory: $memory"}
        // currently testing this, possibly could use & or || to check that both agree
        val damaged = memory.damaged != 0
        if (damaged) {
            d(DEBUG) { "$tile tis damaged point $point"}
        }
        val hp = memory.hp
        val type = memory.type
        val stunned = memory.stunned
        val maxHp = EnemyMaxHpTable.maxHp(type)
        val memoryIndex = memory.index

        val blockable = calcBlockable(tile, type)
        val state = if (hasBounced(memory)) EnemyState.Dead else toState(damaged, isOverworld, isGannon, type)

        // boulder has a different movement direction, down 4 block type
        if (state == EnemyState.Projectile) {
            d(DEBUG) { " Move dir for tile:${tileAttribute.toHex()} $point is ${memory.point} damaged: $damaged pair: ${toStringIsProjLevel()}" }
        }

        return Agent(
            index = index,
            point = memory.point,
            dir = memory.point.direction ?: Direction.None,
            state = state,
            tile = tile,
            attribute = attribute,
            damaged = damaged,
            blockable = blockable,
            stunnedLeft = stunned,
            moving = memory.move,
            color = color,
            hp = hp,
            maxHp = maxHp,
            type = type,
            subpixel = memory.subPixel,
            speed = memory.qSpeed,
            shootTimer = memory.shootTimer,
            wantsToShoot = memory.wantsToShoot,
            slot = memory.index,
            isHalfWidth = memory.isHalfWidth,
            orbit = patraOrbit(memory)
        )
    }

    private val patraManeuver: Lazy<Int> = lazy { api.readCPU(Addresses.More.patraManeuver) }

    private fun angleOf(slot: Int): Int =
        api.readCPU(Addresses.More.objAngleWhole + 1 + slot) * 256 + api.readCPU(Addresses.More.objAngleFraction + 1 + slot)

    private fun patraOrbit(memory: DirectionByMemoryLookup.PointAndDamage): PatraOrbit? =
        if (memory.type in EnemyObjectTypes.patraChildren) {
            // the first small eye starts on the round ring, the second kind on the small one
            val wideWhen = if (memory.type == EnemyObjectTypes.patraChild1) 0 else 1
            PatraOrbit(memory.type, { angleOf(memory.index) }, lazy { patraManeuver.value == wideWhen })
        } else {
            null
        }

    private fun hasBounced(memory: DirectionByMemoryLookup.PointAndDamage): Boolean =
        memory.type in EnemyObjectTypes.bouncingShots &&
            EnemyObjectTypes.isBouncedShot(memory.type, api.readCPU(Addresses.More.objState + 1 + memory.index))

    private fun calcBlockable(tile: Int, type: Int): Blockable =
        when {
            type == EnemyObjectTypes.swordShot -> Blockable.WithMagicShield
            EnemyGroup.projectileUnblockable.contains(tile) || EnemyObjectTypes.projectileObjectTypeUnblockable.contains(type) -> Blockable.No
            EnemyGroup.projectileBlockable.contains(tile) -> Blockable.WithSmallShield
            EnemyGroup.projectileMagicShieldBlockable.contains(tile) -> Blockable.WithMagicShield
            else -> Blockable.No
        }

    private fun calcBlockableFromType(objType: Int): Blockable {
        return when {
            (objType in EnemyObjectTypes.blockableWithoutShield) -> Blockable.WithSmallShield
            // TODO: need to add boulder and other projectiles
            (objType in EnemyObjectTypes.alwaysHarmful) -> Blockable.No
            (objType < 0x53) -> Blockable.No
            else -> Blockable.WithMagicShield
        }
    }

    @VisibleForTesting
    fun combine(toCombine: List<SpriteData>): List<SpriteData> {
        // can delete, because there is a sprite 8pxs to left that is the same
        val toDelete = toCombine
            // keep all the projectiles because most are just small
//            .filter { !SpriteData.projectiles.contains(it.tile) }
            .filter { maybeKeep ->
//                val matched = xMap[it.point.x - 8]
                toCombine.filter { it.point.x == maybeKeep.point.x - 8 }.any { matched ->
                    matched.point.y == maybeKeep.point.y
                }
            }

        val mutable = toCombine.toMutableList()
        for (spriteData in toDelete) {
            if (DEBUG) {
                d { "! remove $spriteData" }
            }
            mutable.remove(spriteData)
        }

        if (DEBUG) {
            d { " alive sprites AFTER delete" }
            mutable.forEachIndexed { index, sprite ->
                d { "$index: $sprite" }
            }
        }

        return mutable
    }

    private fun SpriteData.toState(damaged: Boolean = false, isOverworld: Boolean = false, isGannon: Boolean = false, type: Int = 0): EnemyState {
        val isSword = this.tile in Monsters.darknut.tile
        val facingLink = false

        return when {
            this.hidden -> EnemyState.Dead
            !isOverworld && isSword && facingLink -> EnemyState.Projectile
            isOverworld && isLoot -> EnemyState.Loot
            isGannon && this.tile in EnemyGroup.triforceTiles -> EnemyState.Loot
            !isOverworld && isLoot -> EnemyState.Loot
            // need to test this
            type == EnemyObjectTypes.swordShot -> EnemyState.Projectile
            !isOverworld && EnemyObjectTypes.isEnemy(type) -> EnemyState.Alive
            isOverworld && EnemyObjectTypes.isPeahat(type) -> EnemyState.Projectile
            isOverworld && isProjectile -> EnemyState.Projectile
            !isOverworld && isProjectileLevel -> EnemyState.Projectile
            // treat as projectile for now
            damaged -> EnemyState.Projectile
            else -> EnemyState.Alive
        }
    }

    // this isn't real
    // 21: SpriteData(index=21, point=(74, 23), tile=62, attribute=0, hidden=false)
    // there are always 2 sprites on for each enemy
    // one is at x, other is at x+8, same attribute
    // to translate to current coordinates
    // use the lower x value
    // then subtract 61 from the y, value

    fun getBitBool(x: Int, bit: Int): Boolean {
        return BitUtil.getBit(x, bit) == 1
    }

    private fun readObjectSprites(): List<SpriteData> {
        return (OBJECT_SPRITES_START until SPRITE_COUNT).mapNotNull { i ->
            val base = 0x0200 + i * 4
            val index = i
            val y = api.readCPU(base) and 0xFF
            val tile = api.readCPU(base + 1) and 0xFF
            val attr = api.readCPU(base + 2) and 0xFF
            val x = api.readCPU(base + 3) and 0xFF
            if (y != HIDDEN_Y) {
                readOam(index, x, y, tile, attr)
            } else {
                null
            }
        }
    }

    private fun readData(at: Int): SpriteData {
        val x = api.readOAM(at + 0x0003)
        val y = api.readOAM(at)
        val tile = api.readOAM(at + 0x0001)
        val attrib = api.readOAM(at + 0x0002)
        return readOam(at / 4, x, y, tile, attrib)
    }

    private fun readOam(index: Int, x: Int, y: Int, tile: Int, attrib: Int): SpriteData {
//        val tileAddress = if (ppu.isSpriteSize8x16()) (((tile and 1) shl 12)
//                or ((tile and 0xFE) shl 4)) else (ppu.getSpritePatternTableAddress()
//                or (tile shl 4))
        // if priority is false, then maybe ignore it
        // OAM data frame

        // damaged ghost is only pallette 28.. the palette 24 could be, but it is also the live ghost, depending
//        val paletteIndex = 0x10 or ((attrib and 0x03) shl 2)
        val color = attrib.monsterColor()
        val priority = getBitBool(attrib, 5)
        val xFlip = BitUtil.getBitBool(attrib, 6)
        val yFlip = BitUtil.getBitBool(attrib, 7)
        return SpriteData(index, FramePoint(x, y - MapConstants.yAdjust), tile, attrib,
            priority = priority, xFlip = xFlip, yFlip = yFlip, color = color, combine = combine, isOverworld = isOverworld)
    }

    private fun readOam(): List<SpriteData> {
//        spritesRaw = (0..63).map {
//            readData(0x0001 * (it * 4))
//        }
        spritesRaw = readObjectSprites()

        setLadder(spritesRaw)

        d { " sprites ** alive ** ${spritesRaw.filter { !it.hidden }.size}" }
        // ahh there are twice as many sprites because each sprite is two big
        val alive = spritesRaw.filter { !it.hidden }
        if (DEBUG) {
            d { " alive sprites OAM" }
            alive.forEachIndexed { index, sprite ->
                d { "$index: $sprite" }
            }
        }

        if (DEBUG) {
            d { " raw sprites " }
            spritesRaw.forEachIndexed { index, sprite ->
                d { "$index: $sprite ${LinkDirectionFinder.dirFor(sprite)}" }
            }
        }

        spritesUncombined = alive.toMutableList()
        return if (combine) {
            combine(alive)
        } else {
            // combine only the rhino head
            spritesUncombined
        }
    }

    private fun setLadder(spritesRaw: List<SpriteData>) {
        val ladders = spritesRaw.filter { it.tile == ladder }
        ladderSprite = if (ladders.isNotEmpty()) {
            val sp = if (ladders.size == 1) {
                ladders.first()
            } else {
                if (ladders[0].point.x < ladders[1].point.x) {
                    ladders[0]
                } else {
                    ladders[1]
                }
            }
            d { "set ladder sprite $sp"}
            sp.toAgent().copy(dir = ladderDirection())
        } else {
            null
        }
    }

    fun ladderDirection(): Direction {
        val ladderSlot = api.readCPU(Addresses.ladderSlot) and 0xFF
        val ladderActive = ladderSlot != 0

        d { "ladderSlot: $ladderSlot ladderActive: $ladderActive"}

        val ladderDirection = if (ladderActive) {
            // ladderSlot is indexed assuming link is the first
            // but lookup assumes it's the first enemy
            lookup.get(ladderSlot-1)?.point?.direction ?: Direction.None
        } else {
            Direction.None
        }

        return ladderDirection
    }
}

data class SpriteData(
    val index: Int,
    val point: FramePoint,
    val tile: Int,
    val attribute: Int = 0,
    val tileByte: String = tile.toString(16),
    val attributeByte: String = attribute.toString(16),
    val priority: Boolean = false, // appears true when the monster is hidden
    val xFlip: Boolean = false,
    val yFlip: Boolean = false,
    val color: Int = 0,
    val combine: Boolean = true,
    val isOverworld: Boolean = false,
) {
    val tilePair = tile to attribute

    val hiddenOrLink: Boolean = point.y >= 248 || attribute == 32 ||
            EnemyGroup.ignorePairs.contains(tilePair)
            || (tile == 32) //link sword
            //|| point.y < 60  dont need that because the y coordinate is adjusted
            //|| projectiles.contains(tile) //|| loot.contains(tile) // should be separate
            || ( (tile == 248 || tile == 250) && point.y == 187) // spinny guy
            // tile 52 is a bomb
            || ( (tile == 52) && point.y == 187) // could be just any 187 point should be considered dead
            || ( (tile == 142 || tile == 144) && point.y == 187)
            || ( (tile == 164) && point.y == 187)
            || point.y >= 187 // this keeps coming up, make sense ,because we translated it 61
            || point.y < 0

    // keep
    // Debug: (Kermit) 49: SpriteData(index=49, point=(177, 128), tile=160, attribute=2) None
    val hidden: Boolean = priority || point.y >= 248 ||
            attribute == 32 ||
            tile == 32 || // link's sword
            (!EnemyGroup.keep.contains(tile) && EnemyGroup.ignoreFor(isOverworld).contains(tile)) ||
            EnemyGroup.ignorePairs.contains(tilePair)
            //|| point.y < 60  dont need that because the y coordinate is adjusted
            //|| projectiles.contains(tile) //|| loot.contains(tile) // should be separate
            || ( (tile == 248 || tile == 250) && point.y == 187) // spinny guy
            // tile 52 is a bomb
            || ( (tile == 52) && point.y == 187) // could be just any 187 point should be considered dead
            || ( (tile == 142 || tile == 144) && point.y == 187)
            || ( (tile == 164) && point.y == 187)
            || point.y >= 187 // this keeps coming up, make sense ,because we translated it 61
            || point.y < 0
            || (!combine && (tile == rhinoTail || tile == rhinoMid))

    val isLoot = !hidden && (EnemyGroup.loot.contains(tile))

    val isProjectile = !hidden && (EnemyGroup.projectiles.contains(tile))

    fun toStringIsProj(): String {
        return if (isProjectile) {
             " hidden $hidden enemyGroup: ${EnemyGroup.projectiles.contains(tile)}"
        } else {
            " Not projectile"
        }
    }

    val isProjectileLevel = !hidden && (EnemyGroup.projectilesLevel.contains(tile))

    fun toStringIsProjLevel(): String {
        return if (isProjectileLevel) {
            " hidden $hidden enemyGroup: ${EnemyGroup.projectilesLevel.contains(tile)}"
        } else {
            " Not projectile"
        }
    }
}



