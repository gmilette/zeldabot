package bot.plan.zstar

import util.CostMap

class CostFSequence(
    val costs: List<CostMap>
) {
    fun costAt(progress: Int): CostMap =
        costs.getOrElse(progress,  { costs.last() })
}