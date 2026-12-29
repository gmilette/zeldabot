package bot.state

object Addresses {
   /**
    * 0=Title/transitory    1=Selection Screen
   5=Normal              6=Preparing Scroll
   7=Scrolling           4=Finishing Scroll;
   E=Registration        F=Elimination
   MODE_REVEAL = 3
   MODE_SCROLL_COMPLETE = 4
   MODE_GAMEPLAY = 5
   MODE_SCROLL_START = 6
   MODE_SCROLL = 7
   MODE_GAME_OVER = 8
   MODE_UNDERGROUND = 9
   MODE_UNDERGROUND_TRANSITION = 10
   MODE_CAVE = 11
   MODE_CAVE_TRANSITION = 16
   MODE_DYING = 17
    */
   const val gameMode = 0x0012 // Game Mode

   /**
    * 0 no item screen
    * 7 on item screen
    * 8 exit scrolling
    */
   const val itemSelectionScroll = 0x00E1
   const val level = 0x0010 // level 0 overworld

   const val triforce = 0x0671

//   non-zero means Link is currently being knocked back. The low nibble is the direction of the shove using the same bitmask as movement. This is the primary flag — Walker_Move checks this first before any other movement logic.
   const val shoveDir = 0x00C0
   //   how many pixels of knockback remain. Counts down toward zero each frame. When it hits zero, ObjShoveDir is reset to zero and normal movement resumes.
   const val shoveDist = 0x00D3
//   val objGridOffset: Int,   // $0394
//   val objInputDir: Int,     // $03F8
//   val objDir: Int,          // $0098
//   val objPosFrac: Int,      // $03A8
//   val objQSpeedFrac: Int    // $03BC

   const val stunnedByLikeLike = 0x0512
   const val objInputDir = 0x03F8
   const val objQSpeedFrac = 0x03BC
   const val shootTimer = 0x0451 // also is used differently for fireball, only applicable to some enemies same for wants
   const val wantsToShoot = 0x0412
   // alternates between -128 and 0
   // objPosFrac
   // 0 is for link
   // 1-11 are monsters
   const val subPixel = 0x03A8
   const val objPosFrac = subPixel
   // 0, 1, 3, 4, 6, 7
   // 0,0 x
   // 1,- x
   // 3,0 x
   // 4,- s
   // 6,0 x
   // 7,- s
   // 0,0 x
   // 1,- s
   // 3,0 x
   // 4,- s
   // 6,0 x
   // 7,- x

   // start at 55
   // how many moves to get move to 155
   // 75 or 76 moves to move 100
   // calculate link's speed
   // how many moves to go 100

   const val subTile = 0x0394
   // One-frame flag set by the NES to suppress diagonal turning mid-cell
   const val linkGoStraight = 0x0057
   const val collidingTile = 0x049E

   //Low Nibble = how many hearts are filled. High Nybble = No. of heart containers - 1
   //                                    Ex: $22 = 3 Heart Containers with all 3 filled
   //$FF = Full.
   const val heart1 = 0x0650
   const val heart1Full = 0x0651
   const val heart2 = 0x0652
   const val heart2Full = 0x0653
   const val heart3 = 0x0654
   const val heart3Full = 0x0655
   //C8, C7, C6(6 full hearts), C1(2 full hearts), c0 (1 heart full or 0.5)
   const val heartContainers = 0x066F
   //$00 = empty, $01 to $7F = half full, $80 to $FF = full.
   // empty: FD, 7E, FC (yes it is indeed full), FB, FA, F9, F4(2 full hearts), F3(1 heart)
   // BA
   // half: 7D, 7C, 7B, 7A, 79, 74 (1.5 hearts), 73, only 0.5 hearts
   const val heartContainersHalf = 0x0670

      // relative to each screen which is maybe 240 x 240?
   const val linkX = 0x0070
   const val linkY = 0x0084
   const val linkSwordProjectile = 0x007E

   // 17: sword or boomerang is firing
   // 49: one frame to indicate its complete
   // 0: otherwise. does it mean link can shoot?
   // Correction NO, also sword state needs to be zero too
   const val linkDoingAnAttack = 0x00AC

   // $08=North, $04=South, $01=East, $02=West
//   const val linkDir = 0x0089 //it's 98
   const val moveDir = 0x0F // 01 or FF // Link's Move Direction
   // enemy location is still set when the enemy is dead
   // or if link goes to another screen and there are no enemies
   // todo: precompiled knowledge is number of enemies on each0x12
   // hack: just wait for the enemy to move x or y to really know if it exists
   const val enemyX1 = 0x0071
   const val tenthEnemyCount = 0x0050

