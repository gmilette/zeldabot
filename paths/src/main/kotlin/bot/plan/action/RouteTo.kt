package bot.plan.action

import util.log.DecisionLog
import util.log.RouteTimings
import bot.plan.action.RouteTo.RouteParam
import bot.plan.action.routeto.PointMoveAction
import bot.plan.action.routeto.RouteExecution
import bot.plan.action.routeto.RouteToGetInFrontOf
import bot.plan.zstar.FrameRoute
import bot.plan.zstar.ZStar
import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapCell
import util.LogFile
import util.d

class RouteTo(val params: Param = Param()) {
    private var routeAction = RouteExecution(params)

    companion object {
        /**
         * dont shoot the boomerang too much
         */
        private const val WAIT_BETWEEN_BOOMERANG = 20
        private const val WAIT_BETWEEN_NOT_BOOMERANG = 2
        var allowAttack = true
        fun hardlyReplan(dodgeEnemies: Boolean = true,
                         /** don't try to block or route around projectiles **/
                         ignoreProjectiles:  Boolean = false) = RouteTo(
            Param(
                planCountMax = 100,
                whatToAvoid =
                if (!dodgeEnemies) {
                    WhatToAvoid.None
                } else if (ignoreProjectiles) {
                    WhatToAvoid.JustEnemies
                } else {
                     WhatToAvoid.All
                }
            )
        )
    }

    data class Param(
        var planCountMax: Int = 20,
        /**
         * what obstacles to avoid
         */
        val whatToAvoid: WhatToAvoid = WhatToAvoid.All
    ) {
        companion object {
            /**
             * if ignore projectiles, then just avoid enemies
             * otherwise ignore enemies and projectiles
             */
            fun makeIgnoreProjectiles(ignoreProjectiles: Boolean): WhatToAvoid =
                if (ignoreProjectiles) {
                    WhatToAvoid.JustEnemies // ignore projectiles
                } else {
                    WhatToAvoid.All
                }
        }
    }

    enum class WhatToAvoid {
        None, // avoid nothing even if they exist
        JustProjectiles, // no enemies
        JustEnemies, // no projectiles
        All // include projectiles and enemies
    }

    data class RouteParam(
        /**
         * if set, use this map cell, otherwise look up from the current state
         */
        val overrideMapCell: MapCell? = null,
        /**
         * for attacking use B
         */
        val useB: Boolean = false,
        val allowBlock: Boolean = true,
        val allowAttack: Boolean = true,
        val allowRangedAttack: Boolean = true,
        val breadthFirst: Boolean = false,
        val rParam: RoutingParamCommon = RoutingParamCommon()
    )

    data class RoutingParamCommon(
        val forcePassable: List<FramePoint> = emptyList(),
        val forceImpassable: List<FramePoint> = emptyList(),
        // could be used to avoid spots in front of sword guys too
        val forceHighCost: List<FramePoint> = emptyList(),
        /**
         * ignored
         */
        @Deprecated("Ignored")
        val attackTarget: FramePoint? = null,
        /**
         * move any points to their nearest highway grid spot
         */
        val mapNearest: Boolean = false,
        /**
         * if true, stop searching when route puts link within striking range
         * otherwise route until reach the desired point
         */
        val finishWithinStrikingRange: Boolean = false,
        /**
         * good for the kill all scenario where everything must die
         * if link is just moving around though this will cause
         * too much distraction. Need a long range B weapon or full hearts available
         */
        val finishWithinLongStrikingRange: Boolean = false,
        /**
         * if current spot is not safe, get to a safe spot
         */
        val findNearestSafeIfCurrentlyNotSafe: Boolean = true
    )

    private val routeToFile: LogFile = LogFile("RouteTo", devType = true)

    var route: FrameRoute? = null
        private set
    private var planCount = 0

    fun needsRoute(
        state: MapLocationState,
        to: List<FramePoint>,
        param: RouteParam = RouteParam(),
        // pass in attack targets
        attackableSpec: List<Agent> = emptyList()
    ): GamePad {
        return GamePad.None
    }

