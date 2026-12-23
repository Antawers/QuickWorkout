package com.boycovd.quickworkout.core.domain

import java.time.LocalDate

fun LocalDate.epochDayInt(): Int = toEpochDay().toInt()

fun epochDayToDate(value: Int): LocalDate = LocalDate.ofEpochDay(value.toLong())

fun firstDayOfYear(year: Int): Int = LocalDate.of(year, 1, 1).epochDayInt()

fun yearProgress(today: LocalDate): Pair<Int, Int> {
    val start = LocalDate.of(today.year, 1, 1).epochDayInt()
    val end = LocalDate.of(today.year, 12, 31).epochDayInt()
    return start to end
}
