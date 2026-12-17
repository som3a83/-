package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ActionResult
import com.example.data.local.AppPreferences
import com.example.data.local.AttendanceDayEntity
import com.example.data.local.BackupBundle
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanyOverview
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import com.example.data.local.PayrollRepository
import com.example.data.local.SecuritySettings
import com.example.data.remote.CloudCompany
import com.example.data.remote.CloudSyncUiState
import com.example.data.remote.CloudUserProfile
import com.example.data.remote.FirestorePayrollRepository
import com.example.domain.AttendanceStatus
import com.example.domain.PayrollCalculator
import com.example.domain.PeriodStatement
import com.example.domain.PeriodStatus
import com.example.export.BackupPreview
import com.example.export.BackupSerializer
import com.example.export.StatementExporter
import com.example.export.XlsxExporter
import com.example.security.PasswordBackupCrypto
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

object AppLockBridge {
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    @Volatile
    var suppressNextBackgroundLock: Boolean = false

    private val _foregroundPulse = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val foregroundPulse: SharedFlow<Unit> = _foregroundPulse.asSharedFlow()

    fun setLocked(locked: Boolean) {
        _isLocked.value = locked
    }

    fun notifyAppReturnedFromBackground() {
        if (!suppressNextBackgroundLock) {
            _foregroundPulse.tryEmit(Unit)
        }
    }

    fun clearSuppression() {
        suppressNextBackgroundLock = false
    }
}

sealed class UiEvent {
    data class ShowMessage(val message: String) : UiEvent()
    data class OpenCompanySettingsWithHint(val companyId: Long) : UiEvent()
    data object NavigateAfterCompanyEdit : UiEvent()
    data class OpenPeriodAttendance(val periodId: Long, val scrollToToday: Boolean = false) : UiEvent()
    data class OpenPeriodStatement(val periodId: Long) : UiEvent()
    data class ShareExportedFile(val file: File, val mimeType: String, val title: String) : UiEvent()
    data class BackupReadyToConfirm(val preview: BackupPreview) : UiEvent()
    data class EncryptedBackupNeedsPassword(val rawEncryptedText: String) : UiEvent()
    data object NavigateToCompanies : UiEvent()
    data object NavigateToDashboard : UiEvent()
}

data class ActiveCompanyState(
    val company: CompanyEntity? = null,
    val settings: CompanySettingsEntity? = null,
    val leaveTypes: List<LeaveTypeEntity> = emptyList(),
    val periods: List<PayPeriodEntity> = emptyList(),
    val openPeriod: PayPeriodEntity? = null,
    val openPeriodStatement: PeriodStatement? = null
)

data class StartupState(
    val initialized: Boolean = false,
    val isLocked: Boolean = false,
    val hasCompanies: Boolean = false,
    val companyCount: Int = 0
)

sealed interface CloudCompaniesState {
    data object Loading : CloudCompaniesState
    data class Success(val companies: List<CloudCompany>) : CloudCompaniesState
    data class Error(val message: String) : CloudCompaniesState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MoratabiViewModel(
    val repository: PayrollRepository,
    private val firestoreRepository: FirestorePayrollRepository,
    private val preferences: AppPreferences,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String?
) : ViewModel() {

    private companion object {
        const val TAG = "MoratabiVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _startupState = MutableStateFlow(StartupState())
    val startupState: StateFlow<StartupState> = _startupState.asStateFlow()

    private val _failedBiometricAttempts = MutableStateFlow(0)
    val failedBiometricAttempts: StateFlow<Int> = _failedBiometricAttempts.asStateFlow()

    private val _showSettingsOnboardingHint = MutableStateFlow(false)
    val showSettingsOnboardingHint: StateFlow<Boolean> = _showSettingsOnboardingHint.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.Idle)
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private var activeCloudSyncJob: Job? = null

    val securitySettings: StateFlow<SecuritySettings> = preferences.securitySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SecuritySettings())

