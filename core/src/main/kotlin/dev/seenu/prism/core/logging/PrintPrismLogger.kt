package dev.seenu.prism.core.logging

import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A [PrismLogger] implementation that writes to standard output and standard error.
 *
 * This logger uses only the Kotlin/JVM standard library and is suitable for
 * JVM-based environments, unit tests, or as a quick debugging aid. For Android
 * production apps, prefer wrapping `android.util.Log` or Timber in a custom
 * [PrismLogger] implementation.
 *
 * Messages at [PrismLogLevel.ERROR] are written to [System.err]; all others go
 * to [System.out].
 *
 * ## Output Format
 *
 * ```
 * 2026-03-25T10:30:00 [INFO ] Prism/RoomSchemaProvider: Discovered 3 tables
 * ```
 *
 * @param minLevel The minimum log level to emit. Defaults to [PrismLogLevel.DEBUG].
 * @param tagPrefix An optional prefix prepended to all tags (e.g., `"Prism"`).
 *   Defaults to `"Prism"`.
 */
class PrintPrismLogger constructor(
    override val minLevel: PrismLogLevel = PrismLogLevel.DEBUG,
    private val tagPrefix: String = "Prism"
) : PrismLogger {

    private val timestampFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)

    override fun log(level: PrismLogLevel, tag: String, message: String, throwable: Throwable?) {
        val timestamp = timestampFormatter.format(Date())
        val levelLabel = level.name.padEnd(7)
        val fullTag = if (tagPrefix.isNotEmpty()) "$tagPrefix/$tag" else tag
        val line = "$timestamp [$levelLabel] $fullTag: $message"

        val output = if (level == PrismLogLevel.ERROR) System.err else System.out
        output.println(line)

        if (throwable != null) {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            output.println(sw.toString().trimEnd())
        }
    }
}
