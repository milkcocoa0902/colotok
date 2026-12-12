# Colotok 1.0.1 release notes

Update your Colotok dependencies to `1.0.1` together. See [installation](01-colotok-introduce.md#installation)
and [integration modules](01-colotok-introduce.md#integration-modules) for the artifact coordinates.

## Provider configuration

- Use [`ProviderConfig.withEnv()`](02-01-provider-configuration.md#environment-variable-configuration)
  to set a provider's log threshold and periodic flush settings from an environment map.
  The JVM console provider also accepts ANSI color settings.
- `LogLevel.of(name)` resolves the standard level names, including `OFF`, case-insensitively.
  It throws `IllegalArgumentException` for an unknown name.

## Periodic flushing and recovery

- Built-in providers default to flushing every 30 seconds. This lets Loki and CloudWatch attempt
  publication even when a batch is below its size threshold. The JS/Node console provider always
  disables periodic flushing. See [periodic flushing](02-01-provider-configuration.md#periodic-flushing).
- Fixed a bug where a failed explicit `flush()` stopped the provider. The caller still receives the
  original error and can retry `flush()` on the same provider, which remains available to process
  subsequent log records. An `AsyncProvider` retains a failed batch for retry within its buffer
  limit. If the final flush during graceful shutdown fails, `join()` reports it after cleanup.

## Upgrading custom providers

`ProviderConfig` now requires a mutable `autoFlash` property. This is a source and binary
compatibility change for custom `ProviderConfig` and `AsyncProviderConfig` implementations.
Add the property and rebuild the provider against 1.0.1.
Use this declaration to preserve the 1.0.0 flush schedule.

```kotlin
override var autoFlash: ProviderConfig.AutoFlash = ProviderConfig.AutoFlash.Disabled
```

Use `ProviderConfig.AutoFlash.Enabled()` to enable the 30-second interval. See the
[custom provider example](Create-Plugin.md#define-the-configuration) for a complete configuration.

## Dependency and build updates

- Okio was updated from 3.17.0 to 3.18.2.
- The AWS SDK for Kotlin version catalog used by the CloudWatch integration was updated from
  1.8.35 to 1.9.24.
- The project build uses Android Gradle Plugin 9.5.0. The JVM test suite uses Java 17 with JUnit
  6.1.3 and MockK 1.14.11. The published core JVM artifact targets Java 11.

For upgrades from 0.5.0, see [Migrating from Colotok 0.5.0 to 1.0.0](Migration-to-1.0.md).
