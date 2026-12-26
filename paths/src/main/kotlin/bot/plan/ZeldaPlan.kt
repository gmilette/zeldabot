package bot.plan

import bot.plan.ZeldaPlan.raftLadderSetup
import bot.plan.action.*
import bot.plan.levels.Level1Plan
import bot.plan.levels.Level2Plan
import bot.plan.levels.Level3Plan
import bot.plan.levels.Level4Plan
import bot.plan.levels.Level5Plan
import bot.plan.levels.Level6Plan
import bot.plan.levels.Level7Plan
import bot.plan.levels.Level8Plan
import bot.plan.levels.Level9Plan
import bot.plan.runner.Experiment
import bot.plan.runner.MasterPlan
import bot.state.*
import bot.state.map.*
import bot.state.map.destination.Dest
import bot.state.map.destination.DestType
import bot.state.map.destination.ZeldaItem
import bot.state.map.level.LevelMapCellsLookup
import bot.state.map.level.LevelSpecBuilder
import bot.state.map.level.LevelStartMapLoc
import sequence.findpaths.Plan

object ZeldaPlan {
    private const val DO_HARVEST: Boolean = false
    private const val MAX_RUPEES = 255
    private const val RING_PRICE = 250
    private const val RED_POTION_PRICE = 68

    fun makeMasterPlan(hyrule: Hyrule, mapData: MapCells, levelData: LevelMapCellsLookup): MasterPlan {
        val router = OverworldRouter(hyrule)
        val factory = PlanInputs(mapData, levelData, router)
//        return SpeedRunPlan.blueRingRouteEasy(factory)
        return safety(factory)
    }

    private fun levelTour(factory: PlanInputs): MasterPlan {
        val builder = factory.make("tour of levels")
        return builder {
            startAt(InLocations.Overworld.start)
            seg("level1")
            for (i in 1..9) {
                phase("level $i")
                obj(Dest.level(i))
            }
        }
    }

    private fun safety(factory: PlanInputs): MasterPlan {
        val builder = factory.make("begin!")

        return builder {
//            walkInCircle()
            woodenSwordPhase()

            "gather bombs".seg()
            gatherBombsFirstPhase()

            "gather heart".seg()
            obj(Dest.Heart.bombHeartNorth)
//            2 using level2
            // need the cash to get the candle
//            afterLevel2ItemsLetterEtcPhase(false)

            // should hae enough for candle and shield
            whiteSword()
            seg("get fairy before level 1")
            routeTo(39)
            fairyIfHurt(Dest.Fairy.greenForest, before = Dest.level(1))
            1 using level1
            2 using level2
            // need the cash to get the candle
            afterLevel2ItemsLetterEtcPhase(false)
            itemsNearLevel2CandleShieldPhase()


            // it' not the right save state

            phase("get heart and cash")
            // higher forest secret
            obj(Dest.Secrets.forest30NearDesertForest) // 180
            obj(Dest.Secrets.fire30GreenSouth) //213
            obj(Dest.Heart.fireHeart) // heart
            // now go back to level 1 with 6 hearts

//            obj(Dest.Fairy.greenForest) // 205
            // bomb secret.. later
//            1 using level1 // 238, 219 (after)

            // collect loot loop
            detour(Dest.Secrets.forest10Mid, before = Dest.Shop.potionShopWest, worthIt = ::shortForRing)
            detour(Dest.Secrets.bomb30Start, before = Dest.Shop.potionShopWest, worthIt = ::shortForRing) // 253
            greenPotion()
            ringLevels()
            refillPotion(Dest.Shop.potionShopWest, before = Dest.Secrets.bomb30Start)
            arrowAndHearts()

            // doesn't seem necessary
            phase("harvest after arrow")
            harvest()
            // has 223 coin now
            // should have enough coin for rest of game after
            // 10 harvests

            // then potion?
            phase("level 5 sequence")
            level5sequence()
        }
    }

    val raftLadderSetup: Experiment =
        Experiment(
            sword = ZeldaItem.WhiteSword,
            keys = 4,
            bombs = 8,
            rupees = 250,
            hearts = 8,
            shield = true,
            ladderAndRaft = true,
//            ring = ZeldaItem.BlueRing,
            potion = true,
            candle = true,
            arrowAndBow = true,
        )

    private fun PlanBuilder.itemsNearLevel2CandleShieldPhase() {
        add {
            "candle".seg()
            // more money
            obj(Dest.Shop.candleShopEast) // 199
            "money for shield".seg()
            detour(
                Dest.Secrets.forest10Mid91, before = Dest.Secrets.forest100South,
                worthIt = { it.frameState.inventory.numRupees + 100 < MAX_RUPEES }
            )
            obj(Dest.Secrets.forest100South) // 239
//            startHereAtAfterLevel5()
            "get shield".seg()
            obj(Dest.Shop.eastTreeShop) // 149
        }
    }

