package com.milkcocoa.info.colotok.core.provider.details

import com.milkcocoa.info.colotok.core.level.Level
import com.milkcocoa.info.colotok.core.level.LogLevel
import com.milkcocoa.info.colotok.core.provider.builtin.file.FileProviderConfig
import com.milkcocoa.info.colotok.core.provider.details.ProviderConfig.AutoFlash
import com.milkcocoa.info.colotok.util.color.AnsiColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.seconds

class ProviderConfigWithEnvTest {
    @Test
    fun preserves_existing_config_when_no_matching_keys_are_present() {
        val customLevel = object : Level(25, "CUSTOM", AnsiColor.CYAN) {}
        val originalFlash = AutoFlash.Enabled(45.seconds)
        val config = FileProviderConfig().apply {
            level = customLevel
            autoFlash = originalFlash
            withEnv("FILE", mapOf("CONSOLE__LOG_LEVEL" to "ERROR", "CONSOLE__AUTOFLASH" to "false"))
        }

        assertSame(customLevel, config.level)
        assertSame(originalFlash, config.autoFlash)
    }

    @Test
    fun uses_the_builtin_level_for_a_case_insensitive_name() {
        val config = FileProviderConfig().apply {
            withEnv("FILE", mapOf("FILE__LOG_LEVEL" to "wArN"))
        }

        assertSame(LogLevel.WARN, config.level)
    }

    @Test
    fun uses_a_custom_numeric_level() {
        val config = FileProviderConfig().apply {
            withEnv("FILE", mapOf("FILE__LOG_LEVEL_VALUE" to "25"))
        }

        assertEquals(25, config.level.levelInt)
    }

    @Test
    fun rejects_conflicting_log_level_settings() {
        val config = FileProviderConfig()

        val error = assertFailsWith<IllegalArgumentException> {
            config.withEnv("FILE", mapOf("FILE__LOG_LEVEL" to "INFO", "FILE__LOG_LEVEL_VALUE" to "25"))
        }

        assertEquals("Cannot specify both FILE__LOG_LEVEL and FILE__LOG_LEVEL_VALUE", error.message)
    }

    @Test
    fun interval_only_updates_an_already_enabled_auto_flash() {
        val intervalOnly = mapOf("FILE__AUTOFLASH_INTERVAL_SECONDS" to "60")
        val enabled = FileProviderConfig().apply { withEnv("FILE", intervalOnly) }
        val disabled = FileProviderConfig().apply {
            autoFlash = AutoFlash.Disabled
            withEnv("FILE", intervalOnly)
        }

        assertEquals(AutoFlash.Enabled(60.seconds), enabled.autoFlash)
        assertSame(AutoFlash.Disabled, disabled.autoFlash)
    }

    @Test
    fun enabling_auto_flash_keeps_the_existing_interval_or_uses_the_default() {
        val enable = mapOf("FILE__AUTOFLASH" to "true")
        val enabled = FileProviderConfig().apply {
            autoFlash = AutoFlash.Enabled(45.seconds)
            withEnv("FILE", enable)
        }
        val disabled = FileProviderConfig().apply {
            autoFlash = AutoFlash.Disabled
            withEnv("FILE", enable)
        }

        assertEquals(AutoFlash.Enabled(45.seconds), enabled.autoFlash)
        assertEquals(AutoFlash.Enabled(), disabled.autoFlash)
    }

    @Test
    fun uses_the_auto_flash_flag_regardless_of_case() {
        val config = FileProviderConfig().apply {
            autoFlash = AutoFlash.Disabled
            withEnv(
                "FILE",
                mapOf(
                    "FILE__LOG_LEVEL" to "INFO",
                    "FILE__AUTOFLASH" to "TrUe",
                    "FILE__AUTOFLASH_INTERVAL_SECONDS" to "16"
                )
            )
        }
        assertSame(LogLevel.INFO, config.level)
        assertEquals(AutoFlash.Enabled(16.seconds), config.autoFlash)

        config.apply {
            withEnv(
                "FILE",
                mapOf(
                    "FILE__AUTOFLASH" to "FALSE",
                    "FILE__AUTOFLASH_INTERVAL_SECONDS" to "60"
                )
            )
        }
        assertSame(AutoFlash.Disabled, config.autoFlash)
    }
}
