package com.example.schedule

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar

class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            mgr.updateAppWidget(id, buildViews(ctx))
        }
    }

    companion object {
        private fun toMin(t: String): Int {
            val (h, m) = t.split(":").map { it.toInt() }
            return h * 60 + m
        }

        fun buildViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val dayOfWeek = now.get(Calendar.DAY_OF_WEEK)
            val day = if (dayOfWeek == Calendar.SUNDAY) 7 else dayOfWeek - 1

            val lessons = ScheduleData.forDay(day)
            val dayNames = listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
            val dateStr = "${dayNames[day-1]}, ${now.get(Calendar.DAY_OF_MONTH)} " +
                    now.getDisplayName(Calendar.MONTH, Calendar.LONG, java.util.Locale("ru"))

            rv.setTextViewText(R.id.header, dateStr)

            if (lessons.isEmpty()) {
                rv.setTextViewText(R.id.status, "🎉 Сегодня учёбы нет")
                rv.setTextViewText(R.id.countdown, nextSchoolDayCountdown(now))
                rv.setTextViewText(R.id.lessonList, "")
                return rv
            }

            var current: Lesson? = null
            var next: Lesson? = null
            val sb = StringBuilder()

            lessons.forEachIndexed { i, l ->
                val s = toMin(l.start); val e = toMin(l.end)
                val marker = when {
                    nowMin in s until e -> { current = l; "▶" }
                    nowMin < s && next == null -> { next = l; "•" }
                    nowMin >= e -> "✓"
                    else -> "•"
                }
                sb.append("$marker ${i+1}. ${l.start}–${l.end} ${l.subject} (${l.room})\n")
            }
            rv.setTextViewText(R.id.lessonList, sb.toString().trimEnd())

            when {
                current != null -> {
                    val left = toMin(current!!.end) - nowMin
                    rv.setTextViewText(R.id.status, "🔔 Идёт: ${current!!.subject}")
                    rv.setTextViewText(R.id.countdown,
                        "До звонка ${left} мин (конец в ${current!!.end})")
                }
                next != null -> {
                    val wait = toMin(next!!.start) - nowMin
                    rv.setTextViewText(R.id.status, "⏰ Скоро: ${next!!.subject}")
                    rv.setTextViewText(R.id.countdown,
                        "До урока ${wait} мин (начало в ${next!!.start})")
                }
                else -> {
                    rv.setTextViewText(R.id.status, "✅ Уроки на сегодня закончились")
                    rv.setTextViewText(R.id.countdown, nextSchoolDayCountdown(now))
                }
            }
            return rv
        }

        private fun nextSchoolDayCountdown(now: Calendar): String {
            val curDay = if (now.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY)
                7 else now.get(Calendar.DAY_OF_WEEK) - 1
            for (offset in 1..7) {
                val d = ((curDay - 1 + offset) % 7) + 1
                if (ScheduleData.forDay(d).isNotEmpty()) {
                    val target = (now.clone() as Calendar).apply {
                        add(Calendar.DAY_OF_MONTH, offset)
                        set(Calendar.HOUR_OF_DAY, toMin(ScheduleData.forDay(d).first().start) / 60)
                        set(Calendar.MINUTE, toMin(ScheduleData.forDay(d).first().start) % 60)
                        set(Calendar.SECOND, 0)
                    }
                    val diff = target.timeInMillis - now.timeInMillis
                    val days = diff / (1000*60*60*24)
                    val hours = (diff / (1000*60*60)) % 24
                    val mins = (diff / (1000*60)) % 60
                    val names = listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
                    val parts = mutableListOf<String>()
                    if (days > 0) parts.add("$days д")
                    if (hours > 0) parts.add("$hours ч")
                    if (days == 0L) parts.add("$mins мин")
                    return "⏳ До ${names[d-1]}: ${parts.joinToString(" ")}"
                }
            }
            return ""
        }
    }
}
