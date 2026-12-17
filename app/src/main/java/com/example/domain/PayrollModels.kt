package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class EndMonthMode {
    NEXT_MONTH,
    SAME_MONTH
}

enum class PeriodStatus {
    OPEN,
    CLOSED
}

enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    LEAVE,
    REST
}

data class PeriodStatement(
    val periodId: Long,
    val companyId: Long,
    val companyName: String,
    val employeeCode: String?,
    val department: String?,
    val jobTitle: String?,
    val currency: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val status: PeriodStatus,
    val closedAt: Long?,
    val periodDaysCount: Int,
    val presentDays: Int,
    val absentDays: Int,
    val leaveDays: Int,
    val restDays: Int,
    val totalWorkedHours: BigDecimal,
    val totalOvertimeHours: BigDecimal,
    val totalPermissionHours: BigDecimal,
    val basicSalary: BigDecimal,
    val foodAllowance: BigDecimal,
    val transportAllowance: BigDecimal,
    val incentive: BigDecimal,
    val overtimePay: BigDecimal,
    val totalEarnings: BigDecimal,
    val absenceDeduction: BigDecimal,
    val leaveDeduction: BigDecimal,
    val permissionDeduction: BigDecimal,
    val totalDeductions: BigDecimal,
    val netPay: BigDecimal
)

data class DailyWorkMetrics(
    val workedHours: BigDecimal,
    val overtimeHours: BigDecimal
)

object Formatters {
    private val dateDisplayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM", Locale.US)

    fun money(amount: BigDecimal): String =
        String.format(Locale.US, "%.2f", amount.setScale(2, RoundingMode.HALF_UP))

    fun moneyWithCurrency(amount: BigDecimal, currency: String): String =
        "${money(amount)} $currency"

    fun hours(hours: BigDecimal): String =
        String.format(Locale.US, "%.2f", hours.setScale(2, RoundingMode.HALF_UP))

    fun dateFull(date: LocalDate): String = date.format(dateDisplayFormatter)

    fun dateShort(date: LocalDate): String = date.format(shortDateFormatter)

    fun timeMinutes(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1439)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun arabicDayOfWeek(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "الاثنين"
        DayOfWeek.TUESDAY -> "الثلاثاء"
        DayOfWeek.WEDNESDAY -> "الأربعاء"
        DayOfWeek.THURSDAY -> "الخميس"
        DayOfWeek.FRIDAY -> "الجمعة"
        DayOfWeek.SATURDAY -> "السبت"
        DayOfWeek.SUNDAY -> "الأحد"
    }

    fun arabicDayOfWeekFromIso(isoDay: Int): String {
        val safe = isoDay.coerceIn(1, 7)
        return arabicDayOfWeek(DayOfWeek.of(safe))
    }

    fun dateWithWeekday(date: LocalDate): String =
        "${arabicDayOfWeek(date.dayOfWeek)} ${dateFull(date)}"

    fun periodRangeText(startDate: LocalDate, endDate: LocalDate): String =
        "من ${dateFull(startDate)} إلى ${dateFull(endDate)}"

    fun attendanceStatusLabel(status: AttendanceStatus): String = when (status) {
        AttendanceStatus.PRESENT -> "حضور"
        AttendanceStatus.ABSENT -> "غياب بدون إذن"
        AttendanceStatus.LEAVE -> "إجازة بإذن"
        AttendanceStatus.REST -> "راحة"
    }

    fun preciseHours(hours: BigDecimal): String = hours.stripTrailingZeros().toPlainString()

    fun parseDecimalOrZero(raw: String): BigDecimal {
        val normalized = raw.trim().replace(",", ".")
        return normalized.toBigDecimalOrNull()?.setScale(6, RoundingMode.HALF_UP)
            ?: BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    }
}
