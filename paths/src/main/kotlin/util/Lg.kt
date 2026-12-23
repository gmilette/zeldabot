package util

import bot.ZeldaBot
import co.touchlab.kermit.CommonWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.MessageStringFormatter
import co.touchlab.kermit.Severity
import java.lang.invoke.MethodHandles

object LoggerOverride {
    val log: Boolean
        get() = ZeldaBot.log

    /** Only show logs from these classes/packages (prefix match). If empty, all are shown. */
    private val allowed = listOf<String>(
//        "bot.state.SecretTriggeredDetector",
    )

    /** Hide logs from these classes/packages (prefix match). */
    private val denied = listOf(
        //"bot.state.oam.OamStateReasoner",
//        "bot.plan.zstar.ZStar",
//        "bot.plan.action.routeto.RouteToGetInFrontOf",
        "bot.state.HeartsStateCalculator",
        "bot.plan.runner.PlanRunner",
        "bot.state.oam.LinkDirectionFinder",
        "bot.state.InventoryReader",
        "bot.plan.action.routeto.RouteToGetInFrontOf")

    internal fun isAllowed(name: String): Boolean =
        denied.none { name.startsWith(it) } &&
            (allowed.isEmpty() || allowed.any { name.startsWith(it) })

    fun init() {
        Logger.setLogWriters(CommonWriter(ZFormatter()))
    }
}

/** The name to print for a calling class, and whether its logs are shown. */
@PublishedApi
internal class LogSource(val name: String, val enabled: Boolean)

/** Computed once per calling class. */
@PublishedApi
internal object LogSources : ClassValue<LogSource>() {
    override fun computeValue(type: Class<*>): LogSource {
        val name = type.name.substringBefore('$')
        return LogSource(name, LoggerOverride.isAllowed(name))
    }
}

private class ZFormatter : MessageStringFormatter {
    override fun formatSeverity(severity: Severity): String = ""
}

inline fun v(message: () -> String) = log { tag -> Logger.v(message(), tag = tag) }

inline fun d(enabled: Boolean, message: () -> String) = log { tag -> if (enabled) Logger.d(message(), tag = tag) }

inline fun d(t: Throwable? = null, message: () -> String) = log { tag -> Logger.d(message(), t, tag) }

inline fun i(t: Throwable? = null, message: () -> String) = log { tag -> Logger.i(message(), t, tag) }

inline fun w(t: Throwable? = null, message: () -> String) = log { tag -> Logger.w(message(), t, tag) }

inline fun e(t: Throwable? = null, message: () -> String) = log { tag -> Logger.e(message(), t, tag) }

/**
 * Must stay inline: lookupClass() returns the class this code is inlined into, i.e. the caller.
 * @suppress
 */
@PublishedApi
internal inline fun log(block: (tag: String) -> Unit) {
    if (LoggerOverride.log) {
        val source = LogSources.get(MethodHandles.lookup().lookupClass())
        if (source.enabled) block(source.name)
    }
}