    private fun PlanBuilder.afterLevel2ItemsLetterEtcPhase(withBombHeart: Boolean = true) {
        add {
            phase(Phases.forest30)
            obj(Dest.Secrets.secretForest30NorthEast)
            phase(Phases.forest30 + "_end")
            obj(Dest.Secrets.bombSecret30North)
            obj(ZeldaItem.Letter)
            obj(Dest.Secrets.walk100)
            if (withBombHeart) {
                obj(Dest.Heart.bombHeartNorth)
            }
        }
    }

    private fun PlanBuilder.walkInCircle() {
        val start = FramePoint(5.grid, 5.grid)
        add {
            goTo(start)
            repeat(10) {
                goTo(start)
                goTo(start.rightTwoGrid)
                goTo(start.rightTwoGrid.downTwoGrid)
                goTo(start.downTwoGrid)
            }
            routeTo(127)
        }
    }

    internal fun PlanBuilder.woodenSwordPhase() {
        add {
            startAt(InLocations.Overworld.start)
            phase("Opening sequence")
            obj(Dest.item(ZeldaItem.WoodenSword))
        }
    }

    /**
     * 5 should result in 200 ish
     * 4 = 119
     */
    private fun PlanBuilder.harvest(n: Int = 4) {
        if (DO_HARVEST) {
            add {
                repeat(n) {
                    2 using levelPlan2Harvest2
                }
            }
        }
    }

    private fun PlanBuilder.routeNearLevel8ToGetBombs() {
        add {
            // link routes up and around
            routeTo(127) // near sea corner
            routeTo(111) // one up
            routeTo(63) // corner
            routeTo(46) // corner

//            // good but it makes link walk into the shop it doesn't need to go in
//            routeTo(78) // up near lev2
//            routeTo(127) // near sea corner
//            routeTo(123) // bomb heart
        }
    }

    private fun PlanBuilder.routeNearLevel3ToGetBombs() {
        add {
            routeTo(115) // near lev3
            routeTo(83) // near fairy
            routeTo(81) // burn heart
        }
    }

    private fun PlanBuilder.whiteSword() {
        add {
            objective(ZeldaItem.WhiteSword)
            routeTo(10)
            down
            up
            whiteSwordDodgeRoutine()
            obj(ZeldaItem.WhiteSword)
            downm // do not attack, but it still does!
        }
    }

    private fun PlanBuilder.fireBurn100() {
        add {
            val forestNextToLevel3: MapLoc = 115
            // prevent going down on tile 114
            seg("position burning")
            routeTo(forestNextToLevel3)
            seg("position burning up")
            routeTo(forestNextToLevel3.up)
            seg("position burning left")
            routeTo(forestNextToLevel3.up.left)
            seg("go to obj 100 brown fire")
            obj(Dest.Secrets.fire100SouthBrown)
            // works fine
            seg("away from fire secret")
            up
            right
            // otherwise link might walk back into the secret stairs
//            val forest: MapLoc = 98
//            routeTo(forest.up)
//            routeTo(forest.up.right)
        }
    }

    private fun PlanBuilder.refillPotion(shop: DestType, before: DestType) {
        refillPotion(shop, turnOff(shop, before))
    }

    private fun PlanBuilder.refillPotion(shop: DestType, turnOff: MapLoc) {
        add {
            detourFrom(turnOff, worthIt = { !it.frameState.inventory.hasFullPotion }) {
                enoughForPotion
                obj(shop, Objective.ItemLoc.Right)
            }
        }
    }

    private fun PlanBuilder.fairyIfHurt(fairy: DestType, before: DestType) {
        detour(fairy, before, worthIt = { it.frameState.isHurt })
    }

    private fun PlanBuilder.greenPotion() {
        add {
            enoughForPotion
            obj(Dest.Shop.potionShopWest, Objective.ItemLoc.Right)
        }
    }

    private fun PlanBuilder.forestPotion() {
        add {
            enoughForPotion
            obj(Dest.Shop.potionShopForest, Objective.ItemLoc.Right)
        }
    }

    private fun PlanBuilder.potionLevel6NoBomb() {
        add {
            enoughForPotion
            obj(Dest.Shop.potionShopLevel6, Objective.ItemLoc.Right, action = false)
        }
    }

    /** on the way to the ring link fills up his potion, and gets 100 rupees from [fireBurn100] */
    private fun shortForRing(state: MapLocationState): Boolean =
        shortForRing(state.frameState.inventory.numRupees, state.frameState.inventory.hasFullPotion)

    internal fun shortForRing(rupees: Int, hasFullPotion: Boolean): Boolean =
        minOf(rupees - (if (hasFullPotion) 0 else RED_POTION_PRICE) + 100, MAX_RUPEES) < RING_PRICE

