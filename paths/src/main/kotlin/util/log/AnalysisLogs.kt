package util.log

import bot.ZeldaBot

object AnalysisLogs {
    val enabled: Boolean
        get() = ZeldaBot.analysisLogs
}