   /**
    * 00FA:
    * 02, when horiz going lef
    * 01: going right
    * 08: up
    * 04: down
    */
   // not correct
   const val linkDirReal = 0x00FA
   //  $08=North, $04=South, $01=East, $02=West
   const val linkDir = 0x0098
   // if != 0 then link is currently damaged
   const val linkDamaged = 0x04F0

   // i found
   // 5F if ladder deployed
   // 00 if not
   const val ladderDeployed = 0x035A

   // 0. not active
   // other. what enemy slot it is in
   const val ladderSlot = 0x0064

   // is it link or enemies
   val velocity = listOf(
      0x03BC,
      0x03BD,
      0x03BE,
      0x03BF,
      0x03C0,
      0x03C1,
      0x03C2,
      0x03C3,
      0x03C4,
      0x03C5,
      0x03C6,
      0x03C7,
   )

//   slot 1 (first enemy) is 0x04F1, slot 2 is 0x04F2
   val enemyDamaged = listOf(
      0x04F1, // link is 0x04F0,
      0x04F2,
      0x04F3,
      0x04F4,
      0x04F5,
      0x04F6,
      0x04F7,
      0x04F8,
      0x04F9,
      0x04FA,
      0x04FB,
      0x04FC,
   )

   val pushBlockX = 0x007B
   val ememiesX = listOf(
      0x0071, // link is at 0070
      0x0072,
      0x0073,
      0x0074,
      0x0075,
      0x0076,
      0x0077,
      0x0078,
      0x0079,
      0x007A,
      0x007B, // also push block
      0x007C,
   )

   object LinkProjectileAddr {
      val x = 0x007D
      val y = 0x0091
      val dir = 0x00A5

      /**
       *     Slot    │                                       What the state value says                                       │
       * ├────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────────┤
       * │ 0x0D       │ low nibble = swing step                                                                               │
       * ├────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────────┤
       * │ 0x0E       │ high bit clear = sword beam, high bit set = magic shot; low bit set = bursting apart at a wall        │
       * ├────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────────┤
       * │ 0x0F       │ boomerang: $1x flying out, $2x spark, $40→$50 coming back. Food: $80–$82 on the ground, clears at $83 │
       * ├────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────────┤
       * │ 0x10, 0x11 │ bomb: $1x, sub-step 1–2 fuse, 3 boom, 4 wall check, 5 clears. Candle fire: $2x                        │
       * ├────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────────┤
       * │ 0x12       │ arrow: $1x flying, $2x spark ($28 after a hit). Wand swing: $3x (starts at $31)
       */
      val state = 0x00B9
      const val stateFire = 0x20

      object Index {
         val sword = 0
         val beam = 1 // sword beam, or the wand's magic shot
         val boomerang = 2 // and food
         val bomb = 3 // fire1
         val bomb2 = 4 // fire2
         val arrow = 5 // arrow, or the wand swing
      }
   }

   val pushBlockY = 0x008F
   val pushBlockDir = 0x00A3
   val ememiesY = listOf(
      0x0085, // link is at 0084
      0x0086,
      0x0087,
      0x0088,
      0x0089,
      0x008A,
      0x008B,
      0x008C,
      0x008D,
      0x008E,
      0x008F, // also push block
      0x0090,
   )
   val ememyDir = listOf(
      0x0099, //link starts at 0098
      0x009A,
      0x009B,
      0x009C,
      0x009D,
      0x009E,
      0x009F,
      0x00A0,
      0x00A1,
      0x00A2,
      0x00A3,
      0x00A4,
   )

   // maybe, looks like zeros
   // 40 is dead for snakes,
   // 6 is also dead
   // 40 dead for tricerotops
   // 1 is "throwing the boomerang"
   // 40
   // fire: 93, 65
   // not sure if this is lined up
   // with the other enemies
   val enemyStatus = listOf(
      0x0412,
      0x0413,
      0x0414,
      0x0415,
      0x0416,
      0x0417,
      0x0418,
      0x0419,
      0x041A,
      0x041B,
      0x041C,
      0x041D,
   )

   // 0x03A8 // link, looks related to movement
   // is this the one that is constantly counting up and down
   // if it is only when it moves then we can just delete
   val enemyPresence = listOf(
      0x03A9,
      0x03AA,
      0x03AB,
      0x03AC,
      0x03AD,
      0x03AE,
      0x03AF,
      0x03B0,
      0x03B1,
      0x03B2,
      0x03B3,
      0x03B4,
   )