    private fun PlanBuilder.ringLevels() {
        add {
            // why risk it? get the blue ring first
            // just skip this crap
            // it's currently buggy
            // todo: put back in
            fireBurn100()
            enoughForRing
            fairyIfHurt(Dest.Fairy.brownForest, before = Dest.Shop.blueRing)
//            routeTo(98 - 16) // go up so it routes ok
            obj(Dest.Shop.blueRing, position = true)
            // avoid accidentally going back in
            goIn(GamePad.MoveRight, 25) // test it

            routeTo(115)
            goTo(FramePoint(12.grid, 7.grid))
            // then get closer
            goTo(FramePoint(8.grid, 8.grid))
            goTo(FramePoint(2.grid, 8.grid))
            // grab this cash now, then get fairy so ready to kill level 3
            obj(Dest.Secrets.bombSecret30SouthWest)
            fairyIfHurt(Dest.Fairy.brownForest, before = Dest.level(3))
            killForBombsHere()

            3 using level3
            phase(Phases.level3After)

            // TODO: ideally if don't need, don't go, if need only half, buy only half
            // route to the potion spot
//            routeTo(100)
            // getPotionConditionally()
            // for now just always buy the big potion
            refillPotion(Dest.Shop.potionShopWest, before = Dest.level(4))
            killUntilGetBomb
            // get the potion here if have enough cash
            // possibly only need to refill
            routeTo(102)
            cheatBombs
            4 using level4
        }
    }

    private fun PlanBuilder.arrowAndHearts() {
        add {
            phase("harvest before arrow")
            harvest(5)
            // link had enough for the ring without it
            routeTo(103)
            onlyIf({ !it.frameState.isCaveEmpty }) {
                obj(Dest.Secrets.bomb30Start)
            }
            enoughForArrow
            obj(Dest.Shop.arrowShop)
            phase(Phases.ladderHeart)
            obj(Dest.Heart.ladderHeart)
            // exit the heart area
            goIn(GamePad.MoveLeft, 70, monitor = false)
            obj(Dest.Heart.raftHeart, itemLoc = Objective.ItemLoc.Right)
        }
    }

    private fun PlanBuilder.end() {
        add {
            end
        }
    }


    private fun PlanBuilder.gatherBombsFirstPhase() {
        this.add {
            objective(ZeldaItem.Bomb)
            val bombLoc: MapLoc = 107
            // before there are bombs
            routeTo(bombLoc.down)
            // make it so your first attack could yield a bomb
            killUntilBombsLikely
            up
            killUntilGetBomb
            up
            killUntilGetBomb
            down
            down
            right
            routeTo(126) // farm for bombs along the way
            routeTo(123)
            cheatBombs
//            rightIfNeedBombs
//            rightIfNeedBombs
//            // wait until the monsters appear from smoke
//            goIn(GamePad.MoveRight, 25)
//            killUntilGetBomb(1) // the monster in the water
//            rightIfNeedBombs
//            killUntilGetBomb(1) // the monster in the water
//            leftIfNeedBombs
//            leftIfNeedBombs
//            leftIfNeedBombs
//            routeTo(bombLoc)
            obj(Dest.Heart.bombHeartSouth)
            // avoid getting stuck/ go right first?
//            routeTo(107 - 16)
//            routeTo(107 - 16 + 1)
            routeTo(bombLoc.up)
            routeTo(bombLoc.up.right)
        }
    }

    /** one bomb opens level 9, and four are needed inside */
    private fun readyForLevel9(state: MapLocationState): Boolean =
        state.frameState.inventory.hasFullPotion && state.frameState.inventory.numBombs >= 5

