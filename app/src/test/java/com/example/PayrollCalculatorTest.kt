package com.example

import com.example.data.local.AttendanceDayEntity
import com.example.data.local.BackupBundle
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import com.example.domain.AttendanceStatus
import com.example.domain.EndMonthMode
import com.example.domain.Formatters
import com.example.domain.PayrollCalculator
import com.example.export.XlsxExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
class PayrollCalculatorTest {

    @Test
    fun `period 19 Nov to 20 Dec 2026 has 32 days`() {
        val settings = CompanySettingsEntity(
            companyId = 1L,
            periodStartDay = 19,
            periodEndDay = 20,
            endMonthMode = EndMonthMode.NEXT_MONTH
        )
        val (start, end) = PayrollCalculator.generatePeriodForDate(LocalDate.of(2026, 11, 26), settings)
        assertEquals(LocalDate.of(2026, 11, 19), start)
        assertEquals(LocalDate.of(2026, 12, 20), end)

        val company = CompanyEntity(id = 1L, name = "شركة النيل", isActive = true)
        val period = PayPeriodEntity(id = 1L, companyId = 1L, startDate = start, endDate = end)
        val statement = PayrollCalculator.computeStatement(company, settings, period, emptyList(), emptyList())
        assertEquals(32, statement.periodDaysCount)
    }

    @Test
    fun `next period advances month cleanly`() {
        val settings = CompanySettingsEntity(
            companyId = 1L,
            periodStartDay = 19,
            periodEndDay = 20,
            endMonthMode = EndMonthMode.NEXT_MONTH
        )
        val current = PayPeriodEntity(
            id = 1L,
            companyId = 1L,
            startDate = LocalDate.of(2026, 11, 19),
            endDate = LocalDate.of(2026, 12, 20)
        )
        val (nextStart, nextEnd) = PayrollCalculator.generateNextPeriod(current, LocalDate.of(2026, 12, 21), settings)
        assertEquals(LocalDate.of(2026, 12, 19), nextStart)
        assertEquals(LocalDate.of(2027, 1, 20), nextEnd)
    }

    @Test
    fun `derived overtime rate matches basicSalary div 30 div standardHours`() {
        val rate = PayrollCalculator.computeDerivedOvertimeHourlyRate(
            basicSalary = BigDecimal("6000.00"),
            standardHoursPerDay = 8
        )
        assertEquals(BigDecimal("25.00"), rate)
    }

    @Test
    fun `statement calculates earnings deductions and net pay accurately`() {
        val company = CompanyEntity(
            id = 1L,
            name = "مخازن الدلتا",
            employmentStartDate = LocalDate.of(2026, 11, 20),
            isActive = true
        )
        val settings = CompanySettingsEntity(
            companyId = 1L,
            basicSalary = BigDecimal("6000.00"),
            foodAllowance = BigDecimal("250.00"),
            transportAllowance = BigDecimal("0.00"),
            incentive = BigDecimal("1750.00"),
            absenceDeductionPerDay = BigDecimal("200.00"),
            permissionDeductionPerHour = BigDecimal("25.00"),
            standardHoursPerDay = 8,
            overtimeHourlyRate = BigDecimal("25.00"),
            overtimeMultiplier = BigDecimal("1.50")
        )
        val leaveType = LeaveTypeEntity(
            id = 10L,
            companyId = 1L,
            name = "اعتيادي بإذن",
            isPaid = false,
            deductionPerDay = BigDecimal("200.00")
        )
        val period = PayPeriodEntity(
            id = 5L,
            companyId = 1L,
            startDate = LocalDate.of(2026, 11, 19),
            endDate = LocalDate.of(2026, 12, 20)
        )
        val days = listOf(
            AttendanceDayEntity(
                companyId = 1L,
                date = LocalDate.of(2026, 11, 19),
                status = AttendanceStatus.ABSENT
            ),
            AttendanceDayEntity(
                companyId = 1L,
                date = LocalDate.of(2026, 11, 21),
                status = AttendanceStatus.PRESENT,
                checkInMinutes = 8 * 60,
                checkOutMinutes = 20 * 60,
                permissionHours = BigDecimal("2.00")
            ),
            AttendanceDayEntity(
                companyId = 1L,
                date = LocalDate.of(2026, 11, 22),
                status = AttendanceStatus.PRESENT,
                checkInMinutes = 22 * 60,
                checkOutMinutes = 6 * 60
            ),
            AttendanceDayEntity(
                companyId = 1L,
                date = LocalDate.of(2026, 11, 23),
                status = AttendanceStatus.ABSENT
            ),
            AttendanceDayEntity(
                companyId = 1L,
                date = LocalDate.of(2026, 11, 24),
                status = AttendanceStatus.LEAVE,
                leaveTypeId = 10L
            )
        )

        val st = PayrollCalculator.computeStatement(company, settings, period, days, listOf(leaveType))
        assertEquals(31, st.periodDaysCount)
        assertEquals(2, st.presentDays)
        assertEquals(1, st.absentDays)
        assertEquals(1, st.leaveDays)
        assertEquals(BigDecimal("20.00"), st.totalWorkedHours)
        assertEquals(BigDecimal("4.00"), st.totalOvertimeHours)
        assertEquals(BigDecimal("2.000000"), st.totalPermissionHours)
        assertEquals(BigDecimal("150.00"), st.overtimePay)
        assertEquals(BigDecimal("8150.00"), st.totalEarnings)
        assertEquals(BigDecimal("450.00"), st.totalDeductions)
        assertEquals(BigDecimal("7700.00"), st.netPay)
    }

