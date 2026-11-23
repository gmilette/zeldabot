package bot.plan.zstar

import util.Map2d

class CostFSequence(
    val costs: List<Map2d<Int>>
) {
    fun costAt(progress: Int): Map2d<Int> =
        costs.getOrElse(progress,  { costs.last() })
}