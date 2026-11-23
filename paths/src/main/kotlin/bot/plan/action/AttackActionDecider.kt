package bot.plan.action

import bot.state.*
import bot.state.map.*
import bot.state.oam.*
import util.Geom
import util.d

object AttackActionDecider {
    // how close to get to enemies before engaging the dodge
    private const val dodgeBuffer = 3
    var DEBUG = false

    private val longExtra = MapConstants.swordGridPlusOne
    // if link is half way into a grid, can he swing and hit the target
    private val shortExtra = MapConstants.swordGrid

    fun attackPoints(point: FramePoint) =
        point.allPoints() + point.cornersIn()

    fun attackPointsNoCorner(point: FramePoint) =
        point.allPoints()

    fun attackPoints(point: FramePoint, not: Direction): List<FramePoint> {
        return when (not) {
            // up points is really below the enemy so if the enemy
            // is facing up, then ok to be up
            Direction.Up -> point.horizontalPoints() + point.upPoints()
            Direction.Down -> point.horizontalPoints() + point.downPoint()
            Direction.Left -> point.verticalPoints() + point.leftPoint()
            Direction.Right -> point.verticalPoints() + point.rightPoints()
            else -> attackPointsNoCorner(point)
        }
//        return when (not) {
//            Direction.Up -> point.upPoints() + point.rightPoints() + point.leftPoint() // + point.downPoint()
//            Direction.Down -> point.rightPoints() + point.leftPoint() + point.downPoint()
//            Direction.Left -> point.upPoints() + point.leftPoint() + point.downPoint()
//            Direction.Right -> point.upPoints() + point.rightPoints() + point.downPoint()
//            else -> attackPointsNoCorner(point)
//        }
    }

    fun FramePoint.verticalPoints(): List<FramePoint> = upPoints() + downPoint()
    fun FramePoint.horizontalPoints(): List<FramePoint> = leftPoint() + rightPoints()
    fun FramePoint.allPoints(): List<FramePoint> = upPoints() + rightPoints() + leftPoint() + downPoint()

    fun FramePoint.upPoints(): List<FramePoint> =
        FramePointBuilder.hasL(
            listOf(
                // up points
                // for now
//            x - MapConstants.halfGrid to (y + MapConstants.oneGridPoint5),
                // this -1 should allow link to chase
                x to (y + longExtra) - 3,
                x to (y + longExtra) - 2,
                x to (y + longExtra) - 1,
                x to (y + longExtra),
                // to do add all the points in between
                // i don't think so
                x + shortExtra to (y + longExtra),
                x + shortExtra to (y + longExtra) - 1,
                x + shortExtra to (y + longExtra) - 2,
                x + shortExtra to (y + longExtra) - 3,
            )
        )

    fun FramePoint.rightPoints(): List<FramePoint> =
        FramePointBuilder.hasL(
            listOf(
                // up points
                // for now
//            x - shortExtra to (y + longExtra),
                // this -1 should allow link to chase
                (x - longExtra) to y,
                (x - longExtra + 1) to y,
                (x - longExtra + 2) to y,
                (x - longExtra + 3) to y,
                (x - longExtra) to (y + shortExtra),
                (x - longExtra + 1) to (y + shortExtra),
                (x - longExtra + 2) to (y + shortExtra),
                (x - longExtra + 3) to (y + shortExtra),
            )
        )

    fun FramePoint.leftPoint(): List<FramePoint> =
        FramePointBuilder.hasL(
            listOf(
                // up points
                // for now
                // this -1 should allow link to chase
                (x + longExtra) to y,
                (x + longExtra - 1) to y,
                (x + longExtra - 2) to y,
                (x + longExtra - 3) to y,
                (x + longExtra) to y + shortExtra,
                (x + longExtra - 1) to y + shortExtra,
                (x + longExtra - 2) to y + shortExtra,
                (x + longExtra - 3) to y + shortExtra,
            )
        )