    @Test
    fun `payslip preserves fractional permission hours and matches October 2026 net pay`() {
        val company = CompanyEntity(
            id = 241L,
            name = "شركة السويدي للصناعات الغذائية",
            employeeCode = "241",
            department = "المخازن - الإدارة",
            jobTitle = "مدخل بيانات",
            employmentStartDate = LocalDate.of(2025, 12, 27),
            isActive = true
        )
        val settings = CompanySettingsEntity(
            companyId = 241L,
            basicSalary = BigDecimal("6000.00"),
            foodAllowance = BigDecimal("250.00"),
            incentive = BigDecimal("1750.00"),
            absenceDeductionPerDay = BigDecimal("200.00"),
            permissionDeductionPerHour = BigDecimal("25.00")
        )
        val period = PayPeriodEntity(
            id = 202610L,
            companyId = 241L,
            startDate = LocalDate.of(2026, 10, 1),
            endDate = LocalDate.of(2026, 10, 30)
        )
        val days = (1..30).map { day ->
            val isAbsent = day in setOf(2, 3, 4)
            AttendanceDayEntity(
                companyId = 241L,
                date = LocalDate.of(2026, 10, day),
                status = if (isAbsent) AttendanceStatus.ABSENT else AttendanceStatus.PRESENT,
                permissionHours = if (day == 5) BigDecimal("4.754722222") else BigDecimal.ZERO
            )
        }

        val statement = PayrollCalculator.computeStatement(company, settings, period, days, emptyList())
        assertEquals(27, statement.presentDays)
        assertEquals(30, statement.periodDaysCount)
        assertEquals(BigDecimal("4.754722"), statement.totalPermissionHours)
        assertEquals(BigDecimal("600.00"), statement.absenceDeduction)
        assertEquals(BigDecimal("118.87"), statement.permissionDeduction)
        assertEquals(BigDecimal("718.87"), statement.totalDeductions)
        assertEquals(BigDecimal("7281.13"), statement.netPay)

        val snapshot = PayrollCalculator.snapshotToJson(statement)
        val restored = PayrollCalculator.snapshotFromJson(
            period.copy(status = com.example.domain.PeriodStatus.CLOSED, snapshotJson = snapshot),
            snapshot
        )
        assertEquals(BigDecimal("4.754722"), restored?.totalPermissionHours)
        assertEquals(BigDecimal("118.87"), restored?.permissionDeduction)
    }

    @Test
    fun `xlsx exporter creates valid multi-sheet rtl workbook`() {
        val bundle = BackupBundle(
            companies = listOf(CompanyEntity(id = 1L, name = "شركة السلام", isActive = true)),
            settings = listOf(CompanySettingsEntity(companyId = 1L)),
            leaveTypes = listOf(LeaveTypeEntity(id = 1L, companyId = 1L, name = "اعتيادي بإذن", isPaid = false, deductionPerDay = BigDecimal("200.00"))),
            periods = listOf(PayPeriodEntity(id = 1L, companyId = 1L, startDate = LocalDate.of(2026, 11, 19), endDate = LocalDate.of(2026, 12, 20))),
            attendanceDays = listOf(
                AttendanceDayEntity(
                    id = 1L,
                    companyId = 1L,
                    date = LocalDate.of(2026, 11, 20),
                    status = AttendanceStatus.PRESENT,
                    checkInMinutes = 480,
                    checkOutMinutes = 960,
                    voiceNotePath = "/local/note.m4a"
                )
            )
        )
        val tmpXlsx = File.createTempFile("moratabi_test", ".xlsx")
        try {
            XlsxExporter.exportAllCompaniesWorkbook(bundle, tmpXlsx)
            assertTrue(tmpXlsx.length() > 0L)
            ZipFile(tmpXlsx).use { zip ->
                assertTrue(zip.getEntry("xl/workbook.xml") != null)
                assertTrue(zip.getEntry("xl/worksheets/sheet1.xml") != null)
                val sheetXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
                assertTrue(sheetXml.contains("rightToLeft=\"1\""))
                assertTrue(sheetXml.contains("شركة السلام"))
            }
        } finally {
            tmpXlsx.delete()
        }
    }

    @Test
    fun `formatters use western digits and exact arabic labels`() {
        assertEquals("6000.00", Formatters.money(BigDecimal("6000")))
        assertEquals("08:00", Formatters.timeMinutes(480))
        assertEquals("الخميس 26/11/2026", Formatters.dateWithWeekday(LocalDate.of(2026, 11, 26)))
        assertEquals("من 19/11/2026 إلى 20/12/2026", Formatters.periodRangeText(LocalDate.of(2026, 11, 19), LocalDate.of(2026, 12, 20)))
    }
}
