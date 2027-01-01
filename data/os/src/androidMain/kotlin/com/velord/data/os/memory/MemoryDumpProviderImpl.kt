package com.velord.data.os.memory

import android.os.Debug
import android.system.Os
import android.system.OsConstants
import org.koin.core.annotation.Single
import java.io.BufferedReader
import java.io.FileReader
import kotlin.math.roundToLong

@Single(binds = [MemoryDumpProvider::class])
internal class MemoryDumpProviderImpl(private val logger: MemoryLogger): MemoryDumpProvider {

    private val memoryInfo = Debug.MemoryInfo()
    private val pageSize by lazy { Os.sysconf(OsConstants._SC_PAGESIZE) }

    override fun takeDump(reason: DumpReason, trimLevel: Int?): MemoryDump {
        Debug.getMemoryInfo(memoryInfo)

        val [rss, shared] = getRssAndShared()
        val [swap, pageTable] = getSwapAndPageTable()

        val core = CoreOsMetric(
            rss = rss,
            shared = shared,
            swap = swap,
            pageTable = pageTable,
            uss = rss - shared,
        )
        val pss = PssBreakdown(
            total = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_TOTAL)
                .toLongCompat()
                .kbToMb(),
            javaHeap = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_JAVA_HEAP)
                .toLongCompat()
                .kbToMb(),
            nativeHeap = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_NATIVE_HEAP)
                .toLongCompat()
                .kbToMb(),
            graphics = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_GRAPHICS)
                .toLongCompat()
                .kbToMb(),
            code = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_CODE)
                .toLongCompat()
                .kbToMb(),
            stack = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_STACK)
                .toLongCompat()
                .kbToMb(),
            system = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_SYSTEM)
                .toLongCompat()
                .kbToMb(),
            other = memoryInfo.getMemoryStat(PssBreakdown.KEY_PSS_OTHER)
                .toLongCompat()
                .kbToMb(),
        )
        val snapshot = MemorySnapshot(core = core, pss = pss)
        return MemoryDump(
            reason = reason,
            trimLevel = trimLevel,
            timestamp = System.currentTimeMillis(),
            snapshot = snapshot,
        )
    }

    private fun getRssAndShared(): Pair<Long, Long> = try {
        BufferedReader(FileReader("/proc/self/statm")).use { reader ->
            val line = reader.readLine() ?: return 0L to 0L
            val partRoster = line.split(" ")
            val rss = (partRoster.getOrNull(1)?.toLongOrNull() ?: 0L) * pageSize
            val shared = (partRoster.getOrNull(2)?.toLongOrNull() ?: 0L) * pageSize
            rss.bytesToMb() to shared.bytesToMb()
        }
    } catch (exception: Exception) {
        logger.log("Error reading /proc/self/statm: ${exception.message}")
        0L to 0L
    }

    private fun getSwapAndPageTable(): Pair<Long, Long> {
        var swap = 0L
        var pageTable = 0L
        try {
            BufferedReader(FileReader("/proc/self/status")).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    when {
                        line!!.startsWith("VmSwap:") -> {
                            swap = parseValue(line)
                        }
                        line.startsWith("VmPTE:") -> {
                            pageTable = parseValue(line)
                        }
                    }
                    if (swap > 0 && pageTable > 0) break
                }
            }
        } catch (exception: Exception) {
            logger.log("Error reading /proc/self/status: ${exception.message}")
        }

        return swap.kbToMb() to pageTable.kbToMb()
    }

    private fun parseValue(line: String): Long = line.replace(DIGIT_REGEX, "").toLongOrNull() ?: 0L

    private fun String?.toLongCompat(): Long = this?.toLongOrNull() ?: 0L
    private fun Long.bytesToMb(): Long = (this.toDouble() / BYTES_IN_MB).roundToLong()
    private fun Long.kbToMb(): Long = (this.toDouble() / KB_IN_MB).roundToLong()

    companion object {
        private val DIGIT_REGEX = Regex("[^0-9]")
        private const val KB_IN_MB = 1024.0
        private const val BYTES_IN_MB = 1048576.0
    }
}
