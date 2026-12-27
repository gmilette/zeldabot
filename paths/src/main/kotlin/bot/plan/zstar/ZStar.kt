package bot.plan.zstar

import util.log.RouteTimings
import bot.plan.action.*
import bot.plan.zstar.route.BreadthFirstSearch
import bot.state.*
import bot.state.map.Direction
import bot.state.oam.EnemyObjectTypes
import util.CostMap
import util.JsonFile
import util.Map2d
import util.d
import java.util.*

/**
 * a star implementations modified for zelda routing
 */
class ZStar(
    passable: Map2d<Boolean>,
    halfPassable: Boolean = true,
    isLevel: Boolean = false
) {
    fun passable(): Map2d<Boolean> {
        return neighborFinder.passable
    }
    private val allPassable = passable.copy().mapXy { i, i2 -> true }
    companion object {
        var DEBUG = false
        var DEBUG_B = false
        var DEBUG_V = false
        private val DEBUG_DIR = false
        val DEBUG_ONE = false

        // at 1000, link cant go into the squares
        // at 10000, it is slow, cant find way out of level3 angle room
        var MAX_ITER = 10000 // not sure if need more than this
        var SHORT_ITER = MAX_ITER // 5000 // not sure if i should use
        val LIMIT_ITERATIONS = false
        val DO_CORNERS = true
        val DO_MAKE_CORNERS = false

        const val nearEnemyCost = 10000
        const val onEnemyCost = 100000
        // this would make it safe
//        val HIGH_COST = nearEnemyCost - 1000 // less than near enemy so app can tell
        // a little worse than just plain near enemy
        const val HIGH_COST = nearEnemyCost + 1000

        /**
         * shouldn't need to have any extra off highway cost since link doesn't route there anyway, but still keep it
         * as slightly higher
         */
        const val OFF_HIGHWAY_COST = 10
        // link should never move off highway
//        const val OFF_HIGHWAY_COST = onEnemyCost - 1000
//        val HIGH_COST = onEnemyCost - 1000// this makes link avoid the swords even more, but also attack less
    }

    private var iterCount = 0

    // this really helps keep zelda on track, it's a little strict though walking half way
    // is also acceptable
    // the game is constantly trying to make link travel on one of these paths
    private val highwayDivisor = 8

    // try x,y
    private val initialMap: CostMap =
        passable.mapXyToCost { y, x -> if (x % highwayDivisor == 0 || y % highwayDivisor == 0) 1 else OFF_HIGHWAY_COST }

    // f values
    private val initialPassable = passable
    var costsF: CostMap = initialMap.copy()

    val neighborFinder = NeighborFinder(passable, halfPassable, isLevel)

    private val avoid = mutableListOf<FramePoint>()


    // if link cannot get to the target, instantly return an empty route.
    // like if they do not fit
    // if the cost of the path exceeds a maximum, also just dodge and wait
    // instead link should dodge
    // if the created route doesn't actually go to the target, just return an empty one
    // could return a RouteResult with boolean "found target"

    val customizer = GridCustomizer(initialMap, isLevel)
    val passableCustomizer = PassableGridCustomizer(initialPassable, neighborFinder)

    data class ZRouteParam(
        val start: FramePoint,
        val targets: List<FramePoint>,
        val projectiles: List<FramePoint> = emptyList(),
        val pointBeforeStart: FramePoint? = null,
        val enemies: List<FramePoint> = emptyList(),
        val isGoal: (FramePoint, Boolean, Int) -> Boolean = { _, _, _ -> false },
        val rParam: RouteTo.RoutingParamCommon = RouteTo.RoutingParamCommon(),
    ) {
        // bubbles and shots are in the list of enemies to avoid, but there is no reason to walk up to one
        fun pointsToApproach(): List<FramePoint> =
            enemies.filter { it.agent?.isWorthApproaching() ?: true }
                .ifEmpty { targets.filterNot { it.isZero } }
                .ifEmpty { enemies }

        private fun Agent.isWorthApproaching(): Boolean =
            state == EnemyState.Alive || (damaged && type !in EnemyObjectTypes.bubbles)
    }

    private fun sum(): Int {
        var sum = 0
        for (costRow in costsF.map) {
            sum += costRow.sum()
        }
        return sum
    }

    private fun CostMap.safe(point: FramePoint): Boolean =
        get(point) < 1000

    private fun CostMap.safeFromIntersect(point: FramePoint): Boolean =
        get(point) < nearEnemyCost // note: if a cell is "high cost" it will be less than this too

    private val file = JsonFile("routeInput", "safe")

    fun routeNearestSafe(
        param: ZRouteParam
    ): List<FramePoint> {
        if (DEBUG_B) {
            // keeps overwriting it
            file.write(param)
        }
        customize(param)
        return breadthSearch(param, param.start, targets = param.targets,
            pointBeforeStart = param.pointBeforeStart)
    }

    fun customize(param: ZRouteParam) {
        d { "Plan: iter = enemies ${param.enemies.size}" }
        val passable = RouteTimings.time(RouteTimings.PASSABLE) { passableCustomizer.customizePassable(param) }
        costsF = RouteTimings.time(RouteTimings.CUSTOMIZE) { customizer.customize(param) }
        neighborFinder.costF = costsF
        neighborFinder.passable = passable
    }

    fun customizeProgressed(param: ZRouteParam) {
        neighborFinder.passable = RouteTimings.time(RouteTimings.PASSABLE) { passableCustomizer.customizePassable(param) }
        // only for bfs
        val sequence = RouteTimings.time(RouteTimings.GRIDS) { customizer.progressedGrids(param) }
        costsF = sequence.costAt(0)
        neighborFinder.costF = costsF
        neighborFinder.costs = sequence
    }

    private fun breadthSearch(
        param: ZRouteParam,
        current: FramePoint,
        targets: List<FramePoint>,
        pointBeforeStart: FramePoint?,
        visited: MutableSet<FramePoint> = mutableSetOf()
    ): List<FramePoint> {
        d { " find neighbors bf "}
        val toExplore = neighborFinder.neighbors(current, from = pointBeforeStart).toMutableList()
        val cameFrom = mutableMapOf<FramePoint, FramePoint>()
        var finalPoint = FramePoint()

        // doesn't work. more testing needed
        // d { "start dodge targets $targets start $current toExplore: ${toExplore.size}" }
        var i = 0
        while (toExplore.isNotEmpty() && i < MAX_ITER) {
            if (DEBUG_B) {
                d { "$i: open nodes: ${toExplore.size} : $toExplore" }
            }
            // needs way more testing
//            customizer.setAllEnemyCosts(param, i)
            for (nearPoint in toExplore.toMutableList()) {
                if (DEBUG_B) {
                    d { "$i: -->explore $nearPoint cost=${costsF.get(nearPoint)} safe=${costsF.safe(nearPoint)} safeIntersect=${costsF.safeFromIntersect(nearPoint)}" }
                }
                // check if it intersects any enemies
///                if (costsF.safeFromIntersect(nearPoint)) {
                if (costsF.safe(nearPoint)) {
//                if (nearPoint in targets) {
                    finalPoint = nearPoint
                    toExplore.clear()
                    break;
                } else {
                    visited.add(nearPoint)
                    val neighbors = neighborFinder.neighbors(nearPoint, from = current) - visited
                    for (neighbor in neighbors) {
                        cameFrom[neighbor] = nearPoint
                    }
                    // evaluate all the neighbors, and randomly pick minimal cost
                    toExplore.addAll(neighbors)
                }
                i++
            }
        }

        val path = mutableListOf(finalPoint)
        if (DEBUG_B) {
            d { " came froms " }
            for (entry in cameFrom) {
                d { " ${entry.key} -> ${entry.value}" }
            }
            d { " came from $finalPoint" }
        }

        var lastPoint = finalPoint
        while (cameFrom.containsKey(lastPoint)) {
            lastPoint = cameFrom.getValue(lastPoint)
            path.add(0, lastPoint)
        }

        // add the current point because the route code assumes the current
        // point to be the first one in the path
        path.add(0, current)
        if (DEBUG_B) {
            d { " the final path is $path" }
        }
        return path
    }

    fun routeWithBfs(
        param: ZRouteParam,
        isGoal: (FramePoint, Boolean, Int) -> Boolean
    ): List<FramePoint> {
        customizeProgressed(param)

        val search = BreadthFirstSearch(isGoal, neighborFinder)
        if (search.isTheGoal(param.start, 0)) {
            RouteTimings.set(RouteTimings.BFS_MODE, RouteTimings.MODE_START_IS_GOAL)
            return emptyList()
        }
        val route = RouteTimings.time(RouteTimings.SEARCH) {
            search.breadthFirstSearch(param.start, targets = param.pointsToApproach())
        }.firstOrNull() ?: emptyList()
        d { " Route with bfs is ${route}"}
        return route
    }

    fun route(
        param: ZRouteParam
    ): List<FramePoint> {
        // used for debugging
        val totalCosts = mutableMapOf<FramePoint, Int>()
        // used for debugging
        val distanceToGoal = mutableMapOf<FramePoint, Int>()

        customize(param)

        val maxIter = MAX_ITER
        val targets = if (false && param.rParam.mapNearest) {
            param.targets.flatMap { NearestSafestPoint.nearestSafePoints(it, costsF, passable()) }
        } else {
            param.targets
        }

        //writePassableFile(param.forcePassable)

        val closedList = mutableSetOf<FramePoint>()
        val cameFrom = mutableMapOf<FramePoint, FramePoint>()

        val routeToGoal = param.rParam.finishWithinStrikingRange
        // really what I want is it to just seek ANY safe point
        var routeToSafe = false

        val startIsSafe = costsF.safe(param.start)
        // testing
        val routeSafe = false
        if (routeSafe && param.rParam.findNearestSafeIfCurrentlyNotSafe == true && !startIsSafe) {
            d { " dodge! "}
            return routeNearestSafe(param)
        } else {
            d { " make the route " }
        }

        // can result in NO_ROUTE, if already at target, or if already safe without routing anywhere
        val target = targets.toList().filter { costsF.safe(it) }.ifEmpty {
            routeToSafe = !startIsSafe
            if (routeToSafe) {
                d { " route to safe " }
            } else {
                d { " route to extra points " }
            }
            targets.flatMap { listOf(it.leftOneGrid, it.upOneGrid, it.downOneGrid, it.rightOneGrid,
                it.leftTwoGrid, it.upTwoGrid, it.downTwoGrid, it.rightTwoGrid ) }.filter { costsF.safe(it) }
        }.filter { costsF.safe(it) }
            // if all else fails just go with the original list
            .ifEmpty { targets.toList() }

//        d { " target before ${targets.size} now ${target.size}"}

        // stil getting NO ROUTE
//        d { "From safe: $startIsSafe cost = ${costsF.get(param.start)} targets size = ${target.size} routeToSafe=${routeToSafe}"}
//        d { " targets zstar: "}
//        for (framePoint in target) {
//            d { "$framePoint"}
//        }

        val openList = PriorityQueue<OpenNode>(compareBy { it.priority })

        val costFromStart = mutableMapOf(param.start to 0)
        var pointClosestToGoal = FramePoint()
        var pointClosestToGoalPathSize = Int.MAX_VALUE

        openList.add(OpenNode(param.start, 0))

        var done = false
        iterCount = 0
//        while (true && iterCount < MAX_ITER) {
        while (iterCount < maxIter) {
            iterCount++
            if (DEBUG) {
                d { " ****** ITERATION $iterCount open ${openList.size} ****** " }
            }
            if (DEBUG) {
                openList.forEach { node ->
                    val pt = node.point
                    d {
                        " open: ${pt.x}, ${pt.y} cost ${totalCosts[pt]} to " +
                                "goal" +
                                " " +
                                "${distanceToGoal[pt]}"
                    }
                }
            }
            // 6.5%
            val node = openList.poll() ?: break
            val point = node.point
            if (point in closedList) continue

            if (DEBUG) {
                d { " explore $point" }
            }

            // enemy target is always null currently, this is going to route to nearest
            // which is what we want anyway I think
            var doneBecause = "unknown"
            // iterCount > 0 check is here so that this doesn't return an empty route
            // if the current point really was in range of striking it wouldn't have entered
            // this routine
            done = when {
//                !startIsSafe -> {
//                    doneBecause = "safe"
//                    costsF.safe(point)
//                }
                param.rParam.finishWithinStrikingRange && param.isGoal(point, costsF.safe(point), 0) -> {
                    doneBecause = "goal"
                    true
                }
                (false && iterCount > 0 && param.rParam.finishWithinStrikingRange) -> {
                    doneBecause = "strike"
                    val inLongRange = param.rParam.finishWithinLongStrikingRange &&
                            // hard to do without direction..
                            AttackLongActionDecider.inStrikingRange(point, enemies = param.enemies)
                    // this does match how inRangeOf determines attacking
                    // TODO: Ignores sword in front of!!
                    AttackActionDecider.inStrikingRange(point, enemies = param.enemies)
                }
                (!routeToGoal && routeToSafe && costsF.safe(point)) -> {
                    doneBecause = "safe"
                    true
                }
                else -> {
                    doneBecause = "at target"
                    !routeToGoal && target.contains(point) // && costsF.safe(point)
                }
            }

            if (done) {
                if (DEBUG) {
                    d { " explore found: $point done because $doneBecause" }
                }
                closedList.add(point)
                // the point goal
                pointClosestToGoal = point
                break
            }

            closedList.add(point)

            // I think this is it
            val previousPoint =
                if (iterCount == 1 && param.pointBeforeStart != null) param.pointBeforeStart else cameFrom[point]
            val dir = previousPoint?.let {
                directionToDir(it, point)
            } ?: null
            val dist = previousPoint?.let { prev ->
                param.pointBeforeStart?.let { st ->
                    prev.distTo(param.pointBeforeStart)
                }
            } ?: null
            if (DEBUG) {
                d { "from prev=$previousPoint to $point ${if (point.onHighway) "*" else ""} dir $dir" }
            }

            neighborFinder.costF = costsF
            val fromPoint = cameFrom[point]
            d(DEBUG) { " find neighbors "}
            val neighbors =
                (neighborFinder.neighbors(point, dir, dist ?: 0, from = fromPoint) - closedList - avoid).shuffled()
            if (neighbors.isEmpty()) {
                d(DEBUG) { " no neighbors for $point closed: $closedList avoid: $avoid" }
            } else {
                d(DEBUG) { "found neighbors for $point: ${neighbors.size}" }
            }
            for (toPoint in neighbors) {
                // raw cost of this cell
                val cost = costsF.get(toPoint)
                //val cost = getQuadCost(toPoint)
                // add to the cost of the point
                val parentCost = costFromStart[point] ?: 0 // 99999
                // route to get to this point including parent
                val pathCost = cost + parentCost

                // min distance to link
                val minDistToLong = toPoint.distTo(param.start)
                val minDistToTarget = toPoint.minDistToAny(target)
                val costToGoal = if (routeToSafe) minDistToLong else minDistToTarget
                val totalCost = if (routeToGoal) pathCost else costToGoal + pathCost

                if (DEBUG) {
                    d {
                        " neighbor cost ${toPoint.x} ${toPoint.y} ${toPoint.direction ?: "n"} = $totalCost parent " +
                                "$parentCost toGoal = $costToGoal"
                    }
                }
                val costS = costFromStart.getOrDefault(toPoint, Int.MAX_VALUE)
                //  cost < maximumCost failed attempt to discourage
                if (pathCost < costS) {
                    // todo: prefer short path, so weight path length vs. distance to
                    if (pointClosestToGoal.isZero ||
                        costToGoal < (distanceToGoal[pointClosestToGoal] ?: Int.MAX_VALUE)
                    ) {
                        pointClosestToGoal = toPoint
                    }
                    distanceToGoal[toPoint] = costToGoal
                    costFromStart[toPoint] = pathCost
                    totalCosts[toPoint] = totalCost
                    cameFrom[toPoint] = point
                    // needs to test equality of directions
                    openList.add(OpenNode(toPoint, totalCost))
                }
//                } else {
//                    if (DEBUG) {
//                        d { " not passible $it" }
//                    }
//                }
            }

            if (DEBUG_ONE) {
                break
            }
        }

        d { " route iterations $iterCount"}

        if (DEBUG) {
            d { " ****** DONE $iterCount ****** " }
        }
        // only a goal search should give up; a target route falls back to the closest point
        if (routeToGoal && !done) {
            return emptyList()
        }
        // todo: actually should pick the best path so far..
        // if there is no goal, then use the closest point to the goal
        return generatePath(cameFrom, pointClosestToGoal, totalCosts).also {
            if (it.isEmpty() || it.size == 1) {
                if (DEBUG) {
                    d { " ****** EMPTY ****** " }
                }
//                writePassable(param.start)
            }
        }
    }

    private fun directionToDir(from: FramePoint, to: FramePoint): Direction {
        return NavUtil.directionToDir(from, to)
    }

    private fun pathSize(cameFrom: Map<FramePoint, FramePoint>, from: FramePoint): Int {
        var current = from
        var size = 0
        while (cameFrom.containsKey(current)) {
            current = cameFrom.getValue(current)
            size += 1
        }

        return size
    }

    private fun generatePath(
        cameFrom: Map<FramePoint, FramePoint>,
        endPoint: FramePoint,
        totalCosts: Map<FramePoint, Int> = emptyMap()
    ): List<FramePoint> {
        var current = endPoint

        val path = mutableListOf(current)
        while (cameFrom.containsKey(current)) {
            current = cameFrom.getValue(current)
            path.add(0, current)
        }
        if (DEBUG) {
            if (!cameFrom.containsKey(endPoint)) {
                d { "end point $endPoint has no path back to the start" }

                cameFrom.forEach { (t, u) ->
                    d { "came from $t -> $u" }
                }
            }
            d { " start " }
            path.forEach {
                d { "${it.x},${it.y} c ${totalCosts[it]}" }
            }
            d { " end " }
        }
        // !!! need to remove the DIR or it just doesnt work
        val pathAdjusted = path.toMutableList().map { it.noDir() }

        return pathAdjusted.also {
            if (DEBUG) {
                d {
                    it.fold("") { sum, e -> "$sum -> ${e.x},${e.y}${if (e.onHighway) "*" else ""}${if (e.isTopRightCorner) "C" else ""} ${e.direction ?: ""}" }
                }
            }
        }
    }

    fun clearAvoid() {
        avoid.clear()
    }

    private fun writePassableFile(forcePassable: List<FramePoint>) {
        if (forcePassable.isNotEmpty()) {
            d { " force passable " }
            passable().write("forcePassable.csv") { v, x, y ->
                when {
                    v -> "."
                    forcePassable[0].isInGrid(FramePoint(x, y)) -> "L"
                    else -> "X"
                }
            }
        }
    }

    private fun writePassable(start: FramePoint) {
        passable().write("passable.csv") { v, x, y ->
            when {
                x == start.x && y == start.y -> "L"
                v -> "."
                else -> "X"
            }
        }
    }
}

private data class OpenNode(val point: FramePoint, val priority: Int)