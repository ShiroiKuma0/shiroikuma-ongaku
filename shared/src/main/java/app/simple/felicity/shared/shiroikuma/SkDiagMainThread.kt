package app.simple.felicity.shared.shiroikuma

import android.os.Debug
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Printer
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * What the main thread spends its time on — the probe the 2026-12-27 idle-load hunt needed.
 *
 * The app burnt 6–9 % of a core on its main thread while paused in the background, drawing no
 * frames. Counters on the two loops that looked guilty (the seek loop, the crossfade tick) showed
 * both innocent, and `simpleperf` is refused on a release build. So the main thread reports on
 * itself, two ways, every [REPORT_MS]:
 *
 *  - **Messages** — a [Printer] on the main Looper sees every message dispatched, with its
 *    handler and callback. Count and CPU time are summed per callback; the busiest are written.
 *  - **Stacks** — a sampler thread takes the main thread's stack every [SAMPLE_MS] and counts
 *    the ones where it is not idle in the message queue. This names what message accounting
 *    cannot: coroutine continuations, and work inside one long message.
 *
 * A `cpu` line with the thread's real user and system time from `/proc` says how much of the
 * load the two tables explain. The release build is minified, so names in the file are
 * obfuscated — resolve them with that build's `mapping.txt`.
 *
 * Costs a little while on (a string per message, ten stack walks a second), nothing while off.
 */
object SkDiagMainThread {

    private const val REPORT_MS = 30_000L
    private const val SAMPLE_MS = 100L
    private const val TOP_MESSAGES = 12
    private const val TOP_STACKS = 8
    private const val STACK_DEPTH = 10
    private const val KEY_LENGTH = 200

    private const val BEGIN = ">>>>> Dispatching to "

    private val group = SkDiag.Group.MAINTHREAD

    private class Stat {
        var count = 0
        var cpuNanos = 0L
        var wallMs = 0L
    }

    // ------------------------------------------------------------------ messages (main thread only)

    private val messages = HashMap<String, Stat>()
    private var currentKey: String? = null
    private var currentCpu = 0L
    private var currentWall = 0L
    private var windowStart = 0L

    // Every brace escaped: Android's ICU engine rejects a bare "}" that java.util.regex accepts.
    private val hashes = Regex("[\\{@][0-9a-f]{5,8}\\b\\}?")

    private val printer = Printer { line ->
        if (line.startsWith(BEGIN)) {
            currentKey = keyOf(line)
            currentCpu = Debug.threadCpuTimeNanos()
            currentWall = SystemClock.uptimeMillis()
        } else {
            val key = currentKey
            if (key != null) {
                currentKey = null
                val now = SystemClock.uptimeMillis()
                val stat = messages.getOrPut(key) { Stat() }
                stat.count++
                stat.cpuNanos += Debug.threadCpuTimeNanos() - currentCpu
                stat.wallMs += now - currentWall
                if (now - windowStart >= REPORT_MS) reportMessages(now)
            }
        }
    }

    /** The handler and callback without their identity hashes, so equal work adds up. */
    private fun keyOf(line: String): String {
        val key = hashes.replace(line.substring(BEGIN.length), "")
        return if (key.length > KEY_LENGTH) key.substring(0, KEY_LENGTH) else key
    }

    private fun reportMessages(now: Long) {
        val window = now - windowStart
        val all = messages.entries.sortedByDescending { it.value.cpuNanos }
        val totalCount = all.sumOf { it.value.count }
        val totalCpu = all.sumOf { it.value.cpuNanos } / 1_000_000
        SkDiagLog.log(group) { "messages: $totalCount in $window ms, cpu $totalCpu ms, ${all.size} kinds" }
        for ((key, stat) in all.take(TOP_MESSAGES)) {
            SkDiagLog.log(group) {
                "  msg cpu=${stat.cpuNanos / 1_000_000}ms wall=${stat.wallMs}ms n=${stat.count} $key"
            }
        }
        messages.clear()
        windowStart = now
    }

    // ------------------------------------------------------------------ stacks (sampler thread only)

    private val sampler = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "sk-diag-main").apply { isDaemon = true }
    }

    private var task: ScheduledFuture<*>? = null

    private val stacks = HashMap<String, Int>()
    private var samples = 0
    private var busy = 0
    private var stackWindowStart = 0L
    private var lastCpuTicks: LongArray? = null

    private fun sample() {
        val now = SystemClock.uptimeMillis()
        val trace = Looper.getMainLooper().thread.stackTrace
        samples++
        if (trace.isNotEmpty() && !isIdle(trace)) {
            busy++
            val key = trace.take(STACK_DEPTH).joinToString(" < ") { "${it.className}.${it.methodName}:${it.lineNumber}" }
            stacks[key] = (stacks[key] ?: 0) + 1
        }
        if (now - stackWindowStart >= REPORT_MS) reportStacks(now)
    }

    /** Parked in the message queue, waiting for the next message. */
    private fun isIdle(trace: Array<StackTraceElement>): Boolean {
        val top = trace[0]
        return top.methodName == "nativePollOnce" && top.className == "android.os.MessageQueue"
    }

    private fun reportStacks(now: Long) {
        val window = now - stackWindowStart
        val ticks = mainCpuTicks()
        val last = lastCpuTicks
        if (ticks != null && last != null) {
            // Ticks are 10 ms on every Android kernel we run on.
            val user = (ticks[0] - last[0]) * 10
            val system = (ticks[1] - last[1]) * 10
            val percent = (user + system) * 1000 / window.coerceAtLeast(1) / 10.0
            SkDiagLog.log(group) { "cpu: main thread user=${user}ms system=${system}ms in $window ms = $percent % of a core" }
        }
        lastCpuTicks = ticks

        val all = stacks.entries.sortedByDescending { it.value }
        SkDiagLog.log(group) { "stacks: busy in $busy of $samples samples, ${all.size} kinds" }
        for ((key, count) in all.take(TOP_STACKS)) {
            SkDiagLog.log(group) { "  stack n=$count $key" }
        }
        stacks.clear()
        samples = 0
        busy = 0
        stackWindowStart = now
    }

    /** User and system time of the main thread, whose thread id is the process id. */
    private fun mainCpuTicks(): LongArray? = runCatching {
        val pid = Process.myPid()
        val stat = File("/proc/$pid/task/$pid/stat").readText()
        // The command name is in parentheses and may hold spaces; the fields follow it.
        val fields = stat.substring(stat.lastIndexOf(')') + 2).split(' ')
        longArrayOf(fields[11].toLong(), fields[12].toLong())
    }.getOrNull()

    // ------------------------------------------------------------------ switch

    /** Starts or stops both probes as the switch changes. */
    @Synchronized
    fun onEnabledChanged() {
        val wanted = SkDiag.isOn(group)
        val looper = Looper.getMainLooper()
        if (wanted && task == null) {
            val now = SystemClock.uptimeMillis()
            windowStart = now
            looper.setMessageLogging(printer)
            task = runCatching {
                sampler.scheduleWithFixedDelay({
                    runCatching { sample() }
                }, SAMPLE_MS, SAMPLE_MS, TimeUnit.MILLISECONDS)
            }.getOrNull()
            runCatching {
                sampler.execute {
                    stackWindowStart = SystemClock.uptimeMillis()
                    lastCpuTicks = mainCpuTicks()
                    stacks.clear()
                    samples = 0
                    busy = 0
                }
            }
        } else if (!wanted && task != null) {
            looper.setMessageLogging(null)
            task?.cancel(false)
            task = null
        }
    }
}