    private fun PlanBuilder.level5sequence(endLevel2BoomerangPickup: Boolean = true) {
        phase("gear for level 6")
        // i think this is not needed,  maybe it's after level5?
//            routeTo(83) // position so we don't go through the 100 secret forest and get stuck
//
        obj(ZeldaItem.PowerBracelet, itemLoc = Objective.ItemLoc.None)
//        startHereAtAfterLevel4AndGather()

        seg("position for magic sword")
////            routeTo(32)
        goToAtPoint(33, FramePoint(11.grid, 3.grid))
//            // hard to get into position when its passable, maybe position it
        obj(ZeldaItem.MagicSword)
//
        6 using level6
        // maybe switch to boomerang here
        refillPotion(Dest.Shop.potionShopLevel6, before = Dest.level(5))

        phase("go to level 5")
        5 using level5

        phase("Gear for level 8")
        if (endLevel2BoomerangPickup) {
            seg("whistle to level 2")
            whistleTo(level = 2, thenFrom = 27)
            switchToBoomerang
        } else {
            seg("pre 8 potion")
            forestPotion()
        }
//        greenPotion() // for now, but there is a closer one for sure

//            obj(Dest.Shop.potionShopWest, itemLoc = Dest.Shop.ItemLocs.redPotion)

        // is the 10 secret necessary, eh
//            routeTo(78-16)
//            obj(Dest.Secrets.level2secret10)
        // grab level2 boomerang
        phase("get magic boomerang")
        if (endLevel2BoomerangPickup) {
            2 using levelPlan2Boomerang
            seg("pre 8 potion")
            refillPotion(Dest.Shop.potionShopForest, before = Dest.level(8))
        } //7.5, 8

        phase("pre 8 harvest")
        harvest(2) // didn't need this at all

        phase("and now level 8")
        // make sure approach from left
        // rather than right
        val aboveLevel8: MapLoc = 93
        routeTo(aboveLevel8)
        left
//        harvest()
        down
        right
        8 using level8
        seg("done with 8 get bombs")
        // was missing bombs
        if (DO_HARVEST) {
            routeNearLevel8ToGetBombs()
        }

        phase("items for level 7")
        // the shops are closer to level 3
        whistleTo(level = 3, thenFrom = 93)
        enoughForBait
        obj(Dest.Shop.blueRing, itemLoc = Dest.Shop.ItemLocs.bait, position = true)
        refillPotion(Dest.Shop.potionShopWest, before = Dest.Fairy.brownForest)
        fairyIfHurt(Dest.Fairy.brownForest, before = Dest.level(7))
        // prob do before level 7 too
        if (DO_HARVEST) {
            routeNearLevel3ToGetBombs()
        }
        7 using level7
        if (DO_HARVEST) {
            routeNearLevel3ToGetBombs()
        }
        // link gets most of the bombs for level 9 here
        routeTo(82)
        killForBombsHere()
        onlyIf({ !readyForLevel9(it) }) {
            refillPotion(Dest.Shop.potionShopWest, before = Dest.level(9))
            right
            right
            routeTo(56)
        }
        onlyIf({ it.frameState.mapLoc == 82 }) {
            whistleTo(level = 1, thenFrom = 83)
        }

        phase("go to level 9")
        9 using level9
        end()
    }

    private val level1: PlanBuilder.() -> Unit
        get() = Level1Plan.level1

    private val level2: PlanBuilder.() -> Unit
        get() = Level2Plan.level2

    private val levelPlan2Boomerang: PlanBuilder.() -> Unit
        get() = Level2Plan.levelPlan2Boomerang
    }

    private val levelPlan2Harvest2: PlanBuilder.() -> Unit
        get() = Level2Plan.levelPlan2Harvest2

    private val level3: PlanBuilder.() -> Unit
        get() = Level3Plan.level3

    private val level4: PlanBuilder.() -> Unit
        get() = Level4Plan.level4

    private val level5: PlanBuilder.() -> Unit
        get() = Level5Plan.level5

    private val level6: PlanBuilder.() -> Unit
        get() = Level6Plan.level6

    private val level7: PlanBuilder.() -> Unit
        get() = Level7Plan.level7

    private val level8: PlanBuilder.() -> Unit
        get() = Level8Plan.level8

    private val level9: PlanBuilder.() -> Unit
        get() = Level9Plan.level9

private fun PlanBuilder.startHereAtAfterLevel4AndGather() {
    startHereAt(
        raftLadderSetup.copy(
            hearts = 12,
            ring = ZeldaItem.BlueRing,
            sword = ZeldaItem.WhiteSword,
            rupees = 16,
            keys = 5,
            bombs = 8,
            potion = true,
            candle = true,
            arrowAndBow = true,
            magicKey = false,
            whistle = false,
            bait = false,
            setTriforce = true,
            boomerang = ZeldaItem.Boomerang
        )
    )
}

private fun PlanBuilder.startHereAtAfterLevel5() {
    startHereAt(
        raftLadderSetup.copy(
            hearts = 15,
            ring = ZeldaItem.BlueRing,
            sword = ZeldaItem.MagicSword,
            rupees = 200,
            keys = 4,
            bombs = 1,
            wand = true,
            potion = true,
            candle = true,
            arrowAndBow = true,
            magicKey = false,
            whistle = true,
            bait = false,
            setTriforce = true,
            boomerang = ZeldaItem.Boomerang
        )
    )
}

private fun PlanBuilder.startHereAtLoaded(bomb: Boolean = true, rupee: Int = 0) {
    startHereAt(
        raftLadderSetup.copy(
            ladderAndRaft = false,
            hearts = 16,
            rupees = rupee,
            bombs = if (bomb) 8 else 0,
            ring = ZeldaItem.BlueRing,
            sword = ZeldaItem.MagicSword,
            potion = true,
            candle = true,
            arrowAndBow = true,
//            magicArrowAndBow = true,
            magicKey = true,
            whistle = true,
            bait = true,
            setTriforce = true,
            boomerang = ZeldaItem.MagicalBoomerang
        )
    )
}