    fun FramePoint.downPoint(): List<FramePoint> =
        FramePointBuilder.hasL(
            listOf(
                x to (y - longExtra) - 3,
                x to (y - longExtra) - 2,
                x to (y - longExtra) - 1,
                x to (y - longExtra),
                x + shortExtra to (y - longExtra),
                x + shortExtra to (y - longExtra) - 1,
                x + shortExtra to (y - longExtra) - 2,
                x + shortExtra to (y - longExtra) - 3,
            )
        )

    fun getInFrontOfGrids(state: MapLocationState): Boolean {
        val linkDir = state.frameState.link.dir
        return state.frameState.enemies.any { agent: Agent ->
            swordDir.dirFront(agent)?.let { dir ->
                val pt = dir.pointModifier(MapConstants.oneGrid)(agent.point)
                // link is in danger zone and is facing the enemy
                (state.link.isInGrid(pt) && dir.opposite() == linkDir)
            } ?: false
        }
    }

    fun shouldDodgeDepending(state: MapLocationState): GamePad {
        // if it is ball projectile, going diagonal dodge all directions
        // if it is normal one-direction monster and that monster is facing link and in front of, retreat
        // if it is blockable one-direction projectile, and not facing it, face it (like an arrow)
        // if you have magic shield, you can block more
        // fast monster: attack at 2+ out
        return GamePad.None
    }

    fun shouldDodge(state: MapLocationState): GamePad {
        val link = state.link
        // if it is a small projectile, then we only need to avoid a half grid
        val enemies = state.aliveEnemies.map { it.point }.filter { it.isInGrid(link, dodgeBuffer) }
        if (enemies.isEmpty()) return GamePad.None

        // but some directions you cannot move in! depending on what the previous
        // movement was
        val dirTo = directionToDir(state.previousLocation, link)
        val validDirs = validDir(dirTo, state.previousLocation)

        val preferredDirection = Direction.values().filter { validDirs.contains(it) }.maxBy { dir ->
            val moved = dir.pointModifier()(link)
            val sum = enemies.sumOf { it.distToSquare(moved) }
            d { " dodge $dir -> $sum enemies = ${enemies.size}" }
            sum
        }
        d { " dodge $preferredDirection from ${state.previousMove}" }
        return preferredDirection.toGamePad()
    }

    private fun validDir(dir: Direction, from: FramePoint): List<Direction> {
        val all = Direction.entries

        return when (dir) {
            Direction.Left,
            Direction.Right -> {
                if (from.onHighwayY) {
                    all
                } else {
                    Direction.horizontal
                }
            }

            Direction.Up,
            Direction.Down -> {
                if (from.onHighwayX) {
                    all
                } else {
                    Direction.vertical
                }
            }

            Direction.None -> all
        }
    }

    private fun directionToDir(from: FramePoint, to: FramePoint): Direction {
        return NavUtil.directionToDir(from, to)
    }

    // throw b randomly
    fun shouldThrowProjectile() {
        // if have a projectile
        // if boomerang enabled, throw it at loot
        // if full health
        // if lined up vertical or horiz, and facing
    }

    // if link is facing the right direction to hit this target
    fun shouldAttack(
        state: MapLocationState,
        target: FramePoint
    ): Boolean {
        // untested
        val dir = state.frameState.link.dir
        val swords = swordRectangles(state.link)
        val enemy = target.toRect()
        return swords[dir]?.intersect(enemy) ?: false
    }

    fun inStrikingRange(from: FramePoint, enemies: List<FramePoint>): Boolean {
        val swords = swordRectangles(from)

        val enemiesClose = enemies.filter { from.distTo(it) < MapConstants.twoGrid }.map { it.toRect() }
        for (enemy in enemiesClose) {
            if (swords.any { it.value.intersect(enemy) }) {
                return true
            }
        }

        return false
    }

    fun inStrikingRange(from: FramePoint, enemy: FramePoint): Boolean {
        val swords = swordRectangles(from)
        val enemyRect = enemy.toRect()
        return swords.any { it.value.intersect(enemyRect) }
    }

