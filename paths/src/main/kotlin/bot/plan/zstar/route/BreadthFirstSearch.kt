package bot.plan.zstar.route

import bot.plan.action.distTo
import bot.plan.zstar.NeighborFinder
import bot.plan.zstar.ZStar.Companion.DEBUG_B
import bot.plan.zstar.ZStar.Companion.MAX_ITER
import bot.plan.zstar.isSafe
import bot.state.FramePoint
import bot.state.dirTo
import bot.state.distTo
import util.RouteTimings
import util.d
import java.util.*

typealias Path = List<FramePoint>

private var idCt = 0

data class SearchNode(
    val point: FramePoint,
    val path: List<FramePoint>,
    val depth: Int,
    val foundSafe: Boolean = false,
    val cost: Int,
    val id: Int = idCt++,
)

class CachingGoalChecker(
    private val isGoalCheck: (FramePoint, Boolean, Int) -> Boolean = { _, _ , _ -> false },
) {
    private val framePointFramesComparator: Comparator<GoalAt> = compareBy({ it.point.x }, { it.point.y }, { it.point.direction?.ordinal ?: -1 }, { it.frames })
    data class GoalAt(val point: FramePoint, val frames: Int)
    private val cache = TreeMap<GoalAt, Boolean>(framePointFramesComparator)

    fun isGoal(framePoint: FramePoint, isSafe: Boolean, framesProgressed: Int): Boolean {
        RouteTimings.count(RouteTimings.GOAL_CALLS)
        return cache.getOrPut(GoalAt(framePoint, framesProgressed)) {
            RouteTimings.count(RouteTimings.GOAL_MISSES)
            RouteTimings.time(RouteTimings.GOAL) { isGoalCheck(framePoint, isSafe, framesProgressed) }
        }
    }
}


