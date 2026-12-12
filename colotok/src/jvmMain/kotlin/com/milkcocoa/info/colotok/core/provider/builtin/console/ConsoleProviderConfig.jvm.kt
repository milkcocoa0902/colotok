package com.milkcocoa.info.colotok.core.provider.builtin.console

import com.milkcocoa.info.colotok.core.formatter.builtin.text.DetailTextFormatter
import com.milkcocoa.info.colotok.core.formatter.details.Formatter
import com.milkcocoa.info.colotok.core.level.Level
import com.milkcocoa.info.colotok.core.level.LogLevel
import com.milkcocoa.info.colotok.core.metrics.MetricsCollectorSpec
import com.milkcocoa.info.colotok.core.provider.details.ProviderColorConfig
import com.milkcocoa.info.colotok.core.provider.details.ProviderConfig
import com.milkcocoa.info.colotok.util.color.AnsiColor
import kotlin.time.Duration.Companion.seconds

actual class ConsoleProviderConfig actual constructor() : ProviderConfig, ProviderColorConfig {
    actual override var level: Level = LogLevel.DEBUG
    actual override var formatter: Formatter = DetailTextFormatter
    actual override var metricsSpec: MetricsCollectorSpec = MetricsCollectorSpec.Inherit
    actual override var enableInternalMetricsLogging: Boolean = false

    actual override var autoFlash: ProviderConfig.AutoFlash = ProviderConfig.AutoFlash.Enabled(30.seconds)
    override var colorize: Boolean = true
    override var traceLevelColor: AnsiColor = LogLevel.TRACE.color
    override var debugLevelColor: AnsiColor = LogLevel.DEBUG.color
    override var infoLevelColor: AnsiColor = LogLevel.INFO.color
    override var warnLevelColor: AnsiColor = LogLevel.WARN.color
    override var errorLevelColor: AnsiColor = LogLevel.ERROR.color

    override fun withEnv(pName: String, env: Map<String, String>) {
        val envColorize = env.get("${pName}__CONSOLE_COLORIZE")?.lowercase()?.toBooleanStrictOrNull()
        val envTraceColor = env.get("${pName}__CONSOLE_COLOR__TRACE")?.uppercase()?.let(AnsiColor::valueOf)
        val envDebugColor = env.get("${pName}__CONSOLE_COLOR__DEBUG")?.uppercase()?.let(AnsiColor::valueOf)
        val envInfoColor = env.get("${pName}__CONSOLE_COLOR__INFO")?.uppercase()?.let(AnsiColor::valueOf)
        val envWarnColor = env.get("${pName}__CONSOLE_COLOR__WARN")?.uppercase()?.let(AnsiColor::valueOf)
        val envErrorColor = env.get("${pName}__CONSOLE_COLOR__ERROR")?.uppercase()?.let(AnsiColor::valueOf)


        colorize = envColorize ?: colorize
        traceLevelColor = envTraceColor ?: traceLevelColor
        debugLevelColor = envDebugColor ?: debugLevelColor
        infoLevelColor = envInfoColor ?: infoLevelColor
        warnLevelColor = envWarnColor ?: warnLevelColor
        errorLevelColor = envErrorColor ?: errorLevelColor

        super.withEnv(pName, env)
    }
}