    /**
     * a darknut will move approximately 2 or 3 pixels while link is getting his sword out
     */
    private const val DISTANCE_MOVED_WHILE_SWINGING = 2

    /**
     * null, no attack
     * gamepad dir, move, or gamePad.None not in range, cant attack
     * gamepad
     */
    fun inRangeOf(
        from: Direction,
        link: FramePoint,
        enemies: List<Agent>,
        useB: Boolean,
        stunCycle: StunCycle = StunCycleDetector.UNKNOWN,
        faceEnemy: Boolean = true,
        fromPlan: Boolean = false
    ): GamePad {
        d(DEBUG) { " ** in range of start ** link: $link enemy: ${enemies.toTypedArray()}"}
        val swords = swordRectangles(link)
        val smallTarget = useB // for bombing

        MovementPrediction.DEBUG = fromPlan && DEBUG
        if (DEBUG && fromPlan) {
            for (agent in enemies.sortedBy { it.point.distTo(link) }) {
                val move = MovementPrediction.whileSwinging(agent, stunCycle)
                d { " move prediction ${agent.type} ${agent.point} ${agent.state} stun ${stunCycle.stunCycle} move --> $move" }
            }
        }
        MovementPrediction.DEBUG = false

        val enemiesClose = enemies
            .filter { link.distTo(it.point) < MapConstants.sixGrid }
            .sortedBy { it.point.distTo(link) }
            .map {
                // stun cycle must be progressed
                val distanceMovedWhileSwinging = MovementPrediction.whileSwinging(it, stunCycle)
                //DISTANCE_MOVED_WHILE_SWINGING
                it.point.direction?.pointModifier(distanceMovedWhileSwinging)(it.point) ?: it.point
            } // move the enemies by approximately 2 in their current direction
            .map { if (smallTarget) it.toCenteredRect() else it.toRect16() }

        logDebugInfo(enemiesClose, swords, enemies.points, link, from, smallTarget)

        val linkRect = link.toRectPlus(-2)

        val intersectResult = handleIntersectWithLink(enemiesClose, linkRect, swords, from, useB)
        if (intersectResult != null) {
            d(DEBUG) { " ** intersect result ** "}
            return intersectResult
        }

        if (enemiesClose.any {
                it.intersect(
                    swords.getOrDefault(
                        from,
                        Geom.Rectangle(FramePoint(), FramePoint())
                    )
                )
            }) {
            // attack it
            d(DEBUG) { " ** attack it "}
            return GamePad.aOrB(useB)
        }

        // it's problematic when there is a corner
        // because it faces up, but can't go up, it has to persist in the cornering
        val attackMove = if (faceEnemy) {
            if (DEBUG) {
                d { " ** face" }
            }

            // check other directions
            val otherDirs = swords.filter { it.key != from}.toMutableMap()
            // if near vertical highway, can face up/down,
            if (!link.onHighwayXAlmostOrBeyond) {
                otherDirs.remove(Direction.Up)
                otherDirs.remove(Direction.Down)
            }
            if (!link.onHighwayYAlmostOrBeyond) {
                otherDirs.remove(Direction.Left)
                otherDirs.remove(Direction.Right)
            }

            if (DEBUG) {
                d { " ** face other $otherDirs $from num close ${enemiesClose.size}" }
                for (rectangle in enemiesClose) {
                    d { " enemy close $rectangle" }
                }
            }
            enemiesClose.firstNotNullOfOrNull { enemy ->
                // TODO: if the enemy is a sword then do not face it
                val attackDir = otherDirs.firstNotNullOfOrNull {
                    val dir = it.key
                    val intersect = enemy.intersect(it.value)
                    if (DEBUG) {
                        d { " ** face: try $dir intersect $intersect " }
                    }
                    if (intersect) dir else null
                }
                if (DEBUG) {
                    d { " ** face: ${enemy} attack dir: $attackDir " }
                }
                attackDir
            }?.toGamePad() ?: GamePad.None
        } else {
            d(DEBUG) { " ** face: DONT "}
            GamePad.None
        }

        d(DEBUG) {"Attack move $attackMove" }
        return attackMove
    }

