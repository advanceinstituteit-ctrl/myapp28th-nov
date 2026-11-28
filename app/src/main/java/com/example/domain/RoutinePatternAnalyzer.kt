package com.example.domain

import com.example.data.local.HourlyActivityBucketEntity
import com.example.data.local.RoutineBlockEntity
import java.util.Calendar
import java.util.Locale

class RoutinePatternAnalyzer {

    fun defaultStarterBlocks(): List<RoutineBlockEntity> = listOf(
        RoutineBlockEntity(
            title = "Morning Ramp",
            startHour = 6,
            endHour = 9,
            modeType = RoutineModeType.MORNING_RAMP.name,
            description = "Keeps alarms, commute, and messaging ready while flagging overnight battery drainers.",
            isAutoLearned = true,
            isEnabled = true,
            nudgeEnabled = true
        ),
        RoutineBlockEntity(
            title = "Focus & Work",
            startHour = 9,
            endHour = 18,
            modeType = RoutineModeType.FOCUS_WORK.name,
            description = "Highlights heavy non-whitelisted apps during work hours so battery lasts until evening.",
            isAutoLearned = true,
            isEnabled = true,
            nudgeEnabled = true
        ),
        RoutineBlockEntity(
            title = "Evening Unwind",
            startHour = 18,
            endHour = 23,
            modeType = RoutineModeType.EVENING_UNWIND.name,
            description = "Monitors media and social screen-time spikes and prompts timely power balance.",
            isAutoLearned = true,
            isEnabled = true,
            nudgeEnabled = false
        ),
        RoutineBlockEntity(
            title = "Sleep Guard",
            startHour = 23,
            endHour = 6,
            modeType = RoutineModeType.SLEEP_SAVER.name,
            description = "Encourages Battery Saver overnight and protects only whitelisted emergency notifications.",
            isAutoLearned = true,
            isEnabled = true,
            nudgeEnabled = true
        )
    )

    fun inferRoutineBlocksFromBuckets(
        recentBuckets: List<HourlyActivityBucketEntity>
    ): List<RoutineBlockEntity> {
        if (recentBuckets.isEmpty()) {
            return defaultStarterBlocks()
        }

        val dayCount = recentBuckets.map { it.dateKey }.distinct().size.coerceAtLeast(1)
        val avgByHourMs = DoubleArray(24) { 0.0 }
        recentBuckets.forEach { bucket ->
            if (bucket.hourOfDay in 0..23) {
                avgByHourMs[bucket.hourOfDay] += bucket.totalForegroundMs.toDouble() / dayCount
            }
        }

        // Find quietest 7-hour contiguous sleep stretch using circular sum
        var bestSleepStart = 23
        var minSleepEnergy = Double.MAX_VALUE
        for (start in 0..23) {
            var sum = 0.0
            for (offset in 0 until 7) {
                sum += avgByHourMs[(start + offset) % 24]
            }
            // Prefer realistic night hours slightly when scores are near-zero
            val nightBias = if (start in 21..23 || start in 0..2) 0.85 else 1.15
            val weighted = sum * nightBias
            if (weighted < minSleepEnergy) {
                minSleepEnergy = weighted
                bestSleepStart = start
            }
        }
        val sleepEnd = (bestSleepStart + 7) % 24

        // Find highest 4-hour daytime activity peak
        var peakStart = 10
        var maxPeakEnergy = -1.0
        for (hour in 7..21) {
            var windowEnergy = 0.0
            for (offset in 0 until 4) {
                windowEnergy += avgByHourMs[(hour + offset) % 24]
            }
            if (windowEnergy > maxPeakEnergy) {
                maxPeakEnergy = windowEnergy
                peakStart = hour
            }
        }
        val peakEnd = (peakStart + 4).coerceAtMost(22)
        val morningEnd = peakStart.coerceAtLeast((sleepEnd + 1) % 24).coerceAtMost(11)

        return listOf(
            RoutineBlockEntity(
                title = "Morning Ramp (Learned)",
                startHour = sleepEnd,
                endHour = if (morningEnd > sleepEnd) morningEnd else (sleepEnd + 3) % 24,
                modeType = RoutineModeType.MORNING_RAMP.name,
                description = "Detected wake-up ramp from your on-device usage rhythm.",
                isAutoLearned = true,
                isEnabled = true,
                nudgeEnabled = true
            ),
            RoutineBlockEntity(
                title = "Peak Activity Window",
                startHour = peakStart,
                endHour = peakEnd,
                modeType = RoutineModeType.FOCUS_WORK.name,
                description = "Your highest screen-time window; non-whitelisted background drainers are prioritized here.",
                isAutoLearned = true,
                isEnabled = true,
                nudgeEnabled = true
            ),
            RoutineBlockEntity(
                title = "Evening Wind-Down",
                startHour = peakEnd,
                endHour = bestSleepStart,
                modeType = RoutineModeType.EVENING_UNWIND.name,
                description = "Pre-sleep routine window for trimming heavy apps and preserving overnight battery.",
                isAutoLearned = true,
                isEnabled = true,
                nudgeEnabled = false
            ),
            RoutineBlockEntity(
                title = "Sleep Guard (Learned)",
                startHour = bestSleepStart,
                endHour = sleepEnd,
                modeType = RoutineModeType.SLEEP_SAVER.name,
                description = "Lowest activity stretch detected on-device; ideal for Battery Saver and quiet alerts.",
                isAutoLearned = true,
                isEnabled = true,
                nudgeEnabled = true
            )
        )
    }

