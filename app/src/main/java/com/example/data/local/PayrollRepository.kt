package com.example.data.local

import androidx.room.withTransaction
import com.example.domain.AttendanceStatus
import com.example.domain.PayrollCalculator
import com.example.domain.PeriodStatement
import com.example.domain.PeriodStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

data class CompanyOverview(
    val company: CompanyEntity,
    val openPeriod: PayPeriodEntity?
)

data class BackupBundle(
    val companies: List<CompanyEntity>,
    val settings: List<CompanySettingsEntity>,
    val leaveTypes: List<LeaveTypeEntity>,
    val periods: List<PayPeriodEntity>,
    val attendanceDays: List<AttendanceDayEntity>
)

sealed class ActionResult<out T> {
    data class Success<T>(val data: T) : ActionResult<T>()
    data class Error(val message: String) : ActionResult<Nothing>()
}

class PayrollRepository(private val db: MoratabiDatabase) {

    private val companyDao = db.companyDao()
    private val settingsDao = db.companySettingsDao()
    private val leaveTypeDao = db.leaveTypeDao()
    private val periodDao = db.payPeriodDao()
    private val dayDao = db.attendanceDayDao()

    fun observeCompanies(): Flow<List<CompanyEntity>> = companyDao.observeAll()

    fun observeActiveCompany(): Flow<CompanyEntity?> = companyDao.observeActive()

    fun observeCompanyById(id: Long): Flow<CompanyEntity?> = companyDao.observeById(id)

    fun observeSettings(companyId: Long): Flow<CompanySettingsEntity?> =
        settingsDao.observeForCompany(companyId)

    fun observeLeaveTypes(companyId: Long): Flow<List<LeaveTypeEntity>> =
        leaveTypeDao.observeForCompany(companyId)

    fun observePeriods(companyId: Long): Flow<List<PayPeriodEntity>> =
        periodDao.observeForCompany(companyId)

    fun observeOpenPeriod(companyId: Long): Flow<PayPeriodEntity?> =
        periodDao.observeOpenForCompany(companyId)

    fun observePeriod(periodId: Long): Flow<PayPeriodEntity?> =
        periodDao.observeById(periodId)

    fun observeAttendanceForCompany(companyId: Long): Flow<List<AttendanceDayEntity>> =
        dayDao.observeForCompany(companyId)

