package com.example.export

import com.example.data.local.AttendanceDayEntity
import com.example.data.local.BackupBundle
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import com.example.domain.AttendanceStatus
import com.example.domain.EndMonthMode
import com.example.domain.PeriodStatus
import org.json.JSONArray
import org.json.JSONObject
import java.math.RoundingMode
import java.time.LocalDate

data class BackupPreview(
    val companiesCount: Int,
    val daysCount: Int,
    val periodsCount: Int,
    val bundle: BackupBundle
)

object BackupSerializer {
    private const val BACKUP_FORMAT = "moratabi_backup"
    private const val BACKUP_VERSION = 1

    fun toJson(bundle: BackupBundle): String {
        val root = JSONObject()
        root.put("format", BACKUP_FORMAT)
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val companiesArr = JSONArray()
        for (c in bundle.companies) {
            companiesArr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("employeeCode", c.employeeCode ?: JSONObject.NULL)
                put("department", c.department ?: JSONObject.NULL)
                put("jobTitle", c.jobTitle ?: JSONObject.NULL)
                put("currency", c.currency)
                put("employmentStartDate", c.employmentStartDate?.toString() ?: JSONObject.NULL)
                put("isActive", c.isActive)
                put("createdAt", c.createdAt)
            })
        }
        root.put("companies", companiesArr)

        val settingsArr = JSONArray()
        for (s in bundle.settings) {
            settingsArr.put(JSONObject().apply {
                put("companyId", s.companyId)
                put("periodStartDay", s.periodStartDay)
                put("periodEndDay", s.periodEndDay)
                put("endMonthMode", s.endMonthMode.name)
                put("basicSalary", s.basicSalary.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("foodAllowance", s.foodAllowance.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("transportAllowance", s.transportAllowance.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("incentive", s.incentive.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("absenceDeductionPerDay", s.absenceDeductionPerDay.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("permissionDeductionPerHour", s.permissionDeductionPerHour.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("standardHoursPerDay", s.standardHoursPerDay)
                put("overtimeHourlyRate", s.overtimeHourlyRate.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("overtimeMultiplier", s.overtimeMultiplier.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("restDayOfWeek", s.restDayOfWeek)
                put("autoFillRestDays", s.autoFillRestDays)
            })
        }
        root.put("settings", settingsArr)

        val leaveArr = JSONArray()
        for (lt in bundle.leaveTypes) {
            leaveArr.put(JSONObject().apply {
                put("id", lt.id)
                put("companyId", lt.companyId)
                put("name", lt.name)
                put("isPaid", lt.isPaid)
                put("deductionPerDay", lt.deductionPerDay.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("sortOrder", lt.sortOrder)
            })
        }
        root.put("leaveTypes", leaveArr)

        val periodsArr = JSONArray()
        for (p in bundle.periods) {
            periodsArr.put(JSONObject().apply {
                put("id", p.id)
                put("companyId", p.companyId)
                put("startDate", p.startDate.toString())
                put("endDate", p.endDate.toString())
                put("status", p.status.name)
                put("createdAt", p.createdAt)
                put("closedAt", p.closedAt ?: JSONObject.NULL)
                put("snapshotJson", p.snapshotJson ?: JSONObject.NULL)
                put("note", p.note ?: JSONObject.NULL)
            })
        }
        root.put("periods", periodsArr)

        val daysArr = JSONArray()
        for (d in bundle.attendanceDays) {
            daysArr.put(JSONObject().apply {
                put("id", d.id)
                put("companyId", d.companyId)
                put("date", d.date.toString())
                put("status", d.status.name)
                put("checkInMinutes", d.checkInMinutes ?: JSONObject.NULL)
                put("checkOutMinutes", d.checkOutMinutes ?: JSONObject.NULL)
                put("leaveTypeId", d.leaveTypeId ?: JSONObject.NULL)
                put("permissionHours", d.permissionHours.setScale(2, RoundingMode.HALF_UP).toPlainString())
                put("note", d.note ?: JSONObject.NULL)
                put("voiceNotePath", d.voiceNotePath ?: JSONObject.NULL)
                put("updatedAt", d.updatedAt)
            })
        }
        root.put("attendanceDays", daysArr)

        return root.toString(2)
    }

    fun parseBackup(jsonString: String): BackupPreview {
        val root = JSONObject(jsonString)
        val format = root.optString("format")
        if (format != BACKUP_FORMAT) {
            throw IllegalArgumentException("Invalid backup format")
        }

        fun JSONObject.optStringOrNull(key: String): String? =
            if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

        fun JSONObject.optLongOrNull(key: String): Long? =
            if (isNull(key)) null else optLong(key)

        fun JSONObject.optIntOrNull(key: String): Int? =
            if (isNull(key)) null else optInt(key)

        val companies = mutableListOf<CompanyEntity>()
        val companiesArr = root.getJSONArray("companies")
        for (i in 0 until companiesArr.length()) {
            val o = companiesArr.getJSONObject(i)
            companies.add(
                CompanyEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    employeeCode = o.optStringOrNull("employeeCode"),
                    department = o.optStringOrNull("department"),
                    jobTitle = o.optStringOrNull("jobTitle"),
                    currency = o.optString("currency", "ج.م"),
                    employmentStartDate = o.optStringOrNull("employmentStartDate")?.let { LocalDate.parse(it) },
                    isActive = o.optBoolean("isActive", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }

        val settings = mutableListOf<CompanySettingsEntity>()
        val settingsArr = root.getJSONArray("settings")
        for (i in 0 until settingsArr.length()) {
            val o = settingsArr.getJSONObject(i)
            settings.add(
                CompanySettingsEntity(
                    companyId = o.getLong("companyId"),
                    periodStartDay = o.getInt("periodStartDay"),
                    periodEndDay = o.getInt("periodEndDay"),
                    endMonthMode = EndMonthMode.valueOf(o.getString("endMonthMode")),
                    basicSalary = o.getString("basicSalary").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    foodAllowance = o.getString("foodAllowance").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    transportAllowance = o.getString("transportAllowance").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    incentive = o.getString("incentive").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    absenceDeductionPerDay = o.getString("absenceDeductionPerDay").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    permissionDeductionPerHour = o.getString("permissionDeductionPerHour").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    standardHoursPerDay = o.getInt("standardHoursPerDay"),
                    overtimeHourlyRate = o.getString("overtimeHourlyRate").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    overtimeMultiplier = o.getString("overtimeMultiplier").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    restDayOfWeek = o.getInt("restDayOfWeek"),
                    autoFillRestDays = o.getBoolean("autoFillRestDays")
                )
            )
        }

        val leaveTypes = mutableListOf<LeaveTypeEntity>()
        val leaveArr = root.getJSONArray("leaveTypes")
        for (i in 0 until leaveArr.length()) {
            val o = leaveArr.getJSONObject(i)
            leaveTypes.add(
                LeaveTypeEntity(
                    id = o.getLong("id"),
                    companyId = o.getLong("companyId"),
                    name = o.getString("name"),
                    isPaid = o.getBoolean("isPaid"),
                    deductionPerDay = o.getString("deductionPerDay").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    sortOrder = o.optInt("sortOrder", i)
                )
            )
        }

        val periods = mutableListOf<PayPeriodEntity>()
        val periodsArr = root.getJSONArray("periods")
        for (i in 0 until periodsArr.length()) {
            val o = periodsArr.getJSONObject(i)
            periods.add(
                PayPeriodEntity(
                    id = o.getLong("id"),
                    companyId = o.getLong("companyId"),
                    startDate = LocalDate.parse(o.getString("startDate")),
                    endDate = LocalDate.parse(o.getString("endDate")),
                    status = PeriodStatus.valueOf(o.getString("status")),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    closedAt = o.optLongOrNull("closedAt"),
                    snapshotJson = o.optStringOrNull("snapshotJson"),
                    note = o.optStringOrNull("note")
                )
            )
        }

        val days = mutableListOf<AttendanceDayEntity>()
        val daysArr = root.getJSONArray("attendanceDays")
        for (i in 0 until daysArr.length()) {
            val o = daysArr.getJSONObject(i)
            days.add(
                AttendanceDayEntity(
                    id = o.getLong("id"),
                    companyId = o.getLong("companyId"),
                    date = LocalDate.parse(o.getString("date")),
                    status = AttendanceStatus.valueOf(o.getString("status")),
                    checkInMinutes = o.optIntOrNull("checkInMinutes"),
                    checkOutMinutes = o.optIntOrNull("checkOutMinutes"),
                    leaveTypeId = o.optLongOrNull("leaveTypeId"),
                    permissionHours = o.getString("permissionHours").toBigDecimal().setScale(2, RoundingMode.HALF_UP),
                    note = o.optStringOrNull("note"),
                    voiceNotePath = o.optStringOrNull("voiceNotePath"),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        return BackupPreview(
            companiesCount = companies.size,
            daysCount = days.size,
            periodsCount = periods.size,
            bundle = BackupBundle(
                companies = companies,
                settings = settings,
                leaveTypes = leaveTypes,
                periods = periods,
                attendanceDays = days
            )
        )
    }
}
