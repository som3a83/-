package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import com.example.domain.Formatters
import com.example.domain.PayrollCalculator
import com.example.domain.PeriodStatement
import com.example.domain.PeriodStatus
import com.example.ui.ActiveCompanyState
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
import com.example.ui.theme.SurfaceSoft
import com.example.ui.theme.TextMuted
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class CompanyTab {
    ATTENDANCE,
    SALARY,
    SETTINGS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyTopBar(
    companyName: String,
    onSwitchCompany: () -> Unit,
    onOpenBackup: () -> Unit,
    onShowAbout: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Text(
                text = companyName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleLarge
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = NavyPrimary,
            titleContentColor = Color.White,
            actionIconContentColor = Color.White
        ),
        actions = {
            TextButton(
                onClick = onSwitchCompany,
                colors = ButtonDefaults.textButtonColors(contentColor = GoldAccent),
                modifier = Modifier.testTag("switch_company_button")
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "شركاتي",
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "القائمة")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("النسخ الاحتياطي") },
                        onClick = {
                            menuExpanded = false
                            onOpenBackup()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("عن التطبيق") },
                        onClick = {
                            menuExpanded = false
                            onShowAbout()
                        }
                    )
                }
            }
        }
    )
}

@Composable
fun CompanyBottomNav(
    selectedTab: CompanyTab,
    onSelectTab: (CompanyTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == CompanyTab.ATTENDANCE,
            onClick = { onSelectTab(CompanyTab.ATTENDANCE) },
            icon = { Icon(Icons.Default.EventNote, contentDescription = "الحضور") },
            label = { Text("الحضور") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NavyPrimary,
                selectedTextColor = NavyPrimary,
                indicatorColor = GoldContainer
            ),
            modifier = Modifier.testTag("nav_attendance")
        )
        NavigationBarItem(
            selected = selectedTab == CompanyTab.SALARY,
            onClick = { onSelectTab(CompanyTab.SALARY) },
            icon = { Icon(Icons.Default.Payments, contentDescription = "المرتب") },
            label = { Text("المرتب") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NavyPrimary,
                selectedTextColor = NavyPrimary,
                indicatorColor = GoldContainer
            ),
            modifier = Modifier.testTag("nav_salary")
        )
        NavigationBarItem(
            selected = selectedTab == CompanyTab.SETTINGS,
            onClick = { onSelectTab(CompanyTab.SETTINGS) },
            icon = { Icon(Icons.Default.Settings, contentDescription = "الإعدادات") },
            label = { Text("الإعدادات") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NavyPrimary,
                selectedTextColor = NavyPrimary,
                indicatorColor = GoldContainer
            ),
            modifier = Modifier.testTag("nav_settings")
        )
    }
}

