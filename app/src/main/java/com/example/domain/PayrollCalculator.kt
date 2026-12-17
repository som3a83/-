package com.example.domain

import com.example.data.local.AttendanceDayEntity
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

object PayrollCalculator {

    private val zero2 = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    private val daysInPayrollMonth = BigDecimal(30)
    private val minutesInHour = BigDecimal(60)
    private const val MINUTES_PER_DAY = 1440

    fun computeDerivedOvertimeHourlyRate(
        basicSalary: BigDecimal,
        standardHoursPerDay: Int
    ): BigDecimal {
        val safeHours = standardHoursPerDay.coerceIn(1, 24)
        return basicSalary
            .divide(daysInPayrollMonth, 6, RoundingMode.HALF_UP)
            .divide(BigDecimal(safeHours), 2, RoundingMode.HALF_UP)
    }

    fun computeDailyWorkMetrics(
        day: AttendanceDayEntity,
        standardHoursPerDay: Int
    ): DailyWorkMetrics {
        if (day.status != AttendanceStatus.PRESENT) {
            return DailyWorkMetrics(workedHours = zero2, overtimeHours = zero2)
        }
        val checkIn = day.checkInMinutes
        val checkOut = day.checkOutMinutes
        if (checkIn == null || checkOut == null) {
            return DailyWorkMetrics(workedHours = zero2, overtimeHours = zero2)
        }
        val workedMinutes = if (checkOut >= checkIn) {
            checkOut - checkIn
        } else {
            (MINUTES_PER_DAY - checkIn) + checkOut
        }
        val workedHours = BigDecimal(workedMinutes)
            .divide(minutesInHour, 2, RoundingMode.HALF_UP)
        val standard = BigDecimal(standardHoursPerDay.coerceIn(1, 24)).setScale(2, RoundingMode.HALF_UP)
        val overtimeHours = (workedHours - standard)
            .max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)
        return DailyWorkMetrics(
            workedHours = workedHours,
            overtimeHours = overtimeHours
        )
    }

    fun computeStatement(
        company: CompanyEntity,
        settings: CompanySettingsEntity,
        period: PayPeriodEntity,
        days: List<AttendanceDayEntity>,
        leaveTypes: List<LeaveTypeEntity>
    ): PeriodStatement {
        if (period.status == PeriodStatus.CLOSED && !period.snapshotJson.isNullOrBlank()) {
            snapshotFromJson(period, period.snapshotJson)?.let { return it }
        }

        val leaveTypeMap = leaveTypes.associateBy { it.id }
        val effectiveStart = company.employmentStartDate?.let { empStart ->
            if (empStart.isAfter(period.startDate)) empStart else period.startDate
        } ?: period.startDate

        val periodDaysCount = if (effectiveStart.isAfter(period.endDate)) {
            0
        } else {
            (ChronoUnit.DAYS.between(effectiveStart, period.endDate).toInt() + 1).coerceAtLeast(0)
        }

        val eligibleDays = days.filter { day ->
            !day.date.isBefore(effectiveStart) && !day.date.isAfter(period.endDate)
        }

        var presentDays = 0
        var absentDays = 0
        var leaveDays = 0
        var restDays = 0
        var totalWorkedHours = zero2
        var totalOvertimeHours = zero2
        var totalPermissionHours = zero2
        var leaveDeduction = zero2

        for (day in eligibleDays) {
            when (day.status) {
                AttendanceStatus.PRESENT -> {
                    presentDays++
                    val metrics = computeDailyWorkMetrics(day, settings.standardHoursPerDay)
                    totalWorkedHours = totalWorkedHours.add(metrics.workedHours)
                    totalOvertimeHours = totalOvertimeHours.add(metrics.overtimeHours)
                }
                AttendanceStatus.ABSENT -> {
                    absentDays++
                }
                AttendanceStatus.LEAVE -> {
                    leaveDays++
                    val lt = day.leaveTypeId?.let { leaveTypeMap[it] }
                    if (lt != null && !lt.isPaid) {
                        leaveDeduction = leaveDeduction.add(lt.deductionPerDay)
                    }
                }
                AttendanceStatus.REST -> {
                    restDays++
                }
            }
            totalPermissionHours = totalPermissionHours.add(day.permissionHours)
        }

        totalWorkedHours = totalWorkedHours.setScale(2, RoundingMode.HALF_UP)
        totalOvertimeHours = totalOvertimeHours.setScale(2, RoundingMode.HALF_UP)
        totalPermissionHours = totalPermissionHours.setScale(6, RoundingMode.HALF_UP)
        leaveDeduction = leaveDeduction.setScale(2, RoundingMode.HALF_UP)

        val basicSalary = settings.basicSalary.setScale(2, RoundingMode.HALF_UP)
        val foodAllowance = settings.foodAllowance.setScale(2, RoundingMode.HALF_UP)
        val transportAllowance = settings.transportAllowance.setScale(2, RoundingMode.HALF_UP)
        val incentive = settings.incentive.setScale(2, RoundingMode.HALF_UP)
        val overtimePay = totalOvertimeHours
            .multiply(settings.overtimeHourlyRate)
            .multiply(settings.overtimeMultiplier)
            .setScale(2, RoundingMode.HALF_UP)

        val totalEarnings = basicSalary
            .add(foodAllowance)
            .add(transportAllowance)
            .add(incentive)
            .add(overtimePay)
            .setScale(2, RoundingMode.HALF_UP)

        val absenceDeduction = BigDecimal(absentDays)
            .multiply(settings.absenceDeductionPerDay)
            .setScale(2, RoundingMode.HALF_UP)
        val permissionDeduction = totalPermissionHours
            .multiply(settings.permissionDeductionPerHour)
            .setScale(2, RoundingMode.HALF_UP)

        val totalDeductions = absenceDeduction
            .add(leaveDeduction)
            .add(permissionDeduction)
            .setScale(2, RoundingMode.HALF_UP)

        val netPay = totalEarnings
            .subtract(totalDeductions)
            .setScale(2, RoundingMode.HALF_UP)

        return PeriodStatement(
            periodId = period.id,
            companyId = company.id,
            companyName = company.name,
            employeeCode = company.employeeCode,
            department = company.department,
            jobTitle = company.jobTitle,
            currency = company.currency,
            startDate = period.startDate,
            endDate = period.endDate,
            status = period.status,
            closedAt = period.closedAt,
            periodDaysCount = periodDaysCount,
            presentDays = presentDays,
            absentDays = absentDays,
            leaveDays = leaveDays,
            restDays = restDays,
            totalWorkedHours = totalWorkedHours,
            totalOvertimeHours = totalOvertimeHours,
            totalPermissionHours = totalPermissionHours,
            basicSalary = basicSalary,
            foodAllowance = foodAllowance,
            transportAllowance = transportAllowance,
            incentive = incentive,
            overtimePay = overtimePay,
            totalEarnings = totalEarnings,
            absenceDeduction = absenceDeduction,
            leaveDeduction = leaveDeduction,
            permissionDeduction = permissionDeduction,
            totalDeductions = totalDeductions,
            netPay = netPay
        )
    }

    fun generatePeriodForDate(
        targetDate: LocalDate,
        settings: CompanySettingsEntity
    ): Pair<LocalDate, LocalDate> {
        val ym = YearMonth.from(targetDate)
        val candidates = listOf(ym, ym.minusMonths(1), ym.plusMonths(1))
            .map { buildPeriodRange(it, settings) }

        for ((start, end) in candidates) {
            if (!targetDate.isBefore(start) && !targetDate.isAfter(end)) {
                return start to end
            }
        }

        val fallbackStartYm = when (settings.endMonthMode) {
            EndMonthMode.NEXT_MONTH -> {
                if (targetDate.dayOfMonth < settings.periodStartDay) ym.minusMonths(1) else ym
            }
            EndMonthMode.SAME_MONTH -> ym
        }
        return buildPeriodRange(fallbackStartYm, settings)
    }

    fun generateNextPeriod(
        latestPeriod: PayPeriodEntity?,
        today: LocalDate,
        settings: CompanySettingsEntity
    ): Pair<LocalDate, LocalDate> {
        if (latestPeriod == null) {
            return generatePeriodForDate(today, settings)
        }
        val nextStartYm = YearMonth.from(latestPeriod.startDate).plusMonths(1)
        return buildPeriodRange(nextStartYm, settings)
    }

    fun buildPeriodRange(
        startYm: YearMonth,
        settings: CompanySettingsEntity
    ): Pair<LocalDate, LocalDate> {
        val startDay = settings.periodStartDay.coerceIn(1, 31)
        val endDay = settings.periodEndDay.coerceIn(1, 31)
        val startDate = clampedDate(startYm, startDay)
        val endYm = when (settings.endMonthMode) {
            EndMonthMode.NEXT_MONTH -> startYm.plusMonths(1)
            EndMonthMode.SAME_MONTH -> startYm
        }
        val rawEnd = clampedDate(endYm, endDay)
        val endDate = if (rawEnd.isBefore(startDate)) startDate else rawEnd
        return startDate to endDate
    }

    private fun clampedDate(ym: YearMonth, day: Int): LocalDate =
        ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))

    fun snapshotToJson(statement: PeriodStatement): String {
        val obj = JSONObject()
        obj.put("companyName", statement.companyName)
        obj.put("employeeCode", statement.employeeCode ?: JSONObject.NULL)
        obj.put("department", statement.department ?: JSONObject.NULL)
        obj.put("jobTitle", statement.jobTitle ?: JSONObject.NULL)
        obj.put("currency", statement.currency)
        obj.put("startDate", statement.startDate.toString())
        obj.put("endDate", statement.endDate.toString())
        obj.put("periodDaysCount", statement.periodDaysCount)
        obj.put("presentDays", statement.presentDays)
        obj.put("absentDays", statement.absentDays)
        obj.put("leaveDays", statement.leaveDays)
        obj.put("restDays", statement.restDays)
        obj.put("totalWorkedHours", statement.totalWorkedHours.toPlainString())
        obj.put("totalOvertimeHours", statement.totalOvertimeHours.toPlainString())
        obj.put("totalPermissionHours", statement.totalPermissionHours.toPlainString())
        obj.put("basicSalary", statement.basicSalary.toPlainString())
        obj.put("foodAllowance", statement.foodAllowance.toPlainString())
        obj.put("transportAllowance", statement.transportAllowance.toPlainString())
        obj.put("incentive", statement.incentive.toPlainString())
        obj.put("overtimePay", statement.overtimePay.toPlainString())
        obj.put("totalEarnings", statement.totalEarnings.toPlainString())
        obj.put("absenceDeduction", statement.absenceDeduction.toPlainString())
        obj.put("leaveDeduction", statement.leaveDeduction.toPlainString())
        obj.put("permissionDeduction", statement.permissionDeduction.toPlainString())
        obj.put("totalDeductions", statement.totalDeductions.toPlainString())
        obj.put("netPay", statement.netPay.toPlainString())
        return obj.toString()
    }

    fun snapshotFromJson(period: PayPeriodEntity, json: String): PeriodStatement? {
        return try {
            val obj = JSONObject(json)
            fun bd(key: String) = obj.getString(key).toBigDecimal().setScale(2, RoundingMode.HALF_UP)
            fun bdHours(key: String) = obj.getString(key).toBigDecimal().setScale(6, RoundingMode.HALF_UP)
            fun optStr(key: String): String? =
                if (obj.isNull(key)) null else obj.optString(key).takeIf { it.isNotBlank() }

            PeriodStatement(
                periodId = period.id,
                companyId = period.companyId,
                companyName = obj.getString("companyName"),
                employeeCode = optStr("employeeCode"),
                department = optStr("department"),
                jobTitle = optStr("jobTitle"),
                currency = obj.getString("currency"),
                startDate = LocalDate.parse(obj.getString("startDate")),
                endDate = LocalDate.parse(obj.getString("endDate")),
                status = period.status,
                closedAt = period.closedAt,
                periodDaysCount = obj.getInt("periodDaysCount"),
                presentDays = obj.getInt("presentDays"),
                absentDays = obj.getInt("absentDays"),
                leaveDays = obj.getInt("leaveDays"),
                restDays = obj.getInt("restDays"),
                totalWorkedHours = bd("totalWorkedHours"),
                totalOvertimeHours = bd("totalOvertimeHours"),
                totalPermissionHours = bdHours("totalPermissionHours"),
                basicSalary = bd("basicSalary"),
                foodAllowance = bd("foodAllowance"),
                transportAllowance = bd("transportAllowance"),
                incentive = bd("incentive"),
                overtimePay = bd("overtimePay"),
                totalEarnings = bd("totalEarnings"),
                absenceDeduction = bd("absenceDeduction"),
                leaveDeduction = bd("leaveDeduction"),
                permissionDeduction = bd("permissionDeduction"),
                totalDeductions = bd("totalDeductions"),
                netPay = bd("netPay")
            )
        } catch (_: Exception) {
            null
        }
    }
}
