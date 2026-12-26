package bot.plan.action

import bot.state.*
import bot.state.map.MapConstants
import bot.state.map.toGamePad
import bot.state.oam.oldWoman
import bot.state.oam.potion
import nintaco.api.API
import nintaco.api.ApiSource
import util.d
import util.ZRandom


class SwitchToItem(private val inventoryPosition: () -> Int = { Inventory.Selected.candle }) : Action {

    private val start = StartPresser()

    override fun complete(state: MapLocationState): Boolean =
        selectedItem(state) && state.frameState.inventory.isItemMenuOpen

    private fun selectedItem(state: MapLocationState): Boolean =
        state.frameState.inventory.selectedItem == inventoryPosition() // how does this map

    private fun directionToSelection(state: MapLocationState): GamePad {
        // doesn't work if you have the letter
        val item = state.frameState.inventory.selectedItem

        // for purposes of determining which way to move the cursor
        // use the potion position
        val selected = if (item == Inventory.Selected.letter) {
            Inventory.Selected.potion
        } else {
            item
        }

        return  if (selected < inventoryPosition()) {
            GamePad.MoveRight
        } else {
            GamePad.MoveLeft
        }
    }

    override fun nextStep(state: MapLocationState): GamePad {
        d {
            " selecting item selected=${selectedItem(state)} state=${
                state.frameState.inventory
                    .selectedItem
            } try to select ${inventoryPosition()}"
        }
        if (!state.frameState.inventory.isItemMenuOpen) {
            return start.next(press = !state.frameState.inventory.isItemMenuOpenOrOpening)
        }
        // this is weird, link cannot just keep pressing left for right, it has to
        // press none inbetween sometimes. Whatever this works
        return if (selectedItem(state) || ZRandom.nextBoolean()) {
            GamePad.None
        } else {
            directionToSelection(state)
        }
    }

    override fun target(): FramePoint {
        return FramePoint()
    }

    override fun path(): List<FramePoint> {
        return emptyList()
    }

    override val name: String
        get() = "SwitchToItem to ${inventoryPosition()}"
}

/** the game can miss a press, so this presses start again for as long as the menu has not reacted */
class StartPresser {
    private var framesWaiting = 0

    fun next(press: Boolean): GamePad {
        framesWaiting = if (press) framesWaiting + 1 else 0
        return if (framesWaiting % RETRY_EVERY in 1..HOLD_START) GamePad.Start else GamePad.None
    }

    private companion object {
        private const val RETRY_EVERY = 10
        private const val HOLD_START = 2
    }
}

class CloseItemMenu : Action {
    private val start = StartPresser()

    override fun complete(state: MapLocationState): Boolean =
        !state.frameState.inventory.isItemMenuOpenOrOpening

    override fun nextStep(state: MapLocationState): GamePad =
        start.next(press = state.frameState.inventory.isItemMenuOpen)

    override val name: String
        get() = "CloseItemMenu"
}

class SwitchToItemConditionally(private val inventoryPosition: () -> Int = { Inventory.Selected.candle }) : Action {
    constructor(inventory: Int) : this({ inventory })

    private val switchSequence = mutableListOf(
        // to do repeat pressing start then waiting
//        GoIn(2, GamePad.Start),
//        GoIn(30, GamePad.None),
        OnceAction(HitStartUntilItemScreenChanges()),
        OnceAction(WaitUntilDisplayingInventory()),
        SwitchToItem(inventoryPosition),
        OnceAction(CloseItemMenu()),
        // sometimes is just skip the killall
        GoIn(10, GamePad.None),
    )

    private val positionShoot = OrderedActionSequence(switchSequence, restartWhenDone = false)

    override fun complete(state: MapLocationState): Boolean {
        return (positionShoot.done || startedWithItem || !haveItem).also { d { "SwitchToItemConditionally complete $it" } }
    }

    override fun target(): FramePoint {
        return positionShoot.target()
    }

    private var firstStep = true
    private var startedWithItem = false
    private var haveItem = true

    override fun nextStep(state: MapLocationState): GamePad {
        d {"SwitchToItemConditionallyZ selected: ${state.frameState.inventory.selectedItem} try to select ${inventoryPosition()} complete ${complete(state)} positionShoot ${positionShoot.stepName}"}
        return if (firstStep && state.frameState.inventory.selectedItem == inventoryPosition()) {
            d {"Already have"}
            startedWithItem = true
            GamePad.None
        } else if (firstStep && !haveItem(state)) {
            haveItem = false
            GamePad.None
        } else {
            firstStep = false
            positionShoot.nextStep(state)
        }
    }

    private fun haveItem(state: MapLocationState): Boolean =
        inventoryPositionToHave(inventoryPosition(), state)

    private fun inventoryPositionToName(position: Int): String =
        when (position) {
            0 -> "Boomerang"
            1 -> "Bomb"
            2 -> "Arrow"
            4 -> "Candle"
            5 -> "Whistle"
            6 -> "Bait"
            7 -> "Potion"
            15 -> "letter"
            8 -> "Wand"
            else -> position.toString()
        }

    private fun inventoryPositionToHave(position: Int, state: MapLocationState): Boolean =
        // doesn't need to have all the potions really
        when (position) {
            0 -> state.frameState.inventory.hasBoomerang
            1 -> true // state.frameState.inventory.numBombs > 0
            2 -> true
            4 -> true // state.frameState.inventory.hasCandle
            5 -> true
            6 -> true
            7 -> state.frameState.inventory.hasPotion
            15 -> true //state.frameState.inventory.hasLetter
            8 -> state.frameState.inventory.hasWand
            else -> true
        }

