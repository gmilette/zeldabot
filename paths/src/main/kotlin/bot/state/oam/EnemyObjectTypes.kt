package bot.state.oam

object EnemyObjectTypes {
    val alwaysHarmful = setOf(0x56, 0x5A)
    val blockableWithShield = setOf(0x55, 0x57, 0x58, 0x59)
    val blockableWithoutShield = setOf(0x53, 0x54, 0x5B, 0x5C)

    val unblockableFireball = 0x56
    val regularFireball = 0x55
    val projectileObjectTypeUnblockable = setOf(unblockableFireball, moldorm)
    val fireball = setOf(regularFireball, unblockableFireball)

    private val enemiesOnProjectileTiles = setOf(moldorm, zol, vire, likeLike, keeseBlue, keeseRed)

    fun isEnemy(type: Int): Boolean = type in enemiesOnProjectileTiles

    fun isPeahat(type: Int): Boolean = type == peahat

    private const val STATE_BOUNCING = 0x30

    // a shot that bounced off the shield is still drawn, but cannot hit link anymore
    fun isBouncedShot(type: Int, objState: Int): Boolean =
        type in bouncingShots && (objState and 0xF0) == STATE_BOUNCING

    private const val WIZZROBE_FADING = 0x40

    // the teleporting wizzrobe counts down from $FF; below $40 it is not in the room
    fun isWizzrobeGone(objState: Int): Boolean = objState < WIZZROBE_FADING

    /**
     * Gleeok 1–4 are the number of heads, in order.
     * bubbleFlashing is the one that blocks the sword temporarily. Between bubble2 and bubble3, one blocks the sword until a fairy and the other unblocks it, but the code doesn’t say which is which.
     * swordShot ($57) is the Lynel’s sword beam.
     * fireballUnblockable ($56) is the fireball the magic shield can’t stop.
     * monsterShot58–5A use the generic shot routine, and the code doesn’t name them. The $56/$5A special case in the collision code means $5A is also unblockable.
     * Cave people start at $6A and continue upward ($6A + cave index).
     */
    const val lynelBlue = 0x01
    const val lynelRed = 0x02
    const val moblinBlue = 0x03
    const val moblinRed = 0x04
    const val goriyaBlue = 0x05
    const val goriyaRed = 0x06
    const val octorokRedSlow = 0x07
    const val octorokRedFast = 0x08
    const val octorokBlueSlow = 0x09
    const val octorokBlueFast = 0x0A
    const val darknutRed = 0x0B
    const val darknutBlue = 0x0C
    const val tektite1 = 0x0D
    const val tektite2 = 0x0E
    const val leeverBlue = 0x0F
    const val leeverRed = 0x10
    const val zora = 0x11
    const val vire = 0x12
    const val zol = 0x13
    const val gelChild = 0x14
    const val gel = 0x15
    const val polsVoice = 0x16
    const val likeLike = 0x17
    const val digdogger = 0x18
    const val unused19 = 0x19
    const val peahat = 0x1A
    const val keeseBlue = 0x1B
    const val keeseRed = 0x1C
    const val keese3 = 0x1D
    const val armos = 0x1E
    const val boulderSet = 0x1F
    const val boulder = 0x20
    const val ghini = 0x21
    const val flyingGhini = 0x22
    const val wizzrobeBlue = 0x23
    const val wizzrobeRed = 0x24
    const val patraChild1 = 0x25
    const val patraChild2 = 0x26
    const val wallmaster = 0x27
    const val rope = 0x28
    const val unused29 = 0x29
    const val stalfos = 0x2A
    const val bubbleFlashing = 0x2B
    const val bubble2 = 0x2C
    const val bubble3 = 0x2D
    const val whirlwind = 0x2E
    const val pondFairy = 0x2F
    const val gibdo = 0x30
    const val dodongo1 = 0x31
    const val dodongo2 = 0x32
    const val gohma1 = 0x33
    const val gohma2 = 0x34
    const val rupeeStash = 0x35
    const val grumble = 0x36
    const val zelda = 0x37
    const val digdogger2 = 0x38
    const val digdogger3 = 0x39
    const val lamnola1 = 0x3A
    const val lamnola2 = 0x3B
    const val manhandla = 0x3C
    const val aquamentus = 0x3D
    const val ganon = 0x3E
    const val guardFire = 0x3F
    const val standingFire = 0x40
    const val moldorm = 0x41
    const val gleeok1 = 0x42
    const val gleeok2 = 0x43
    const val gleeok3 = 0x44
    const val gleeok4 = 0x45
    const val gleeokHead = 0x46
    const val patra1 = 0x47
    const val patra2 = 0x48
    const val trap1 = 0x49
    const val trap2 = 0x4A
    const val person1 = 0x4B
    const val person2 = 0x4C
    const val person3 = 0x4D
    const val person4 = 0x4E
    const val person5 = 0x4F
    const val person6 = 0x50
    const val personLifeOrMoney = 0x51
    const val person8 = 0x52
    const val flyingRock = 0x53
    const val monsterShot54 = 0x54
    const val fireballUnblockable = 0x56
    const val swordShot = 0x57
    const val monsterShot58 = 0x58
    const val monsterShot59 = 0x59
    const val monsterShot5A = 0x5A
    const val arrow = 0x5B
    const val boomerang = 0x5C
    const val deadDummy = 0x5D
    const val fluteSecret = 0x5E
    const val ladder = 0x5F
    const val item = 0x60
    const val dock = 0x61
    const val rock = 0x62
    const val rockWall = 0x63
    const val tree = 0x64
    const val gravestone = 0x65
    const val armosStatue = 0x66
    const val rockWall2 = 0x67
    const val block = 0x68
    const val unused69 = 0x69
    const val cavePersonFirst = 0x6A

