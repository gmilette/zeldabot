package bot.plan.action

import bot.state.*
import bot.state.map.Direction
import bot.state.map.pointModifier
import bot.state.oam.Monsters
import org.jheaps.annotations.VisibleForTesting
import util.Geom
import util.Map2d
import util.d
import util.ifFalse
import util.log.DecisionLog

object AttackLongActionDecider {
    const val DEBUG = false

    private fun isInsideEnoughToShoot(state: MapLocationState, link: FramePoint) =
        if (state.frameState.isLevel) {
            link.isInLevelMap
        } else {
            true
        }

    private fun ableToShoot(state: MapLocationState, link: FramePoint): Boolean {
        val swordIsFlying by lazy {
            state.frameState.projectileStatus.swordIsFlying
        }
        val canShoot = state.frameState.inventory.heartCalc.full(state)
        val isInEnoughToShoot = isInsideEnoughToShoot(state, link)
        if (swordIsFlying) {
            d { " SWORD IS FLYING by sprite -->-->-->-->"}
        }

        d { "should shoot sword can=$canShoot fly=$swordIsFlying ${isInEnoughToShoot.ifFalse("not in enough")} "}
        return (canShoot && !swordIsFlying && isInEnoughToShoot)
    }

    fun shouldShootSword(state: MapLocationState, targets: List<Agent>, link: FramePoint = state.link, linkDir: Direction = state.frameState.link.dir): Boolean {
        return ableToShoot(state, link) && targetInLongRange(state, targets, link, linkDir) != null
    }

    // problem: Need to pass in non-boomerangable enemies since they could potentially block projectiles
    // solution: pass in all targets, and if any are not boomerangable they will block
    // and so shouldBoomerang is false
    fun shouldBoomerang(state: MapLocationState, targets: List<Agent>, allEnemies: List<Agent>, link: FramePoint = state.link, linkDir: Direction = state.frameState.link.dir, logDecision: Boolean = false): Boolean {
        d { "X-> should boomerang targets=$targets ${state.frameState.projectileStatus.status()}" }
        // includes loot
        val shouldShoot = targets.isNotEmpty()
        var canShoot = false
        val boomerangIsFlying = when {
            (state.boomerangActive) -> {
                canShoot = true
                state.frameState.projectileStatus.boomerangInFlight
            }
            (state.wandActive) -> {
                canShoot = true
                state.frameState.projectileStatus.weaponInFlight
            }
            (state.arrowActive) -> {
                canShoot = state.frameState.inventory.hasRupees
                state.frameState.projectileStatus.weaponInFlight
            }
            else -> false
        }
        val inRange by lazy {
            val rect = longRectangle(state.currentMapCell.passable, link, linkDir)
            val hit = nearestHit(rect, link, linkDir, allEnemies)
            if (logDecision && DecisionLog.enabled) {
                noteBoomerangHit(rect, hit, targets)
            }
            hit != null && hit in targets
        }
        d(DEBUG) { "Shoot boomerang $shouldShoot can=$canShoot flying=$boomerangIsFlying range=$inRange"}
        return (shouldShoot && canShoot && !boomerangIsFlying && inRange)
    }

    fun shouldWand(state: MapLocationState, targets: List<FramePoint>): Boolean {
        d { "X-> should wand" }
        // only alive enemies
        // should use the targets list for this
        val shouldShoot = state.aliveEnemies.isNotEmpty()
        val canShoot = state.wandActive
        val inRange by lazy { targetInLongRange(state, emptyList()) != null }
        d { "Shoot want $shouldShoot can=$canShoot"} // range=$inRange" }
        return (shouldShoot && canShoot && inRange)
    }

    fun targetInLongRange(state: MapLocationState, targets: List<Agent>, link: FramePoint = state.link, linkDir: Direction = state.frameState.link.dir): Agent? {
        return firstEnemyIntersect(longRectangle(state.currentMapCell.passable,  link, linkDir), targets)
    }

    fun longRectangle(passable: Map2d<Boolean>, link: FramePoint, dir: Direction): Geom.Rectangle {
        // assume go right
        val midLink = link.justDownFourth
        val bottomLink = link.justDownThreeFourth
        val endReach = rayFrom(passable, bottomLink, dir)
        if (DEBUG) {
            d { " end reach is $endReach $dir" }
        }
        val swordRectangle = swordRectangle(link, endReach, dir)
        if (DEBUG) {
            d { " $link intersect sword rect $swordRectangle" }
        }
        return swordRectangle
    }

    @VisibleForTesting
    fun nearestHit(rect: Geom.Rectangle, link: FramePoint, dir: Direction, agents: List<Agent>): Agent? =
        firstEnemyIntersect(rect, agents.sortedBy { forwardDistance(link, it.point, dir) })

