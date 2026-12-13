# Provider

Colotok has built-in providers. A provider receives accepted log records and writes them to a
destination.

## Common Provider Configuration

Every provider config exposes the following options. The defaults below apply to the core built-in
providers (`ConsoleProvider`, `FileProvider`, and `StreamProvider`); integration providers may
choose different level and formatter defaults, as listed in the [official plugin guide](Official-Plugin.md).

| Property | Description | Default |
| :--- | :--- | :--- |
| `level` | Minimum log level for this provider | `LogLevel.DEBUG` |
| `formatter` | Formatter to use | `DetailTextFormatter` |
| `metricsSpec` | How to collect metrics (`Inherit`, `Explicit`, `NoOp`) | `MetricsCollectorSpec.Inherit` |
| `enableInternalMetricsLogging` | Whether to log metrics as internal records (`LogRecord.Metrics`) | `false` |
| `autoFlash` | Periodic `flush()` configuration | `ProviderConfig.AutoFlash.Enabled()` (30 seconds), except for `ConsoleProvider` on JS/Node |

### Periodic flushing

Set `autoFlash` when constructing the provider. Use `ProviderConfig.AutoFlash.Enabled(interval)`
to set a custom interval greater than 15 seconds, or `ProviderConfig.AutoFlash.Disabled` to
disable periodic flushing.

The JS/Node `ConsoleProvider` always disables periodic flushing when it is constructed.
On Node.js, timers from providers that support periodic flushing can keep the process running.
Shut down the logging context when the application finishes. To disable the timer for a provider
that supports it, set `autoFlash` in its configuration.

```kotlin
import com.milkcocoa.info.colotok.core.provider.builtin.stream.StreamProvider
import com.milkcocoa.info.colotok.core.provider.details.ProviderConfig

val provider = StreamProvider {
    autoFlash = ProviderConfig.AutoFlash.Disabled
}
```

Disabling periodic flushing still allows explicit `flush()` and the final flush during graceful
shutdown.

### Environment variable configuration

Call `ProviderConfig.withEnv(pName, env)` before constructing the provider. Pass the environment
as a `Map<String, String>` and choose a prefix for that provider. Keys match the prefix exactly,
so distinct prefixes let you configure multiple providers independently. On JVM, for example,
start the application with `CONSOLE__LOG_LEVEL=INFO` and `CONSOLE__CONSOLE_COLORIZE=false`.

```kotlin
import com.milkcocoa.info.colotok.core.provider.builtin.console.ConsoleProvider
import com.milkcocoa.info.colotok.core.provider.builtin.console.ConsoleProviderConfig

val config = ConsoleProviderConfig().apply {
    withEnv("CONSOLE", System.getenv())
}
val provider = ConsoleProvider(config)
```

Common keys use the prefix in place of `<prefix>`.

| Key | Accepted values and behavior |
| :--- | :--- |
| `<prefix>__LOG_LEVEL` | `TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR`, or `OFF`, case-insensitive. An unknown name throws `IllegalArgumentException`. |
| `<prefix>__LOG_LEVEL_VALUE` | A Kotlin `Int` threshold. Standard level values are 0, 10, 20, 30, 40, and 50 in the order above. For example, 25 accepts `WARN` and `ERROR` from the standard logging methods. |
| `<prefix>__AUTOFLASH` | `true` or `false`, case-insensitive. Enabling without an interval keeps an existing enabled interval or starts at 30 seconds. Disabling ignores the interval. |
| `<prefix>__AUTOFLASH_INTERVAL_SECONDS` | A whole number of seconds greater than 15 when applied. Setting only the interval updates a provider whose periodic flushing is already enabled. |

Use one log-level key per provider. A level name supplied together with a parseable numeric level
throws `IllegalArgumentException`. Missing keys and unparseable numeric or boolean values leave
the corresponding setting as configured. An interval of 15 seconds or less throws
`IllegalArgumentException` when applied.

On JVM, the console provider also reads these keys.

