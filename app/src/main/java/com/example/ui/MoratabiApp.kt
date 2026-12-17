package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.authStateFlow
import com.example.data.local.AppPreferences
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.MoratabiDatabase
import com.example.data.local.PayrollRepository
import com.example.data.remote.FirestorePayrollRepository
import com.example.domain.PeriodStatus
import com.example.export.BackupPreview
import com.example.export.StatementExporter
import com.example.ui.screens.BackupAndSettingsScreen
import com.example.ui.screens.CompaniesScreen
import com.example.ui.screens.CompanyDashboardScreen
import com.example.ui.screens.CompanyProfileScreen
import com.example.ui.screens.CompanySettingsScreen
import com.example.ui.screens.CompanyTab
import com.example.ui.screens.DailyAttendanceScreen
import com.example.ui.screens.LeaveTypesScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.PeriodStatementScreen
import com.example.ui.screens.PeriodsScreen
import com.example.ui.theme.NavyPrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object MoratabiRoutes {
    const val COMPANIES = "companies"
    const val COMPANY_FORM = "company_form?companyId={companyId}"
    const val DASHBOARD = "dashboard"
    const val ATTENDANCE_TAB = "attendance_tab?scrollToToday={scrollToToday}"
    const val SETTINGS = "settings"
    const val LEAVE_TYPES = "leave_types"
    const val PERIODS = "periods"
    const val STATEMENT = "statement/{periodId}"
    const val PERIOD_ATTENDANCE = "period_attendance/{periodId}?scrollToToday={scrollToToday}"
    const val BACKUP = "backup"

    fun companyForm(companyId: Long? = null): String =
        if (companyId == null) "company_form?companyId=-1" else "company_form?companyId=$companyId"

    fun attendanceTab(scrollToToday: Boolean = false): String =
        "attendance_tab?scrollToToday=$scrollToToday"

    fun statement(periodId: Long): String = "statement/$periodId"

    fun periodAttendance(periodId: Long, scrollToToday: Boolean = false): String =
        "period_attendance/$periodId?scrollToToday=$scrollToToday"
}

@Composable
fun MoratabiApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var authError by remember { mutableStateOf<String?>(null) }
    var authAttempt by remember { mutableIntStateOf(0) }
    var localAuthReady by remember { mutableStateOf(false) }

    // Personal-use mode: silently replace any Google account session with one
    // persistent anonymous Firebase identity. No email picker or registration UI.
    LaunchedEffect(auth, authAttempt) {
        localAuthReady = false
        authError = null
        try {
            if (auth.currentUser?.isAnonymous != true) {
                auth.signOut()
            }
            if (auth.currentUser == null) {
                auth.signInAnonymously().await()
            }
            localAuthReady = true
        } catch (error: Exception) {
            authError = error.localizedMessage
                ?.takeIf { it.isNotBlank() }
                ?: "تعذر تهيئة التطبيق. تحقق من اتصال الإنترنت وإعداد الدخول المجهول في Firebase."
        }
    }

    if (!localAuthReady || user == null || !user.isAnonymous) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Text(text = authError ?: "جارٍ تجهيز مرتبي...", color = NavyPrimary)
                if (authError != null) {
                    Button(onClick = { authAttempt++ }) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        }
    } else {
        key(user.uid) {
            AuthenticatedMoratabiContent(
                currentUserId = user.uid,
                currentUserName = "ملف شخصي",
                currentUserEmail = null
            )
        }
    }
}