    fun observeAttendanceInRange(
        companyId: Long,
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<AttendanceDayEntity>> =
        dayDao.observeInRange(companyId, startDate, endDate)

    fun observeCompaniesWithOpenPeriod(): Flow<List<CompanyOverview>> =
        combine(
            companyDao.observeAll(),
            periodDao.observeAllFlow()
        ) { companies, allPeriods ->
            companies.map { company ->
                val open = allPeriods.firstOrNull {
                    it.companyId == company.id && it.status == PeriodStatus.OPEN
                }
                CompanyOverview(company = company, openPeriod = open)
            }
        }

    suspend fun getCompanyCountOnce(): Int = companyDao.countCompanies()

    suspend fun getActiveCompanyOnce(): CompanyEntity? = companyDao.getActiveOnce()

    suspend fun getCompanyOnce(companyId: Long): CompanyEntity? = companyDao.getByIdOnce(companyId)

    suspend fun getAllCompaniesOnce(): List<CompanyEntity> = companyDao.getAllOnce()

    suspend fun getSettingsOnce(companyId: Long): CompanySettingsEntity? =
        settingsDao.getForCompanyOnce(companyId)

    suspend fun getLeaveTypesOnce(companyId: Long): List<LeaveTypeEntity> =
        leaveTypeDao.getForCompanyOnce(companyId)

    suspend fun getPeriodOnce(periodId: Long): PayPeriodEntity? =
        periodDao.getByIdOnce(periodId)

    suspend fun getPeriodsOnce(companyId: Long): List<PayPeriodEntity> =
        periodDao.getForCompanyOnce(companyId)

    suspend fun getAttendanceDayOnce(companyId: Long, date: LocalDate): AttendanceDayEntity? =
        dayDao.getByCompanyAndDate(companyId, date)

    suspend fun getAttendanceInRangeOnce(
        companyId: Long,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<AttendanceDayEntity> = dayDao.getInRangeOnce(companyId, startDate, endDate)

    suspend fun createCompany(
        name: String,
        employeeCode: String?,
        department: String?,
        jobTitle: String?,
        currency: String,
        employmentStartDate: LocalDate?
    ): Long = db.withTransaction {
        companyDao.deactivateAll()
        val companyId = companyDao.insert(
            CompanyEntity(
                name = name.trim(),
                employeeCode = employeeCode?.trim()?.takeIf { it.isNotEmpty() },
                department = department?.trim()?.takeIf { it.isNotEmpty() },
                jobTitle = jobTitle?.trim()?.takeIf { it.isNotEmpty() },
                currency = currency.trim().ifEmpty { "ج.م" },
                employmentStartDate = employmentStartDate,
                isActive = true,
                createdAt = System.currentTimeMillis()
            )
        )
        settingsDao.upsert(CompanySettingsEntity(companyId = companyId))
        leaveTypeDao.insert(
            LeaveTypeEntity(
                companyId = companyId,
                name = "اعتيادي بإذن",
                isPaid = false,
                deductionPerDay = BigDecimal("200.00"),
                sortOrder = 0
            )
        )
        companyId
    }

    suspend fun updateCompany(
        company: CompanyEntity,
        name: String,
        employeeCode: String?,
        department: String?,
        jobTitle: String?,
        currency: String,
        employmentStartDate: LocalDate?
    ) = db.withTransaction {
        val updated = company.copy(
            name = name.trim(),
            employeeCode = employeeCode?.trim()?.takeIf { it.isNotEmpty() },
            department = department?.trim()?.takeIf { it.isNotEmpty() },
            jobTitle = jobTitle?.trim()?.takeIf { it.isNotEmpty() },
            currency = currency.trim().ifEmpty { "ج.م" },
            employmentStartDate = employmentStartDate
        )
        companyDao.update(updated)
        if (employmentStartDate != null) {
            dayDao.deleteBeforeDate(company.id, employmentStartDate)
        }
    }

    suspend fun setActiveCompany(companyId: Long) = db.withTransaction {
        companyDao.deactivateAll()
        companyDao.activate(companyId)
    }

    suspend fun deleteCompany(companyId: Long) = db.withTransaction {
        val target = companyDao.getByIdOnce(companyId) ?: return@withTransaction
        companyDao.deleteById(companyId)
        if (target.isActive) {
            val remaining = companyDao.getAllOnce()
            if (remaining.isNotEmpty()) {
                companyDao.activate(remaining.first().id)
            }
        }
    }

    suspend fun updateSettings(settings: CompanySettingsEntity) = db.withTransaction {
        settingsDao.upsert(settings)
        if (settings.autoFillRestDays) {
            val openPeriod = periodDao.getOpenForCompanyOnce(settings.companyId)
            val company = companyDao.getByIdOnce(settings.companyId)
            if (openPeriod != null && company != null) {
                autoFillRestDaysForPeriod(company, settings, openPeriod)
            }
        }
    }

    suspend fun addLeaveType(
        companyId: Long,
        name: String,
        isPaid: Boolean,
        deductionPerDay: BigDecimal
    ): ActionResult<Long> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return ActionResult.Error("اكتب اسم نوع الإجازة")
        }
        val dup = leaveTypeDao.countByName(companyId, cleanName)
        if (dup > 0) {
            return ActionResult.Error("الاسم ده موجود بالفعل")
        }
        val nextSort = leaveTypeDao.maxSortOrder(companyId) + 1
        val finalDeduction = if (isPaid) {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        } else {
            deductionPerDay.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        }
        val id = leaveTypeDao.insert(
            LeaveTypeEntity(
                companyId = companyId,
                name = cleanName,
                isPaid = isPaid,
                deductionPerDay = finalDeduction,
                sortOrder = nextSort
            )
        )
        return ActionResult.Success(id)
    }