    fun routeTo(
        state: MapLocationState,
        to: List<FramePoint>,
        param: RouteParam = RouteParam(),
        attackableSpec: List<Agent> = emptyList()
    ): GamePad {
        return routeAction.route(state, to, param, attackableSpec, this)
    }

    private fun writeFile(
        to: List<FramePoint>,
        state: MapLocationState,
        gamePad: GamePad
    ) {
        val target = to.minByOrNull { it.distTo(state.link) }
        val distTo = target?.distTo(state.link) ?: 0
        routeToFile.write(
            state.currentMapCell.mapLoc,
            target?.oneStr ?: "0_0",
            state.link.oneStr,
            distTo,
            planCount,
            gamePad.name
        )
    }

    fun makeNewRoute(
        param: RouteParam,
        state: MapLocationState,
        to: List<FramePoint>,
        avoid: List<Agent>,
        avoidProjectiles: List<Agent>,
        nextPoint: FramePoint,
        attackableSpec: List<Agent> = emptyList()
    ): FramePoint {
        RouteTimings.begin()
        val linkPt = state.frameState.link.point
        val ladder = state.frameState.ladder
        var nextPoint1 = nextPoint
        val passable = param.rParam.forcePassable.toMutableList()

        if (ladder != null) {
            passable.add(ladder.point)
        }

        val mapCell = param.overrideMapCell ?: state.currentMapCell

        val inFrontOfGrids = RouteToGetInFrontOf.getInFrontOfGrids(state)
        for (point in inFrontOfGrids) {
            d { "in front grid $point"}
        }

        // don't need I think
//        if (state.frameState.ladderDeployed) {
//            val dirToGo = state.bestDirection()
//            d { " make new route ladder deployed Go dir: $dirToGo"}
//            val modifier = if (dirToGo == Direction.None) {
//                GamePad.randomDirection(state.link).toDirection().pointModifier()
//            } else {
//                dirToGo.pointModifier()
//            }
//            return modifier(linkPt)
//        }

        val goalFunction = RouteTimings.time(RouteTimings.PREPARE) { IsGoal(routeAction, state, param, attackableSpec) }
        val bypassGoal = { point: FramePoint -> false}
        val paramZ = ZStar.ZRouteParam(
            start = linkPt,
            targets = to,
            pointBeforeStart = state.previousMove.from,
            enemies = avoid.pointsWithAgent,
            projectiles = avoidProjectiles.pointsWithAgent, // .map { it.point }, // don't add if there is no dodging
            isGoal = goalFunction::isGoal,
            rParam = param.rParam.copy(
                forcePassable = passable,
                forceHighCost = param.rParam.forceHighCost // + inFrontOfGrids // added in zstar
            )
        )

        val routePoints = if (param.breadthFirst) {
            val goalFunction = IsGoal(routeAction, state, param, attackableSpec)
            RouteTimings.time(RouteTimings.ROUTE) { mapCell.zstar.routeWithBfs(paramZ, goalFunction::isGoal) }
            // do the NO goal zstar route
        } else {
            RouteTimings.time(RouteTimings.ROUTE) { mapCell.zstar.route(paramZ) }
        }
        if (RouteTimings.enabled) {
            val nearest = state.aliveEnemies.minByOrNull { it.point.distTo(linkPt) }
            RouteTimings.note(RouteTimings.FRAME, state.frameState.currentFrame)
            RouteTimings.note(RouteTimings.LINK_X, linkPt.x)
            RouteTimings.note(RouteTimings.LINK_Y, linkPt.y)
            RouteTimings.note(RouteTimings.LINK_DIR, state.frameState.link.dir)
            if (nearest != null) {
                RouteTimings.note(RouteTimings.NEAREST_DIST, nearest.point.distTo(linkPt))
                RouteTimings.note(RouteTimings.NEAREST_TYPE, nearest.typeByte)
                RouteTimings.note(RouteTimings.NEAREST_FRONT_OK, nearest.canAttackFront(state.frameState.level))
            }
        }
        RouteTimings.end(
            mapLoc = state.frameState.mapLoc,
            algorithm = if (param.breadthFirst) "bfs" else "astar",
            enemies = avoid.size,
            projectiles = avoidProjectiles.size,
            pathSize = routePoints.size,
            canAttack = goalFunction.determine.preparation.canAttack,
            canUseSword = state.frameState.canUseSword,
            linkAttacking = state.frameState.linkDoingAnAttack(),
            attackable = goalFunction.determine.preparation.attackable(state.frameState.link.dir).size
        )
        route = FrameRoute(routePoints)

        route?.next15()
        nextPoint1 = route?.popOrEmpty() ?: FramePoint() // skip first point because it is the current location
        nextPoint1 = route?.popOrEmpty() ?: FramePoint()
        if (nextPoint1.isZero) {
            d { "NO ROUTE" }
        } else {
            d { " router size: ${route?.numPoints ?: 0} goal: ${goalFunction.getGoalAction(nextPoint1, isSafe = true, 0)}" }
            route?.next5()
//            d { " next 100 "}
//            route?.next100()
        }
        planCount = 0
        val pointDir = route?.decideDirection(linkPt, state.frameState.link.dir) ?: nextPoint1.direction
        if (DecisionLog.enabled) {
            DecisionLog.note(DecisionLog.BFS_MODE, RouteTimings.countOf(RouteTimings.BFS_MODE))
            DecisionLog.note(DecisionLog.ITERATIONS, RouteTimings.countOf(RouteTimings.BFS_ITERATIONS))
            DecisionLog.note(DecisionLog.PATH_SIZE, routePoints.size)
            DecisionLog.note(DecisionLog.FIRST_STEP_X, nextPoint1.x)
            DecisionLog.note(DecisionLog.FIRST_STEP_Y, nextPoint1.y)
            DecisionLog.note(DecisionLog.FIRST_STEP_DIR, pointDir)
            DecisionLog.note(DecisionLog.PATH_END_X, routePoints.lastOrNull()?.x)
            DecisionLog.note(DecisionLog.PATH_END_Y, routePoints.lastOrNull()?.y)
            val costs = mapCell.zstar.neighborFinder.costs
            if (param.breadthFirst && costs.costs.isNotEmpty()) {
                DecisionLog.note(DecisionLog.DANGER_HERE, costs.costAt(0).get(linkPt))
                if (!nextPoint1.isZero) DecisionLog.note(DecisionLog.DANGER_FIRST_STEP, costs.costAt(1).get(nextPoint1))
            }
        }
        d { " next is $nextPoint1 of ${route?.numPoints ?: 0}" }
        return nextPoint1.copy(direction = pointDir)
    }
}

class IsGoal(
    private val routeAction: RouteExecution,
    private val state: MapLocationState,
    private val param: RouteParam,
    attackableSpec: List<Agent> = emptyList()
) {
    val determine = routeAction.getDetermine(state, param, attackableSpec)
    fun isGoal(point: FramePoint, isSafe: Boolean, framesProgressed: Int): Boolean {
        val action = getGoalAction(point, isSafe, framesProgressed)
//            action == PointMoveAction.LongAttack || action == PointMoveAction.ShortAttack || action == PointMoveAction.BoomerangAttack
        return action != PointMoveAction.Route
    }

    fun getGoalAction(point: FramePoint, isSafe: Boolean, framesProgressed: Int): PointMoveAction =
        // TODO: Have to progress enemies, attackable agents, and boomerangable
        determine.nextAttackAction(state, emptyList(),
            state.frameState.enemies, // not sure if this will contain what i want
            param, routeAction.boomerangCt,
            routeAction.theAttack.isAttacking(state),
            faceEnemy = isSafe && false, // just for now never face the enemy
            framesProgressed = framesProgressed,
            link = point, linkDir = point.direction ?: Direction.None
        )
}