package bot.plan.zstar

import bot.plan.zstar.ZStar.Companion.HIGH_COST
import bot.plan.zstar.ZStar.Companion.OFF_HIGHWAY_COST
import bot.plan.zstar.ZStar.Companion.nearEnemyCost
import bot.plan.zstar.ZStar.ZRouteParam
import bot.state.*
import bot.state.map.Direction
import bot.state.map.MapConstants
import bot.state.map.pointModifier
import util.Geom
import util.Map2d
import util.d

typealias PassableMap = Map2d<Boolean>
typealias CostMap = Map2d<Int>

class PassableGridCustomizer(
    val initialPassable: PassableMap,
    val neighborFinder: NeighborFinder
) {
    fun customizePassable(param: ZRouteParam): PassableMap {
        val passable = resetPassable(param.start)
        setForcePassable(passable, param.rParam.forcePassable)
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
    val initialMap: CostMap
) {
    fun customize(param: ZRouteParam): CostMap {
        val costsF = initialMap.copy()
        setEnemyCostsByIntersect(costsF, param.enemies, param.projectiles, 0)
        setForceHighCost(costsF, param.rParam.forceHighCost)
        return costsF
    }

    fun progressedGrids(param: ZRouteParam, maxProgressionFrames: Int = MapConstants.twoGrid): CostFSequence {
        val costs = mutableListOf<CostMap>()
        for (progress in 0..maxProgressionFrames) {
            val costsF = initialMap.copy()
            setEnemyCostsByIntersect(costsF, param.enemies, param.projectiles, progress)
            setForceHighCost(costsF, param.rParam.forceHighCost)
            costs.add(costsF)
        }
        val sequence = CostFSequence(costs)
        return sequence
    }

    private fun setEnemyCostsByIntersect(costsF: CostMap,
                                         enemies: List<FramePoint> = emptyList(),
                                         projectiles: List<FramePoint>,
                                         progress: Int = 0) {
        // it takes about 4 to turn around
        val turnAroundTolerance = 0 // eh, maybe helps a little but no
        val enemyRect = if (progress == 0) {
            enemies.map { it.toRectPlus(turnAroundTolerance) }
        } else {
            projectiles.map { pt ->
                // dumb assumption moving 1 pixel per frame
                val movement = MovementPrediction.movement(pt.agent, progress)
                pt.direction?.pointModifier(movement)?.let { mod ->
                    val adj = mod(pt)
                    d { "$progress: moveit to $pt to $adj"}
                    adj
                } ?: pt
            }.map { it.toRect() } + (enemies - projectiles.toSet()).map { it.toRect() }
        }

        setEnemyCosts(costsF, enemyRect)
    }

    private fun setEnemyCosts(costsF: CostMap, enemyRect: List<Geom.Rectangle>) {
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

    private fun setForceHighCost(costsF: CostMap, grids: List<FramePoint> = emptyList()) {
        // was some repeats
        for (grid in grids.toSet()) {
            d { " set highcost $grid" }
            costsF.modifyTo(grid, MapConstants.oneGrid, HIGH_COST)
        }
    }
}