// S4: Company Dashboard (الشركة)
@Composable
fun CompanyDashboardScreen(
    state: ActiveCompanyState,
    onSwitchCompany: () -> Unit,
    onSelectTab: (CompanyTab) -> Unit,
    onOpenBackup: () -> Unit,
    onShowAbout: () -> Unit,
    onStartPeriod: (Long) -> Unit,
    onCloseAndStartNext: (Long) -> Unit,
    onRecordToday: (Long) -> Unit,
    onOpenStatement: (Long) -> Unit,
    onOpenPeriodsList: () -> Unit
) {
    val company = state.company ?: return
    val openPeriod = state.openPeriod
    val statement = state.openPeriodStatement
    val today = remember { LocalDate.now() }
    val periodEnded = openPeriod != null && today.isAfter(openPeriod.endDate)

    Scaffold(
        topBar = {
            CompanyTopBar(
                companyName = company.name,
                onSwitchCompany = onSwitchCompany,
                onOpenBackup = onOpenBackup,
                onShowAbout = onShowAbout
            )
        },
        bottomBar = {
            CompanyBottomNav(
                selectedTab = CompanyTab.SALARY,
                onSelectTab = onSelectTab
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (periodEnded) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GoldContainer,
                    border = BorderStroke(1.dp, GoldAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "الدورة دي خلصت. اقفلها وابدأ دورة جديدة",
                            style = MaterialTheme.typography.titleSmall,
                            color = NavyPrimary
                        )
                        Button(
                            onClick = { onCloseAndStartNext(company.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = NavyPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("إقفال وبدء دورة جديدة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (openPeriod == null || statement == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = GoldOnLight,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "مفيش دورة مفتوحة",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                        Button(
                            onClick = { onStartPeriod(company.id) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_period_button")
                        ) {
                            Text("ابدأ دورة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Formatters.periodRangeText(openPeriod.startDate, openPeriod.endDate),
                                style = MaterialTheme.typography.titleSmall,
                                color = NavyPrimary
                            )
                            Surface(
                                color = SurfaceSoft,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "أيام الدورة ${statement.periodDaysCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NavySurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // 2x2 grid of counters
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CounterBox(
                                label = "أيام الحضور",
                                value = "${statement.presentDays}",
                                fg = StatusPresentFg,
                                bg = StatusPresentBg,
                                modifier = Modifier.weight(1f)
                            )
                            CounterBox(
                                label = "أيام غياب بدون إذن",
                                value = "${statement.absentDays}",
                                fg = StatusAbsentFg,
                                bg = StatusAbsentBg,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CounterBox(
                                label = "أيام إجازة بإذن",
                                value = "${statement.leaveDays}",
                                fg = StatusLeaveFg,
                                bg = StatusLeaveBg,
                                modifier = Modifier.weight(1f)
                            )
                            CounterBox(
                                label = "إجمالي ساعات الإضافي",
                                value = Formatters.hours(statement.totalOvertimeHours),
                                fg = GoldOnLight,
                                bg = GoldContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Recorded days & visual breakdown bar
                        val recordedDays = statement.presentDays + statement.absentDays + statement.leaveDays + statement.restDays
                        val totalDays = statement.periodDaysCount.coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "الأيام المسجلة: $recordedDays من ${statement.periodDaysCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                                Text(
                                    text = "الراحة: ${statement.restDays}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SurfaceSoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (statement.presentDays > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(statement.presentDays.toFloat())
                                                .fillMaxHeight()
                                                .background(StatusPresentFg)
                                        )
                                    }
                                    if (statement.absentDays > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(statement.absentDays.toFloat())
                                                .fillMaxHeight()
                                                .background(StatusAbsentFg)
                                        )
                                    }
                                    if (statement.leaveDays > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(statement.leaveDays.toFloat())
                                                .fillMaxHeight()
                                                .background(StatusLeaveFg)
                                        )
                                    }
                                    if (statement.restDays > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(statement.restDays.toFloat())
                                                .fillMaxHeight()
                                                .background(StatusRestFg)
                                        )
                                    }
                                    val unrecorded = (totalDays - recordedDays).coerceAtLeast(0)
                                    if (unrecorded > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(unrecorded.toFloat())
                                                .fillMaxHeight()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Net Banner
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NavyPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "صافي المرتب المتوقع",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = Formatters.moneyWithCurrency(statement.netPay, statement.currency),
                                style = MaterialTheme.typography.headlineMedium,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "إجمالي المستحقات",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = Formatters.moneyWithCurrency(statement.totalEarnings, statement.currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "إجمالي الاستقطاعات",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = Formatters.moneyWithCurrency(statement.totalDeductions, statement.currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Two large action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onRecordToday(openPeriod.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("record_today_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تسجيل اليوم", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onOpenStatement(openPeriod.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("period_statement_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, NavyPrimary)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("كشف الدورة", fontWeight = FontWeight.Bold)
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenPeriodsList,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("all_periods_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("الدورات")
            }
        }
    }
}

@Composable
private fun CounterBox(
    label: String,
    value: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = fg,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.9f),
                maxLines = 2
            )
        }
    }
}

// S7: Periods Screen (الدورات)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodsScreen(
    company: CompanyEntity,
    settings: CompanySettingsEntity,
    leaveTypes: List<LeaveTypeEntity>,
    periods: List<PayPeriodEntity>,
    periodDaysProvider: @Composable (PayPeriodEntity) -> List<com.example.data.local.AttendanceDayEntity>,
    onBack: () -> Unit,
    onOpenPeriod: (PayPeriodEntity) -> Unit,
    onCreateNextPeriod: (closeOpenFirst: Boolean, onOpenExists: () -> Unit) -> Unit
) {
    var showConfirmCloseOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الدورات") },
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Button(
                onClick = {
                    onCreateNextPeriod(false) {
                        showConfirmCloseOpen = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(50.dp)
                    .testTag("new_period_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("دورة جديدة", fontWeight = FontWeight.Bold)
            }

            if (periods.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("مفيش دورات لسه", color = TextMuted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(periods, key = { it.id }) { period ->
                        val days = periodDaysProvider(period)
                        val st = remember(period, days, settings, leaveTypes) {
                            PayrollCalculator.computeStatement(company, settings, period, days, leaveTypes)
                        }
                        val isOpen = period.status == PeriodStatus.OPEN
                        Card(
                            onClick = { onOpenPeriod(period) },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (isOpen) GoldAccent else BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("period_card_${period.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = Formatters.periodRangeText(period.startDate, period.endDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = NavyPrimary
                                    )
                                    Surface(
                                        color = if (isOpen) StatusPresentBg else StatusRestBg,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (isOpen) "مفتوحة" else "مقفولة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOpen) StatusPresentFg else StatusRestFg,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "أيام الدورة: ${st.periodDaysCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                    Text(
                                        text = Formatters.moneyWithCurrency(st.netPay, st.currency),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = NavyPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (!isOpen && period.closedAt != null) {
                                    val closedDate = Instant.ofEpochMilli(period.closedAt)
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    Text(
                                        text = "اتقفلت يوم ${Formatters.dateFull(closedDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmCloseOpen) {
        AlertDialog(
            onDismissRequest = { showConfirmCloseOpen = false },
            title = { Text("فيه دورة مفتوحة حالياً") },
            text = { Text("لازم تقفل الدورة المفتوحة قبل ما تبدأ دورة جديدة. نقفلها ونبدأ الجديدة؟") },
            confirmButton = {
                Button(onClick = {
                    showConfirmCloseOpen = false
                    onCreateNextPeriod(true) {}
                }) {
                    Text("إقفال وبدء الجديدة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCloseOpen = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

// S8: Period Statement Screen (كشف الدورة)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodStatementScreen(
    statement: PeriodStatement,
    onBack: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onExportCsv: () -> Unit,
    onClosePeriod: () -> Unit,
    onReopenPeriod: () -> Unit
) {
    var showReopenDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("كشف الدورة") },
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header block (navy)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NavyPrimary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "كشف المرتب والحضور",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                        if (statement.status == PeriodStatus.CLOSED) {
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "مقفولة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    val empLine = listOfNotNull(
                        statement.jobTitle?.takeIf { it.isNotBlank() },
                        statement.employeeCode?.takeIf { it.isNotBlank() }?.let { "كود: $it" },
                        statement.department?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (empLine.isNotEmpty()) {
                        Text(
                            text = empLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Text(
                        text = "${Formatters.periodRangeText(statement.startDate, statement.endDate)}  •  أيام الدورة ${statement.periodDaysCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = statement.companyName,
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldAccent
                    )
                }
            }

            // Attendance summary block (2 columns)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SummaryPairRow(
                        "أيام الحضور", "${statement.presentDays}",
                        "أيام غياب بدون إذن", "${statement.absentDays}"
                    )
                    SummaryPairRow(
                        "أيام إجازة بإذن", "${statement.leaveDays}",
                        "أيام الراحة", "${statement.restDays}"
                    )
                    SummaryPairRow(
                        "إجمالي ساعات العمل", Formatters.hours(statement.totalWorkedHours),
                        "إجمالي ساعات الإضافي", Formatters.hours(statement.totalOvertimeHours)
                    )
                    SummaryPairRow(
                        "إجمالي ساعات الإذن", Formatters.hours(statement.totalPermissionHours),
                        "أيام الدورة", "${statement.periodDaysCount}"
                    )
                }
            }

            // Earnings block
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "المستحقات",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                    StatementLine("المرتب الأساسي", Formatters.money(statement.basicSalary))
                    StatementLine("بدل اللبن", Formatters.money(statement.foodAllowance))
                    if (statement.transportAllowance > BigDecimal.ZERO) {
                        StatementLine("بدل المواصلات", Formatters.money(statement.transportAllowance))
                    }
                    StatementLine("الحافز المتغير", Formatters.money(statement.incentive))
                    StatementLine(
                        "أجر الإضافي (${Formatters.hours(statement.totalOvertimeHours)})",
                        Formatters.money(statement.overtimePay)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    StatementLine(
                        "إجمالي المستحقات",
                        Formatters.moneyWithCurrency(statement.totalEarnings, statement.currency),
                        bold = true
                    )
                }
            }

            // Deductions block
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "الاستقطاعات",
                        style = MaterialTheme.typography.titleSmall,
                        color = StatusAbsentFg
                    )
                    StatementLine(
                        "خصم غياب بدون إذن (${statement.absentDays})",
                        Formatters.money(statement.absenceDeduction)
                    )
                    StatementLine(
                        "خصم الإجازة بإذن (${statement.leaveDays})",
                        Formatters.money(statement.leaveDeduction)
                    )
                    StatementLine(
                        "خصم الإذن (${Formatters.hours(statement.totalPermissionHours)})",
                        Formatters.money(statement.permissionDeduction)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    StatementLine(
                        "إجمالي الاستقطاعات",
                        Formatters.moneyWithCurrency(statement.totalDeductions, statement.currency),
                        bold = true
                    )
                }
            }

            // Net banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NavyPrimary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "صافي المرتب المتوقع",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = Formatters.moneyWithCurrency(statement.netPay, statement.currency),
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "الصافي = إجمالي المستحقات − إجمالي الاستقطاعات.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )

            // Action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onExportPdf,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_button"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تصدير PDF", fontSize = 11.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportExcel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_excel_button"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تصدير Excel", fontSize = 11.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_csv_button"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تصدير CSV", fontSize = 11.sp, maxLines = 1)
                }
            }

            if (statement.status == PeriodStatus.OPEN) {
                Button(
                    onClick = onClosePeriod,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("close_period_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إقفال الدورة", fontWeight = FontWeight.Bold)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = StatusRestBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "مقفولة",
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusRestFg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    TextButton(
                        onClick = { showReopenDialog = true },
                        modifier = Modifier.testTag("reopen_period_button")
                    ) {
                        Text("إعادة فتح", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showReopenDialog) {
        AlertDialog(
            onDismissRequest = { showReopenDialog = false },
            title = { Text("إعادة فتح الدورة") },
            text = { Text("إعادة الفتح هتخلي الكشف يتأثر بأي تعديل في الإعدادات. متأكد؟") },
            confirmButton = {
                Button(onClick = {
                    showReopenDialog = false
                    onReopenPeriod()
                }) {
                    Text("إعادة فتح")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReopenDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun SummaryPairRow(
    label1: String,
    val1: String,
    label2: String,
    val2: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label1, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Text(val1, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label2, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Text(val2, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
        }
    }
}

@Composable
private fun StatementLine(
    label: String,
    amount: String,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) NavyPrimary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = amount,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = if (bold) NavyPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}