| Key | Accepted values |
| :--- | :--- |
| `<prefix>__CONSOLE_COLORIZE` | `true` or `false`, case-insensitive. |
| `<prefix>__CONSOLE_COLOR__<LEVEL>` | Use `TRACE`, `DEBUG`, `INFO`, `WARN`, or `ERROR` in the key. Values are `BLACK`, `RED`, `GREEN`, `YELLOW`, `BLUE`, `MAGENTA`, `CYAN`, or `WHITE`, case-insensitive. An unknown color throws `IllegalArgumentException`. |

## Log levels and filtering

Levels are ordered from least to most severe:

`TRACE < DEBUG < INFO < WARN < ERROR < OFF`

Each provider applies its own `level` as the minimum accepted level. A record is accepted by that
provider when `record.level >= provider.level`.

| Provider level | Accepted standard log levels |
| :--- | :--- |
| `TRACE` | `TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR` |
| `DEBUG` | `DEBUG`, `INFO`, `WARN`, `ERROR` |
| `INFO` | `INFO`, `WARN`, `ERROR` |
| `WARN` | `WARN`, `ERROR` |
| `ERROR` | `ERROR` only |
| `OFF` | No standard `TRACE` through `ERROR` records |

`OFF` is a threshold above `ERROR`; it disables all standard logging methods for that provider.
Because thresholds belong to providers, the same logger can send a `DEBUG` event to one provider
while another provider configured at `INFO` filters it out. Filtering happens before enqueue and
does not emit runtime metrics for the filtered record.

## ConsoleProvider
`ConsoleProvider` writes log records to the platform console.

```Kotlin
....
.addProvider(ConsoleProvider(ConsoleProviderConfig().apply {
    level = LogLevel.DEBUG
    formatter = DetailTextFormatter
    colorize = true

    traceLevelColor = AnsiColor.WHITE
    debugLevelColor = AnsiColor.BLUE
    infoLevelColor = AnsiColor.GREEN
    warnLevelColor = AnsiColor.YELLOW
    errorLevelColor = AnsiColor.RED
}))
```

On Android, `ConsoleProvider()` does not write to Logcat with its default configuration. From your
Android source set, provide the debug-mode decision explicitly when debug output is wanted:

```Kotlin
.addProvider(ConsoleProvider {
    detectDebugModeFn = { BuildConfig.DEBUG }
})
```

| `isOutputEnabled` | `isEnabledForRelease` | `detectDebugModeFn()` | Output |
| :---: | :---: | :---: | :---: |
| `false` | any | any | disabled |
| `true` | `true` | any | enabled |
| `true` | `false` | `true` | enabled |
| `true` | `false` | `false` | disabled (default) |

Colotok does not infer debug builds from `BuildConfig.DEBUG`.

On JVM and Native targets, `ConsoleProvider` can colorize output with ANSI colors. The color
properties are platform-specific; Android's `ConsoleProvider` writes to Logcat and does not expose
these color properties.

## FileProvider
FileProvider writes the log into a file asynchronously. It lazily opens and reuses the sink,
flushes each write, and closes it on rotation, an explicit or periodic flush, shutdown, or failure. After a flush,
the next record reopens the sink; an unused provider does not open a file merely to shut down.

`FileProvider` accepts an Okio `Path`. Okio is exposed transitively by the `colotok` artifact; add a
direct Okio dependency only when your own code uses Okio APIs.

```Kotlin
import okio.Path.Companion.toPath

.addProvider(FileProvider("test.log".toPath()) {
    level = LogLevel.TRACE
    formatter = DetailTextFormatter
    // use size base rotation
    rotation = SizeBaseRotation(size = 8192L)
    
    // Metrics configuration
    enableInternalMetricsLogging = true
    metricsSpec = MetricsCollectorSpec.Inherit
})
```

FileProvider can rotate log files using `rotation`. A rotated file keeps its original name
with an increasing suffix: for example, `test.log.1`, `test.log.2`, and so on. When the path passed to `FileProvider` is an
existing directory, the active file is `application.log` inside that directory.

#### SizeBaseRotation
This rotation is checked after writes and when a flush closes an open sink. It runs when the file
size is greater than `size` bytes.

```Kotlin
rotation = SizeBaseRotation(size = 8192L)
```