    override val name: String
        get() = "SwitchToItemConditionally to ${inventoryPositionToName(inventoryPosition())}"
}

class UseItem(private val usedTimes: Int = 5) : Action {
    private var used = 3
    override fun complete(state: MapLocationState): Boolean =
        used > usedTimes

    override fun nextStep(state: MapLocationState): GamePad {
        return GamePad.B.also {
            used++
        }
    }

    override fun target(): FramePoint {
        return FramePoint()
    }

    override fun path(): List<FramePoint> {
        return emptyList()
    }

    override val name: String
        get() = "Use item $used"
}

class WaitForOldWoman : Action {
    override fun complete(state: MapLocationState): Boolean {
        return state.frameState.hasOldWoman
    }

    override fun nextStep(state: MapLocationState): GamePad {
        return GamePad.None
    }

    override val name: String
        get() = "WaitForOldWoman"
}

open class WaitAtMost(
    private val frames: Int,
    private val what: String,
    private val done: (MapLocationState) -> Boolean
) : Action {
    private var waited = 0

    override fun reset() {
        waited = 0
    }

    override fun complete(state: MapLocationState): Boolean =
        done(state) || waited >= frames

    override fun nextStep(state: MapLocationState): GamePad {
        waited++
        return GamePad.None
    }

    override val name: String
        get() = "Wait until $what $waited of $frames"
}

class WaitUntilShopIsOpen : WaitAtMost(350, "shop is open", { it.frameState.isShopOpen })

class WaitUntilGrumbleListens : WaitAtMost(200, "grumble listens", { it.frameState.isGrumbleListening })

private val FrameState.hasOldWoman
    get() = enemies.any { it.tile == oldWoman }

class OnceAction(action: Action) : WrappedAction(action) {
    private var completed = false

    override fun complete(state: MapLocationState): Boolean {
        completed = completed || wrapped.complete(state)
        d { "OnceAction complete ${wrapped.name} $completed"}
        return completed
    }
}

class HitStartUntilItemScreenChanges : Action {
    private var frames = 0
    override fun complete(state: MapLocationState): Boolean {
        return state.frameState.inventory.isItemMenuChanging
    }

    override fun nextStep(state: MapLocationState): GamePad {
        frames++
        return if (state.frameState.inventory.isItemMenuChanging) {
            d { " hit start until not changing"}
            GamePad.None
        } else {
            val r = frames % 10
            if (r < 3) {
                d { " hit start until START" }
                GamePad.Start
            } else if (r < 6) {
                GamePad.None
            } else if (r < 9) {
                d { " hit start until random"}
                state.bestDirection().toGamePad()
            } else {
                GamePad.None
            }
        }
    }

    override val name: String
        get() = "HitStartUntilItemScreenChanges"
}

class WaitUntilDisplayingInventory : Action {
    override fun complete(state: MapLocationState): Boolean {
        return state.frameState.inventory.isItemMenuOpen
    }

    override fun nextStep(state: MapLocationState): GamePad {
        return GamePad.None
    }

    override val name: String
        get() = "WaitUntilDisplayingInventory"
}

class WaitUntilDisplayingInventoryByPixels : Action {
    private val allPixels by lazy { IntArray(256 * 240) }

    private fun isShowingSelectInventory(): Boolean {
        // somehow get this value via API
        ApiSource.getAPI().getPixels(allPixels)
        val count = allPixels.count { it == 0 }
        d { " showing count $count"}
        return count < 60 // was == 40
    }

    override fun complete(state: MapLocationState): Boolean {
        return isShowingSelectInventory().also {
            if (!it) {
                d { " waiting to show inventory "}
            }
        }
    }

    override fun nextStep(state: MapLocationState): GamePad {
        // maybe hit start while waiting
        return GamePad.None
    }

    override val name: String
        get() = "WaitUntilDisplayingInventory"
}

private val FrameState.hasPotion
    get() = enemies.any { it.tile == potion }


// any time enter shop add this action just in case
class ShowLetterConditionally(
    steps: List<Action> = listOf(
        GoInConsume(MapConstants.twoGrid, GamePad.MoveUp),
        GoIn(50, GamePad.None),
//        WaitForPotionOrOldWoman(),
        WaitForOldWoman(),
//        SwitchToItem(Inventory.Selected.potionletter),
        SwitchToItemConditionally(Inventory.Selected.letter),
        UseItem(),
        // the lady talks first, then she sells the potions
        WaitUntilShopIsOpen(),
    )
) : Action {
    private var frameCt = 0

    private val sequence = OrderedActionSequence(steps, restartWhenDone = false)

    override fun complete(state: MapLocationState): Boolean {
        // if there is a potion in the inventory skip,
        // if there is just a letter then we need to show it I think
        return state.frameState.inventory.hasPotion || isLastStepComplete(state)
    }

    // the sequence is done as soon as its last step starts
    private fun isLastStepComplete(state: MapLocationState): Boolean =
        sequence.done && sequence.currentAction?.complete(state) != false

    override fun target(): FramePoint {
        return sequence.target()
    }

    override fun nextStep(state: MapLocationState): GamePad {
        d {"ShowLetterConditionally"}
        frameCt++
        return sequence.nextStep(state)
     }

    override val name: String
        get() = "ShowLetterConditionally current: ${sequence.currentAction?.name ?: "no action"}"
}