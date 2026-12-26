package bot.state

import bot.plan.zstar.PassableMap
import bot.state.MovementPrediction.SwingMotionTable.PrecomputedSwingMotions
import bot.state.map.MapConstants
import bot.state.map.pointModifier
import bot.state.oam.EnemyObjectTypes
import util.d
import kotlin.math.roundToInt

object MovementPrediction {
    const val FRAMES_BEFORE_HIT_WINDOW = 5
    const val FRAMES_FULL_SWING = 14
    private const val MAX_FRAMES_AHEAD_STUNNED = MapConstants.threeGrid

    var DEBUG = false

    /**
     * frames before the sword is in position after pressing A
     */
    fun whileSwinging(agent: Agent, cycle: StunCycle): Int {
        return agent.predictPixels(cycle, FRAMES_BEFORE_HIT_WINDOW)
    }

    /**
     * where the enemy is while the sword is out, several points if it is too fast for one
     */
    fun pointsWhileSwordOut(agent: Agent, cycle: StunCycle): List<FramePoint> {
        val orbit = agent.orbit
        if (orbit != null && !cycle.clockActive) {
            return (FRAMES_BEFORE_HIT_WINDOW until FRAMES_FULL_SWING - 1 step 2).map { orbit.move(agent.point, it) }
        }
        val moved = whileSwinging(agent, cycle)
        return listOf(agent.point.direction?.pointModifier(moved)?.invoke(agent.point) ?: agent.point)
    }

    fun progress(agents: List<Agent>, progress: Int, clockActive: Boolean = false): List<Agent> =
        if (clockActive) {
            agents
        } else {
            agents.map { progress(it, progress) }
        }

    fun progressUntilPassable(agent: Agent, progress: Int, passableMap: PassableMap): Agent {
        if (progress == 0) return agent
        val direction = agent.point.direction ?: return agent
        val movement = movement(agent, progress)
        val modifier = if (agent.state == EnemyState.Projectile) {
            agent.moving.pointModifier(movement)
        } else {
            direction.pointModifier(movement)
        }
        val movedPoint = modifier(agent.point)
        return if (passableMap.get(movedPoint)) {
            agent.copy(point = movedPoint)
        } else {
            // Needs work
            var farthestPoint = agent.point
            while (passableMap.get(farthestPoint)) {
                farthestPoint = modifier(farthestPoint)
            }
            agent.copy(point = farthestPoint)
        }
    }

    fun progress(agent: Agent, progress: Int): Agent {
        if (progress == 0) return agent
        agent.orbit?.let { return agent.copy(point = it.move(agent.point, progress), orbit = it.after(progress)) }
        // link stuns it again before it gets far, so where it would be long after is no guide to where to hit it
        val frames = if (agent.isStunned) minOf(progress, MAX_FRAMES_AHEAD_STUNNED) else progress
        val later = agent.copy(stunnedLeft = (agent.stunnedLeft - stunTicks(frames)).coerceAtLeast(0))
        val direction = agent.point.direction ?: return later
        val movement = movement(agent, (frames - agent.leastStunFrames()).coerceAtLeast(0))
        val movedPoint = if (agent.state == EnemyState.Projectile) {
            agent.moving.pointModifier(movement)(agent.point)
        } else {
            direction.pointModifier(movement)(agent.point)
        }
        return later.copy(point = movedPoint)
    }

    // the stun counts down once every 10 frames, rounded up so that it never seems longer than it is
    private fun stunTicks(frames: Int): Int = (frames + 9) / 10

    /** the game tests no contact between link and a stunned enemy, so it is harmless */
    fun harmlessFor(agent: Agent, frames: Int): Boolean = agent.leastStunFrames() >= frames

    private const val DEFAULT_PX_PER_FRAME = 0.5

    private val stationaryTypes = setOf(EnemyObjectTypes.tektite1, EnemyObjectTypes.tektite2, EnemyObjectTypes.boulder, EnemyObjectTypes.wizzrobeRed)

    fun movement(agent: Agent?, frames: Int, cycle: StunCycle = StunCycleDetector.UNKNOWN): Int {
        val agent = agent ?: return frames
        if (agent.type in stationaryTypes) return 0
        val pxPerFrame = PrecomputedSwingMotions.byType[agent.type]?.pxPerFrame ?: DEFAULT_PX_PER_FRAME
        return (pxPerFrame * frames.toDouble()).toInt()
    }

    private val shooterTypes = EnemyObjectTypes.shooters
    private val blueShooterTypes = EnemyObjectTypes.blueShooters

    fun Agent.stunFramesRemaining(timers: StunCycle): Int =
        if (!isStunned) 0
        else timers.stunCycle + (stunnedLeft - 1) * 10

    private fun Agent.leastStunFrames(): Int = stunFramesRemaining(StunCycleDetector.UNKNOWN)