    private fun forwardDistance(link: FramePoint, point: FramePoint, dir: Direction): Int = when (dir) {
        Direction.Right -> point.x - link.x
        Direction.Left -> link.x - point.x
        Direction.Down -> point.y - link.y
        Direction.Up -> link.y - point.y
        else -> point.distTo(link)
    }

    private fun noteBoomerangHit(rect: Geom.Rectangle, hit: Agent?, targets: List<Agent>) {
        val outcome = when {
            hit == null -> "none"
            hit in targets -> "target"
            else -> "blocked"
        }
        DecisionLog.note(DecisionLog.BOOMERANG_HIT, outcome)
        if (hit == null || hit in targets) return
        DecisionLog.note(DecisionLog.BOOMERANG_BLOCKER_TILE, hit.tile.toString(16))
        DecisionLog.note(DecisionLog.BOOMERANG_BLOCKER_TYPE, hit.type.toString(16))
        DecisionLog.note(DecisionLog.BOOMERANG_BLOCKER_STUN, hit.stunnedLeft)
        DecisionLog.note(DecisionLog.BOOMERANG_TARGET_BEHIND, firstEnemyIntersect(rect, targets) != null)
    }

    private fun firstEnemyIntersect(
        swordRectangle: Geom.Rectangle,
        targets: List<Agent>
    ): Agent? {
        //     0  link
        //     +4 top sword
        // -->
        //     +12 bottom sword (account for size of sword or boomerang)

        // depends on direction
        if (DEBUG) {
            for (aliveEnemy in targets) {
                val inter = swordRectangle.intersect(aliveEnemy.rect)
                d { "long intersect $aliveEnemy $inter" }
            }
        }

        return targets.firstOrNull {
            swordRectangle.intersect(it.rect)
        }
    }

    @VisibleForTesting
    fun swordRectangle(link: FramePoint, to: FramePoint, dir: Direction) = when (dir) {
//        Direction.Left -> Geom.Rectangle(link.justDownFourth.withX(to.x), link.justDownThreeFourth)
//        Direction.Right -> Geom.Rectangle(link.justDownFourth, link.justDownThreeFourth.withX(to.x))
//        Direction.Down -> Geom.Rectangle(link.justRightFourth, link.justRightThreeFourth.withY(to.y))
//        Direction.Up -> Geom.Rectangle(link.justRightFourth.withY(to.y), link.justRightThreeFourth)
        Direction.Left -> Geom.Rectangle(link.justDown6.withX(to.x), link.justDownLast6)
        Direction.Right -> Geom.Rectangle(link.justDown6, link.justDownLast6.withX(to.x))
        Direction.Down -> Geom.Rectangle(link.justRight6, link.justRightLast6.withY(to.y))
        Direction.Up -> Geom.Rectangle(link.justRight6.withY(to.y), link.justRightLast6)
        else -> link.toRect()
    }

    private fun rayFrom(map: Map2d<Boolean>, point: FramePoint, dir: Direction): FramePoint {
        if (dir == Direction.None) return FramePoint()
        var farthestPoint = point.copy()
        val modifier = dir.pointModifier()
        // it is ok to shoot over not passible areas
//        while (map.getOr(farthestPoint, false) && farthestPoint.isOnMap) {
        // could be more efficient and just find the farthest point on the map
        while (farthestPoint.isOnMap) {
            farthestPoint = modifier(farthestPoint)
        }
        return farthestPoint
    }

    fun shouldActivateBoomerang(state: MapLocationState) {
        // there are enemies or loot that are affected by boomerang
        // have the boomerang
    }

    fun inStrikingRange(point: FramePoint, enemies: List<FramePoint>): Boolean {
        return false
    }
}

val MapLocationState.boomerangActive: Boolean
    get() = this.frameState.inventory.selectedItem == Inventory.Selected.boomerang

val MapLocationState.wandActive: Boolean
    get() = this.frameState.inventory.selectedItem == Inventory.Selected.wand

val MapLocationState.arrowActive: Boolean
    get() = this.frameState.inventory.selectedItem == Inventory.Selected.arrow

fun Agent.arrowKillable(level: Int) =
    Monsters.lookup(level)[tile]?.arrowKillable ?: true

fun Agent.affectedByBoomerang(level: Int) =
    Monsters.lookup(level)[tile]?.affectedByBoomerang ?: true // most monsters can be boomeranged AND loot

// a boomerang does no damage, so it only kills enemies without hp and freezes the others, which the clock already did
fun Agent.boomerangWouldStunOrKill(clockActive: Boolean) = !clockActive || hp == 0

fun Agent.lootNeeded(state: MapLocationState) = LootKnowledge.neededValuable(state, this)
