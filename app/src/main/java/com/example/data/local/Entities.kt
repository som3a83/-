package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.AttendanceStatus
import com.example.domain.EndMonthMode
import com.example.domain.PeriodStatus
import java.math.BigDecimal
import java.time.LocalDate

@Entity(tableName = "company")
data class CompanyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val employeeCode: String? = null,
    val department: String? = null,
    val jobTitle: String? = null,
    val currency: String = "ج.م",
    val employmentStartDate: LocalDate? = null,
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "companySettings",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CompanySettingsEntity(
    @PrimaryKey val companyId: Long,
    val periodStartDay: Int = 19,
    val periodEndDay: Int = 20,
    val endMonthMode: EndMonthMode = EndMonthMode.NEXT_MONTH,
    val basicSalary: BigDecimal = BigDecimal("6000.00"),
    val foodAllowance: BigDecimal = BigDecimal("250.00"),
    val transportAllowance: BigDecimal = BigDecimal("0.00"),
    val incentive: BigDecimal = BigDecimal("1750.00"),
    val absenceDeductionPerDay: BigDecimal = BigDecimal("200.00"),
    val permissionDeductionPerHour: BigDecimal = BigDecimal("25.00"),
    val standardHoursPerDay: Int = 8,
    val overtimeHourlyRate: BigDecimal = BigDecimal("25.00"),
    val overtimeMultiplier: BigDecimal = BigDecimal("1.00"),
    val restDayOfWeek: Int = 5,
    val autoFillRestDays: Boolean = true
)

@Entity(
    tableName = "leaveType",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["companyId", "name"], unique = true)
    ]
)
data class LeaveTypeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val companyId: Long,
    val name: String,
    val isPaid: Boolean,
    val deductionPerDay: BigDecimal,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "payPeriod",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["companyId"])
    ]
)
data class PayPeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val companyId: Long,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val status: PeriodStatus = PeriodStatus.OPEN,
    val createdAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val snapshotJson: String? = null,
    val note: String? = null
)

@Entity(
    tableName = "attendanceDay",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["companyId", "date"], unique = true),
        Index(value = ["leaveTypeId"])
    ]
)
data class AttendanceDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val companyId: Long,
    val date: LocalDate,
    val status: AttendanceStatus,
    val checkInMinutes: Int? = null,
    val checkOutMinutes: Int? = null,
    val leaveTypeId: Long? = null,
    val permissionHours: BigDecimal = BigDecimal("0.00"),
    val note: String? = null,
    val voiceNotePath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
