package com.milkcocoa.info.colotok.core.provider.details

import com.milkcocoa.info.colotok.core.formatter.details.Formatter
import com.milkcocoa.info.colotok.core.level.Level
import com.milkcocoa.info.colotok.core.level.LogLevel
import com.milkcocoa.info.colotok.core.metrics.MetricsCollectorSpec
import com.milkcocoa.info.colotok.util.color.AnsiColor
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/**
 * provider's basic config
 */
interface ProviderConfig {
    /**
     * providers log level
     */
    var level: Level

    /**
     * formatter
     */
    var formatter: Formatter

    /**
     * metrics collector specification.
     * default is [MetricsCollectorSpec.Inherit].
     */
    var metricsSpec: MetricsCollectorSpec

    /**
     * whether to enable internal metrics logging.
     * if true, metrics will be logged as [com.milkcocoa.info.colotok.core.logger.LogRecord.Metrics] to this provider.
     */
    var enableInternalMetricsLogging: Boolean

    sealed interface AutoFlash {
        data object Disabled : AutoFlash
        data class Enabled(
            val interval: Duration = 30.seconds
        ) : AutoFlash {
            init {
                require(interval > 15.seconds) { "interval must be between 15.seconds" }
            }
        }
    }
    var autoFlash: AutoFlash



    fun withEnv(pName: String, env: Map<String, String>): ProviderConfig {
        val envLevel = env.get("${pName}__LOG_LEVEL")
        val envLevelValue = env.get("${pName}__LOG_LEVEL_VALUE")?.toIntOrNull()

        val effectiveLevel = when{
            envLevel != null && envLevelValue != null -> {
                // neither specified
                throw IllegalStateException("")
            }

            envLevel != null -> {
                LogLevel.of(envLevel)
            }

            envLevelValue != null -> {
                object : Level(
                    levelInt = envLevelValue,
                    name = "${pName}__LOG_LEVEL_${envLevelValue}",
                    color = AnsiColor.BLACK,
                ) {}
            }
            else -> {
                this.level
            }
        }

        val envAutoFlash = env.get("${pName}__AUTOFLASH")?.lowercase()?.toBooleanStrictOrNull()
        val envAutoFlashInterval = env.get("${pName}__AUTOFLASH_INTERVAL_SECONDS")?.toIntOrNull()?.seconds

        val effectiveFlash = when{
            envAutoFlash != null && envAutoFlashInterval != null -> {
                if(envAutoFlash){
                    AutoFlash.Enabled(envAutoFlashInterval)
                }else{
                    AutoFlash.Disabled
                }
            }
            envAutoFlash != null -> {
                if(envAutoFlash){
                    AutoFlash.Enabled(
                        (this.autoFlash as? AutoFlash.Enabled)?.interval
                        ?: 30.seconds
                    )
                }else {
                    AutoFlash.Disabled
                }
            }
            envAutoFlashInterval != null -> {
                (this.autoFlash as? AutoFlash.Enabled)?.copy(
                    interval = envAutoFlashInterval,
                ) ?: this.autoFlash
            }
            else -> {
                this.autoFlash
            }
        }

        this.autoFlash = effectiveFlash
        this.level = effectiveLevel

        return this
    }
}