   // the enemy cycles between 2 animations when alive
   // when it is dead, it is dead, no movement, i mean common that's what
   // dead is NOT moving, no animating! no need for this counter
   //       0x03E4, ?? link?
   val enemyAnimationOnOff = listOf(
      0x03E5,
      0x03E6,
      0x03E7,
      0x03E8,
      0x03E9,
      0x03EA,
      0x03EB,
      0x03EC,
      0x03ED,
      0x03EF,
      0x03F0,
      0x03F1,
   )

   // only when enemy moves
   val enemyMoves = listOf(
      0x0395,
   )

   /**
    * HexDecimal0x000 (dead/empty)0x10160x20320x30480x40640x60960x801280x901440xA01600xF0240
    */
//   0x0485,  // slot 0: Link
   val enemyHp = listOf(
      0x0486,  // slot 1: enemy
      0x0487,
      0x0488,
      0x0489,
      0x048A,
      0x048B,
      0x048C,
      0x048D,
      0x048E,
      0x048F,
      0x0490,  // slot 11: last enemy
      0x0491, // make s
   )

   val enemyCountdowns = listOf(
      0x0029,
      0x002A,
      0x002B,
      0x002C,
      0x002D,
      0x002E,
      0x002F,
      0x0030,
      0x0031,
      0x0032,
      0x0033,
      0x0034,
   )

   // 10 enemies
   val dropItemType = listOf(
      0x00AD,
      0x00AE,
      0x00AF,
      0x00B0,
      0x00B1,
      0x00B2,
      // enemy projectile state
      // $00=Not Existant, $10=In Movement, $20=Start of Blowing Animation, $28=End of Blowing Animation, $30=Being Deflected by Shield
      0x00B3,
      0x00B4,
      0x00B5,
      0x00B6,
      0x00B7,
      0x00B8,
   )

   val dropEnemyItem = listOf(
      0x00C2,
      0x00C3,
      0x00C4,
      0x00C5,
      0x00C6,
      0x00C7,
      0x00C8,
      0x00C9,
      0x00CA,
      0x00CB,
      0x00CC,
      0x00CD,
   )

   // 25 key
   // 23 map
   // 29 boomerang
   // 3 nothing?
   const val dungeonTypeOfItem = 0x00AB
   // y coordinate of dropped item?
   const val dungeonFloorItem = 0x0097

   const val clockActivated = 0x066C

   const val swordUseCountdown = 0x004C
   const val swordBlocked = 0x052E

   // inventory
   const val selectedItem = 0x0656
   const val numBombs = 0x0658
   const val numKeys = 0x066E //066E
   const val numRupees = 0x066D

   //0657    Current sword               $00=None, $01=Sword, $02=White Sword, $03=Magical Sword
   const val hasSword = 0x0657
   // $00=None, $01=Blue Candle, $02=Red Candle
   const val hasCandle = 0x065B
   const val hasBow = 0x065A
   const val hasArrow = 0x0659
   const val hasWhistle = 0x065C
   const val hasFood = 0x065D
   const val hasPotion = 0x065E
   const val hasRod = 0x065F
   const val hasRaft = 0x0660
   const val hasBook = 0x0661
   const val hasRing = 0x0662 //$00-None, $01-Blue Ring, $02-Red Ring.
   const val hasLadder = 0x0663
   const val hasBracelet = 0x0665
   const val hasLetter = 0x0666
   const val hasBoomerang = 0x0674
   const val hasMagicBoomerang = 0x0675
   const val hasShield = 0x0676
   const val hasMagicKey = 0x0664

   const val tunicColor = 0x6804

   // useful for predicting item drops
   // https://www.zeldaspeedruns.com/loz/generalknowledge/item-drops-chart
   const val enemiesKilledCount = 0x052A
   // after 10 without damage, get a bomb if killed with bomb, or 5 rupee otherwise
   const val enemiesKilledWithoutTakingDamage = 0x050A
   // after 16, it is a fairy drop
   const val enemiesKilledWithoutTakingDamageUntilFairy = 0x0627

   const val fluteTimer = 0x003C
   const val usedFlute  = 0x051B
   const val shopkeeperSells = 2
   const val grumbleListens = 1 // state of object 1 in a cave: 0 = prices, 1 = text, 2 = link can buy
   const val whirlwindTeleporting = 0x0522 // 1 = carrying link away, 2 = dropping him off
   const val whirlwindLevelIndex = 0x0523 // the level of the next ride, 0 = level 1, not limited to 0-7

   const val overworldFlags = 0x067F // one byte per room
   const val roomItemTaken = 0x10

   const val worldFlagsAddrLo = 0x6BAF
   const val worldFlagsAddrHi = 0x6BB0

   const val fireballDirX = 0x0412
   const val fireballDirY = 0x0437

