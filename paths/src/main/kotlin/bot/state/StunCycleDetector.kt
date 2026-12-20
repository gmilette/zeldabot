package bot.state

import nintaco.api.API

data class StunCycle (
    val clockActive: Boolean,
    val stunCycle: Int
)

class StunCycleDetector(private val api: API, state: FrameState) {
    companion object {
        val UNKNOWN = StunCycle(false, 0)
    }

    val cycle by lazy { api.readCPU(0x0026) and 0xFF }
    val clockActive = state.clockActivated
    //        val cycle = api.readCPU(0x0026) and 0xFF
    val stunCycle by lazy {
        StunCycle(clockActive = clockActive, stunCycle = cycle) }
}
