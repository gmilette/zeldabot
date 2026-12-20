package bot.plan.zstar

import bot.state.FramePoint
import util.CostMap

class CostFSequence(
    val costs: List<CostMap>,
    val enemies: List<List<FramePoint>> = emptyList()
) {
    fun costAt(progress: Int): CostMap =
        costs.getOrElse(progress,  { costs.last() })
}