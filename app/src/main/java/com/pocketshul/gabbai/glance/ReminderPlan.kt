package com.pocketshul.gabbai.glance

import com.pocketshul.gabbai.core.AdarCustom
import com.pocketshul.gabbai.data.LifeEvent
import com.pocketshul.gabbai.data.LifeEvents
import com.pocketshul.gabbai.data.UpcomingEvent
import java.time.LocalDate

object ReminderPlan {
    /**
     * Dates to mention on [today]: [daysBefore] days ahead, and once more on the day at whose evening the date begins.
     * A reminder that would fall on Shabbat or Yom Tov moves back to the last weekday before it.
     */
    fun due(events: List<LifeEvent>, today: Long, daysBefore: Int, adar: AdarCustom, isRestDay: (LocalDate) -> Boolean): List<UpcomingEvent> =
        LifeEvents.upcoming(events.filter { it.remind }, today, adar).filter { event ->
            setOf(event.day - daysBefore, event.day - 1).any { planned ->
                var day = planned
                while (isRestDay(LocalDate.ofEpochDay(day))) day--
                day == today
            }
        }
}
