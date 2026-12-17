package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.audio.GreetingSpeaker
import com.example.audio.VoiceNoteManager
import com.example.data.local.AttendanceDayEntity
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import com.example.domain.AttendanceStatus
import com.example.domain.Formatters
import com.example.domain.PayrollCalculator
import com.example.domain.PeriodStatement
import com.example.domain.PeriodStatus
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnLight
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavySurface
import com.example.ui.theme.StatusAbsentBg
import com.example.ui.theme.StatusAbsentFg
import com.example.ui.theme.StatusLeaveBg
import com.example.ui.theme.StatusLeaveFg
import com.example.ui.theme.StatusPresentBg
import com.example.ui.theme.StatusPresentFg
import com.example.ui.theme.StatusRestBg
import com.example.ui.theme.StatusRestFg
import com.example.ui.theme.StatusUnrecordedBg
import com.example.ui.theme.StatusUnrecordedFg
import com.example.ui.theme.SurfaceSoft
import com.example.ui.theme.TextMuted
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime

// S9: Daily Attendance Screen (الحضور والانصراف)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyAttendanceScreen(
    company: CompanyEntity,
    settings: CompanySettingsEntity,
    period: PayPeriodEntity?,
    days: List<AttendanceDayEntity>,
    leaveTypes: List<LeaveTypeEntity>,
    statement: PeriodStatement?,
    scrollToToday: Boolean,
    showBottomNav: Boolean,
    onBack: () -> Unit,
    onSwitchCompany: () -> Unit,
    onSelectTab: (CompanyTab) -> Unit,
    onOpenBackup: () -> Unit,
    onShowAbout: () -> Unit,
    onStartPeriod: () -> Unit,
    onOpenStatement: (Long) -> Unit,
    onOpenPeriodsList: () -> Unit,
    onSaveDay: (
        date: LocalDate,
        status: AttendanceStatus,
        checkInMinutes: Int?,
        checkOutMinutes: Int?,
        leaveTypeId: Long?,
        permissionHours: BigDecimal,
        note: String?,
        voiceNotePath: String?,
        onDone: () -> Unit
    ) -> Unit,
    onClearDay: (LocalDate) -> Unit
) {
    var editingDate by remember { mutableStateOf<LocalDate?>(null) }

    val calendarDates = remember(period?.startDate, period?.endDate) {
        if (period == null) emptyList()
        else buildList {
            var cursor = period.startDate
            while (!cursor.isAfter(period.endDate)) {
                add(cursor)
                cursor = cursor.plusDays(1)
            }
        }
    }
    val dayMap = remember(days) { days.associateBy { it.date } }
    var selectedFilter by remember { mutableStateOf<String>("ALL") }
    val filteredDates = remember(calendarDates, dayMap, selectedFilter, company.employmentStartDate) {
        when (selectedFilter) {
            "PRESENT" -> calendarDates.filter { dayMap[it]?.status == AttendanceStatus.PRESENT }
            "ABSENT" -> calendarDates.filter { dayMap[it]?.status == AttendanceStatus.ABSENT }
            "LEAVE" -> calendarDates.filter { dayMap[it]?.status == AttendanceStatus.LEAVE }
            "REST" -> calendarDates.filter { dayMap[it]?.status == AttendanceStatus.REST }
            "UNRECORDED" -> calendarDates.filter { d ->
                val beforeStart = company.employmentStartDate != null && d.isBefore(company.employmentStartDate)
                !beforeStart && dayMap[d] == null
            }
            else -> calendarDates
        }
    }
    val listState = rememberLazyListState()
    val today = remember { LocalDate.now() }

    LaunchedEffect(scrollToToday, period?.id, filteredDates.size) {
        if (scrollToToday && filteredDates.isNotEmpty() && selectedFilter == "ALL") {
            val idx = filteredDates.indexOf(today)
            if (idx >= 0) {
                listState.scrollToItem(idx)
            }
        }
    }

    Scaffold(
        topBar = {
            if (showBottomNav) {
                CompanyTopBar(
                    companyName = company.name,
                    onSwitchCompany = onSwitchCompany,
                    onOpenBackup = onOpenBackup,
                    onShowAbout = onShowAbout
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text("الحضور والانصراف", style = MaterialTheme.typography.titleMedium)
                            if (period != null) {
                                Text(
                                    text = Formatters.periodRangeText(period.startDate, period.endDate),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldAccent
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NavyPrimary,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            }
        },
        bottomBar = {
            if (showBottomNav) {
                CompanyBottomNav(
                    selectedTab = CompanyTab.ATTENDANCE,
                    onSelectTab = onSelectTab
                )
            }
        }
    ) { innerPadding ->
        if (period == null || statement == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = GoldOnLight,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "مفيش دورة مفتوحة",
                        style = MaterialTheme.typography.titleMedium,
                        color = NavyPrimary
                    )
                    Button(
                        onClick = onStartPeriod,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("ابدأ دورة", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            val isClosed = period.status == PeriodStatus.CLOSED
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showBottomNav) {
                    Surface(
                        color = SurfaceSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "الحضور والانصراف",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = Formatters.periodRangeText(period.startDate, period.endDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = onOpenPeriodsList) {
                                    Text("الدورات")
                                }
                                TextButton(onClick = { onOpenStatement(period.id) }) {
                                    Text("كشف الدورة", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (isClosed) {
                    Surface(
                        color = StatusRestBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "الدورة مقفولة",
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusRestFg,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                // Filter chips for quick scanning
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf(
                        "ALL" to "الكل",
                        "PRESENT" to "حضور",
                        "ABSENT" to "غياب",
                        "LEAVE" to "إجازة",
                        "REST" to "راحة",
                        "UNRECORDED" to "مش مسجل"
                    )
                    filters.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = GoldAccent
                            )
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredDates, key = { it.toString() }) { date ->
                        val beforeStart = company.employmentStartDate != null && date.isBefore(company.employmentStartDate)
                        val day = dayMap[date]
                        val isToday = date == today

                        AttendanceDayRow(
                            date = date,
                            day = day,
                            standardHoursPerDay = settings.standardHoursPerDay,
                            beforeEmploymentStart = beforeStart,
                            isToday = isToday,
                            readOnly = isClosed || beforeStart,
                            onClick = {
                                if (!isClosed && !beforeStart) {
                                    editingDate = date
                                }
                            }
                        )
                    }
                }

                // Sticky summary bar
                Surface(
                    color = NavyPrimary,
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MiniStat("حضور", "${statement.presentDays}", Color.White)
                            MiniStat("غياب", "${statement.absentDays}", Color(0xFFFFB4AB))
                            MiniStat("إجازة", "${statement.leaveDays}", Color(0xFFADC6FF))
                            MiniStat("إضافي", Formatters.hours(statement.totalOvertimeHours), GoldAccent)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "الصافي المتوقع",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                text = Formatters.moneyWithCurrency(statement.netPay, statement.currency),
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    val targetDate = editingDate
    if (targetDate != null && period != null) {
        DayEditorSheet(
            company = company,
            settings = settings,
            leaveTypes = leaveTypes,
            date = targetDate,
            existingDay = dayMap[targetDate],
            onDismiss = { editingDate = null },
            onSave = { status, checkIn, checkOut, leaveTypeId, permissionHours, note, voicePath ->
                onSaveDay(
                    targetDate,
                    status,
                    checkIn,
                    checkOut,
                    leaveTypeId,
                    permissionHours,
                    note,
                    voicePath
                ) {
                    editingDate = null
                }
            },
            onClear = {
                onClearDay(targetDate)
            }
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun AttendanceDayRow(
    date: LocalDate,
    day: AttendanceDayEntity?,
    standardHoursPerDay: Int,
    beforeEmploymentStart: Boolean,
    isToday: Boolean,
    readOnly: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isToday) GoldAccent else BorderSubtle
    val bgColor = if (beforeEmploymentStart) StatusUnrecordedBg else MaterialTheme.colorScheme.surface

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isToday) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(enabled = !readOnly, onClick = onClick)
            .testTag("day_row_${date}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Date & weekday
            Column(modifier = Modifier.width(68.dp)) {
                Text(
                    text = Formatters.dateShort(date),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (beforeEmploymentStart) TextMuted else NavyPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = Formatters.arabicDayOfWeek(date.dayOfWeek),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            // Status & times
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (beforeEmploymentStart) {
                    Text(
                        text = "قبل بداية العمل",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusUnrecordedFg
                    )
                } else if (day == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusUnrecordedFg
                        )
                        Text(
                            text = "مش مسجل",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusUnrecordedFg
                        )
                    }
                } else {
                    val (chipFg, chipBg) = when (day.status) {
                        AttendanceStatus.PRESENT -> StatusPresentFg to StatusPresentBg
                        AttendanceStatus.ABSENT -> StatusAbsentFg to StatusAbsentBg
                        AttendanceStatus.LEAVE -> StatusLeaveFg to StatusLeaveBg
                        AttendanceStatus.REST -> StatusRestFg to StatusRestBg
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(color = chipBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = Formatters.attendanceStatusLabel(day.status),
                                style = MaterialTheme.typography.labelSmall,
                                color = chipFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (!day.voiceNotePath.isNullOrBlank()) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "ملاحظة صوتية",
                                tint = NavySurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (day.status == AttendanceStatus.PRESENT && day.checkInMinutes != null && day.checkOutMinutes != null) {
                        Text(
                            text = "${Formatters.timeMinutes(day.checkInMinutes)} - ${Formatters.timeMinutes(day.checkOutMinutes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }

            // Hours & overtime
            if (!beforeEmploymentStart && day != null && day.status == AttendanceStatus.PRESENT) {
                val metrics = PayrollCalculator.computeDailyWorkMetrics(day, standardHoursPerDay)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${Formatters.hours(metrics.workedHours)} س",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (metrics.overtimeHours > BigDecimal.ZERO) {
                        Text(
                            text = "+${Formatters.hours(metrics.overtimeHours)} إضافي",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldOnLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// S10: Day Editor Bottom Sheet (full height)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayEditorSheet(
    company: CompanyEntity,
    settings: CompanySettingsEntity,
    leaveTypes: List<LeaveTypeEntity>,
    date: LocalDate,
    existingDay: AttendanceDayEntity?,
    onDismiss: () -> Unit,
    onSave: (
        status: AttendanceStatus,
        checkInMinutes: Int?,
        checkOutMinutes: Int?,
        leaveTypeId: Long?,
        permissionHours: BigDecimal,
        note: String?,
        voiceNotePath: String?
    ) -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultStatus = remember(date, settings.restDayOfWeek) {
        if (date.dayOfWeek.value == settings.restDayOfWeek) AttendanceStatus.REST else AttendanceStatus.PRESENT
    }

    var status by remember(date, existingDay) {
        mutableStateOf(existingDay?.status ?: defaultStatus)
    }
    var checkInMinutes by remember(date, existingDay) { mutableStateOf(existingDay?.checkInMinutes) }
    var checkOutMinutes by remember(date, existingDay) { mutableStateOf(existingDay?.checkOutMinutes) }
    var selectedLeaveTypeId by remember(date, existingDay, leaveTypes) {
        mutableStateOf(existingDay?.leaveTypeId ?: leaveTypes.firstOrNull()?.id)
    }
    var permissionText by remember(date, existingDay) {
        mutableStateOf(
            if (existingDay != null && existingDay.permissionHours > BigDecimal.ZERO) {
                Formatters.preciseHours(existingDay.permissionHours)
            } else {
                "0"
            }
        )
    }
    var note by remember(date, existingDay) { mutableStateOf(existingDay?.note ?: "") }
    val initialVoicePath = existingDay?.voiceNotePath
    var voiceNotePath by remember(date, existingDay) { mutableStateOf(initialVoicePath) }
    val tempRecordings = remember(date, existingDay) { mutableSetOf<String>() }

    val voiceManager = remember(context) { VoiceNoteManager(context) }
    val greetingSpeaker = remember(context) { GreetingSpeaker(context) }
    var greetingBanner by remember(date) { mutableStateOf<String?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var audioMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(tempRecordings) {
        onDispose {
            voiceManager.release()
            greetingSpeaker.shutdown()
            tempRecordings.forEach { voiceManager.deleteFile(it) }
            tempRecordings.clear()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1000)
                recordingSeconds++
                if (recordingSeconds >= 60) {
                    val file = voiceManager.stopRecording()
                    isRecording = false
                    if (file != null) {
                        voiceNotePath?.takeIf { it in tempRecordings }?.let {
                            voiceManager.deleteFile(it)
                            tempRecordings.remove(it)
                        }
                        tempRecordings.add(file.absolutePath)
                        voiceNotePath = file.absolutePath
                    }
                }
            }
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                voiceManager.startRecording(company.id, date)
                isRecording = true
                audioMessage = null
            } catch (_: Exception) {
                audioMessage = "تعذر بدء التسجيل الصوتي"
            }
        } else {
            audioMessage = "اسمح بصلاحية الميكروفون عشان تسجل ملاحظة صوتية"
        }
    }

    val permissionHours = remember(permissionText) {
        Formatters.parseDecimalOrZero(permissionText).max(BigDecimal.ZERO).coerceAtMost(BigDecimal("24.00"))
    }

    val previewMetrics = remember(status, checkInMinutes, checkOutMinutes, settings.standardHoursPerDay) {
        PayrollCalculator.computeDailyWorkMetrics(
            AttendanceDayEntity(
                companyId = company.id,
                date = date,
                status = status,
                checkInMinutes = checkInMinutes,
                checkOutMinutes = checkOutMinutes
            ),
            settings.standardHoursPerDay
        )
    }

    val halfTimesWarning = status == AttendanceStatus.PRESENT &&
        ((checkInMinutes == null) != (checkOutMinutes == null))
    val permissionExceedsWorkedWarning = status == AttendanceStatus.PRESENT &&
        checkInMinutes != null &&
        checkOutMinutes != null &&
        permissionHours > previewMetrics.workedHours

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = Formatters.dateWithWeekday(date),
                style = MaterialTheme.typography.headlineSmall,
                color = NavyPrimary
            )

            // 4 Status segmented buttons
            val statuses = listOf(
                AttendanceStatus.PRESENT to "حضور",
                AttendanceStatus.ABSENT to "غياب بدون إذن",
                AttendanceStatus.LEAVE to "إجازة بإذن",
                AttendanceStatus.REST to "راحة"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    statuses.take(2).forEach { (st, label) ->
                        StatusChoiceButton(
                            label = label,
                            selected = status == st,
                            onClick = { status = st },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_btn_${st.name}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    statuses.drop(2).forEach { (st, label) ->
                        StatusChoiceButton(
                            label = label,
                            selected = status == st,
                            onClick = { status = st },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_btn_${st.name}")
                        )
                    }
                }
            }

            if (status == AttendanceStatus.PRESENT) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimeFieldBox(
                                label = "وقت الحضور",
                                minutes = checkInMinutes,
                                onPick = {
                                    val initMin = checkInMinutes ?: (8 * 60)
                                    TimePickerDialog(
                                        context,
                                        { _, h, m -> checkInMinutes = h * 60 + m },
                                        initMin / 60,
                                        initMin % 60,
                                        true
                                    ).show()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TimeFieldBox(
                                label = "وقت الانصراف",
                                minutes = checkOutMinutes,
                                onPick = {
                                    val initMin = checkOutMinutes ?: (16 * 60)
                                    TimePickerDialog(
                                        context,
                                        { _, h, m -> checkOutMinutes = h * 60 + m },
                                        initMin / 60,
                                        initMin % 60,
                                        true
                                    ).show()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val now = LocalTime.now()
                                    checkInMinutes = now.hour * 60 + now.minute
                                    greetingBanner = "نورت ي مدير"
                                    greetingSpeaker.speak("نورت يا مدير")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stamp_checkin_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("بصمة حضور")
                            }
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val now = LocalTime.now()
                                    checkOutMinutes = now.hour * 60 + now.minute
                                    greetingBanner = "مع السلامه ي مدير"
                                    greetingSpeaker.speak("مع السلامة يا مدير")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stamp_checkout_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("بصمة انصراف")
                            }
                        }

                        if (greetingBanner != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = NavyPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stamp_greeting_banner")
                            ) {
                                Text(
                                    text = greetingBanner!!,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GoldAccent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = BorderSubtle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "عدد الساعات: ${Formatters.hours(previewMetrics.workedHours)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = NavyPrimary
                            )
                            Text(
                                text = "إضافي الساعات: ${Formatters.hours(previewMetrics.overtimeHours)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldOnLight
                            )
                        }
                    }
                }
            }

            if (status == AttendanceStatus.LEAVE) {
                var leaveDropdownExpanded by remember { mutableStateOf(false) }
                val selectedLeave = leaveTypes.firstOrNull { it.id == selectedLeaveTypeId } ?: leaveTypes.firstOrNull()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("نوع الإجازة", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                        Box {
                            OutlinedButton(
                                onClick = { leaveDropdownExpanded = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(selectedLeave?.name ?: "اختر نوع الإجازة")
                                    Icon(Icons.Default.ExpandMore, contentDescription = null)
                                }
                            }
                            DropdownMenu(
                                expanded = leaveDropdownExpanded,
                                onDismissRequest = { leaveDropdownExpanded = false }
                            ) {
                                leaveTypes.forEach { lt ->
                                    DropdownMenuItem(
                                        text = { Text(lt.name) },
                                        onClick = {
                                            selectedLeaveTypeId = lt.id
                                            leaveDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (selectedLeave != null) {
                            Text(
                                text = if (selectedLeave.isPaid) {
                                    "مدفوعة، مفيش خصم"
                                } else {
                                    "هيتخصم ${Formatters.moneyWithCurrency(selectedLeave.deductionPerDay, company.currency)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selectedLeave.isPaid) StatusPresentFg else StatusAbsentFg,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Permission hours
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("ساعات الإذن", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                OutlinedTextField(
                    value = permissionText,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(",", ".")
                        if (cleaned.count { it == '.' } <= 1 && cleaned.all { it.isDigit() || it == '.' }) {
                            permissionText = cleaned
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permission_hours_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Text(
                    text = "الإذن بيتخصم ومش بيغيّر ساعات اليوم",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            // Notes
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("ملاحظات", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_note_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Voice Note section (ملاحظة صوتية قصيرة محفوظة محلياً)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ملاحظة صوتية",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (isRecording) {
                                    val file = voiceManager.stopRecording()
                                    isRecording = false
                                    if (file != null) {
                                        voiceNotePath?.takeIf { it in tempRecordings }?.let {
                                            voiceManager.deleteFile(it)
                                            tempRecordings.remove(it)
                                        }
                                        tempRecordings.add(file.absolutePath)
                                        voiceNotePath = file.absolutePath
                                    }
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        try {
                                            voiceManager.startRecording(company.id, date)
                                            isRecording = true
                                            audioMessage = null
                                        } catch (_: Exception) {
                                            audioMessage = "تعذر بدء التسجيل الصوتي"
                                        }
                                    } else {
                                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) StatusAbsentFg else NavySurface,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_record_button")
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRecording) {
                                    "إيقاف (${String.format("%02d:%02d", recordingSeconds / 60, recordingSeconds % 60)})"
                                } else {
                                    "تسجيل ملاحظة صوتية"
                                }
                            )
                        }
                    }

                    if (!voiceNotePath.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (isPlaying) {
                                        voiceManager.stopPlayback()
                                        isPlaying = false
                                    } else {
                                        isPlaying = true
                                        voiceManager.startPlayback(
                                            filePath = voiceNotePath!!,
                                            onCompletion = { isPlaying = false },
                                            onError = {
                                                isPlaying = false
                                                audioMessage = "تعذر تشغيل الملاحظة الصوتية"
                                            }
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("voice_play_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isPlaying) "إيقاف التشغيل" else "تشغيل الملاحظة")
                            }

                            IconButton(
                                onClick = {
                                    voiceManager.stopPlayback()
                                    isPlaying = false
                                    val current = voiceNotePath
                                    if (current != null && current in tempRecordings) {
                                        voiceManager.deleteFile(current)
                                        tempRecordings.remove(current)
                                    }
                                    voiceNotePath = null
                                },
                                modifier = Modifier.testTag("voice_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "حذف الملاحظة الصوتية",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    if (audioMessage != null) {
                        Text(
                            text = audioMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAbsentFg
                        )
                    }
                }
            }

            // Inline non-blocking warnings
            if (halfTimesWarning) {
                WarningBanner("كمّل وقت الحضور والانصراف أو سيب الاتنين فاضيين")
            }
            if (permissionExceedsWorkedWarning) {
                WarningBanner("ساعات الإذن أكتر من ساعات اليوم")
            }

            // Action buttons
            Button(
                onClick = {
                    if (isRecording) {
                        val file = voiceManager.stopRecording()
                        isRecording = false
                        if (file != null) {
                            tempRecordings.add(file.absolutePath)
                            voiceNotePath = file.absolutePath
                        }
                    }
                    voiceManager.stopPlayback()
                    val finalPath = voiceNotePath
                    if (initialVoicePath != null && initialVoicePath != finalPath) {
                        voiceManager.deleteFile(initialVoicePath)
                    }
                    if (finalPath != null) {
                        tempRecordings.remove(finalPath)
                    }
                    tempRecordings.forEach { voiceManager.deleteFile(it) }
                    tempRecordings.clear()
                    onSave(
                        status,
                        checkInMinutes,
                        checkOutMinutes,
                        if (status == AttendanceStatus.LEAVE) selectedLeaveTypeId else null,
                        permissionHours,
                        note,
                        finalPath
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_day_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("حفظ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        voiceManager.stopPlayback()
                        initialVoicePath?.let { voiceManager.deleteFile(it) }
                        tempRecordings.forEach { voiceManager.deleteFile(it) }
                        tempRecordings.clear()
                        checkInMinutes = null
                        checkOutMinutes = null
                        selectedLeaveTypeId = leaveTypes.firstOrNull()?.id
                        permissionText = "0"
                        note = ""
                        voiceNotePath = null
                        status = defaultStatus
                        onClear()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("clear_day_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("مسح اليوم")
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cancel_day_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("إلغاء")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) NavyPrimary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) NavyPrimary else BorderSubtle)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) GoldAccent else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TimeFieldBox(
    label: String,
    minutes: Int?,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onPick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderSubtle),
        color = SurfaceSoft
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.AccessTime, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(16.dp))
                Text(
                    text = minutes?.let { Formatters.timeMinutes(it) } ?: "--:--",
                    style = MaterialTheme.typography.titleSmall,
                    color = NavyPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WarningBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = GoldContainer,
        border = BorderStroke(1.dp, GoldAccent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = GoldOnLight, modifier = Modifier.size(18.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
        }
    }
}
