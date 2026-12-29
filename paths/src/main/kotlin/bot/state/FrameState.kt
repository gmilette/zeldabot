package bot.state

import bot.plan.action.LootKnowledge
import bot.state.map.MapConstants
import bot.state.map.destination.ZeldaItem
import bot.state.map.destination.zeldaItemsRequired
import nintaco.api.API
import nintaco.api.ApiSource
import util.Geom
import util.d

data class FrameState(
    val api: API = ApiSource.getAPI(),
    val currentFrame: Int,
    val enemies: List<Agent>,
    val enemiesUncombined: List<Tile>,
    val enemiesRaw: List<Tile>,
    val level: Int,
    val mapLoc: MapLoc,
    val link: Agent,
    val ladder: Agent?,
    val inventory: Inventory,
) {
    val linkRect: Geom.Rectangle = link.point.toRect()

    val trigger by lazy { SecretTriggeredDetector(api, mapLoc) }
    val whistle by lazy { WhistleCalculator(api) }
    val likelike by lazy { LikeLikeLogic(api) }
    val projectileStatus = LinkProjectileStatus(api)
    val enemiesLeftCalculator: EnemiesLeftCalculator by lazy { EnemiesLeftCalculator(api) }
    val stunCycle: StunCycleDetector by lazy { StunCycleDetector(api, this) }
    val linkProjectiles by lazy { DirectionByMemoryLinkProjectileLookup(api) }

    private val linkState: Int by lazy { api.readCPU(Addresses.linkDoingAnAttack) }
    private val swordState: Int by lazy { api.readCPU(Addresses.More.swordState) }
    private val linkDoingAnAttack: Boolean by lazy { LinkSwingingDetection.attacking(linkState, swordState) }

    val numRupees: Int
        get() = inventory.numRupees
    val numKeys: Int
        get() = inventory.numKeys
    val numBombs: Int
        get() = inventory.numBombs
    val life: Double
        get() = inventory.heartCalc.lifeInHearts()
    val isHurt: Boolean
        get() = inventory.heartCalc.missingHearts() > 0.5
    val damageNumber: Int
        get() = inventory.heartCalc.damageNumber()

    /**
     *  0=Title/transitory    1=Selection Screen
    5=Normal              6=Preparing Scroll
    7=Scrolling           4=Finishing Scroll;
    E=Registration        F=Elimination
     */
    val gameMode: Int by lazy { api.readCPU(Addresses.gameMode) }
    val tenth: Int by lazy { api.readCPU(Addresses.tenthEnemyCount) }
    val clockActivated: Boolean by lazy { api.readCpuB(Addresses.clockActivated) }
    private val swordUseCountdown: Int by lazy { api.readCPU(Addresses.swordUseCountdown) }
    private val swordBlocked: Int by lazy { api.readCPU(Addresses.swordBlocked) }

    val isLevel = level != MapConstants.overworld
    val isOverworld = !isLevel

    val isDead: Boolean
        get() = gameMode == 8

    /** in a room, not in a cellar, a cave or on the way between rooms */
    val isNormalPlay: Boolean
        get() = gameMode == 5

    /** the shopkeeper has said his text, now link can buy */
    val isShopOpen: Boolean by lazy {
        personState == Addresses.shopkeeperSells
    }
    /** his text is over, so he takes the bait */
    val isGrumbleListening: Boolean by lazy {
        personState == Addresses.grumbleListens
    }
    val isGannonReadyForDeath: Boolean by lazy {
        personState != 0 && api.readCPU(Addresses.More.gannonDyingPhase) == 0
    }
    private val personState: Int by lazy {
        api.readCPU(Addresses.More.objState + 1)
    }

    /** link has taken what the cave in this overworld room held */
    val isCaveEmpty: Boolean by lazy {
        api.readCPU(Addresses.overworldFlags + mapLoc) and Addresses.roomItemTaken != 0
    }

    val isLevelItemRoom = gameMode == 9 || gameMode == 10 //10 is the transition

    val isInCave = gameMode == 11 || gameMode == 16

    val canUseSword: Boolean = swordUseCountdown == 0 && swordBlocked == 0
    val isScrolling: Boolean
        get() = gameMode == 7 || gameMode == 6 || gameMode == 4

    val isDoneScrolling: Boolean
        get() = gameMode == 4

    val ladderDeployed: Boolean
        get() = ladder != null && ladder.point.y >= 0 //on selection screen it is above normal items

    fun enemiesClosestToLink(stateOfEnemy: EnemyState = EnemyState.Alive): List<Agent> {
        return enemies.filter {
            it.state == stateOfEnemy
        }.sortedBy {
            it.point.distTo(link.point)
        }
    }

    fun heartsClosestToLink(): List<Agent> {
        return enemies.filter {
            it.state == EnemyState.Loot && it.tile in LootKnowledge.heartSet
        }.sortedBy {
            it.point.distTo(link.point)
        }
    }

    fun logEnemies() {
        d { " remaining enemies: ${enemies.size}" }
        for (enemy in enemiesSorted) {
            d { " remaining enemy $enemy" }
        }
    }

    fun logAliveEnemies() {
        d { " remaining enemies: ${enemies.size}" }
        for (enemy in enemiesSorted.filter { it.state == EnemyState.Alive }) {
            d { " remaining enemy $enemy" }
        }
    }

    val enemiesSorted: List<Agent>
        get() = enemies.sortedBy { it.point.distTo(link.point) }

    fun linkDoingAnAttack(): Boolean = linkDoingAnAttack

    val canWalkAfterSwing: Boolean by lazy { LinkSwingingDetection.canWalkAgain(linkState, swordState) }

    val standsStillToSwing: Boolean
        get() = linkDoingAnAttack && !canWalkAfterSwing
}