    fun Agent.stoppedFrames(timers: StunCycle, frames: Int): Int {
        if (timers.clockActive) return frames
        val stun = stunFramesRemaining(timers)
        if (type !in shooterTypes || damaged) {
            d(DEBUG) { " move prediction ${type} ${point} ${state} ** notType=${type !in shooterTypes} damaged=${damaged}" }
            return stun
        }
        if (speed == 0) {
            d(DEBUG) { " move prediction ${type} ${point} ${state} ** speed 0 stun $stun shoot=$shootTimer" }
            return maxOf(stun, shootTimer)
        }
        if (this.wantsToShoot != 0 && type in blueShooterTypes && stun == 0) {
            d(DEBUG) { " move prediction ${type} ${point} ${state} ** stun 0, wants to shoot $wantsToShoot" }
            return minOf(0x30, frames - 1)
        }
        return stun
    }

    fun Agent.predictPixels(timers: StunCycle, frames: Int): Int {
        if (type in stationaryTypes) return 0
        val movingQSpeed = SwingMotionTable[type]?.qSpeed ?: speed
        val stoppedFrames = stoppedFrames(timers, frames)
        val moving = (frames - stoppedFrames).coerceIn(0, frames)
        d(DEBUG) { " move prediction ${type} ${point} ${state} moving $moving movingQSpeed $movingQSpeed stoppedFrames $stoppedFrames frames $frames" }

        return SwingMotionTable.pixelsMoved(movingQSpeed, moving, this.subpixel)
    }

    /**
     * how far will the agent go while link is attacking
     */
    fun advanceWhileAttacking() {

    }

    // ObjPosFrac

//    fun pixelsMoved(qSpeed: Int, frames: Int, posFrac: Int): Int =
//        (posFrac + 4 * qSpeed * frames) / 256
//
//    // if we don't know posFrac
//
//    fun maxRange(qSpeed: Int, frames: Int): Int =
//        pixelsMoved(qSpeed, frames, 255)
//
//    fun pixelRange(qSpeed: Int, frames: Int): IntRange =
//        pixelsMoved(qSpeed, frames, 0)..pixelsMoved(qSpeed, frames, 255)


    // AI stuff
    data class SwingMotion(
        val name: String,
        val qSpeed: Int,
        val pxPerFrame: Double,
        val beforeHit: IntRange,
        val wholeSwing: IntRange
    )

    data class EnemySpeed(
        val objType: Int,
        val name: String,
        val qSpeed: Int
    )

    object SwingMotionTable {
        const val FRAMES_BEFORE_HIT_WINDOW = 5
        const val FRAMES_FULL_SWING = 14

        fun pixelsMoved(qSpeed: Int, frames: Int, posFrac: Int): Int =
            (posFrac + 4 * qSpeed * frames) / 256

        fun pixelRange(qSpeed: Int, frames: Int): IntRange =
            pixelsMoved(qSpeed, frames, 0)..pixelsMoved(qSpeed, frames, 255)

        fun maxRange(qSpeed: Int, frames: Int): Int =
            pixelsMoved(qSpeed, frames, 255)

        fun motionFor(name: String, qSpeed: Int): SwingMotion = SwingMotion(
            name = name,
            qSpeed = qSpeed,
            pxPerFrame = qSpeed / 64.0,
            beforeHit = pixelRange(qSpeed, FRAMES_BEFORE_HIT_WINDOW),
            wholeSwing = pixelRange(qSpeed, FRAMES_FULL_SWING)
        )

        data class EnemySwingMotion(
            val objType: Int,
            val name: String,
            val qSpeed: Int,
            val pxPerFrame: Double,
            val beforeHit: IntRange,
            val wholeSwing: IntRange
        )