   object More {
      val gannonDyingPhase = 0x042D
      // the room data including the secret trigger
      val secretTrigger = 0x04CD
      val secretTriggered = 0x04CE
      val blockPushed = 0x04CF
      // Stun timer countdown before an object can act again after being hit
      // link: 0x003D,
      val objAttr = (1..12).map { 0x04BF + it }

      val objStunTimer = listOf(
         0x003E, 0x003F, 0x0040, 0x0041, 0x0042,
         0x0043, 0x0044, 0x0045, 0x0046, 0x0047, 0x0048,
         0x0049 // extra
      )
      // slot 0 is link
      val objState = 0x00AC
      const val objAngleFraction = 0x0380
      const val objAngleWhole = 0x0394
      const val patraManeuver = 0x045F

      // counts down so that stun timers only decrease once per 10 frames
      val stunCycle = 0x0026

      // Object type ID — identifies what kind of enemy/object is in each slot
      // Note: slot 0 (0x034F) overlaps with the room kill counter
      val objectTypeLinkAndRoomKillCounter = 0x034F
      val roomObjectCount = 0x034E
      val allEnemiesDead = 0x034D
      val pushBlockType = 0x035A
      val objType = listOf(
         0x0350, 0x0351, 0x0352, 0x0353, 0x0354,
         0x0355, 0x0356, 0x0357, 0x0358, 0x0359,
         0x035A, // push block type
         0x035B // added 1 more
      )

      // Object spawn/death state machine — alive, spawning, dying transitions
      //
      val objMetastate = listOf(
         0x0405, 0x0406, 0x0407, 0x0408, 0x0409, 0x040A,
         0x040B, 0x040C, 0x040D, 0x040E, 0x040F, 0x0410,
      )

      // Weapon slot ObjState addresses (OBJ_STATE = 0x00AC + slot number)
      const val swordState     = 0x00B9 // Sword / Magic Rod projectile state
      const val beamState      = 0x00BA // Sword beam / Magic Rod shot state
      const val boomerangState = 0x00BB // Boomerang / Food state

      // can use to detect if arrow is in the Air
      //   ANIMATION_ARROW_ACTIVE = 10
      //  ANIMATION_ARROW_HIT = 20
      //  ANIMATION_ARROW_END = 21
      //  And the check:
      //  if ANIMATION_ARROW_ACTIVE <= arrows <= ANIMATION_ARROW_END:
      //      state = AnimationState.ACTIVE
      // So while in flight the value is somewhere in the range 10–21.
      // It enters at 10, hits something at 20, and ends at 21, then drops back to 0 when gone.
      const val weaponState = 0x00BE // Arrow / Rod shot state

      // Treasure / floor item
      const val treasureX    = 0x0083 // X position of a dropped or floor item
      // Note: 0x0097 is used as treasure Y in Python; Addresses.kt calls it dungeonFloorItem
      const val treasureY    = 0x0097 // Y position of a dropped or floor item
      const val treasureFlag = 0x00BF // Whether a treasure item is currently present

      // Tile layout — full 32x22 play-area tile grid for the current room (704 bytes)
      const val tileLayout = 0x0D30

      // Sound
      const val tune0 = 0x0605 // Sound pulse 1 channel — detect audio events (e.g. enemy hit, item pickup)

      // RNG state — 12 consecutive bytes at 0x0018-0x0023
      const val rngBase = 0x0018
      const val moneyGameAmounts = 0x0448

      // Inventory items missing from Addresses.kt
      const val hasCompass  = 0x0667 // Compass for the current dungeon
      const val hasMap      = 0x0668 // Map for the current dungeon
      const val hasCompass9 = 0x0669 // Compass for level 9
      const val hasMap9     = 0x066A // Map for level 9
      const val hasTriforceOfPower = 0x0672 // Triforce of Power / last boss defeated flag
      const val maxBombs    = 0x067C // Maximum bomb carrying capacity
      const val rupeesAdd   = 0x067D // Pending rupee addition (being counted up on screen)
   }

   object Ram {
      const val killedEnemyCount = 0x0627
      const val screenOptions = 0x04CD
      const val candleUsed = 0x0513
      // num hearts
      // need more info
      const val hearts = 0x0650
      // Low Nibble = how many hearts are filled. High Nybble = Number of heart containers - 1
      const val containers = 0x066F
   }

   object ZeroPage {
      const val mapLoc = 0x00EB // Value equals map x location + 0x10 * map y location
      // n
      const val subY = 0x00FC // ? Used for storyboard text and subscreen position
      const val subX = 0x00FD // ?
      const val screenScrolling = 0x00e8 //$00=No, $08=Northbound, $04=Southbound, $01=Eastbound, $02=Westbound
   }
}