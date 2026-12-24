package bot.plan.zstar

import bot.plan.action.routeto.RouteToGetInFrontOf
import bot.plan.zstar.ZStar.Companion.HIGH_COST
import bot.plan.zstar.ZStar.Companion.OFF_HIGHWAY_COST
import bot.plan.zstar.ZStar.Companion.nearEnemyCost
import bot.plan.zstar.ZStar.ZRouteParam
import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapConstants
import util.CostMap
import util.Map2d
import util.d

typealias PassableMap = Map2d<Boolean>

fun CostMap.isSafe(point: FramePoint): Boolean =
    get(point) < 100


class PassableGridCustomizer(
    val initialPassable: PassableMap,
    val neighborFinder: NeighborFinder
) {
    fun customizePassable(param: ZRouteParam): PassableMap {
        val passable = resetPassable(param.start)
        setForcePassable(passable, param.rParam.forcePassable)
        setForcePassable(passable, param.rParam.forceImpassable, setTo = false)
        if (param.rParam.forceImpassable.any { it.stopsLinkAt(param.start) }) {
            setForcePassable(passable, listOf(param.start))
        }
        return passable
    }

    private fun resetPassable(start: FramePoint): PassableMap {
        // and no neighbors
        d { " reset passable " }
        val initialNeighbors = neighborFinder.neighbors(start, Direction.None)
        val passable = if (initialNeighbors.isNotEmpty() && neighborFinder.passableAndWithin(start)) {
            initialPassable.copy()
        } else {
            d { " !!! ALL *not* PASSABLE !!! ESCAPE!"}
            // make current block passable
            initialPassable.copy().also {
                it.modifyTo(start, 16, true)
            }
        }
        return passable
    }

    // only the lower half of Link collides
    private fun FramePoint.stopsLinkAt(link: FramePoint): Boolean =
        link.x in x - MapConstants.oneGrid + 1 until x + MapConstants.oneGrid &&
            link.y in y - MapConstants.oneGrid + 1 until y + MapConstants.halfGrid

    private fun setForcePassable(passable: PassableMap, passableSpot: List<FramePoint> = emptyList(), setTo: Boolean = true) {
        if (passableSpot.isNotEmpty()) {
            d { " force passable $passableSpot" }
            for (spot in passableSpot) {
                passable.modifyTo(spot, MapConstants.oneGrid, setTo)
            }
        }
    }
}

class GridCustomizer(
    val initialMap: CostMap,
    isLevel: Boolean = false
) {
    private val minDangerX = if (isLevel) LevelObjectBounds.SAFE_MAX_X + 1 else 0
    private val maxDangerX = if (isLevel) LevelObjectBounds.SAFE_MIN_X - 1 else Int.MAX_VALUE
    private val minDangerY = if (isLevel) LevelObjectBounds.SAFE_MAX_Y + 1 else 0
    private val maxDangerY = if (isLevel) LevelObjectBounds.SAFE_MIN_Y - 1 else Int.MAX_VALUE

    fun customize(param: ZRouteParam): CostMap {
        val costsF = initialMap.copy()
        setEnemyCostsByIntersect(costsF, param.enemies.filterNot { it.stunnedUntilPassedBy(param.start) }, param.projectiles, 0)
        setForceHighCost(costsF, param.rParam.forceHighCost)
        return costsF
    }

    fun progressedGrids(param: ZRouteParam, maxProgressionFrames: Int = MapConstants.threeGrid): CostFSequence {
        val costs = mutableListOf<CostMap>()
        val base = initialMap.copy()
        setForceHighCost(base, param.rParam.forceHighCost)
        for (progress in 0..maxProgressionFrames) {
            val costsF = base.copy()
            setEnemyCostsByIntersect(costsF, param.enemies, param.projectiles, progress)
            costs.add(costsF)
        }
        return CostFSequence(costs)
    }

    private fun List<FramePoint>.agents(): List<Agent> = mapNotNull { pt -> pt.agent?.copy(point = pt) }

    private fun setEnemyCostsByIntersect(
        costsF: CostMap,
        enemies: List<FramePoint> = emptyList(),
        projectiles: List<FramePoint>,
        progress: Int = 0
    ) {
        // it takes about 4 to turn around
        val enemies = enemies.map { progress(it, progress) }
        val projectiles = projectiles.map { progress(it, progress) }
        // we may want to leave out in front of grids
        val ADD_ENEMY_IN_FRONT = true
        val inFrontOf = RouteToGetInFrontOf.getInFrontOfGrids(
            if (ADD_ENEMY_IN_FRONT) enemies.agents().filterNot { MovementPrediction.harmlessFor(it, 1) } else emptyList(),
            projectiles.agents()
        )
        val enemyRect = (enemies + projectiles + inFrontOf) //.map { it.toRect() }

//        setEnemyCostsAll(costsF, enemyRect)
        setEnemyCosts(costsF, enemyRect)
    }

    // two enemy widths, link walks at least one pixel per frame
    private val FRAMES_TO_WALK_PAST = MapConstants.twoGrid

    private fun FramePoint.stunnedUntilPassedBy(link: FramePoint): Boolean =
        agent?.let { MovementPrediction.harmlessFor(it, distTo(link) + FRAMES_TO_WALK_PAST) } ?: false

    private fun progress(pt: FramePoint, progress: Int): FramePoint {
        val agent = pt.agent ?: return pt
        val predicted = MovementPrediction.progress(agent, progress)
        return predicted.point.copy(agent = predicted)
    }

    private fun setEnemyCostsAll(costsF: CostMap, enemy: List<FramePoint>) {
        val enemyRect = enemy.map { it.toRect() }
        // note: more efficient to cycle over enemies than over points, but this more logical
        // note: only really need to compute highway points
        costsF.mapXyCurrent { x, y, current ->
            val pt = FramePoint(x,y)
            if (pt.onHighway) {
                val rect = pt.toRect()
                if (enemyRect.any { rect.intersect(it) }) {
                    current + nearEnemyCost
                } else {
                    current
                }
            } else {
                OFF_HIGHWAY_COST
            }
        }
    }

    private fun setEnemyCosts(costsF: CostMap, enemies: List<FramePoint>) {
        for (enemy in enemies) {
            costsF.addAround(enemy, MapConstants.oneGrid - 1, nearEnemyCost)
        }
    }

    fun CostMap.addAround(point: FramePoint, reach: Int, amount: Int) {
        val yStart = (point.y - reach).coerceAtLeast(minDangerY)
        val yEnd = (point.y + reach).coerceAtMost(minOf(maxY - 1, maxDangerY))
        val xStart = (point.x - reach).coerceAtLeast(minDangerX)
        val xEnd = (point.x + reach).coerceAtMost(minOf(maxX - 1, maxDangerX))
//        val yStart = (point.y - reach).coerceAtLeast(0)
//        val yEnd = (point.y + reach).coerceAtMost(maxY - 1)
//        val xStart = (point.x - reach).coerceAtLeast(0)
//        val xEnd = (point.x + reach).coerceAtMost(maxX - 1)
        for (y in yStart..yEnd) {
            val row = map[y]
            for (x in xStart..xEnd) {
                if (x % 8 == 0 || y % 8 == 0) {
                    row[x] += amount
                }
            }
        }
    }

    private fun setForceHighCost(costsF: CostMap, grids: List<FramePoint> = emptyList()) {
        // was some repeats
        for (grid in grids.toSet()) {
            d { " set highcost $grid" }
            costsF.modifyTo(grid, MapConstants.oneGrid, HIGH_COST)
        }
    }
}