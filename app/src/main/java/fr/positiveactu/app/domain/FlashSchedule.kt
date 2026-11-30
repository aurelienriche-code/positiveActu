package fr.positiveactu.app.domain

import java.util.Calendar
import java.util.TimeZone

/** Horaire du Flash 5 quotidien. */
object FlashSchedule {

    const val HOUR_OF_DAY = 8

    /**
     * Délai en millisecondes jusqu'au prochain [hour] h 00 local (demain si l'heure est
     * passée ou si c'est l'heure pile). Calendar plutôt que java.time : minSdk 24.
     */
    fun delayUntilNext(
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        hour: Int = HOUR_OF_DAY
    ): Long {
        val next = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - nowMs
    }
}
