package fr.positiveactu.app.domain

import java.util.Calendar
import java.util.TimeZone

/** Horaire du Flash 5 quotidien. */
object FlashSchedule {

    /** Heure d'envoi par défaut, en minutes depuis minuit : 8 h. */
    const val DEFAULT_MINUTE_OF_DAY = 8 * 60

    /** « 8 h », « 18 h 05 ». */
    fun format(minuteOfDay: Int): String {
        val hour = minuteOfDay / 60
        val minute = minuteOfDay % 60
        return if (minute == 0) "$hour h" else "$hour h ${minute.toString().padStart(2, '0')}"
    }

    /**
     * Prochain instant (epoch, ms) où il sera [minuteOfDay] à l'heure locale : demain si
     * l'heure est passée ou si c'est l'heure pile. Calendar plutôt que java.time : minSdk 24.
     */
    fun nextTriggerAt(
        nowMs: Long,
        minuteOfDay: Int = DEFAULT_MINUTE_OF_DAY,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val next = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis
    }
}