#### DateBaseRotation
This rotation is checked after writes and when a flush closes an open sink. It runs when the file's
creation time (or, when unavailable, last modified time) is at least `period` old. Rotation requires
one of those timestamps. A periodic flush can trigger a rotation check while the sink is open.
```Kotlin
import kotlin.time.Duration.Companion.days

rotation = DateBaseRotation(period = 7.days)
```

## StreamProvider
`StreamProvider` writes log records to an Okio sink.

`StreamProvider` accepts an Okio `Sink` factory. Okio is exposed transitively by the `colotok`
artifact; add a direct Okio dependency only when your own code uses Okio APIs.

StreamProvider manages a separate Sink for each record. `outputStreamBuilder` creates the Sink;
the Provider writes the record, flushes it, and closes it. Supply a factory that opens a new
Sink on each call. For testing, the default factory uses a blackhole Sink that discards output.

```Kotlin
import okio.blackholeSink

val logger = ColotokLoggerContext()
    .addProvider(StreamProvider {
        formatter = SimpleStructureFormatter
        outputStreamBuilder = { blackholeSink() }
    })
    .getLogger()
```

## Provider lifecycle

Providers process queued records asynchronously. Call `flush()` while a Provider is open to
wait for accepted records and flush its output. `close()` starts graceful shutdown; `join()`
waits for worker termination and resource cleanup. Use `ColotokLoggerContext.shutdown()` to
shut down all Providers in a Context.

An explicit flush failure is returned to its caller, and the provider continues processing.
If the final flush during graceful shutdown fails, `join()` reports the failure after cleanup.

Once shutdown starts, `flush()` throws `ProviderClosedException`. If the Provider recorded a
processing or cleanup failure, lifecycle methods report that original failure instead.

`forceShutdown()` requests cancellation and returns before worker termination and resource
cleanup. Use a completion callback or `join()` to wait for cleanup. After forced shutdown,
`join()` waits for cleanup and throws `ProviderClosedException`, or the original Provider
failure if one was recorded.

See [shutdown and completion](02-configuration.md#force-shutdown) and
[the 1.0.0 migration guide](Migration-to-1.0.md) for examples.

## AsyncProvider buffering

Choose the logging call according to the enqueue behavior you need:

- `atInfoAsync { print(...) }` provides a suspending block with non-blocking `print()` calls.
  Each `print()` uses `Provider.write()`, including for `AsyncProvider`.
- Message calls such as `infoAsync(message)` and `atAsync(level, message)` wait for channel
  capacity when the destination is an `AsyncProvider`.

`Provider.write()` attempts to enqueue a record without blocking. With the default `SUSPEND`
overflow policy, a full channel rejects the newest record and preserves previously accepted
records in FIFO order. `AsyncProvider.writeAsync()` suspends until channel capacity is available.
Coroutine logging extensions targeting a regular `Provider` use its non-blocking `write()` method.

`bufferSize` is the publish threshold, with a valid range of `1..4096`. Failed batches are retained
for retry, up to `min(bufferSize * 4, 4096)` records. At the retention limit, new records are dropped
so previously buffered records can be retried.

If a destination accepts part of a batch before a request fails, retrying the batch can duplicate
records. Use idempotent requests or destination-side deduplication when duplicates matter.
Queue limits, retention limits, and forced shutdown can cause log loss; at-least-once delivery
is not guaranteed.

Publication is attempted at threshold multiples, at the retention limit, on explicit `flush()`,
and during graceful shutdown. With `autoFlash` enabled, the provider also attempts publication
periodically, even if the batch is below the threshold.

Automatic publish failures retain the batch for a later attempt. An explicit flush failure
returns the error to its caller and leaves the batch available for retry. The Provider keeps
processing records. If the final flush during graceful shutdown fails, `join()` reports that failure.

At full retention capacity, the Provider keeps the buffered batch and drops new records.
The next periodic flush, explicit `flush()`, or graceful shutdown retries that batch. Incoming
records do not trigger publication while the buffer is full.

Attributes and MDC are captured when the log call creates the record. Later changes to the
original maps do not affect formatter output.
