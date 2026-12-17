package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface CompanyDao {
    @Query("SELECT * FROM company ORDER BY createdAt ASC, id ASC")
    fun observeAll(): Flow<List<CompanyEntity>>

    @Query("SELECT * FROM company ORDER BY createdAt ASC, id ASC")
    suspend fun getAllOnce(): List<CompanyEntity>

    @Query("SELECT * FROM company WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<CompanyEntity?>

    @Query("SELECT * FROM company WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveOnce(): CompanyEntity?

    @Query("SELECT * FROM company WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<CompanyEntity?>

    @Query("SELECT * FROM company WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: Long): CompanyEntity?

    @Query("SELECT COUNT(*) FROM company")
    suspend fun countCompanies(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(company: CompanyEntity): Long

    @Update
    suspend fun update(company: CompanyEntity)

    @Query("UPDATE company SET isActive = 0")
    suspend fun deactivateAll()

    @Query("UPDATE company SET isActive = 1 WHERE id = :companyId")
    suspend fun activate(companyId: Long)

    @Query("DELETE FROM company WHERE id = :companyId")
    suspend fun deleteById(companyId: Long)

    @Query("DELETE FROM company")
    suspend fun deleteAll()
}

@Dao
interface CompanySettingsDao {
    @Query("SELECT * FROM companySettings WHERE companyId = :companyId LIMIT 1")
    fun observeForCompany(companyId: Long): Flow<CompanySettingsEntity?>

    @Query("SELECT * FROM companySettings WHERE companyId = :companyId LIMIT 1")
    suspend fun getForCompanyOnce(companyId: Long): CompanySettingsEntity?

    @Query("SELECT * FROM companySettings")
    suspend fun getAllOnce(): List<CompanySettingsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: CompanySettingsEntity)

    @Query("DELETE FROM companySettings")
    suspend fun deleteAll()
}

@Dao
interface LeaveTypeDao {
    @Query("SELECT * FROM leaveType WHERE companyId = :companyId ORDER BY sortOrder ASC, id ASC")
    fun observeForCompany(companyId: Long): Flow<List<LeaveTypeEntity>>

    @Query("SELECT * FROM leaveType WHERE companyId = :companyId ORDER BY sortOrder ASC, id ASC")
    suspend fun getForCompanyOnce(companyId: Long): List<LeaveTypeEntity>

    @Query("SELECT * FROM leaveType ORDER BY companyId ASC, sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<LeaveTypeEntity>

    @Query("SELECT COUNT(*) FROM leaveType WHERE companyId = :companyId AND name = :name AND id != :excludeId")
    suspend fun countByName(companyId: Long, name: String, excludeId: Long = 0L): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM leaveType WHERE companyId = :companyId")
    suspend fun maxSortOrder(companyId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(leaveType: LeaveTypeEntity): Long

    @Update
    suspend fun update(leaveType: LeaveTypeEntity)

    @Query("DELETE FROM leaveType WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM leaveType")
    suspend fun deleteAll()
}

@Dao
interface PayPeriodDao {
    @Query("SELECT * FROM payPeriod ORDER BY startDate DESC, id DESC")
    fun observeAllFlow(): Flow<List<PayPeriodEntity>>

    @Query("SELECT * FROM payPeriod WHERE companyId = :companyId ORDER BY startDate DESC, id DESC")
    fun observeForCompany(companyId: Long): Flow<List<PayPeriodEntity>>

    @Query("SELECT * FROM payPeriod WHERE companyId = :companyId ORDER BY startDate DESC, id DESC")
    suspend fun getForCompanyOnce(companyId: Long): List<PayPeriodEntity>

    @Query("SELECT * FROM payPeriod ORDER BY companyId ASC, startDate DESC, id DESC")
    suspend fun getAllOnce(): List<PayPeriodEntity>

    @Query("SELECT * FROM payPeriod WHERE id = :periodId LIMIT 1")
    fun observeById(periodId: Long): Flow<PayPeriodEntity?>

    @Query("SELECT * FROM payPeriod WHERE id = :periodId LIMIT 1")
    suspend fun getByIdOnce(periodId: Long): PayPeriodEntity?

    @Query("SELECT * FROM payPeriod WHERE companyId = :companyId AND status = 'OPEN' ORDER BY startDate DESC LIMIT 1")
    fun observeOpenForCompany(companyId: Long): Flow<PayPeriodEntity?>

    @Query("SELECT * FROM payPeriod WHERE companyId = :companyId AND status = 'OPEN' ORDER BY startDate DESC LIMIT 1")
    suspend fun getOpenForCompanyOnce(companyId: Long): PayPeriodEntity?

    @Query("SELECT COUNT(*) FROM payPeriod WHERE companyId = :companyId AND status = 'CLOSED' AND :date >= startDate AND :date <= endDate")
    suspend fun countClosedCoveringDate(companyId: Long, date: LocalDate): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(period: PayPeriodEntity): Long

    @Update
    suspend fun update(period: PayPeriodEntity)

    @Query("DELETE FROM payPeriod")
    suspend fun deleteAll()
}

@Dao
interface AttendanceDayDao {
    @Query("SELECT * FROM attendanceDay WHERE companyId = :companyId ORDER BY date ASC")
    fun observeForCompany(companyId: Long): Flow<List<AttendanceDayEntity>>

    @Query("SELECT * FROM attendanceDay WHERE companyId = :companyId AND date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun observeInRange(companyId: Long, startDate: LocalDate, endDate: LocalDate): Flow<List<AttendanceDayEntity>>

    @Query("SELECT * FROM attendanceDay WHERE companyId = :companyId AND date >= :startDate AND date <= :endDate ORDER BY date ASC")
    suspend fun getInRangeOnce(companyId: Long, startDate: LocalDate, endDate: LocalDate): List<AttendanceDayEntity>

    @Query("SELECT * FROM attendanceDay WHERE companyId = :companyId AND date = :date LIMIT 1")
    suspend fun getByCompanyAndDate(companyId: Long, date: LocalDate): AttendanceDayEntity?

    @Query("SELECT * FROM attendanceDay ORDER BY companyId ASC, date ASC")
    suspend fun getAllOnce(): List<AttendanceDayEntity>

    @Query("SELECT COUNT(*) FROM attendanceDay WHERE leaveTypeId = :leaveTypeId")
    suspend fun countByLeaveTypeId(leaveTypeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(day: AttendanceDayEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(days: List<AttendanceDayEntity>)

    @Query("DELETE FROM attendanceDay WHERE companyId = :companyId AND date = :date")
    suspend fun deleteByCompanyAndDate(companyId: Long, date: LocalDate)

    @Query("DELETE FROM attendanceDay WHERE companyId = :companyId AND date < :minDate")
    suspend fun deleteBeforeDate(companyId: Long, minDate: LocalDate)

    @Query("DELETE FROM attendanceDay")
    suspend fun deleteAll()
}