    fun resolveActiveBlock(
        blocks: List<RoutineBlockEntity>,
        currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): RoutineBlockEntity? {
        return blocks.firstOrNull { block ->
            block.isEnabled && isHourWithinRange(currentHour, block.startHour, block.endHour)
        } ?: blocks.firstOrNull { it.isEnabled }
    }

    fun buildInsightSummary(
        blocks: List<RoutineBlockEntity>,
        todayBuckets: List<HourlyActivityBucketEntity>,
        currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): RoutineInsightSummary {
        val activeBlock = resolveActiveBlock(blocks, currentHour)
        val activeMode = activeBlock?.let {
            runCatching { RoutineModeType.valueOf(it.modeType) }.getOrDefault(RoutineModeType.CUSTOM)
        } ?: RoutineModeType.FOCUS_WORK

        val peakBucket = todayBuckets.maxByOrNull { it.totalForegroundMs }
        val peakHourLabel = if (peakBucket != null && peakBucket.totalForegroundMs > 0L) {
            "${formatHour(peakBucket.hourOfDay)} – ${formatHour((peakBucket.hourOfDay + 1) % 24)}"
        } else {
            "Learning from activity"
        }

        val sleepBlock = blocks.firstOrNull { it.modeType == RoutineModeType.SLEEP_SAVER.name }
        val quietLabel = if (sleepBlock != null) {
            "${formatHour(sleepBlock.startHour)} – ${formatHour(sleepBlock.endHour)}"
        } else {
            "23:00 – 06:00"
        }

        return RoutineInsightSummary(
            peakHourLabel = peakHourLabel,
            quietWindowLabel = quietLabel,
            activeBlockTitle = activeBlock?.title ?: "Balanced Mode",
            activeBlockMode = activeMode,
            learnedDaysCount = todayBuckets.map { it.dateKey }.distinct().size
        )
    }

    fun isHourWithinRange(hour: Int, startHour: Int, endHour: Int): Boolean {
        return if (startHour == endHour) {
            true
        } else if (startHour < endHour) {
            hour in startHour until endHour
        } else {
            hour >= startHour || hour < endHour
        }
    }

    fun formatHour(hour: Int): String {
        val normalized = ((hour % 24) + 24) % 24
        return String.format(Locale.US, "%02d:00", normalized)
    }
}