        object PrecomputedSwingMotions {
            val all = listOf(
                EnemySwingMotion(0x54, "Unused shot",          0xE0, 3.5, 17..18, 49..49),
                EnemySwingMotion(0x57, "Sword beam",           0xC0, 3.0, 15..15, 42..42),
                EnemySwingMotion(0x58, "Blue Wizzrobe shot",   0xC0, 3.0, 15..15, 42..42),
                EnemySwingMotion(0x59, "Red Wizzrobe shot",    0xC0, 3.0, 15..15, 42..42),
                EnemySwingMotion(0x5A, "Unused shot",          0xC0, 3.0, 15..15, 42..42),
                EnemySwingMotion(0x01, "Blue Lynel",             0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x02, "Red Lynel",              0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x03, "Blue Moblin",            0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x04, "Red Moblin",             0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x05, "Goriya",                 0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x06, "Goriya",                 0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x07, "Red Octorok (slow)",     0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x08, "Red Octorok (fast)",     0x40, 1.0, 5..5, 14..14),
                EnemySwingMotion(0x09, "Blue Octorok (slow)",    0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x0A, "Blue Octorok (fast)",    0x40, 1.0, 5..5, 14..14),
                EnemySwingMotion(0x0B, "Red Darknut",            0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x0C, "Blue Darknut",           0x28, 0.625, 3..4, 8..9),
                EnemySwingMotion(0x0F, "Blue Leever (surfaced)", 0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x10, "Red Leever (surfaced)",  0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x13, "Zol",                    0x18, 0.375, 1..2, 5..6),
                EnemySwingMotion(0x14, "Gel (from Zol)",         0x40, 1.0, 5..5, 14..14),
                EnemySwingMotion(0x15, "Gel",                    0x40, 1.0, 5..5, 14..14),
                EnemySwingMotion(0x17, "Like Like",              0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x1E, "Armos",                  0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x21, "Ghini",                  0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x27, "Wallmaster",             0x18, 0.375, 1..2, 5..6),
                EnemySwingMotion(0x28, "Rope (walking)",         0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x2A, "Stalfos",                0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x2B, "Bubble",                 0x40, 1.0, 5..5, 14..14),
                EnemySwingMotion(0x2C, "Bubble",                 0x40, 1.0, 5..5, 14..14),
                EnemySwingMotion(0x2D, "Bubble",                 0x40, 1.0, 5..5, 14..14),
                EnemySwingMotion(0x30, "Gibdo",                  0x20, 0.5, 2..3, 7..7),
                EnemySwingMotion(0x49, "Trap (charging)",        0x70, 1.75, 8..9, 24..25),
                EnemySwingMotion(0x4A, "Trap (charging)",        0x70, 1.75, 8..9, 24..25),
                EnemySwingMotion(0x53, "Octorok rock",           0xC0, 3.0, 15..15, 42..42),
                EnemySwingMotion(0x55, "Fireball (straight)",    0x70, 1.75, 8..9, 24..25),
                EnemySwingMotion(0x56, "Fireball (straight)",    0x70, 1.75, 8..9, 24..25),
                EnemySwingMotion(0x5B, "Arrow",                  0x80, 2.0, 10..10, 28..28),
                EnemySwingMotion(0x5C, "Boomerang",              0xA0, 2.5, 12..13, 35..35)
            )

            val byType: Map<Int, EnemySwingMotion> = all.associateBy { it.objType }

            operator fun get(objType: Int): EnemySwingMotion? = byType[objType]
        }

        private val speeds = listOf(
            EnemySpeed(0x54, "Unused shot", 0xE0),
            EnemySpeed(0x57, "Sword beam", 0xC0),
            EnemySpeed(0x58, "Blue Wizzrobe shot", 0xC0),
            EnemySpeed(0x59, "Red Wizzrobe shot", 0xC0),
            EnemySpeed(0x5A, "Unused shot", 0xC0),
            EnemySpeed(0x01, "Blue Lynel", 0x20),
            EnemySpeed(0x02, "Red Lynel", 0x20),
            EnemySpeed(0x03, "Blue Moblin", 0x20),
            EnemySpeed(0x04, "Red Moblin", 0x20),
            EnemySpeed(0x05, "Goriya", 0x20),
            EnemySpeed(0x06, "Goriya", 0x20),
            EnemySpeed(0x07, "Red Octorok (slow)", 0x20),
            EnemySpeed(0x08, "Red Octorok (fast)", 0x40),
            EnemySpeed(0x09, "Blue Octorok (slow)", 0x20),
            EnemySpeed(0x0A, "Blue Octorok (fast)", 0x40),
            EnemySpeed(0x0B, "Red Darknut", 0x20),
            EnemySpeed(0x0C, "Blue Darknut", 0x28),
            EnemySpeed(0x0F, "Blue Leever (surfaced)", 0x20),
            EnemySpeed(0x10, "Red Leever (surfaced)", 0x20),
            EnemySpeed(0x13, "Zol", 0x18),
            EnemySpeed(0x14, "Gel (from Zol)", 0x40),
            EnemySpeed(0x15, "Gel", 0x40),
            EnemySpeed(0x17, "Like Like", 0x20),
            EnemySpeed(0x1E, "Armos", 0x20),
            EnemySpeed(0x21, "Ghini", 0x20),
            EnemySpeed(0x27, "Wallmaster", 0x18),
            EnemySpeed(0x28, "Rope (walking)", 0x20),
            EnemySpeed(0x2A, "Stalfos", 0x20),
            EnemySpeed(0x2B, "Bubble", 0x40),
            EnemySpeed(0x2C, "Bubble", 0x40),
            EnemySpeed(0x2D, "Bubble", 0x40),
            EnemySpeed(0x30, "Gibdo", 0x20),
            EnemySpeed(0x49, "Trap (charging)", 0x70),
            EnemySpeed(0x4A, "Trap (charging)", 0x70),
            EnemySpeed(0x53, "Octorok rock", 0xC0),
            EnemySpeed(0x55, "Fireball (straight)", 0x70),
            EnemySpeed(0x56, "Fireball (straight)", 0x70),
            EnemySpeed(0x5B, "Arrow", 0x80),
            EnemySpeed(0x5C, "Boomerang", 0xA0)
        )

        val byType: Map<Int, SwingMotion> =
            speeds.associate { it.objType to motionFor(it.name, it.qSpeed) }

        operator fun get(objType: Int): SwingMotion? = byType[objType]

        fun forLiveQSpeed(objType: Int, liveQSpeed: Int): SwingMotion =
            motionFor(byType[objType]?.name ?: "Type 0x%02X".format(objType), liveQSpeed)
    }
}