    suspend fun updateLeaveType(
        existing: LeaveTypeEntity,
        name: String,
        isPaid: Boolean,
        deductionPerDay: BigDecimal
    ): ActionResult<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return ActionResult.Error("اكتب اسم نوع الإجازة")
        }
        val dup = leaveTypeDao.countByName(existing.companyId, cleanName, existing.id)
        if (dup > 0) {
            return ActionResult.Error("الاسم ده موجود بالفعل")
        }
        val finalDeduction = if (isPaid) {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        } else {
            deductionPerDay.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        }
        leaveTypeDao.update(
            existing.copy(
                name = cleanName,
                isPaid = isPaid,
                deductionPerDay = finalDeduction
            )
        )
        return ActionResult.Success(Unit)
    }

    suspend fun deleteLeaveType(leaveTypeId: Long): ActionResult<Unit> {
        val usageCount = dayDao.countByLeaveTypeId(leaveTypeId)
        if (usageCount > 0) {
            return ActionResult.Error("النوع ده مستخدم في أيام. غيّر الأيام الأول.")
        }
        leaveTypeDao.deleteById(leaveTypeId)
        return ActionResult.Success(Unit)
    }

    suspend fun startPeriodForToday(
        companyId: Long,
        today: LocalDate = LocalDate.now()
    ): ActionResult<Long> = db.withTransaction {
        val existingOpen = periodDao.getOpenForCompanyOnce(companyId)
        if (existingOpen != null) {
            return@withTransaction ActionResult.Success(existingOpen.id)
        }
        val company = companyDao.getByIdOnce(companyId)
            ?: return@withTransaction ActionResult.Error("الشركة غير موجودة")
        val settings = settingsDao.getForCompanyOnce(companyId)
            ?: CompanySettingsEntity(companyId = companyId)
        val (startDate, endDate) = PayrollCalculator.generatePeriodForDate(today, settings)
        val period = PayPeriodEntity(
            companyId = companyId,
            startDate = startDate,
            endDate = endDate,
            status = PeriodStatus.OPEN,
            createdAt = System.currentTimeMillis()
        )
        val periodId = periodDao.insert(period)
        val insertedPeriod = period.copy(id = periodId)
        if (settings.autoFillRestDays) {
            autoFillRestDaysForPeriod(company, settings, insertedPeriod)
        }
        ActionResult.Success(periodId)
    }

    suspend fun createNextPeriod(
        companyId: Long,
        today: LocalDate = LocalDate.now(),
        closeOpenFirst: Boolean = false
    ): ActionResult<Long> = db.withTransaction {
        val company = companyDao.getByIdOnce(companyId)
            ?: return@withTransaction ActionResult.Error("الشركة غير موجودة")
        val settings = settingsDao.getForCompanyOnce(companyId)
            ?: CompanySettingsEntity(companyId = companyId)

        val currentOpen = periodDao.getOpenForCompanyOnce(companyId)
        if (currentOpen != null) {
            if (!closeOpenFirst) {
                return@withTransaction ActionResult.Error("OPEN_EXISTS")
            }
            closePeriodInternal(company, settings, currentOpen)
        }

        val allPeriods = periodDao.getForCompanyOnce(companyId)
        val latest = allPeriods.maxByOrNull { it.startDate }
        val (startDate, endDate) = PayrollCalculator.generateNextPeriod(latest, today, settings)
        val newPeriod = PayPeriodEntity(
            companyId = companyId,
            startDate = startDate,
            endDate = endDate,
            status = PeriodStatus.OPEN,
            createdAt = System.currentTimeMillis()
        )
        val periodId = periodDao.insert(newPeriod)
        val insertedPeriod = newPeriod.copy(id = periodId)
        if (settings.autoFillRestDays) {
            autoFillRestDaysForPeriod(company, settings, insertedPeriod)
        }
        ActionResult.Success(periodId)
    }

    suspend fun closePeriod(periodId: Long): ActionResult<Unit> = db.withTransaction {
        val period = periodDao.getByIdOnce(periodId)
            ?: return@withTransaction ActionResult.Error("الدورة غير موجودة")
        if (period.status == PeriodStatus.CLOSED) {
            return@withTransaction ActionResult.Success(Unit)
        }
        val company = companyDao.getByIdOnce(period.companyId)
            ?: return@withTransaction ActionResult.Error("الشركة غير موجودة")
        val settings = settingsDao.getForCompanyOnce(period.companyId)
            ?: CompanySettingsEntity(companyId = period.companyId)
        closePeriodInternal(company, settings, period)
        ActionResult.Success(Unit)
    }

    suspend fun reopenPeriod(periodId: Long): ActionResult<Unit> = db.withTransaction {
        val period = periodDao.getByIdOnce(periodId)
            ?: return@withTransaction ActionResult.Error("الدورة غير موجودة")
        if (period.status == PeriodStatus.OPEN) {
            return@withTransaction ActionResult.Success(Unit)
        }
        val existingOpen = periodDao.getOpenForCompanyOnce(period.companyId)
        if (existingOpen != null && existingOpen.id != periodId) {
            return@withTransaction ActionResult.Error("فيه دورة مفتوحة حالياً. اقفلها الأول عشان تفتح الدورة دي.")
        }
        periodDao.update(
            period.copy(
                status = PeriodStatus.OPEN,
                closedAt = null,
                snapshotJson = null
            )
        )
        ActionResult.Success(Unit)
    }

    private suspend fun closePeriodInternal(
        company: CompanyEntity,
        settings: CompanySettingsEntity,
        period: PayPeriodEntity
    ) {
        val days = dayDao.getInRangeOnce(company.id, period.startDate, period.endDate)
        val leaveTypes = leaveTypeDao.getForCompanyOnce(company.id)
        val now = System.currentTimeMillis()
        val statement = PayrollCalculator.computeStatement(company, settings, period, days, leaveTypes)
        val snapshotJson = PayrollCalculator.snapshotToJson(statement.copy(closedAt = now))
        periodDao.update(
            period.copy(
                status = PeriodStatus.CLOSED,
                closedAt = now,
                snapshotJson = snapshotJson
            )
        )
    }

    private suspend fun autoFillRestDaysForPeriod(
        company: CompanyEntity,
        settings: CompanySettingsEntity,
        period: PayPeriodEntity
    ) {
        val start = company.employmentStartDate?.let {
            if (it.isAfter(period.startDate)) it else period.startDate
        } ?: period.startDate
        if (start.isAfter(period.endDate)) return

        val toInsert = mutableListOf<AttendanceDayEntity>()
        var cursor = start
        val now = System.currentTimeMillis()
        while (!cursor.isAfter(period.endDate)) {
            if (cursor.dayOfWeek.value == settings.restDayOfWeek) {
                toInsert.add(
                    AttendanceDayEntity(
                        companyId = company.id,
                        date = cursor,
                        status = AttendanceStatus.REST,
                        permissionHours = BigDecimal("0.00"),
                        updatedAt = now
                    )
                )
            }
            cursor = cursor.plusDays(1)
        }
        if (toInsert.isNotEmpty()) {
            dayDao.insertAllIgnore(toInsert)
        }
    }

    suspend fun saveAttendanceDay(
        companyId: Long,
        date: LocalDate,
        status: AttendanceStatus,
        checkInMinutes: Int?,
        checkOutMinutes: Int?,
        leaveTypeId: Long?,
        permissionHours: BigDecimal,
        note: String?,
        voiceNotePath: String? = null
    ): ActionResult<Unit> = db.withTransaction {
        val company = companyDao.getByIdOnce(companyId)
            ?: return@withTransaction ActionResult.Error("الشركة غير موجودة")
        if (company.employmentStartDate != null && date.isBefore(company.employmentStartDate)) {
            return@withTransaction ActionResult.Error("اليوم ده قبل بداية العمل")
        }
        val closedCount = periodDao.countClosedCoveringDate(companyId, date)
        if (closedCount > 0) {
            return@withTransaction ActionResult.Error("الدورة مقفولة")
        }

        val cleanPermission = permissionHours.max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP)
        val cleanIn = if (status == AttendanceStatus.PRESENT) checkInMinutes else null
        val cleanOut = if (status == AttendanceStatus.PRESENT) checkOutMinutes else null
        val cleanLeaveId = if (status == AttendanceStatus.LEAVE) leaveTypeId else null
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val cleanVoicePath = voiceNotePath?.trim()?.takeIf { it.isNotEmpty() }

        val existing = dayDao.getByCompanyAndDate(companyId, date)
        val entity = AttendanceDayEntity(
            id = existing?.id ?: 0L,
            companyId = companyId,
            date = date,
            status = status,
            checkInMinutes = cleanIn,
            checkOutMinutes = cleanOut,
            leaveTypeId = cleanLeaveId,
            permissionHours = cleanPermission,
            note = cleanNote,
            voiceNotePath = cleanVoicePath,
            updatedAt = System.currentTimeMillis()
        )
        dayDao.upsert(entity)
        ActionResult.Success(Unit)
    }

    suspend fun clearAttendanceDay(
        companyId: Long,
        date: LocalDate
    ): ActionResult<Unit> = db.withTransaction {
        val closedCount = periodDao.countClosedCoveringDate(companyId, date)
        if (closedCount > 0) {
            return@withTransaction ActionResult.Error("الدورة مقفولة")
        }
        dayDao.deleteByCompanyAndDate(companyId, date)
        ActionResult.Success(Unit)
    }

    suspend fun computeStatementOnce(periodId: Long): PeriodStatement? {
        val period = periodDao.getByIdOnce(periodId) ?: return null
        val company = companyDao.getByIdOnce(period.companyId) ?: return null
        val settings = settingsDao.getForCompanyOnce(period.companyId)
            ?: CompanySettingsEntity(companyId = period.companyId)
        val days = dayDao.getInRangeOnce(company.id, period.startDate, period.endDate)
        val leaveTypes = leaveTypeDao.getForCompanyOnce(company.id)
        return PayrollCalculator.computeStatement(company, settings, period, days, leaveTypes)
    }

    suspend fun exportFullBundle(): BackupBundle {
        return BackupBundle(
            companies = companyDao.getAllOnce(),
            settings = settingsDao.getAllOnce(),
            leaveTypes = leaveTypeDao.getAllOnce(),
            periods = periodDao.getAllOnce(),
            attendanceDays = dayDao.getAllOnce()
        )
    }

    suspend fun clearAllLocalData() = db.withTransaction {
        dayDao.deleteAll()
        periodDao.deleteAll()
        leaveTypeDao.deleteAll()
        settingsDao.deleteAll()
        companyDao.deleteAll()
    }

    suspend fun restoreFullBundle(bundle: BackupBundle) = db.withTransaction {
        dayDao.deleteAll()
        periodDao.deleteAll()
        leaveTypeDao.deleteAll()
        settingsDao.deleteAll()
        companyDao.deleteAll()

        if (bundle.companies.isEmpty()) return@withTransaction

        val hasActive = bundle.companies.any { it.isActive }
        var assignedActive = false
        for (c in bundle.companies) {
            val active = if (!hasActive && !assignedActive) {
                assignedActive = true
                true
            } else if (c.isActive && !assignedActive) {
                assignedActive = true
                true
            } else {
                false
            }
            companyDao.insert(c.copy(isActive = active))
        }
        for (s in bundle.settings) {
            settingsDao.upsert(s)
        }
        for (lt in bundle.leaveTypes) {
            leaveTypeDao.insert(lt)
        }
        for (p in bundle.periods) {
            periodDao.insert(p)
        }
        for (d in bundle.attendanceDays) {
            dayDao.upsert(d)
        }
    }
}