    private fun handleIntersectWithLink(
        enemiesClose: List<Geom.Rectangle>,
        linkRect: Geom.Rectangle,
        swords: Map<Direction, Geom.Rectangle>,
        from: Direction,
        useB: Boolean
    ): GamePad? {
        // need?
        val intersectWithLink = enemiesClose.firstOrNull { it.intersect(linkRect) } ?: return null

        d(DEBUG) { " intersects with link $linkRect enemy that intersects: $intersectWithLink" }
        val dirToAttack = intersectWithLink.distTo(swords[from] ?: Geom.Rectangle())
        d(DEBUG) { " sword is ${swords[from]} $dirToAttack"}

        // if link is in a pancake then no swords will intersect
        if (intersectWithLink.intersect(swords[from] ?: Geom.Rectangle())) {
            d(DEBUG) { " intersects with link's sword. Attack!" }
            return GamePad.aOrB(useB)
        } else {
            for (enemy in enemiesClose) {
                d(DEBUG) { " enemy close to not evade $enemy" }
            }
            d(DEBUG) { " doesnt intersect, evade" }
            return null // try null, maybe link will move towards enemy then
            // otherwise he just sits there, doesn't actually move
//            return GamePad.None
        }
    }

    private fun logDebugInfo(enemiesClose: List<Geom.Rectangle>, swords: Map<Direction, Geom.Rectangle>,
                             enemies: List<FramePoint>, link: FramePoint, from: Direction, smallTarget: Boolean) {
        if (DEBUG) {
            d { " link $link from direction $from" }
            for (enemy in enemies) {
                d { " enemy $enemy dist=${enemy.distTo(link)}" }
            }
            d { "**check intersect** near small=$smallTarget numClose=${enemiesClose.size}" }

            for (enemy in enemiesClose) {
                d { "enemy: $enemy" }
                for (sword in swords) {
                    if (sword.value.intersect(enemy)) {
                        d { "  ${sword.key}: Intersects sword ${sword.value}" }
                    } else {
                        d { "  ${sword.key}: Intersects No ${sword.value}" }
                    }
                }
            }
        }
    }

    fun facing(dir: Direction, other: Direction) = dir.opposite() == other

    fun swordRectangles(link: FramePoint): Map<Direction, Geom.Rectangle> {
//        val nearSize = MapConstants.halfGrid
//        val farSize = MapConstants.oneGridPoint5
        // experiment with this number. 2 seems too short
//        val swordSizeLessThanGrid = 6
        // 4 I still saw it miss, standing next to an enemy, so i changed it back to 6 so the
        // sword length would be 16 - 6 = 10, I just tried 8 to see if that is better
        // based on visuals, 8 is too small, go 6
        // could go 1 or 2 more, but let's try 6 for now
        // 5-25, i think we want less
        val swordSizeLessThanGrid = 7 // // sword length
        val nearSize = MapConstants.oneGrid - swordSizeLessThanGrid
        val farSize = MapConstants.twoGrid - swordSizeLessThanGrid
        val leftAttack = Geom.Rectangle(
            link.justDown6.withX(link.x - nearSize), link.justDownLast6
        )
        val rightAttack = Geom.Rectangle(
            link.justDown6.justRightEnd,
            link.justDownLast6.justRightEnd.withX(link.x + farSize)
        )
        val upAttack = Geom.Rectangle(
            link.justRight6.withY(link.y - nearSize), link.justRightLast6
        )
        val downAttack = Geom.Rectangle(
            link.justRight6.justLeftDown,
            link.justRightLast6.justLeftDown.withY(link.y + farSize)
        )
        val swords = mapOf(
            Direction.Left to leftAttack,
            Direction.Right to rightAttack,
            Direction.Up to upAttack,
            Direction.Down to downAttack
        )
        return swords
    }
}