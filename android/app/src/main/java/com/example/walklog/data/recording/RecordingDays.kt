package com.example.walklog.data.recording

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

// 기록은 기기 시간대의 하루 단위로 나눈다. 키(yyyy-MM-dd)는 문자열 순서가 날짜 순서와 같아서 오래된 날을 문자열 비교로 고른다.
// 기기 언어가 태국어 등이면 기본 Calendar 가 불력이 되므로 그레고리력 · Locale.US 로 고정한다

internal fun dayKeyOf(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
    keyFormat(zone).format(millis)

internal fun dayStartOf(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long =
    calendarAt(millis, zone).apply { toDayStart() }.timeInMillis

internal fun nextDayStartAfter(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long =
    calendarAt(dayStartOf(millis, zone), zone).apply {
        add(Calendar.DAY_OF_MONTH, 1)
        // 자정이 없는 서머타임 날(0시 → 1시)은 lenient 계산으로 그날의 첫 시각이 된다
        toDayStart()
    }.timeInMillis

internal fun previousDayKeyOf(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
    dayKeyOf(calendarAt(dayStartOf(millis, zone), zone).apply { add(Calendar.DAY_OF_MONTH, -1) }.timeInMillis, zone)

/** 키가 가리키는 날의 0시. 키 꼴이 틀리면 null. */
internal fun dayStartOfKey(key: String, zone: TimeZone = TimeZone.getDefault()): Long? {
    if (!isDayKey(key)) return null
    val position = ParsePosition(0)
    val date = keyFormat(zone).parse(key, position) ?: return null
    if (position.index != key.length) return null
    return dayStartOf(date.time, zone)
}

internal fun isDayKey(name: String): Boolean = DAY_KEY.matches(name)

private val DAY_KEY = Regex("^\\d{4}-\\d{2}-\\d{2}$")

private fun keyFormat(zone: TimeZone) = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    // calendar 를 바꾸면 lenient 가 다시 켜지므로 그 뒤에 끈다
    calendar = GregorianCalendar(zone, Locale.US)
    isLenient = false
}

private fun calendarAt(millis: Long, zone: TimeZone) = GregorianCalendar(zone, Locale.US).apply { timeInMillis = millis }

private fun Calendar.toDayStart() {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}