@Composable
private fun AuthenticatedMoratabiContent(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String?
) {
    val viewModel: MoratabiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                // Use this Firebase project's default Firestore database.
                val firestore = FirebaseFirestore.getInstance()
                MoratabiViewModel(
                    repository = PayrollRepository(MoratabiDatabase.getInstance(app)),
                    firestoreRepository = FirestorePayrollRepository(firestore, Firebase.auth),
                    preferences = AppPreferences(app),
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserEmail = currentUserEmail
                )
            }
        }
    )

    val context = LocalContext.current

    val startupState by viewModel.startupState.collectAsStateWithLifecycle()
    val failedBiometricAttempts by viewModel.failedBiometricAttempts.collectAsStateWithLifecycle()
    val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val companies by viewModel.companiesOverview.collectAsStateWithLifecycle()
    val activeState by viewModel.activeCompanyState.collectAsStateWithLifecycle()
    val showSettingsHint by viewModel.showSettingsOnboardingHint.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val cloudCompaniesState by viewModel.cloudCompaniesState.collectAsStateWithLifecycle()

    val cloudCompaniesCount = when (val cs = cloudCompaniesState) {
        is CloudCompaniesState.Success -> cs.companies.size
        else -> companies.size
    }

    if (!startupState.initialized) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAboutDialog by remember { mutableStateOf(false) }
    var pendingRestorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var pendingEncryptedBackupText by remember { mutableStateOf<String?>(null) }

    val startDestination = remember(startupState.initialized) {
        when {
            !startupState.hasCompanies -> MoratabiRoutes.COMPANIES
            startupState.isLocked -> MoratabiRoutes.DASHBOARD
            startupState.companyCount == 1 -> MoratabiRoutes.DASHBOARD
            else -> MoratabiRoutes.COMPANIES
        }
    }

    fun switchCompanyTab(tab: CompanyTab) {
        val target = when (tab) {
            CompanyTab.ATTENDANCE -> MoratabiRoutes.attendanceTab(scrollToToday = true)
            CompanyTab.SALARY -> MoratabiRoutes.DASHBOARD
            CompanyTab.SETTINGS -> MoratabiRoutes.SETTINGS
        }
        navController.navigate(target) {
            popUpTo(MoratabiRoutes.DASHBOARD) { saveState = false }
            launchSingleTop = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.OpenCompanySettingsWithHint -> {
                    navController.navigate(MoratabiRoutes.SETTINGS) {
                        popUpTo(MoratabiRoutes.COMPANIES) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                is UiEvent.NavigateAfterCompanyEdit -> {
                    navController.popBackStack()
                }
                is UiEvent.OpenPeriodAttendance -> {
                    navController.navigate(MoratabiRoutes.periodAttendance(event.periodId, event.scrollToToday))
                }
                is UiEvent.OpenPeriodStatement -> {
                    navController.navigate(MoratabiRoutes.statement(event.periodId))
                }
                is UiEvent.ShareExportedFile -> {
                    viewModel.suppressNextBackgroundLock = true
                    StatementExporter.shareFile(context, event.file, event.mimeType, event.title)
                }
                is UiEvent.BackupReadyToConfirm -> {
                    pendingEncryptedBackupText = null
                    pendingRestorePreview = event.preview
                }
                is UiEvent.EncryptedBackupNeedsPassword -> {
                    pendingEncryptedBackupText = event.rawEncryptedText
                }
                is UiEvent.NavigateToCompanies -> {
                    navController.navigate(MoratabiRoutes.COMPANIES) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                is UiEvent.NavigateToDashboard -> {
                    navController.navigate(MoratabiRoutes.DASHBOARD) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            // S2: Companies
            composable(MoratabiRoutes.COMPANIES) {
                CompaniesScreen(
                    companies = companies,
                    onSelectCompany = { companyId -> viewModel.selectActiveCompany(companyId) },
                    onAddCompany = { navController.navigate(MoratabiRoutes.companyForm(null)) },
                    onEditCompany = { companyId -> navController.navigate(MoratabiRoutes.companyForm(companyId)) },
                    onDeleteCompany = { companyId -> viewModel.deleteCompany(companyId, navigateToCompaniesAfter = false) },
                    onOpenBackup = { navController.navigate(MoratabiRoutes.BACKUP) },
                    onExportAnnualPdf = { year -> viewModel.exportAnnualReportPdf(context, year) },
                    onShowAbout = { showAboutDialog = true }
                )
            }

            // S3: Company Profile (Create / Edit)
            composable(
                route = MoratabiRoutes.COMPANY_FORM,
                arguments = listOf(navArgument("companyId") { type = NavType.LongType; defaultValue = -1L })
            ) { backStackEntry ->
                val companyId = backStackEntry.arguments?.getLong("companyId") ?: -1L
                val editingCompany by if (companyId > 0L) {
                    viewModel.repository.observeCompanyById(companyId).collectAsStateWithLifecycle(initialValue = null)
                } else {
                    remember { mutableStateOf(null) }
                }

                CompanyProfileScreen(
                    existingCompany = if (companyId > 0L) editingCompany else null,
                    onSave = { name, code, dept, job, curr, startDate ->
                        viewModel.saveCompany(
                            editingCompany = if (companyId > 0L) editingCompany else null,
                            name = name,
                            employeeCode = code,
                            department = dept,
                            jobTitle = job,
                            currency = curr,
                            employmentStartDate = startDate
                        )
                    },
                    onDelete = { id ->
                        viewModel.deleteCompany(id, navigateToCompaniesAfter = true)
                    },
                    onCancel = { navController.popBackStack() }
                )
            }

            // S4: Company Dashboard
            composable(MoratabiRoutes.DASHBOARD) {
                val company = activeState.company
                if (company == null) {
                    LaunchedEffect(Unit) {
                        navController.navigate(MoratabiRoutes.COMPANIES) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                } else {
                    CompanyDashboardScreen(
                        state = activeState,
                        onSwitchCompany = { navController.navigate(MoratabiRoutes.COMPANIES) },
                        onSelectTab = { tab -> switchCompanyTab(tab) },
                        onOpenBackup = { navController.navigate(MoratabiRoutes.BACKUP) },
                        onShowAbout = { showAboutDialog = true },
                        onStartPeriod = { cid -> viewModel.startPeriodForToday(cid, openAfter = false) },
                        onCloseAndStartNext = { cid -> viewModel.closeCurrentAndStartNext(cid) },
                        onRecordToday = { periodId ->
                            navController.navigate(MoratabiRoutes.periodAttendance(periodId, scrollToToday = true))
                        },
                        onOpenStatement = { periodId ->
                            navController.navigate(MoratabiRoutes.statement(periodId))
                        },
                        onOpenPeriodsList = {
                            navController.navigate(MoratabiRoutes.PERIODS)
                        }
                    )
                }
            }

            // S9 via bottom tab (الحضور)
            composable(
                route = MoratabiRoutes.ATTENDANCE_TAB,
                arguments = listOf(navArgument("scrollToToday") { type = NavType.BoolType; defaultValue = true })
            ) { backStackEntry ->
                val scrollToToday = backStackEntry.arguments?.getBoolean("scrollToToday") ?: true
                val company = activeState.company
                val settings = activeState.settings
                val openPeriod = activeState.openPeriod
                if (company != null && settings != null) {
                    val days by if (openPeriod != null) {
                        viewModel.repository.observeAttendanceInRange(company.id, openPeriod.startDate, openPeriod.endDate)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                    } else {
                        remember { mutableStateOf(emptyList()) }
                    }
                    DailyAttendanceScreen(
                        company = company,
                        settings = settings,
                        period = openPeriod,
                        days = days,
                        leaveTypes = activeState.leaveTypes,
                        statement = activeState.openPeriodStatement,
                        scrollToToday = scrollToToday,
                        showBottomNav = true,
                        onBack = { navController.popBackStack() },
                        onSwitchCompany = { navController.navigate(MoratabiRoutes.COMPANIES) },
                        onSelectTab = { tab -> switchCompanyTab(tab) },
                        onOpenBackup = { navController.navigate(MoratabiRoutes.BACKUP) },
                        onShowAbout = { showAboutDialog = true },
                        onStartPeriod = { viewModel.startPeriodForToday(company.id, openAfter = false) },
                        onOpenStatement = { pid -> navController.navigate(MoratabiRoutes.statement(pid)) },
                        onOpenPeriodsList = { navController.navigate(MoratabiRoutes.PERIODS) },
                        onSaveDay = { date, status, checkIn, checkOut, leaveId, permHours, note, voicePath, onDone ->
                            viewModel.saveAttendanceDay(company.id, date, status, checkIn, checkOut, leaveId, permHours, note, voicePath, onDone)
                        },
                        onClearDay = { date -> viewModel.clearAttendanceDay(company.id, date) }
                    )
                }
            }

            // S9 for a specific period (from S4 "تسجيل اليوم" or S7)
            composable(
                route = MoratabiRoutes.PERIOD_ATTENDANCE,
                arguments = listOf(
                    navArgument("periodId") { type = NavType.LongType },
                    navArgument("scrollToToday") { type = NavType.BoolType; defaultValue = false }
                )
            ) { backStackEntry ->
                val periodId = backStackEntry.arguments?.getLong("periodId") ?: return@composable
                val scrollToToday = backStackEntry.arguments?.getBoolean("scrollToToday") ?: false
                val detail by viewModel.observeStatementForPeriod(periodId)
                    .collectAsStateWithLifecycle(initialValue = Triple(null, null, emptyList()))
                val period = detail.first
                val statement = detail.second
                val days = detail.third
                val company = activeState.company
                val settings = activeState.settings

                if (company != null && settings != null && period != null) {
                    DailyAttendanceScreen(
                        company = company,
                        settings = settings,
                        period = period,
                        days = days,
                        leaveTypes = activeState.leaveTypes,
                        statement = statement,
                        scrollToToday = scrollToToday,
                        showBottomNav = false,
                        onBack = { navController.popBackStack() },
                        onSwitchCompany = { navController.navigate(MoratabiRoutes.COMPANIES) },
                        onSelectTab = { tab -> switchCompanyTab(tab) },
                        onOpenBackup = { navController.navigate(MoratabiRoutes.BACKUP) },
                        onShowAbout = { showAboutDialog = true },
                        onStartPeriod = { viewModel.startPeriodForToday(company.id, openAfter = false) },
                        onOpenStatement = { pid -> navController.navigate(MoratabiRoutes.statement(pid)) },
                        onOpenPeriodsList = { navController.navigate(MoratabiRoutes.PERIODS) },
                        onSaveDay = { date, status, checkIn, checkOut, leaveId, permHours, note, voicePath, onDone ->
                            viewModel.saveAttendanceDay(company.id, date, status, checkIn, checkOut, leaveId, permHours, note, voicePath, onDone)
                        },
                        onClearDay = { date -> viewModel.clearAttendanceDay(company.id, date) }
                    )
                }
            }

            // S5: Company Settings
            composable(MoratabiRoutes.SETTINGS) {
                val company = activeState.company
                val settings = activeState.settings
                if (company != null && settings != null) {
                    CompanySettingsScreen(
                        company = company,
                        settings = settings,
                        showOnboardingHint = showSettingsHint,
                        onDismissHint = { viewModel.clearSettingsHint() },
                        onUpdateSettings = { updated -> viewModel.updateSettings(updated) },
                        onOpenLeaveTypes = { navController.navigate(MoratabiRoutes.LEAVE_TYPES) },
                        onEditCompanyProfile = { navController.navigate(MoratabiRoutes.companyForm(company.id)) },
                        onSwitchCompany = { navController.navigate(MoratabiRoutes.COMPANIES) },
                        onSelectTab = { tab -> switchCompanyTab(tab) },
                        onOpenBackup = { navController.navigate(MoratabiRoutes.BACKUP) },
                        onShowAbout = { showAboutDialog = true }
                    )
                }
            }

            // S6: Leave Types
            composable(MoratabiRoutes.LEAVE_TYPES) {
                val company = activeState.company
                if (company != null) {
                    LeaveTypesScreen(
                        currency = company.currency,
                        leaveTypes = activeState.leaveTypes,
                        onBack = { navController.popBackStack() },
                        onAddLeaveType = { name, isPaid, dec ->
                            viewModel.addLeaveType(company.id, name, isPaid, dec)
                        },
                        onUpdateLeaveType = { existing, name, isPaid, dec ->
                            viewModel.updateLeaveType(existing, name, isPaid, dec)
                        },
                        onDeleteLeaveType = { id -> viewModel.deleteLeaveType(id) }
                    )
                }
            }

            // S7: Periods
            composable(MoratabiRoutes.PERIODS) {
                val company = activeState.company
                val settings = activeState.settings ?: company?.let { CompanySettingsEntity(companyId = it.id) }
                if (company != null && settings != null) {
                    val allCompanyDays by viewModel.repository.observeAttendanceForCompany(company.id)
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    PeriodsScreen(
                        company = company,
                        settings = settings,
                        leaveTypes = activeState.leaveTypes,
                        periods = activeState.periods,
                        periodDaysProvider = { period ->
                            allCompanyDays.filter { !it.date.isBefore(period.startDate) && !it.date.isAfter(period.endDate) }
                        },
                        onBack = { navController.popBackStack() },
                        onOpenPeriod = { period ->
                            if (period.status == PeriodStatus.OPEN) {
                                navController.navigate(MoratabiRoutes.periodAttendance(period.id, scrollToToday = false))
                            } else {
                                navController.navigate(MoratabiRoutes.statement(period.id))
                            }
                        },
                        onCreateNextPeriod = { closeOpenFirst, onOpenExists ->
                            viewModel.createNextPeriodFromPeriodsScreen(company.id, closeOpenFirst, onOpenExists)
                        }
                    )
                }
            }

            // S8: Period Statement
            composable(
                route = MoratabiRoutes.STATEMENT,
                arguments = listOf(navArgument("periodId") { type = NavType.LongType })
            ) { backStackEntry ->
                val periodId = backStackEntry.arguments?.getLong("periodId") ?: return@composable
                val detail by viewModel.observeStatementForPeriod(periodId)
                    .collectAsStateWithLifecycle(initialValue = Triple(null, null, emptyList()))
                val statement = detail.second
                if (statement != null) {
                    PeriodStatementScreen(
                        statement = statement,
                        onBack = { navController.popBackStack() },
                        onExportPdf = { viewModel.exportStatementPdf(context, periodId) },
                        onExportExcel = { viewModel.exportStatementExcel(context, periodId) },
                        onExportCsv = { viewModel.exportStatementCsv(context, periodId) },
                        onClosePeriod = { viewModel.closePeriod(periodId) },
                        onReopenPeriod = { viewModel.reopenPeriod(periodId) }
                    )
                }
            }

            // S11: Backup, Cloud Sync & App Settings
            composable(MoratabiRoutes.BACKUP) {
                BackupAndSettingsScreen(
                    securitySettings = securitySettings,
                    userName = currentUserName,
                    userEmail = currentUserEmail,
                    cloudSyncState = cloudSyncState,
                    cloudCompaniesCount = cloudCompaniesCount,
                    pendingRestorePreview = pendingRestorePreview,
                    pendingEncryptedBackupText = pendingEncryptedBackupText,
                    onBack = { navController.popBackStack() },
                    onSuppressLock = { suppress -> viewModel.suppressNextBackgroundLock = suppress },
                    onSetAppLockEnabled = { enabled -> viewModel.setAppLockEnabled(enabled) },
                    onSetScreenProtectionEnabled = { enabled -> viewModel.setScreenProtectionEnabled(enabled) },
                    onShowMessage = { msg -> viewModel.viewModelScopeLaunchMessage(msg) },
                    onSyncToCloud = { viewModel.syncNowToCloud() },
                    onRestoreFromCloud = { viewModel.restoreFromCloud() },
                    onSignOut = {},
                    onExportBackupJson = { pass -> viewModel.exportBackupJson(context, pass) },
                    onPickRestoreUri = { uri -> viewModel.readBackupPreviewFromUri(context, uri) },
                    onDecryptBackup = { encryptedText, pass ->
                        viewModel.decryptAndPreviewBackup(encryptedText, pass)
                    },
                    onDismissEncryptedPrompt = { pendingEncryptedBackupText = null },
                    onConfirmRestore = { preview ->
                        pendingRestorePreview = null
                        viewModel.confirmRestoreBackup(preview)
                    },
                    onDismissRestore = { pendingRestorePreview = null },
                    onExportAllExcel = { viewModel.exportAllCompaniesExcel(context) },
                    onExportAnnualPdf = { year -> viewModel.exportAnnualReportPdf(context, year) }
                )
            }
        }

        // S1: Lock Screen overlay when locked
        if (startupState.isLocked) {
            LockScreen(
                failedAttempts = failedBiometricAttempts,
                onSuppressLock = { suppress -> viewModel.suppressNextBackgroundLock = suppress },
                onUnlockSuccess = { viewModel.onBiometricUnlockSuccess() },
                onUnlockFailure = { viewModel.onBiometricUnlockFailure() }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("مرتبي", fontWeight = FontWeight.Bold, color = NavyPrimary) },
            text = {
                Text("تطبيق لحساب المرتب ومتابعة الحضور والانصراف للشركات. بياناتك محفوظة على تليفونك وتتم مزامنتها بأمان مع حسابك على Firebase.")
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }
}
