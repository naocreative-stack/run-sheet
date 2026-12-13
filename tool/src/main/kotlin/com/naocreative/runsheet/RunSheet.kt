package com.naocreative.runsheet

import kotlinx.serialization.Serializable

private const val MINUTES_PER_DAY = 24 * 60

@Serializable
data class Cue(
    val id: String,
    val plannedMinute: Int,
    val title: String,
    val note: String = "",
    val delayMinutes: Long = 0,
) {
    val scheduledTime: String get() = formatTime(plannedMinute + delayMinutes)

    val timingLabel: String
        get() = if (delayMinutes == 0L) scheduledTime
        else "$scheduledTime · planned ${formatTime(plannedMinute.toLong())}"
}

@Serializable
data class RunSheet(
    val cues: List<Cue> = emptyList(),
    val position: Int = -1,
) {
    val isReady: Boolean get() = position == -1
    val isFinished: Boolean get() = !isReady && position == cues.size
    val current: Cue? get() = cues.getOrNull(position)
    val next: Cue? get() = cues.getOrNull(position + 1)

    fun advance(): RunSheet =
        if (cues.isEmpty() || isFinished) this else copy(position = position + 1)

    fun back(): RunSheet =
        if (isReady) this else copy(position = position - 1)

    fun goToCue(id: String): RunSheet {
        if (current == null) return this
        val target = cues.indexOfFirst { it.id == id }
        return if (target < 0) this else copy(position = target)
    }

    fun delay(minutes: Int): RunSheet = adjustUpcoming { it + minutes }

    fun restorePlannedTimes(): RunSheet = adjustUpcoming { 0 }

    fun prepareNewRun(): RunSheet =
        if (isFinished) freshRun() else this

    fun freshRun(): RunSheet =
        copy(position = -1, cues = cues.map { it.copy(delayMinutes = 0) })

    private fun adjustUpcoming(adjust: (Long) -> Long): RunSheet {
        if (current == null) return this
        return copy(cues = cues.mapIndexed { index, cue ->
            if (index < position) cue else cue.copy(delayMinutes = adjust(cue.delayMinutes))
        })
    }

    fun saveCue(cue: Cue): RunSheet {
        if (!isReady) return this
        val existing = cues.firstOrNull { it.id == cue.id }
        return copy(
            cues = if (existing == null) cues + cue else cues.map {
                if (it.id == cue.id) cue.copy(delayMinutes = it.delayMinutes) else it
            },
        )
    }

    fun deleteCue(id: String): RunSheet =
        if (isReady) copy(cues = cues.filterNot { it.id == id }) else this

    fun moveCue(id: String, by: Int): RunSheet {
        if (!isReady) return this
        val from = cues.indexOfFirst { it.id == id }
        val to = from + by
        if (from < 0 || to !in cues.indices) return this
        val reordered = cues.toMutableList()
        reordered.add(to, reordered.removeAt(from))
        return copy(cues = reordered)
    }
}

internal fun parseTime(text: String): Int? {
    val match = Regex("([0-9]{1,2}):([0-9]{2})").matchEntire(text.trim()) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    return if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
}

internal fun formatTime(minutes: Long): String {
    val day = Math.floorDiv(minutes, MINUTES_PER_DAY.toLong())
    val clock = Math.floorMod(minutes, MINUTES_PER_DAY.toLong()).toInt()
    val hour = (clock / 60).toString().padStart(2, '0')
    val minute = (clock % 60).toString().padStart(2, '0')
    val suffix = when {
        day > 0 -> " (+${day}d)"
        day < 0 -> " (${day}d)"
        else -> ""
    }
    return "$hour:$minute$suffix"
}
