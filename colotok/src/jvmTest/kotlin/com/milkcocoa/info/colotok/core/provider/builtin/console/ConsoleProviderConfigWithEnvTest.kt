package com.milkcocoa.info.colotok.core.provider.builtin.console

import com.milkcocoa.info.colotok.core.level.LogLevel
import com.milkcocoa.info.colotok.core.provider.details.ProviderConfig
import com.milkcocoa.info.colotok.core.provider.details.ProviderConfig.AutoFlash
import com.milkcocoa.info.colotok.util.color.AnsiColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ConsoleProviderConfigWithEnvTest {
    @Test
    fun applies_case_insensitive_console_colors_and_shared_provider_settings() {
        val config = ConsoleProviderConfig()
        val providerConfig: ProviderConfig = config

        providerConfig.withEnv(
            "TERMINAL",
            mapOf(
                "TERMINAL__LOG_LEVEL" to "INFO",
                "TERMINAL__AUTOFLASH_INTERVAL_SECONDS" to "60",
                "TERMINAL__CONSOLE_COLORIZE" to "FaLsE",
                "TERMINAL__CONSOLE_COLOR__TRACE" to "cyan",
                "TERMINAL__CONSOLE_COLOR__DEBUG" to "White",
                "TERMINAL__CONSOLE_COLOR__INFO" to "bLuE",
                "TERMINAL__CONSOLE_COLOR__WARN" to "magenta",
                "TERMINAL__CONSOLE_COLOR__ERROR" to "Yellow"
            )
        )

        assertSame(LogLevel.INFO, config.level)
        assertEquals(AutoFlash.Enabled(60.seconds), config.autoFlash)
        assertFalse(config.colorize)
        assertEquals(AnsiColor.CYAN, config.traceLevelColor)
        assertEquals(AnsiColor.WHITE, config.debugLevelColor)
        assertEquals(AnsiColor.BLUE, config.infoLevelColor)
        assertEquals(AnsiColor.MAGENTA, config.warnLevelColor)
        assertEquals(AnsiColor.YELLOW, config.errorLevelColor)
    }

    @Test
    fun enables_colorization_with_a_mixed_case_flag() {
        val config = ConsoleProviderConfig().apply { colorize = false }

        config.withEnv("TERMINAL", mapOf("TERMINAL__CONSOLE_COLORIZE" to "TrUe"))

        assertTrue(config.colorize)
    }

    @Test
    fun preserves_existing_values_for_missing_keys_and_other_prefixes() {
        val config = ConsoleProviderConfig().apply {
            colorize = false
            debugLevelColor = AnsiColor.CYAN
            warnLevelColor = AnsiColor.WHITE
        }

        config.withEnv(
            "TERMINAL",
            mapOf(
                "TERMINAL__CONSOLE_COLOR__INFO" to "BLUE",
                "OTHER__CONSOLE_COLORIZE" to "true",
                "OTHER__CONSOLE_COLOR__DEBUG" to "RED"
            )
        )

        assertFalse(config.colorize)
        assertEquals(AnsiColor.CYAN, config.debugLevelColor)
        assertEquals(AnsiColor.BLUE, config.infoLevelColor)
        assertEquals(AnsiColor.WHITE, config.warnLevelColor)
    }

    @Test
    fun preserves_colorization_when_the_flag_is_invalid() {
        val config = ConsoleProviderConfig().apply { colorize = true }

        config.withEnv("TERMINAL", mapOf("TERMINAL__CONSOLE_COLORIZE" to "yes"))

        assertTrue(config.colorize)
    }

    @Test
    fun rejects_an_unknown_ansi_color() {
        val config = ConsoleProviderConfig()

        assertFailsWith<IllegalArgumentException> {
            config.withEnv("TERMINAL", mapOf("TERMINAL__CONSOLE_COLOR__INFO" to "ORANGE"))
        }
    }
}
