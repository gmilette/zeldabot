package bot.plan

import bot.plan.ZeldaPlan.woodenSwordPhase
import bot.plan.levels.Level2Plan
import bot.plan.runner.MasterPlan
import bot.state.map.Hyrule
import bot.state.map.MapCells
import bot.state.map.level.LevelMapCellsLookup

/**
 * plans to run zelda as fast as possible any% no up and A
 * Clipping and other techniques are usable
 */
object SpeedRunPlan {
    fun makeMasterPlan(hyrule: Hyrule, mapData: MapCells, levelData: LevelMapCellsLookup): MasterPlan {
        val router = OverworldRouter(hyrule)
        val factory = PlanInputs(mapData, levelData, router)
        return blueRingRouteEasy(factory)
    }

    fun blueRingRouteEasy(factory: PlanInputs): MasterPlan {
        val builder = factory.make("begin!")

        return builder {
            // turn off bomb hunting
            woodenSwordPhase()
            2 using level2

        }
    }

    private val level2: PlanBuilder.() -> Unit
        get() = Level2Plan.level2Any
}