package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.AttendanceDayEntity
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import com.example.domain.AttendanceStatus
import com.example.domain.EndMonthMode
import com.example.domain.PeriodStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    @ServerTimestamp val lastSyncedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCompany(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val employeeCode: String? = null,
    val department: String? = null,
    val jobTitle: String? = null,
    val currency: String = "ج.م",
    val employmentStartDate: String? = null,
    val activeCompany: Boolean = false,
    val localCreatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCompanySettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyLocalId: Long = 0L,
    val periodStartDay: Long = 19L,
    val periodEndDay: Long = 20L,
    val endMonthMode: String = EndMonthMode.NEXT_MONTH.name,
    val basicSalary: String = "6000.00",
    val foodAllowance: String = "250.00",
    val transportAllowance: String = "0.00",
    val incentive: String = "1750.00",
    val absenceDeductionPerDay: String = "200.00",
    val permissionDeductionPerHour: String = "25.00",
    val standardHoursPerDay: Long = 8L,
    val overtimeHourlyRate: String = "25.00",
    val overtimeMultiplier: String = "1.00",
    val restDayOfWeek: Long = 5L,
    val autoFillRestDays: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudLeaveType(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val companyLocalId: Long = 0L,
    val name: String = "",
    val paidLeave: Boolean = false,
    val deductionPerDay: String = "200.00",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPayPeriod(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val companyLocalId: Long = 0L,
    val startDate: String = "",
    val endDate: String = "",
    val status: String = PeriodStatus.OPEN.name,
    val localCreatedAt: Long = 0L,
    val closedAtMillis: Long? = null,
    val snapshotJson: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAttendanceDay(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val companyLocalId: Long = 0L,
    val date: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val checkInMinutes: Long? = null,
    val checkOutMinutes: Long? = null,
    val leaveTypeLocalId: Long? = null,
    val permissionHours: String = "0.00",
    val note: String? = null,
    val localUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface CloudSyncUiState {
    data object Idle : CloudSyncUiState
    data object Syncing : CloudSyncUiState
    data class Synced(val companiesCount: Int, val lastSyncedMillis: Long?) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

internal object FirestoreMappers {
    fun companyDocId(companyId: Long): String = "c_$companyId"
    fun leaveTypeDocId(leaveTypeId: Long): String = "lt_$leaveTypeId"
    fun periodDocId(periodId: Long): String = "p_$periodId"
    fun dayDocId(date: LocalDate): String = "d_$date"

    private fun moneyStr(value: BigDecimal): String =
        value.setScale(2, RoundingMode.HALF_UP).toPlainString().take(30)

    private fun parseDecimal(raw: String, fallback: String = "0.00"): BigDecimal =
        runCatching { BigDecimal(raw).setScale(2, RoundingMode.HALF_UP) }
            .getOrElse { BigDecimal(fallback).setScale(2, RoundingMode.HALF_UP) }

    fun companyToCreateMap(uid: String, c: CompanyEntity): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "localId" to c.id.coerceAtLeast(1L),
            "name" to c.name.trim().ifEmpty { "شركة" }.take(120),
            "employeeCode" to c.employeeCode?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
            "department" to c.department?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
            "jobTitle" to c.jobTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
            "currency" to c.currency.trim().ifEmpty { "ج.م" }.take(20),
            "employmentStartDate" to c.employmentStartDate?.toString()?.take(20),
            "activeCompany" to c.isActive,
            "localCreatedAt" to c.createdAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun companyToUpdateMap(c: CompanyEntity): Map<String, Any> = mapOf(
        "localId" to c.id.coerceAtLeast(1L),
        "name" to c.name.trim().ifEmpty { "شركة" }.take(120),
        "employeeCode" to (c.employeeCode?.trim()?.takeIf { it.isNotEmpty() }?.take(60) ?: FieldValue.delete()),
        "department" to (c.department?.trim()?.takeIf { it.isNotEmpty() }?.take(100) ?: FieldValue.delete()),
        "jobTitle" to (c.jobTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(100) ?: FieldValue.delete()),
        "currency" to c.currency.trim().ifEmpty { "ج.م" }.take(20),
        "employmentStartDate" to (c.employmentStartDate?.toString()?.take(20) ?: FieldValue.delete()),
        "activeCompany" to c.isActive,
        "localCreatedAt" to c.createdAt.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun companyFromCloud(doc: CloudCompany): CompanyEntity? {
        val localId = doc.localId.takeIf { it > 0L }
            ?: doc.id.removePrefix("c_").toLongOrNull()
            ?: return null
        val parsedStart = doc.employmentStartDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return CompanyEntity(
            id = localId,
            name = doc.name.ifBlank { "شركة" },
            employeeCode = doc.employeeCode,
            department = doc.department,
            jobTitle = doc.jobTitle,
            currency = doc.currency.ifBlank { "ج.م" },
            employmentStartDate = parsedStart,
            isActive = doc.activeCompany,
            createdAt = doc.localCreatedAt.coerceAtLeast(0L)
        )
    }

    fun settingsToCreateMap(uid: String, s: CompanySettingsEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "companyLocalId" to s.companyId.coerceAtLeast(1L),
        "periodStartDay" to s.periodStartDay.coerceIn(1, 31).toLong(),
        "periodEndDay" to s.periodEndDay.coerceIn(1, 31).toLong(),
        "endMonthMode" to s.endMonthMode.name,
        "basicSalary" to moneyStr(s.basicSalary),
        "foodAllowance" to moneyStr(s.foodAllowance),
        "transportAllowance" to moneyStr(s.transportAllowance),
        "incentive" to moneyStr(s.incentive),
        "absenceDeductionPerDay" to moneyStr(s.absenceDeductionPerDay),
        "permissionDeductionPerHour" to moneyStr(s.permissionDeductionPerHour),
        "standardHoursPerDay" to s.standardHoursPerDay.coerceIn(1, 24).toLong(),
        "overtimeHourlyRate" to moneyStr(s.overtimeHourlyRate),
        "overtimeMultiplier" to moneyStr(s.overtimeMultiplier),
        "restDayOfWeek" to s.restDayOfWeek.coerceIn(1, 7).toLong(),
        "autoFillRestDays" to s.autoFillRestDays,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun settingsToUpdateMap(s: CompanySettingsEntity): Map<String, Any> = mapOf(
        "companyLocalId" to s.companyId.coerceAtLeast(1L),
        "periodStartDay" to s.periodStartDay.coerceIn(1, 31).toLong(),
        "periodEndDay" to s.periodEndDay.coerceIn(1, 31).toLong(),
        "endMonthMode" to s.endMonthMode.name,
        "basicSalary" to moneyStr(s.basicSalary),
        "foodAllowance" to moneyStr(s.foodAllowance),
        "transportAllowance" to moneyStr(s.transportAllowance),
        "incentive" to moneyStr(s.incentive),
        "absenceDeductionPerDay" to moneyStr(s.absenceDeductionPerDay),
        "permissionDeductionPerHour" to moneyStr(s.permissionDeductionPerHour),
        "standardHoursPerDay" to s.standardHoursPerDay.coerceIn(1, 24).toLong(),
        "overtimeHourlyRate" to moneyStr(s.overtimeHourlyRate),
        "overtimeMultiplier" to moneyStr(s.overtimeMultiplier),
        "restDayOfWeek" to s.restDayOfWeek.coerceIn(1, 7).toLong(),
        "autoFillRestDays" to s.autoFillRestDays,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun settingsFromCloud(doc: CloudCompanySettings, fallbackCompanyId: Long): CompanySettingsEntity {
        val cid = doc.companyLocalId.takeIf { it > 0L } ?: fallbackCompanyId
        val mode = enumValues<EndMonthMode>().firstOrNull { it.name == doc.endMonthMode } ?: EndMonthMode.NEXT_MONTH
        return CompanySettingsEntity(
            companyId = cid,
            periodStartDay = doc.periodStartDay.toInt().coerceIn(1, 31),
            periodEndDay = doc.periodEndDay.toInt().coerceIn(1, 31),
            endMonthMode = mode,
            basicSalary = parseDecimal(doc.basicSalary, "6000.00"),
            foodAllowance = parseDecimal(doc.foodAllowance, "250.00"),
            transportAllowance = parseDecimal(doc.transportAllowance, "0.00"),
            incentive = parseDecimal(doc.incentive, "1750.00"),
            absenceDeductionPerDay = parseDecimal(doc.absenceDeductionPerDay, "200.00"),
            permissionDeductionPerHour = parseDecimal(doc.permissionDeductionPerHour, "25.00"),
            standardHoursPerDay = doc.standardHoursPerDay.toInt().coerceIn(1, 24),
            overtimeHourlyRate = parseDecimal(doc.overtimeHourlyRate, "25.00"),
            overtimeMultiplier = parseDecimal(doc.overtimeMultiplier, "1.00"),
            restDayOfWeek = doc.restDayOfWeek.toInt().coerceIn(1, 7),
            autoFillRestDays = doc.autoFillRestDays
        )
    }

    fun leaveTypeToCreateMap(uid: String, lt: LeaveTypeEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "localId" to lt.id.coerceAtLeast(1L),
        "companyLocalId" to lt.companyId.coerceAtLeast(1L),
        "name" to lt.name.trim().ifEmpty { "إجازة" }.take(80),
        "paidLeave" to lt.isPaid,
        "deductionPerDay" to moneyStr(lt.deductionPerDay),
        "sortOrder" to lt.sortOrder.coerceIn(0, 1000).toLong(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun leaveTypeToUpdateMap(lt: LeaveTypeEntity): Map<String, Any> = mapOf(
        "localId" to lt.id.coerceAtLeast(1L),
        "companyLocalId" to lt.companyId.coerceAtLeast(1L),
        "name" to lt.name.trim().ifEmpty { "إجازة" }.take(80),
        "paidLeave" to lt.isPaid,
        "deductionPerDay" to moneyStr(lt.deductionPerDay),
        "sortOrder" to lt.sortOrder.coerceIn(0, 1000).toLong(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun leaveTypeFromCloud(doc: CloudLeaveType, fallbackCompanyId: Long): LeaveTypeEntity? {
        val localId = doc.localId.takeIf { it > 0L }
            ?: doc.id.removePrefix("lt_").toLongOrNull()
            ?: return null
        return LeaveTypeEntity(
            id = localId,
            companyId = doc.companyLocalId.takeIf { it > 0L } ?: fallbackCompanyId,
            name = doc.name.ifBlank { "إجازة" },
            isPaid = doc.paidLeave,
            deductionPerDay = parseDecimal(doc.deductionPerDay, "0.00"),
            sortOrder = doc.sortOrder.toInt().coerceIn(0, 1000)
        )
    }

    fun periodToCreateMap(uid: String, p: PayPeriodEntity): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "localId" to p.id.coerceAtLeast(1L),
            "companyLocalId" to p.companyId.coerceAtLeast(1L),
            "startDate" to p.startDate.toString().take(20),
            "endDate" to p.endDate.toString().take(20),
            "status" to p.status.name,
            "localCreatedAt" to p.createdAt.coerceAtLeast(0L),
            "closedAtMillis" to p.closedAt?.coerceAtLeast(0L),
            "snapshotJson" to p.snapshotJson?.takeIf { it.isNotEmpty() }?.take(50000),
            "note" to p.note?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun periodToUpdateMap(p: PayPeriodEntity): Map<String, Any> = mapOf(
        "localId" to p.id.coerceAtLeast(1L),
        "companyLocalId" to p.companyId.coerceAtLeast(1L),
        "startDate" to p.startDate.toString().take(20),
        "endDate" to p.endDate.toString().take(20),
        "status" to p.status.name,
        "localCreatedAt" to p.createdAt.coerceAtLeast(0L),
        "closedAtMillis" to (p.closedAt?.coerceAtLeast(0L) ?: FieldValue.delete()),
        "snapshotJson" to (p.snapshotJson?.takeIf { it.isNotEmpty() }?.take(50000) ?: FieldValue.delete()),
        "note" to (p.note?.trim()?.takeIf { it.isNotEmpty() }?.take(500) ?: FieldValue.delete()),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun periodFromCloud(doc: CloudPayPeriod, fallbackCompanyId: Long): PayPeriodEntity? {
        val localId = doc.localId.takeIf { it > 0L }
            ?: doc.id.removePrefix("p_").toLongOrNull()
            ?: return null
        val start = runCatching { LocalDate.parse(doc.startDate) }.getOrNull() ?: return null
        val end = runCatching { LocalDate.parse(doc.endDate) }.getOrNull() ?: return null
        val status = enumValues<PeriodStatus>().firstOrNull { it.name == doc.status } ?: PeriodStatus.OPEN
        return PayPeriodEntity(
            id = localId,
            companyId = doc.companyLocalId.takeIf { it > 0L } ?: fallbackCompanyId,
            startDate = start,
            endDate = end,
            status = status,
            createdAt = doc.localCreatedAt.coerceAtLeast(0L),
            closedAt = doc.closedAtMillis,
            snapshotJson = doc.snapshotJson,
            note = doc.note
        )
    }

    fun dayToCreateMap(uid: String, d: AttendanceDayEntity): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "localId" to d.id.coerceAtLeast(1L),
            "companyLocalId" to d.companyId.coerceAtLeast(1L),
            "date" to d.date.toString().take(20),
            "status" to d.status.name,
            "checkInMinutes" to d.checkInMinutes?.coerceIn(0, 1440)?.toLong(),
            "checkOutMinutes" to d.checkOutMinutes?.coerceIn(0, 1440)?.toLong(),
            "leaveTypeLocalId" to d.leaveTypeId?.takeIf { it >= 1L },
            "permissionHours" to moneyStr(d.permissionHours),
            "note" to d.note?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
            "localUpdatedAt" to d.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun dayToUpdateMap(d: AttendanceDayEntity): Map<String, Any> = mapOf(
        "localId" to d.id.coerceAtLeast(1L),
        "companyLocalId" to d.companyId.coerceAtLeast(1L),
        "date" to d.date.toString().take(20),
        "status" to d.status.name,
        "checkInMinutes" to (d.checkInMinutes?.coerceIn(0, 1440)?.toLong() ?: FieldValue.delete()),
        "checkOutMinutes" to (d.checkOutMinutes?.coerceIn(0, 1440)?.toLong() ?: FieldValue.delete()),
        "leaveTypeLocalId" to (d.leaveTypeId?.takeIf { it >= 1L } ?: FieldValue.delete()),
        "permissionHours" to moneyStr(d.permissionHours),
        "note" to (d.note?.trim()?.takeIf { it.isNotEmpty() }?.take(1000) ?: FieldValue.delete()),
        "localUpdatedAt" to d.updatedAt.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun dayFromCloud(doc: CloudAttendanceDay, fallbackCompanyId: Long): AttendanceDayEntity? {
        val dateStr = doc.date.ifBlank { doc.id.removePrefix("d_") }
        val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null
        val status = enumValues<AttendanceStatus>().firstOrNull { it.name == doc.status }
            ?: AttendanceStatus.PRESENT
        return AttendanceDayEntity(
            id = doc.localId.coerceAtLeast(0L),
            companyId = doc.companyLocalId.takeIf { it > 0L } ?: fallbackCompanyId,
            date = parsedDate,
            status = status,
            checkInMinutes = doc.checkInMinutes?.toInt()?.coerceIn(0, 1440),
            checkOutMinutes = doc.checkOutMinutes?.toInt()?.coerceIn(0, 1440),
            leaveTypeId = doc.leaveTypeLocalId?.takeIf { it >= 1L },
            permissionHours = parseDecimal(doc.permissionHours, "0.00"),
            note = doc.note,
            voiceNotePath = null,
            updatedAt = doc.localUpdatedAt.coerceAtLeast(0L)
        )
    }
}
