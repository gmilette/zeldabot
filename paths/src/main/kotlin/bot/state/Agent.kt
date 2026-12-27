package bot.state

import bot.state.map.Direction
import bot.state.map.MapConstants
import bot.state.map.MovingDirection
import bot.state.oam.EnemyObjectTypes
import bot.state.oam.MonstersOverworld
import bot.state.oam.TileAttribute
import bot.state.oam.swordDir

val List<Agent>.points: List<FramePoint>
    get() = this.map { it.point }

val List<Agent>.pointsWithAgent: List<FramePoint>
    get() = this.map {
        val pt = it.point.withDir(it.dir)
        pt.agent = it
        pt
    }


val emptyAgent = Agent(0, FramePoint(0, 0), Direction.Down, EnemyState.Unknown, 0)

data class Agent(
    val index: Int = 0, // index into OAM
    val point: FramePoint,
    val dir: Direction = Direction.None,
    val state: EnemyState = EnemyState.Unknown,
    val tile: Tile = 0,
    val attribute: Int = 0,
    val tileByte: String = tile.toString(16),
    val attributeByte: String = attribute.toString(16),
    val damaged: Boolean = false,
    // count down to being unstunned from max of 16
    val stunnedLeft: Int = 0,
    val blockable: Blockable = Blockable.No,
    val moving: MovingDirection = MovingDirection.UnknownOrStationary,
    val color: Int = 0,
    val hp: Int = 0, // current hp
    val maxHp: Int = 0,
    val type: Int = 0,
    val typeByte: String = type.toString(16),
    val subpixel: Int = 0,
    val speed: Int = 0,
    val shootTimer: Int = 0,
    val wantsToShoot: Int = 0,
    val slot: Int = 0, // which enemy it was
    val isHalfWidth: Boolean = false,
    val orbit: PatraOrbit? = null, // only patra's small eyes
) {
    val tileAttrib = TileAttribute(tile, attribute)

    val damagedString: String = if (damaged) "*D*" else ""

    val isLoot: Boolean
        get() = state == EnemyState.Loot

    val topCenter = FramePoint(point.x + 8, point.y + 0)
    val x: Int
        get() = point.x

    val y: Int
        get() = point.y

    // tileAttribute.tile in Monsters.darknut.tile
    // look up monster, then check attribute
    val canAttackFront by lazy {
        !swordDir.inAny(tile) // && tile !in MonstersOverworld.lynel.tile, overlaps with gannon
    }

    fun canAttackFront(level: Int): Boolean =
        if (level == MapConstants.overworld) {
            tile !in MonstersOverworld.lynel.tile
        } else {
            !swordDir.inAny(tile)
        }

    val hurt: Boolean
        get() = state == EnemyState.Alive && type > 0 && maxHp > 0 && hp > 0 && hp < maxHp

    val isStunned: Boolean
        get() = stunnedLeft > 0 && type !in EnemyObjectTypes.stunImmune

    val rect by lazy { point.toRect() }

    fun toRect() = rect
}

typealias Tile = Int

enum class EnemyState {
    Unknown,
    Alive,
    Dead,
    Loot,
    Projectile
}

sealed class EnemyStates {
    object Unknown : EnemyStates()
    object Alive : EnemyStates()
    object Dead : EnemyStates()
    object Loot : EnemyStates()
    sealed class Projectile(val blockable: Boolean, val magicShieldBlockable: Boolean) : EnemyStates() {
        object DamagedEnemy: Projectile(blockable = false, magicShieldBlockable = false)
        object Unblockable : Projectile(blockable = false, magicShieldBlockable = false)
        object Blockable : Projectile(blockable = true, magicShieldBlockable = false)
        object BlockableWithMagicShield : Projectile(blockable = true, magicShieldBlockable = true)
    }
}

sealed class Blockable(val blockable: Boolean, val requiresMagicShield: Boolean) {
    object No : Blockable(blockable = false, requiresMagicShield = false)
    object WithSmallShield : Blockable(blockable = true, requiresMagicShield = false)
    object WithMagicShield : Blockable(blockable = true, requiresMagicShield = true)

    override fun toString(): String {
        return this.javaClass.simpleName.toString()
    }
}
