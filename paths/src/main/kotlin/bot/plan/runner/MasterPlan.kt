package bot.plan.runner

import bot.plan.action.Action
import bot.plan.action.EndAction
import bot.plan.action.StartHereAction
import bot.plan.action.StartHereByLocationAction
import bot.state.MapCoordinates
import bot.state.MapLoc
import bot.state.MapLocationState
import bot.state.map.Objective
import util.d
import util.i

// master plan
// - plan phase (main thing doing, get to lev 1, gather stuff for lev 3, just
// a name
//  - plan segment (sub route
//  -- plan objective (per screen)

class MasterPlan(val segments: List<PlanSegment> = emptyList()) {
    private var justRemoved: PlanStep = PlanStep(PlanSegment("", "", emptyList()), EndAction())

    private var initialPlanSize: Int = 0

    private var giant = segments.flatMap { seg -> seg.plan.map { PlanStep(seg, it) } }.toMutableList().also {
        initialPlanSize = it.size
//        if (initialPlanSize == 0) {
//            throw RuntimeException("Ahh")
//        }
        d { " created plan with $initialPlanSize actions" }
        for (planStep in it) {
            // level mapLoc action name
            planStep.action.apply {
                d { "$levelLoc $actionLoc $name" }
            }
        }
    }

    fun reset() {
        justRemoved = PlanStep(PlanSegment("", "", emptyList()), EndAction())
        giant = segments.flatMap { seg -> seg.plan.map { PlanStep(seg, it) } }.toMutableList().also {
            initialPlanSize = it.size
            d { " reset: created plan with $initialPlanSize actions" }
        }
    }

    val actionsLeft: Int
        get() = initialPlanSize - giant.size

    val percentDoneInt: Int
        get() = (percentDone * 100).toInt()

    val percentDone: Float
        get() = actionsLeft.toFloat() / initialPlanSize.toFloat()

    val complete: Boolean
        get() = giant.isEmpty()

    fun current(): Action =
        giant.first().action

    fun next(): Action =
        if (giant.isEmpty()) {
            EmptyAction()
        } else {
            giant[0].action
        }

    fun nextAfter(): Action =
        if (giant.size <= 1) {
            EmptyAction()
        } else {
            giant[1].action
        }

    fun pop(): Action {
        justRemoved = giant.removeFirst()
        return justRemoved.action.also {
            i { "--> switch to ${it.name} ${it.actionLoc}, ${it.levelLoc}" }
        }
    }

    private fun dynamicSegment(action: Action) = PlanSegment("any", "any", listOf(action))

    fun push(action: Action) {
        i { "--> push to ${action.name}" }
        giant.add(0, PlanStep(dynamicSegment(action), action))
    }

    fun findStartHere(): StartHereByLocationAction? =
        giant.map { it.action }.firstOrNull { it is StartHereByLocationAction } as? StartHereByLocationAction

    fun getPlanPhase(phaseName: String, segment: String? = null): MasterPlan =
        MasterPlan(segments.filter { segment == null || it.name == segment }.filter { it.phase == phaseName })

    fun getPlanAfter(phaseName: String, seg: String = ""): MasterPlan {
        val index = segments.indexOfFirst { it.phase == phaseName && (seg.isEmpty() || it.name == seg) }
        return MasterPlan(segments.subList(index, segments.size))
    }

    fun between(level: Int, from: MapLoc, to: MapLoc): List<Action> {
        val steps = segments.flatMap { it.plan }
        var room = MapCoordinates(-1, -1)
        val rooms = steps.map { step ->
            if (step.actionLoc >= 0 && step.levelLoc >= 0) {
                room = MapCoordinates(step.levelLoc, step.actionLoc)
            }
            room
        }
        val arrivals = rooms.indices.filter { it == 0 || rooms[it - 1] != rooms[it] }
        val starts = arrivals.filter { rooms[it] == MapCoordinates(level, from) }
        val end = arrivals.firstOrNull { arrival ->
            rooms[arrival] == MapCoordinates(level, to) && starts.any { it <= arrival }
        }
        requireNotNull(end) { "the plan never goes from $level:$from to $level:$to" }
        val afterStart = starts.last { it <= end } + 1
        val leaving = rooms.indices.firstOrNull { it > end && rooms[it] != rooms[end] } ?: steps.size
        return steps.subList(afterStart, leaving)
    }

    fun skipToLocation(mapLoc: MapLoc, level: Int): Action {
        var keepGoing = true
        var current = pop()
        while(keepGoing && giant.isNotEmpty()) {
            val first = giant.first().action
//            d { " SEARCH one ${first.actionLoc} at lev ${first.levelLoc} for $mapLoc at level ${level}"}
             if (first.actionLoc == mapLoc && first.levelLoc == level) {
                d { " search plan move ${first.actionLoc} " }
                // stop
                keepGoing = false
                 current = pop()
            } else {
                current = pop()
            }
        }
        return current
    }

    fun skipToStartAt(): Action {
        var ct = 0
        return if (true) {
            var action = pop()
            while (action !is StartHereByLocationAction) {
                action = pop()
//                d { " skip ${action.name}" }
                ct++
            }
            d { " advanced $ct steps" }
            action
        } else {
            pop()
        }
    }

    /**
     * return the next action
     */
    fun skipToStart(): Action {
        var ct = 0
        return if (hasStartHere) {
            var action = pop()
            while (action !is StartHereAction) {
                action = pop()
                d { " skip ${action.name}" }
                ct++
            }
            action.restoreSaveSlot()
            d { " advanced $ct steps" }
            action
        } else {
            pop()
        }
    }

    private val hasStartHere: Boolean
        get() = giant.any { it.action is StartHereAction }

    private val numMoves: Int
        get() = if (giant.isNullOrEmpty()) 0 else giant.count {
            true
//            it.action is MoveTo
        }

    fun log() {
        val first = giant.firstOrNull()

        first?.inSegment?.apply {
            d { "*** ${phase}: ${name}: ${first.action.name}" }
        }
    }

    fun toStringCurrentPlanPhase(): String =
        justRemoved.inSegment.toStringShort()

    fun toStringCurrentPhase(): String =
        justRemoved.inSegment.phase

    fun toStringCurrentSeg(): String =
        justRemoved.inSegment.name

    fun currentSeg(): PlanSegment =
        justRemoved.inSegment

    override fun toString(): String {
        val first = giant.firstOrNull()

        val text = first?.inSegment?.let {
            "**** Phase: ${it.phase}: seg: ${it.name}: action:${first.action.name}"
        } ?: ""

        return text
    }

    fun toStringAll(): String {
        var text = ""
        for ((i, step) in giant.withIndex()) {
            text += "$i ${step.action.name} \n"
        }

        return text
    }
}

class EmptyAction : Action {
    override fun complete(state: MapLocationState): Boolean {
        return true
    }

    override val name: String
        get() = "empty"
}

data class PlanStep(val inSegment: PlanSegment, val action: Action)

data class PlanSegment(
    val phase: String,
    val name: String,
    val plan: List<Action>,
    val objective: Objective = Objective.empty
) {
    override fun toString(): String {
        return plan.fold("") { R, t -> "$R $t " }
    }

    fun toStringShort(): String =
        "ph: $phase seg: $name"
}