private fun API.readCpuB(address: Int): Boolean =
    readCPU(address) != 0

data class Inventory(
    val api: API = ApiSource.getAPI()
) {
    val itemMenu: Int by lazy { api.readCPU(Addresses.itemSelectionScroll)}

    private val menuPhase by lazy { ItemMenuPhase.of(itemMenu, isOverworld = api.readCPU(Addresses.level) == 0) }
    val isItemMenuChanging: Boolean get() = menuPhase == ItemMenuPhase.Moving
    val isItemMenuOpenOrOpening: Boolean get() = menuPhase != ItemMenuPhase.Closed
    val isItemMenuOpen: Boolean get() = menuPhase == ItemMenuPhase.Open
    val selectedItem by lazy { api.readCPU(Addresses.selectedItem) }
    val hasWand by lazy { api.readCpuB(Addresses.hasRod) }
    val isCandleFireLit by lazy {
        listOf(Addresses.LinkProjectileAddr.Index.bomb, Addresses.LinkProjectileAddr.Index.bomb2).any {
            api.readCPU(Addresses.LinkProjectileAddr.state + it) and 0xF0 == Addresses.LinkProjectileAddr.stateFire
        }
    }
    val numBombs = api.readCPU(Addresses.numBombs)
    val numRupees = api.readCPU(Addresses.numRupees)
    val hasRupees: Boolean
        get() = numRupees > 0
    val numPotions by lazy { api.readCPU(Addresses.hasPotion) }
    // these values are not lazy because they are compared between
    // states and we want them to be set
    val numKeys = api.readCPU(Addresses.numKeys)
    val hearts = api.readCPU(Addresses.heartContainers)
    val damage = api.readCPU(Addresses.heartContainersHalf)
    val triforce by lazy { api.readCPU(Addresses.triforce) }

    val inventoryItems = InventoryItems(api)
    val heartCalc = HeartsStateCalculator(this)
    val items: Set<ZeldaItem> by lazy { InventoryReader.readInventory(api, inventoryItems) }

    val hasHalfPotion: Boolean
        get() = items.contains(ZeldaItem.Potion)

    val hasPotion: Boolean
        get() = items.contains(ZeldaItem.Potion) || items.contains(ZeldaItem.SecondPotion)

    val hasFullPotion: Boolean
        get() = items.contains(ZeldaItem.SecondPotion)

    val hasLetter: Boolean
        get() = items.contains(ZeldaItem.Letter)

    val hasFood: Boolean
        get() = items.contains(ZeldaItem.Food)

    val percentComplete: Float
        get() = items.size.toFloat() / zeldaItemsRequired.size.toFloat()

    val missingItems: Set<ZeldaItem>
        get() = zeldaItemsRequired - items

    val acquiredItems: Set<ZeldaItem>
        get() = zeldaItemsRequired.intersect(items)

    val hasCandle: Boolean
        get() = items.contains(ZeldaItem.BlueCandle) || items.contains((ZeldaItem.RedCandle))

    val hasBoomerang: Boolean
        get() = items.contains(ZeldaItem.Boomerang) || items.contains((ZeldaItem.MagicalBoomerang))

    fun setBombs() {
        if (numBombs < 4) {
            api.writeCPU(Addresses.numBombs, 8)
        }
    }

    fun hasTriforce(level: Int): Boolean =
        triforce and (1 shl (level - 1)) != 0

//    fun addRupee(add: Int) {
//        val current = numRupees
//        val plus100 = max(252, current + add)
//        api.writeCPU(Addresses.numRupees, plus100)
//    }

    fun addRupeeIfNeed(upTo: Int) {
        val current = numRupees
        if (current < upTo) {
            api.writeCPU(Addresses.numRupees, upTo)
        }
    }

    fun setLetter() {
        api.writeCPU(Addresses.hasLetter, 1)
    }

    fun addKey() {
        val current = numKeys
        api.writeCPU(Addresses.numKeys, current + 1)
    }

    object Selected {
        val boomerang = 0
        val bomb = 1
        val arrow = 2
        val candle = 4
        val whistle = 5
        val bait = 6 //?
        val potion = 7
        // what if we just make letter the 7th position?
        val letter = 15
        val wand = 8 //?
    }
}