    // monsters and their shots, not people, and not the rupees that lie in a room as one object
    val enemies = (lynelBlue..deadDummy).toSet() - rupeeStash - (person1..person8).toSet()

    val lynels = setOf(lynelBlue, lynelRed)
    val moblins = setOf(moblinBlue, moblinRed)
    val goriyas = setOf(goriyaBlue, goriyaRed)
    val octoroks = setOf(octorokRedSlow, octorokRedFast, octorokBlueSlow, octorokBlueFast)
    val darknuts = setOf(darknutRed, darknutBlue)
    val tektites = setOf(tektite1, tektite2)
    val leevers = setOf(leeverBlue, leeverRed)
    val gels = setOf(gelChild, gel)
    val keese = setOf(keeseBlue, keeseRed, keese3)
    val ghinis = setOf(ghini, flyingGhini)
    val wizzrobes = setOf(wizzrobeBlue, wizzrobeRed)
    val bouncingShots = setOf(flyingRock, monsterShot54, swordShot, monsterShot58, monsterShot59, monsterShot5A, arrow)
    val bubbles = setOf(bubbleFlashing, bubble2, bubble3)
    val boulders = setOf(boulderSet, boulder)

    val digdoggers = setOf(digdogger, digdogger2, digdogger3)
    val dodongos = setOf(dodongo1, dodongo2)
    val gohmas = setOf(gohma1, gohma2)
    val lamnolas = setOf(lamnola1, lamnola2)
    val gleeoks = setOf(gleeok1, gleeok2, gleeok3, gleeok4)
    val gleeokParts = gleeoks + gleeokHead
    val patras = setOf(patra1, patra2)
    val patraChildren = setOf(patraChild1, patraChild2)
    val patraParts = patras + patraChildren
    val traps = setOf(trap1, trap2)
    val fires = setOf(guardFire, standingFire)

    val persons = setOf(person1, person2, person3, person4, person5, person6, personLifeOrMoney, person8)

    val fireballs = setOf(regularFireball, fireballUnblockable)
    val monsterShots = setOf(flyingRock, monsterShot54, swordShot, monsterShot58, monsterShot59, monsterShot5A)
    val projectiles = monsterShots + fireballs + arrow + boomerang

    val rockWalls = setOf(rockWall, rockWall2)
    val terrainObjects = setOf(rock, rockWall, tree, gravestone, armosStatue, rockWall2, block)

    val bosses = digdoggers + dodongos + gohmas + lamnolas + gleeokParts + patraParts +
            setOf(manhandla, aquamentus, ganon, moldorm)

    val shooters = lynels + moblins + octoroks
    val blueShooters = setOf(lynelBlue, moblinBlue, octorokBlueSlow, octorokBlueFast)
    val stunImmune = darknuts

    val unused = setOf(unused19, unused29, unused69)
}