    val appLockEnabled: StateFlow<Boolean> = preferences.appLockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val companiesOverview: StateFlow<List<CompanyOverview>> = repository.observeCompaniesWithOpenPeriod()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    // Two-tier Flow error handling for Firestore realtime observations
    val cloudCompaniesState: StateFlow<CloudCompaniesState> = firestoreRepository
        .observeCloudCompanies(currentUserId)
        .map<List<CloudCompany>, CloudCompaniesState> { CloudCompaniesState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud companies", rootError)
            emit(CloudCompaniesState.Error(rootError.localizedMessage ?: "تعذر متابعة السحابة"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), CloudCompaniesState.Loading)

    val cloudProfile: StateFlow<CloudUserProfile?> = firestoreRepository
        .observeUserProfile(currentUserId)
        .map<CloudUserProfile?, CloudUserProfile?> { it }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing cloud user profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeCompanyState: StateFlow<ActiveCompanyState> = repository.observeActiveCompany()
        .flatMapLatest { company ->
            if (company == null) {
                flowOf(ActiveCompanyState())
            } else {
                combine(
                    repository.observeSettings(company.id),
                    repository.observeLeaveTypes(company.id),
                    repository.observePeriods(company.id),
                    repository.observeAttendanceForCompany(company.id)
                ) { settings, leaveTypes, periods, days ->
                    val resolvedSettings = settings ?: CompanySettingsEntity(companyId = company.id)
                    val openPeriod = periods.firstOrNull { it.status == PeriodStatus.OPEN }
                    val openStatement = openPeriod?.let { p ->
                        val periodDays = days.filter { !it.date.isBefore(p.startDate) && !it.date.isAfter(p.endDate) }
                        PayrollCalculator.computeStatement(company, resolvedSettings, p, periodDays, leaveTypes)
                    }
                    ActiveCompanyState(
                        company = company,
                        settings = resolvedSettings,
                        leaveTypes = leaveTypes,
                        periods = periods,
                        openPeriod = openPeriod,
                        openPeriodStatement = openStatement
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ActiveCompanyState())

    var suppressNextBackgroundLock: Boolean
        get() = AppLockBridge.suppressNextBackgroundLock
        set(value) {
            AppLockBridge.suppressNextBackgroundLock = value
        }

    init {
        viewModelScope.launch {
            val lastUid = preferences.getLastSignedInUidOnce()
            if (lastUid != null && lastUid != currentUserId) {
                withContext(Dispatchers.IO) {
                    repository.clearAllLocalData()
                }
            }
            preferences.setLastSignedInUid(currentUserId)

            val count = repository.getCompanyCountOnce()
            val lockOn = preferences.isAppLockEnabledOnce()
            val initialLocked = count > 0 && lockOn
            AppLockBridge.setLocked(initialLocked)
            _startupState.value = StartupState(
                initialized = true,
                isLocked = initialLocked,
                hasCompanies = count > 0,
                companyCount = count
            )

            launchCloudTask {
                firestoreRepository.ensureUserProfile(currentUserName, currentUserEmail, markSynced = false)
                if (count == 0) {
                    pullFromCloudInternal(silent = true)
                } else {
                    syncAllToCloudInternal(silent = true)
                }
            }
        }

        viewModelScope.launch {
            AppLockBridge.foregroundPulse.collect {
                onAppEnteredBackground()
            }
        }
    }

    fun prepareForSignOut() {
        activeCloudSyncJob?.cancel()
        activeCloudSyncJob = null
        AppLockBridge.setLocked(false)
    }

    private fun launchCloudTask(block: suspend () -> Unit) {
        activeCloudSyncJob = viewModelScope.launch(Dispatchers.IO) {
            block()
        }
    }

    fun onAppEnteredBackground() {
        if (suppressNextBackgroundLock) return
        viewModelScope.launch {
            val lockOn = preferences.isAppLockEnabledOnce()
            val count = repository.getCompanyCountOnce()
            if (lockOn && count > 0) {
                _failedBiometricAttempts.value = 0
                AppLockBridge.setLocked(true)
                _startupState.value = _startupState.value.copy(
                    isLocked = true,
                    hasCompanies = true,
                    companyCount = count
                )
            }
        }
    }

    fun onBiometricUnlockSuccess() {
        _failedBiometricAttempts.value = 0
        AppLockBridge.setLocked(false)
        _startupState.value = _startupState.value.copy(isLocked = false)
        _events.tryEmit(UiEvent.NavigateToDashboard)
    }

    fun onBiometricUnlockFailure() {
        _failedBiometricAttempts.value = _failedBiometricAttempts.value + 1
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAppLockEnabled(enabled)
        }
    }

    fun setScreenProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setScreenProtectionEnabled(enabled)
        }
    }

    fun viewModelScopeLaunchMessage(message: String) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(message))
        }
    }

    fun clearSettingsHint() {
        _showSettingsOnboardingHint.value = false
    }

    fun syncNowToCloud() {
        launchCloudTask {
            syncAllToCloudInternal(silent = false)
        }
    }

    fun restoreFromCloud() {
        launchCloudTask {
            pullFromCloudInternal(silent = false)
        }
    }

    private suspend fun syncAllToCloudInternal(silent: Boolean) {
        _cloudSyncState.value = CloudSyncUiState.Syncing
        val bundle = withContext(Dispatchers.IO) { repository.exportFullBundle() }
        val result = firestoreRepository.pushFullBundle(bundle, currentUserName, currentUserEmail)
        result.fold(
            onSuccess = { count ->
                _cloudSyncState.value = CloudSyncUiState.Synced(count, System.currentTimeMillis())
                if (!silent) {
                    _events.emit(UiEvent.ShowMessage("تمت المزامنة مع السحابة بنجاح ($count شركة)"))
                }
            },
            onFailure = { error ->
                val msg = error.localizedMessage ?: "تعذر المزامنة مع السحابة"
                _cloudSyncState.value = CloudSyncUiState.Error(msg)
                if (!silent) {
                    _events.emit(UiEvent.ShowMessage("تعذر المزامنة مع السحابة"))
                }
            }
        )
    }

    private suspend fun pullFromCloudInternal(silent: Boolean) {
        _cloudSyncState.value = CloudSyncUiState.Syncing
        val result = firestoreRepository.pullFullBundle()
        result.fold(
            onSuccess = { pulled ->
                if (pulled.companies.isEmpty()) {
                    _cloudSyncState.value = CloudSyncUiState.Synced(0, System.currentTimeMillis())
                    if (!silent) {
                        _events.emit(UiEvent.ShowMessage("مفيش بيانات محفوظة على السحابة لسه"))
                    }
                    return
                }
                val mergedBundle = withContext(Dispatchers.IO) {
                    val existingDays = repository.exportFullBundle().attendanceDays
                    val voiceByKey = existingDays
                        .filter { !it.voiceNotePath.isNullOrBlank() }
                        .associate { (it.companyId to it.date) to it.voiceNotePath }
                    val mergedDays = pulled.attendanceDays.map { day ->
                        val localVoice = voiceByKey[day.companyId to day.date]
                        if (localVoice != null) day.copy(voiceNotePath = localVoice) else day
                    }
                    val finalBundle = pulled.copy(attendanceDays = mergedDays)
                    repository.restoreFullBundle(finalBundle)
                    finalBundle
                }
                val count = mergedBundle.companies.size
                _startupState.value = _startupState.value.copy(
                    hasCompanies = count > 0,
                    companyCount = count
                )
                _cloudSyncState.value = CloudSyncUiState.Synced(count, System.currentTimeMillis())
                if (!silent) {
                    _events.emit(UiEvent.ShowMessage("تمت استعادة البيانات من السحابة ($count شركة)"))
                    _events.emit(UiEvent.NavigateToDashboard)
                }
            },
            onFailure = { error ->
                val msg = error.localizedMessage ?: "تعذر التحميل من السحابة"
                _cloudSyncState.value = CloudSyncUiState.Error(msg)
                if (!silent) {
                    _events.emit(UiEvent.ShowMessage("تعذر الاستعادة من السحابة"))
                }
            }
        )
    }

    fun selectActiveCompany(companyId: Long) {
        viewModelScope.launch {
            repository.setActiveCompany(companyId)
            _events.emit(UiEvent.NavigateToDashboard)
            launchCloudTask {
                repository.getAllCompaniesOnce().forEach { company ->
                    firestoreRepository.syncCompany(company)
                }
            }
        }
    }

    fun saveCompany(
        editingCompany: CompanyEntity?,
        name: String,
        employeeCode: String?,
        department: String?,
        jobTitle: String?,
        currency: String,
        employmentStartDate: LocalDate?
    ) {
        if (name.isBlank()) {
            _events.tryEmit(UiEvent.ShowMessage("اكتب اسم الشركة"))
            return
        }
        viewModelScope.launch {
            if (editingCompany == null) {
                val newId = repository.createCompany(
                    name = name,
                    employeeCode = employeeCode,
                    department = department,
                    jobTitle = jobTitle,
                    currency = currency,
                    employmentStartDate = employmentStartDate
                )
                _showSettingsOnboardingHint.value = true
                _events.emit(UiEvent.OpenCompanySettingsWithHint(newId))
                launchCloudTask {
                    repository.getAllCompaniesOnce().forEach { firestoreRepository.syncCompany(it) }
                    repository.getSettingsOnce(newId)?.let { firestoreRepository.syncSettings(it) }
                    repository.getLeaveTypesOnce(newId).forEach { firestoreRepository.syncLeaveType(it) }
                }
            } else {
                repository.updateCompany(
                    company = editingCompany,
                    name = name,
                    employeeCode = employeeCode,
                    department = department,
                    jobTitle = jobTitle,
                    currency = currency,
                    employmentStartDate = employmentStartDate
                )
                _events.emit(UiEvent.NavigateAfterCompanyEdit)
                launchCloudTask {
                    repository.getCompanyOnce(editingCompany.id)?.let { firestoreRepository.syncCompany(it) }
                    if (employmentStartDate != null) {
                        // Sync current cloud state if old days were pruned
                        syncAllToCloudInternal(silent = true)
                    }
                }
            }
        }
    }

    fun deleteCompany(companyId: Long, navigateToCompaniesAfter: Boolean) {
        viewModelScope.launch {
            repository.deleteCompany(companyId)
            _events.emit(UiEvent.ShowMessage("تم حذف الشركة"))
            if (navigateToCompaniesAfter) {
                _events.emit(UiEvent.NavigateToCompanies)
            }
            launchCloudTask {
                firestoreRepository.deleteCompanyCascade(companyId)
                repository.getActiveCompanyOnce()?.let { firestoreRepository.syncCompany(it) }
            }
        }
    }

    fun updateSettings(settings: CompanySettingsEntity) {
        viewModelScope.launch {
            repository.updateSettings(settings)
            launchCloudTask {
                firestoreRepository.syncSettings(settings)
                if (settings.autoFillRestDays) {
                    val openPeriod = repository.getPeriodsOnce(settings.companyId)
                        .firstOrNull { it.status == PeriodStatus.OPEN }
                    if (openPeriod != null) {
                        repository.getAttendanceInRangeOnce(
                            settings.companyId,
                            openPeriod.startDate,
                            openPeriod.endDate
                        ).forEach { firestoreRepository.syncAttendanceDay(it) }
                    }
                }
            }
        }
    }

    fun addLeaveType(companyId: Long, name: String, isPaid: Boolean, deductionPerDay: BigDecimal) {
        viewModelScope.launch {
            when (val res = repository.addLeaveType(companyId, name, isPaid, deductionPerDay)) {
                is ActionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("تم إضافة نوع الإجازة"))
                    launchCloudTask {
                        repository.getLeaveTypesOnce(companyId)
                            .firstOrNull { it.id == res.data }
                            ?.let { firestoreRepository.syncLeaveType(it) }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun updateLeaveType(existing: LeaveTypeEntity, name: String, isPaid: Boolean, deductionPerDay: BigDecimal) {
        viewModelScope.launch {
            when (val res = repository.updateLeaveType(existing, name, isPaid, deductionPerDay)) {
                is ActionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("تم تعديل نوع الإجازة"))
                    launchCloudTask {
                        repository.getLeaveTypesOnce(existing.companyId)
                            .firstOrNull { it.id == existing.id }
                            ?.let { firestoreRepository.syncLeaveType(it) }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun deleteLeaveType(leaveTypeId: Long) {
        val companyId = activeCompanyState.value.company?.id
        viewModelScope.launch {
            when (val res = repository.deleteLeaveType(leaveTypeId)) {
                is ActionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("تم حذف نوع الإجازة"))
                    if (companyId != null) {
                        launchCloudTask {
                            firestoreRepository.deleteLeaveType(companyId, leaveTypeId)
                        }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun startPeriodForToday(companyId: Long, openAfter: Boolean = false) {
        viewModelScope.launch {
            when (val res = repository.startPeriodForToday(companyId, LocalDate.now())) {
                is ActionResult.Success -> {
                    if (openAfter) {
                        _events.emit(UiEvent.OpenPeriodAttendance(res.data, scrollToToday = true))
                    }
                    launchCloudTask {
                        val period = repository.getPeriodOnce(res.data)
                        if (period != null) {
                            firestoreRepository.syncPeriod(period)
                            repository.getAttendanceInRangeOnce(companyId, period.startDate, period.endDate)
                                .forEach { firestoreRepository.syncAttendanceDay(it) }
                        }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun closeCurrentAndStartNext(companyId: Long) {
        viewModelScope.launch {
            when (val res = repository.createNextPeriod(companyId, LocalDate.now(), closeOpenFirst = true)) {
                is ActionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("تم إقفال الدورة وبدء دورة جديدة"))
                    launchCloudTask {
                        repository.getPeriodsOnce(companyId).forEach { firestoreRepository.syncPeriod(it) }
                        repository.getPeriodOnce(res.data)?.let { period ->
                            repository.getAttendanceInRangeOnce(companyId, period.startDate, period.endDate)
                                .forEach { firestoreRepository.syncAttendanceDay(it) }
                        }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun createNextPeriodFromPeriodsScreen(companyId: Long, closeOpenFirst: Boolean = false, onOpenExists: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.createNextPeriod(companyId, LocalDate.now(), closeOpenFirst = closeOpenFirst)) {
                is ActionResult.Success -> {
                    _events.emit(UiEvent.OpenPeriodAttendance(res.data, scrollToToday = false))
                    launchCloudTask {
                        repository.getPeriodsOnce(companyId).forEach { firestoreRepository.syncPeriod(it) }
                        repository.getPeriodOnce(res.data)?.let { period ->
                            repository.getAttendanceInRangeOnce(companyId, period.startDate, period.endDate)
                                .forEach { firestoreRepository.syncAttendanceDay(it) }
                        }
                    }
                }
                is ActionResult.Error -> {
                    if (res.message == "OPEN_EXISTS") {
                        onOpenExists()
                    } else {
                        _events.emit(UiEvent.ShowMessage(res.message))
                    }
                }
            }
        }
    }

    fun closePeriod(periodId: Long) {
        viewModelScope.launch {
            when (val res = repository.closePeriod(periodId)) {
                is ActionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("تم إقفال الدورة"))
                    launchCloudTask {
                        repository.getPeriodOnce(periodId)?.let { firestoreRepository.syncPeriod(it) }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun reopenPeriod(periodId: Long) {
        viewModelScope.launch {
            when (val res = repository.reopenPeriod(periodId)) {
                is ActionResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("تم إعادة فتح الدورة"))
                    launchCloudTask {
                        repository.getPeriodOnce(periodId)?.let { firestoreRepository.syncPeriod(it) }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun observeStatementForPeriod(periodId: Long): Flow<Triple<PayPeriodEntity?, PeriodStatement?, List<AttendanceDayEntity>>> {
        return repository.observePeriod(periodId).flatMapLatest { period ->
            if (period == null) {
                flowOf(Triple(null, null, emptyList()))
            } else {
                combine(
                    repository.observeCompanyById(period.companyId),
                    repository.observeSettings(period.companyId),
                    repository.observeLeaveTypes(period.companyId),
                    repository.observeAttendanceInRange(period.companyId, period.startDate, period.endDate)
                ) { company, settings, leaveTypes, days ->
                    if (company == null) {
                        Triple(period, null, days)
                    } else {
                        val resolvedSettings = settings ?: CompanySettingsEntity(companyId = company.id)
                        val st = PayrollCalculator.computeStatement(company, resolvedSettings, period, days, leaveTypes)
                        Triple(period, st, days)
                    }
                }
            }
        }
    }

    fun saveAttendanceDay(
        companyId: Long,
        date: LocalDate,
        status: AttendanceStatus,
        checkInMinutes: Int?,
        checkOutMinutes: Int?,
        leaveTypeId: Long?,
        permissionHours: BigDecimal,
        note: String?,
        voiceNotePath: String?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repository.saveAttendanceDay(
                companyId = companyId,
                date = date,
                status = status,
                checkInMinutes = checkInMinutes,
                checkOutMinutes = checkOutMinutes,
                leaveTypeId = leaveTypeId,
                permissionHours = permissionHours,
                note = note,
                voiceNotePath = voiceNotePath
            )) {
                is ActionResult.Success -> {
                    onSaved()
                    launchCloudTask {
                        repository.getAttendanceDayOnce(companyId, date)?.let {
                            firestoreRepository.syncAttendanceDay(it)
                        }
                    }
                }
                is ActionResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun clearAttendanceDay(companyId: Long, date: LocalDate) {
        viewModelScope.launch {
            repository.clearAttendanceDay(companyId, date)
            launchCloudTask {
                firestoreRepository.deleteAttendanceDay(companyId, date)
            }
        }
    }

    fun exportStatementPdf(context: Context, periodId: Long) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val st = repository.computeStatementOnce(periodId)
                        ?: throw IllegalStateException("الدورة غير موجودة")
                    val safeName = sanitizeFileNamePart(st.companyName)
                    val outFile = File(context.cacheDir, "exports/كشف-$safeName-${st.startDate}.pdf")
                    StatementExporter.exportPdf(context, st, outFile)
                    outFile
                }
                _events.emit(UiEvent.ShareExportedFile(file, "application/pdf", "تصدير PDF"))
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("تعذر إنشاء ملف PDF"))
            }
        }
    }

    fun exportStatementExcel(context: Context, periodId: Long) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val period = repository.getPeriodOnce(periodId)
                        ?: throw IllegalStateException("الدورة غير موجودة")
                    val company = repository.getCompanyOnce(period.companyId)
                        ?: throw IllegalStateException("الشركة غير موجودة")
                    val settings = repository.getSettingsOnce(company.id)
                        ?: CompanySettingsEntity(companyId = company.id)
                    val leaveTypes = repository.getLeaveTypesOnce(company.id)
                    val days = repository.getAttendanceInRangeOnce(company.id, period.startDate, period.endDate)
                    val st = PayrollCalculator.computeStatement(company, settings, period, days, leaveTypes)
                    val safeName = sanitizeFileNamePart(company.name)
                    val outFile = File(context.cacheDir, "exports/كشف-$safeName-${period.startDate}.xlsx")
                    XlsxExporter.exportPeriodStatementWorkbook(st, days, settings, leaveTypes, outFile)
                    outFile
                }
                _events.emit(
                    UiEvent.ShareExportedFile(
                        file,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "تصدير Excel"
                    )
                )
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("تعذر إنشاء ملف Excel"))
            }
        }
    }

    fun exportStatementCsv(context: Context, periodId: Long) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val period = repository.getPeriodOnce(periodId)
                        ?: throw IllegalStateException("الدورة غير موجودة")
                    val company = repository.getCompanyOnce(period.companyId)
                        ?: throw IllegalStateException("الشركة غير موجودة")
                    val settings = repository.getSettingsOnce(company.id)
                        ?: CompanySettingsEntity(companyId = company.id)
                    val leaveTypes = repository.getLeaveTypesOnce(company.id)
                    val days = repository.getAttendanceInRangeOnce(company.id, period.startDate, period.endDate)
                    val st = PayrollCalculator.computeStatement(company, settings, period, days, leaveTypes)
                    val safeName = sanitizeFileNamePart(company.name)
                    val outFile = File(context.cacheDir, "exports/كشف-$safeName-${period.startDate}.csv")
                    StatementExporter.exportCsv(st, days, settings, leaveTypes, outFile)
                    outFile
                }
                _events.emit(UiEvent.ShareExportedFile(file, "text/csv", "تصدير CSV"))
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("تعذر إنشاء ملف CSV"))
            }
        }
    }

    private fun sanitizeFileNamePart(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "company" }

    private fun pruneExportsCache(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, "exports")
            if (dir.exists()) {
                val cutoff = System.currentTimeMillis() - 10 * 60 * 1000L
                dir.listFiles()?.forEach { f ->
                    if (f.lastModified() < cutoff) f.delete()
                }
            }
        }
    }

    fun exportBackupJson(context: Context, passphrase: String? = null) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    pruneExportsCache(context)
                    val bundle = repository.exportFullBundle()
                    val json = BackupSerializer.toJson(bundle)
                    val today = LocalDate.now().toString()
                    val isEncrypted = !passphrase.isNullOrBlank()
                    val content = if (isEncrypted) {
                        PasswordBackupCrypto.encryptBackupJson(json, passphrase)
                    } else {
                        json
                    }
                    val fileName = if (isEncrypted) {
                        "مرتبي-backup-$today.enc.json"
                    } else {
                        "مرتبي-backup-$today.json"
                    }
                    val outFile = File(context.cacheDir, "exports/$fileName")
                    outFile.parentFile?.mkdirs()
                    outFile.writeText(content, Charsets.UTF_8)
                    preferences.recordBackupTimestamp()
                    outFile
                }
                _events.emit(UiEvent.ShareExportedFile(file, "application/json", "تصدير نسخة احتياطية"))
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("تعذر تصدير النسخة الاحتياطية"))
            }
        }
    }

    fun exportAllCompaniesExcel(context: Context) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    pruneExportsCache(context)
                    val bundle = repository.exportFullBundle()
                    val today = LocalDate.now().toString()
                    val outFile = File(context.cacheDir, "exports/مرتبي-كل-البيانات-$today.xlsx")
                    XlsxExporter.exportAllCompaniesWorkbook(bundle, outFile)
                    outFile
                }
                _events.emit(
                    UiEvent.ShareExportedFile(
                        file,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "تصدير كل البيانات"
                    )
                )
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("تعذر تصدير ملف Excel"))
            }
        }
    }

    fun exportAnnualReportPdf(context: Context, year: Int) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    pruneExportsCache(context)
                    val bundle = repository.exportFullBundle()
                    val outFile = File(context.cacheDir, "exports/تقرير-سنوي-شامل-$year.pdf")
                    StatementExporter.exportAnnualPdf(context, year, bundle, outFile)
                    outFile
                }
                _events.emit(
                    UiEvent.ShareExportedFile(
                        file,
                        "application/pdf",
                        "تصدير التقرير السنوي PDF"
                    )
                )
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("تعذر إنشاء التقرير السنوي PDF"))
            }
        }
    }

    fun readBackupPreviewFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: throw IllegalStateException("Empty file")
                }
                if (PasswordBackupCrypto.isEncryptedBackup(text)) {
                    _events.emit(UiEvent.EncryptedBackupNeedsPassword(text))
                } else {
                    val preview = withContext(Dispatchers.IO) { BackupSerializer.parseBackup(text) }
                    _events.emit(UiEvent.BackupReadyToConfirm(preview))
                }
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("الملف ده مش نسخة احتياطية صالحة"))
            }
        }
    }

    fun decryptAndPreviewBackup(encryptedText: String, passphrase: String) {
        viewModelScope.launch {
            try {
                val preview = withContext(Dispatchers.IO) {
                    val plainJson = PasswordBackupCrypto.decryptBackupJson(encryptedText, passphrase)
                    BackupSerializer.parseBackup(plainJson)
                }
                _events.emit(UiEvent.BackupReadyToConfirm(preview))
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("كلمة السر غلط أو النسخة تالفة"))
            }
        }
    }

    fun confirmRestoreBackup(preview: BackupPreview) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.restoreFullBundle(preview.bundle)
                }
                _events.emit(UiEvent.ShowMessage("تم استرجاع النسخة الاحتياطية بنجاح"))
                if (preview.bundle.companies.isEmpty()) {
                    _events.emit(UiEvent.NavigateToCompanies)
                } else {
                    _events.emit(UiEvent.NavigateToDashboard)
                }
                launchCloudTask {
                    syncAllToCloudInternal(silent = true)
                }
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowMessage("حصل خطأ أثناء الاسترجاع"))
            }
        }
    }
}