class BreadthFirstSearch(
    isGoal: (FramePoint, Boolean, Int) -> Boolean = { _, _, _, -> false },
    private val neighborFinder: NeighborFinder,
) {
    private val goalChecker = CachingGoalChecker(isGoal)

    companion object {
        val MAX_PATHS = 3
        val framePointComparator: Comparator<FramePoint> = compareBy({ it.x }, { it.y }, { it.direction?.ordinal ?: -1 })
    }

    private fun sortByCostThenSize(foundPaths: List<FoundPath>): List<List<FramePoint>> {
        return foundPaths.sortedWith(compareBy({ it.cost }, { it.path.size })).map { it.path }
    }

    private fun sortPathsByBestFirst(foundPaths: List<List<FramePoint>>): List<List<FramePoint>> {
        return foundPaths.sortedWith(
            compareBy<List<FramePoint>> { countUnsafe(it) }
                .thenBy { it.size }
        )
    }

    private fun sortPathsByBestFirstDist(foundPaths: List<List<FramePoint>>, enemies: List<FramePoint>): List<List<FramePoint>> {
        return foundPaths.sortedWith(
            compareBy<List<FramePoint>> { countUnsafe(it) }
                .thenByDescending { it.countDistance(enemies) }
        )
    }

    private fun List<FramePoint>.countDistance(enemies: List<FramePoint>): Int {
        val sum: Int = sumOf { it.distTo(enemies) }
        return sum
    }

    private fun countSafe(path: List<FramePoint>): Double {
        val sum: Double = path.sumOf { if (neighborFinder.isSafe(it)) 1.0 else 0.0 }
        return sum
    }

    private fun countUnsafe(path: List<FramePoint>): Double {
        val sum: Double = path.sumOf { if (neighborFinder.isSafe(it)) 0.0 else 1.0 }
        return sum
    }

    /**
     * search out from current location
     * and find all goals
     * then we have
     */
    fun isTheGoal(point: FramePoint, framesProgressed: Int): Boolean {
        d { " goal from $point}"}
        return goalChecker.isGoal(point, true, framesProgressed)
    }

    private fun isSafe(point: FramePoint): Boolean {
        return neighborFinder.isSafe(point)
    }

    // this should return an action not a point

    // for each step in the breadth first search, move the enemies closer to link
    // regardless if the enemy is moving in the direction as link, just assume it's going
    // to do the worst thing
    // if I know the direction the enemy is facing, then be smart.
    // some enemies only travel on the highways
    /**
     * @param time how long to progress enemy
     */
    private fun progressEnemies(speed: Int = 1, time: Int) {
        // for now, only progress projectiles, how fast do they go? let's say 1 pixel per frame?
    }

    data class FoundPath(val path: List<FramePoint>, val cost: Int)


    data class PathResult(val path: List<Path>, val closestToEnemyPath: Path?)

    // safe goal
    // link is safe, get closer to enemy
    // link is not safe, still take the same route to get closest to the enemy
    // link is not safe, route to any unsafe goal, and if there are no goals, pick route that gets closest to an ememy
    // otherwise route towards the center of the screen or random or stand still
    fun breadthFirstSearch(
        start: FramePoint,
        targets: List<FramePoint> = emptyList(),
        maxDepth: Int = 5000,
        safeFirst: Boolean = true,
    ): List<Path> {
        val safeRun = breadthFirstSearchRun(start, targets, maxDepth, safeFirst)
        return when {
            safeRun.path.isNotEmpty() -> {
                d { " Path type --> SafePath"}
                RouteTimings.set(RouteTimings.BFS_MODE, if (safeFirst) RouteTimings.MODE_SAFE_GOAL else RouteTimings.MODE_RELAXED_GOAL)
                safeRun.path
            }
            safeRun.closestToEnemyPath == null -> when {
                safeFirst -> {
                    d { " Path type --> No safe paths retry"}
                    breadthFirstSearch(start, targets, maxDepth, safeFirst = false)
                }
                else -> {
                    d { " Path type --> No paths at all"}
                    RouteTimings.set(RouteTimings.BFS_MODE, RouteTimings.MODE_NOTHING)
                    emptyList()
                }
            }
            else -> {
                d { " Path type --> No goal take closest path"}
                RouteTimings.set(RouteTimings.BFS_MODE, if (safeFirst) RouteTimings.MODE_SAFE_CLOSEST else RouteTimings.MODE_RELAXED_CLOSEST)
                listOf(safeRun.closestToEnemyPath)
            }
        }
    }

    fun breadthFirstSearchRun(
        start: FramePoint,
        targets: List<FramePoint> = emptyList(),
        maxDepth: Int = 5000,
        safeFirst: Boolean = true,
    ): PathResult {
        val queue = PriorityQueue<SearchNode>( compareBy { it.cost })
        val visited = TreeSet(framePointComparator)
        val foundPaths = mutableListOf<FoundPath>()
        val defaultFoundSafe = !safeFirst
        var closestSafeRoute: FoundPath? = null

        queue.offer(SearchNode(start, listOf(start), 0, foundSafe = defaultFoundSafe, cost = 0))
        
        var iterations = 0
        while (queue.isNotEmpty() && iterations < MAX_ITER && foundPaths.size < MAX_PATHS) {
            val current = queue.poll()
            
            if (DEBUG_B) {
                d { "$iterations: exploring ${current.point} at depth ${current.depth} queue: ${queue.size}" }
                for (node in queue) {
                    d { "   $iterations: $node" }
                }
                if (DEBUG_B) {
                    d { "currentNode: $current" }
                }
            }
            
            if (current.depth > maxDepth) continue

            // maybe just do limited path length
            // then pick safest
            // generally going towards safety is going to help keep link alive
            // an opportunity to attack will appear

            // how would this work if it was an 8x8 grid?
            // start at nearest point on grid. then at end of grid.
            //  before routing on the grid. explore the routes within 8 or 16 depth, if there is nothing there, then change
            //  to the 8 grid route, and explore it all. Maybe if it find no action it can find the safest route that leads
            // to a grid location instead. Rough 8 grid is all i need to create a go in X direction.

            if (current.foundSafe && goalChecker.isGoal(current.point, true, current.depth)) {
                // Ensure the final path includes the current point (last visited point)
                val completePath = if (current.path.last() == current.point) {
                    current.path
                } else {
                    current.path + current.point
                }
                
                foundPaths.add(FoundPath(completePath, cost = current.cost))
                if (DEBUG_B) {
                    d { "Found goal path: $completePath" }
                }
                visited.add(current.point)
                continue
            }
            
            if (current.point in visited) continue
            iterations++
            visited.add(current.point)

            if (targets.isNotEmpty() && (!safeFirst || current.foundSafe)) {
                val close = targets.minOf { it.distTo(current.point) }
                if (closestSafeRoute == null || (close < closestSafeRoute.cost)) {
                    closestSafeRoute = FoundPath(current.path, close)
                }
            }

            val from = current.path.getOrNull(current.path.size - 2)

            val neighbors = neighborFinder.neighbors(
                current.point, 
                from = from
            )
            if (DEBUG_B) {
                d { "Neighbors of ${current.point} from ${from}: $neighbors" }
            }

            for (neighbor in neighbors - visited) {
                val depth = current.depth + 1
                val costFAt = neighborFinder.costs.costAt(depth)

                val safe = !safeFirst || costFAt.isSafe(neighbor)
                val shouldExplore = if (current.foundSafe) safe else true
                val newFoundSafe = current.foundSafe || safe

                if (shouldExplore) {
                    val newPath = current.path + neighbor.copy(
                        direction = current.point.dirTo(neighbor)
                    )

                    val cost = costFAt.get(neighbor)
                    d(DEBUG_B) { "  $neighbor: $cost to $newPath" }

                    queue.offer(
                        SearchNode(
                            point = neighbor,
                            path = newPath,
                            depth = depth,
                            foundSafe = newFoundSafe,
                            cost = current.cost + cost,
                        )
                    )
                } else {
                    d { " do not explore "}
                }
            }
        }
        
        RouteTimings.count(RouteTimings.BFS_ITERATIONS, iterations)

        if (DEBUG_B) {
            d { "BFS completed: found ${foundPaths.size} paths in $iterations iterations" }
            for (path in foundPaths) {
                val dist = path.path.countDistance(targets)
                d { "BFS path: ${path.path.size} $path $dist"}
            }
        }

        d { "BFS sort by size" }
        return PathResult(sortByCostThenSize(foundPaths), closestSafeRoute?.path)
        .also {
            if (DEBUG_B) {
                d { "BFS sorted" }
                for (path in it.path) {
                    val dist = path.countDistance(targets)
                    d { "BFS sorted path: ${path.size} $path $dist"}
                }
            }
        }
    }
}

