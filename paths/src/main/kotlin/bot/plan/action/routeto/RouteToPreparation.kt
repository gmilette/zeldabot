package bot.plan.action.routeto

import bot.plan.action.*
import bot.plan.action.RouteTo.Param
import bot.plan.action.RouteTo.RouteParam
import bot.plan.action.RouteTo.WhatToAvoid
import bot.plan.zstar.route.AttackableDecider
import bot.state.Agent
import bot.state.FramePoint
import bot.state.Inventory
import bot.state.MapLocationState
import bot.state.map.Direction
import util.d

/**
 * unchanged data while trying different routes
 */
class RoutePreparation(val params: Param = Param()) {
    companion object {
        // when less than this threshold, allow stunning again
        // It should found down over 16 frames
        const val STUN_AGAIN = 4
    }

    var attackableFrom: Map<Direction, List<Agent>> = emptyMap()
        private set
    private var attackable: List<Agent> = emptyList()
        private set
    var boomerangable: List<FramePoint> = emptyList()
    var boomerangableAgents: List<Agent> = emptyList()

    var boomerangableBlockers: List<Agent> = emptyList()
    // can be stopped by a bubble
    var canAttack = false
    // link can still attack even if hit with bubble
    var canLongAttack = false
    var attackPossible = false
//        var attackWithWand
    var useB = false

    var avoid: List<Agent> = emptyList()
    var avoidProjectiles: List<Agent> = emptyList()
    var passable: List<FramePoint> = emptyList()
//    var forceHighCost: List<FramePoint> = emptyList()
//    var avoidEnemies: List<Agent> = emptyList()

    fun attackable(forDir: Direction): List<Agent> = attackableFrom.getOrDefault(forDir, emptyList())

    fun prepare(
        state: MapLocationState,
        param: RouteParam = RouteParam(),
        // pass in attack targets
        attackableSpec: List<Agent> = emptyList(),
        isAttacking: Boolean = state.frameState.linkDoingAnAttack()
    ) {
        // Just changed linkDoingAnAttack to be more specific
        // NEED TO TEST THIS
        canAttack = param.allowAttack && !isAttacking && (param.useB || state.frameState.canUseSword)
        canLongAttack = param.allowAttack && !isAttacking
        attackPossible = params.whatToAvoid != WhatToAvoid.None // && canAttack // Test this comment

        // attack with wand as if it is a sword
        val attackWithWand =
            param.allowAttack && !state.frameState.canUseSword && state.frameState.inventory.selectedItem == Inventory.Selected.wand
        useB = if (attackWithWand) {
            true
        } else {
            param.useB
        }

        if (attackableSpec.isNotEmpty()) {
            attackable = attackableSpec
            val fromAttackable = emptyMap<Direction, List<Agent>>().toMutableMap()
            for (direction in Direction.entries) {
                fromAttackable[direction] = attackableSpec
            }
            attackableFrom = fromAttackable
        } else {
            attackableFrom = AttackableDecider.aliveEnemiesCanAttack(state) //// TODO
            attackable = attackableFrom[state.frameState.link.dir] ?: emptyList()
        }

        val level = state.frameState.level

        val affectedByProjectileAgents: List<Agent> = when {
            state.boomerangActive -> attackable.filter {
                it.affectedByBoomerang(level) && it.boomerangWouldStunOrKill(state.frameState.clockActivated)
            }
            state.wandActive -> attackable.filter { it.affectedByBoomerang(level) }
            // if you can hit it with a boomerang, you can hit it with an arrow
            state.arrowActive -> attackable.filter { it.arrowKillable(level) || (level != 8 && it.affectedByBoomerang(level)) }
            // bomb? or candle?
            else -> emptyList()
        }
        // below STUN_AGAIN, is about 40 frames, the enemy is stunned for about 160 frames total
        // could apply this only when boomerange is active
        val stunnedAgents = attackable.filter { it.stunnedLeft > STUN_AGAIN }.toSet()
        val affectedByProjectileLoot = state.loot.filter { it.lootNeeded(state) }
        boomerangableAgents = (affectedByProjectileAgents + affectedByProjectileLoot - stunnedAgents)
//        boomerangableAgents = (affectedByProjectileAgents + affectedByProjectileLoot)
        boomerangable = boomerangableAgents.map { it.point }

        boomerangableBlockers = state.aliveEnemies + state.loot
//            (affectedByProjectileAgents + affectedByProjectileLoot - stunnedAgents)
//                .map { it.point }  // won't boomerang for useless stuff like keys, compass, etc.

        // what is only boomerangable?
//        onlyBoomerangable = (boomerangable - attackable.map { it.point }.toSet())

        prepareAvoid(state, param)

        //// LOG
        log(param, state, attackableSpec, attackable)
    }

    private fun log(
        param: RouteParam,
        state: MapLocationState,
        attackableSpec: List<Agent>,
        attackableAgents: List<Agent>
    ) {
        d { " route To attackOrRoute attack=$attackPossible can=$canAttack allowBlock=${param.allowBlock} avoid=${params.whatToAvoid} useB=${useB} canUseSword=${state.frameState.canUseSword} spec`${attackableSpec}" }
        if (state.frameState.linkDoingAnAttack()) {
            // observation: This always lasts 15 frames
            d { " xxLink is attackingxx " }
        }

        for (agent in attackableSpec) {
            d { " attackableSpec: $agent" }
        }

        for (framePoint in attackableAgents) {
            d { " attackable agent: $framePoint" }
        }

        for (directionAgents in attackableFrom.entries) {
            for (agent in directionAgents.value) {
                d { "${directionAgents.key.toArrow()} attackable agent: $agent" }
            }
        }

        if (attackable.isEmpty()) {
            d { "No attackable" }
        } else {
            for (framePoint in attackable) {
                d { " attackable: $framePoint" }
            }
        }
        for (framePoint in boomerangable) {
            d { " boomerangable: $framePoint" }
        }
    }

    private fun prepareAvoid(state: MapLocationState, routeParam: RouteParam) {
        avoid = if (state.frameState.clockActivated) {
            emptyList()
        } else {
            // this seems to be ok, except link can get hit from the side
            // unless it avoids projectiles
            when (params.whatToAvoid) {
                WhatToAvoid.None -> emptyList()
                WhatToAvoid.JustProjectiles -> state.projectiles
                WhatToAvoid.JustEnemies -> state.aliveEnemies
                else -> state.aliveOrProjectile
            }
        }

        avoidProjectiles = if (state.frameState.clockActivated) {
            emptyList()
        } else {
            when (params.whatToAvoid) {
                WhatToAvoid.None,
                WhatToAvoid.JustEnemies -> emptyList()
                else -> state.projectiles
            }
        }


//        val inFrontOfGrids = RouteToGetInFrontOf.getInFrontOfGrids(state)
//        forceHighCost = routeParam.rParam.forceHighCost + inFrontOfGrids

//        val passable = routeParam.rParam.forcePassable.toMutableList()
//        state.frameState.ladder?.let {
//            passable.add(it.point)
//        }
//        this.passable = passable

        passable = state.frameState.ladder?.let {
            routeParam.rParam.forcePassable + listOf(it.point)
        } ?: routeParam.rParam.forcePassable
    }
}