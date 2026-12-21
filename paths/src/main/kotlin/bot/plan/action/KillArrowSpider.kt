package bot.plan.action

import bot.state.*
import bot.state.map.MapConstants
import bot.state.map.andAHalf
import bot.state.map.grid
import bot.state.oam.spiderHeadOpen
import bot.state.oam.spiderHeadOpening
import util.d

// assume switched to arrow
class KillArrowSpider : Action {
    object KillArrowSpiderData {
        // should be the middle of the attack area
        val attackAreaLeftSideMiddleVertical = FramePoint(8.grid, 7.grid)
        val attackAreaLeftSideMiddleVerticalBottom = FramePoint(8.grid, 8.grid)
        val safeArea = FramePoint(7.grid.andAHalf, 9.grid)
        val emergeArea = safeArea.upOneGrid
    }

    private val positionShootActions = mutableListOf<Action>(
        InsideNavAbout(
            KillArrowSpiderData.attackAreaLeftSideMiddleVerticalBottom,
            MapConstants.oneGrid / 2, // stay in middle
            vertical = 4,
            negVertical = 4
        )
    ).also { list ->
        repeat(5) {
            list.add(GoIn(3, GamePad.MoveUp, reset = true))
            // only shoot if the nose is open
            list.add(GoIn(3, GamePad.B, reset = true) { state ->
                state.vulnerable()
            })
            list.add(GoIn(3, GamePad.None, reset = true))
        }
    }

    private val positionShoot = OrderedActionSequence(positionShootActions)

    private val criteria = DeadForAWhile(limit = 200) {
        it.clearedWithMinIgnoreLoot(0)
    }

    override fun complete(state: MapLocationState): Boolean = criteria(state)

    override fun target(): FramePoint {
        return positionShoot.target()
    }

    override fun nextStep(state: MapLocationState): GamePad {
        d { "KillArrowSpider" }
        criteria.nextStep(state)

        // if I can detect the nose open then, I can dodge while that is happening
        // otherwise, just relentlessly attack

        return positionShoot.nextStep(state)
    }

    override val name: String
        get() = "KillArrowSpider ${criteria.frameCount}"
}


// start 8_62_m_b
fun killSpider(): Action {
    return NoEscapeAction(DecisionAction(EnsureHaveArrows(emergeAndKill()), Optional(HideFromSpider())) { state ->
        (state.vulnerable() || state.aliveEnemies.isEmpty())
    })
}

class NoEscapeAction(wrapped: Action) : WrappedAction(wrapped) {
    override val escapeActionEnabled: Boolean
        get() = false
}

class EnsureHaveArrows(val action: Action) : WrappedAction(action) {
    override fun nextStep(state: MapLocationState): GamePad {
        executeRupeeCheat(state, 20, "archery")
        return super.nextStep(state)
    }
}

private fun emergeAndKill(): Action {
    val emerge = InsideNav(KillArrowSpider.KillArrowSpiderData.emergeArea, tag = "emerge from spider", allowAttack = false)
    val kill = KillAll(useBombs = true,
        allowBlock = true, // but if spider head isn't open, do block
        targetOnly = listOf(spiderHeadOpen, spiderHeadOpening))
//        targetOnly = listOf(spiderHeadOpen, spiderHeadOpening, spiderClaw2, spiderClaw))
    return DecisionAction(Optional(emerge), kill) { state ->
        state.frameState.link.point.toRect().intersect(KillArrowSpider.KillArrowSpiderData.safeArea.toRect())
    }
}

private fun MapLocationState.vulnerable(): Boolean = frameState.enemiesUncombined
    .any { it == spiderHeadOpen || it == spiderHeadOpening }

class HideFromSpider : Action {
    private val goTo = InsideNav(KillArrowSpider.KillArrowSpiderData.safeArea, tag = "hide from spider", allowAttack = false)
    private val doNothing = DoNothing()

    private val goToAndStay = DecisionAction(goTo, doNothing) { state ->
        state.awayFromSafeArea()
    }

    override fun complete(state: MapLocationState): Boolean {
        return goToAndStay.complete(state)
    }

    override fun nextStep(state: MapLocationState): GamePad {
        return goToAndStay.nextStep(state)
    }
}

private fun MapLocationState.awayFromSafeArea() = !link.safeInLevelDoorway()
