package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.domain.EndMonthMode
import com.example.domain.Formatters
import com.example.domain.PayrollCalculator
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SurfaceSoft
import com.example.ui.theme.TextMuted
import java.math.BigDecimal
import java.math.RoundingMode

// S5: Company Settings Screen (إعدادات المرتب)
@Composable
fun CompanySettingsScreen(
    company: CompanyEntity,
    settings: CompanySettingsEntity,
    showOnboardingHint: Boolean,
    onDismissHint: () -> Unit,
    onUpdateSettings: (CompanySettingsEntity) -> Unit,
    onOpenLeaveTypes: () -> Unit,
    onEditCompanyProfile: () -> Unit,
    onSwitchCompany: () -> Unit,
    onSelectTab: (CompanyTab) -> Unit,
    onOpenBackup: () -> Unit,
    onShowAbout: () -> Unit
) {
    val derivedOvertimeRate = remember(settings.basicSalary, settings.standardHoursPerDay) {
        PayrollCalculator.computeDerivedOvertimeHourlyRate(
            settings.basicSalary,
            settings.standardHoursPerDay
        )
    }

    Scaffold(
        topBar = {
            CompanyTopBar(
                companyName = "إعدادات المرتب - ${company.name}",
                onSwitchCompany = onSwitchCompany,
                onOpenBackup = onOpenBackup,
                onShowAbout = onShowAbout
            )
        },
        bottomBar = {
            CompanyBottomNav(
                selectedTab = CompanyTab.SETTINGS,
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
            if (showOnboardingHint) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GoldContainer,
                    border = BorderStroke(1.dp, GoldAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ظبط إعدادات المرتب الأول، وبعدها ابدأ تسجيل الحضور",
                            style = MaterialTheme.typography.titleSmall,
                            color = NavyPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissHint) {
                            Text("حسناً")
                        }
                    }
                }
            }

            // Quick link to edit company basic info
            OutlinedButton(
                onClick = onEditCompanyProfile,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تعديل بيانات الشركة (${company.name})")
            }

            // 1. فترة الحساب
            SettingsGroupCard(
                title = "فترة الحساب",
                note = "الدورة بتبدأ يوم البداية من شهر وتنتهي يوم النهاية في الشهر اللي بعده."
            ) {
                IntSettingRow(
                    label = "يوم بداية الدورة",
                    value = settings.periodStartDay,
                    minVal = 1,
                    maxVal = 31,
                    onValidChange = { onUpdateSettings(settings.copy(periodStartDay = it)) },
                    testTag = "setting_period_start_day"
                )
                HorizontalDivider(color = BorderSubtle)
                IntSettingRow(
                    label = "يوم نهاية الدورة",
                    value = settings.periodEndDay,
                    minVal = 1,
                    maxVal = 31,
                    onValidChange = { onUpdateSettings(settings.copy(periodEndDay = it)) },
                    testTag = "setting_period_end_day"
                )
                HorizontalDivider(color = BorderSubtle)
                DropdownSettingRow(
                    label = "نهاية الدورة في",
                    selectedLabel = if (settings.endMonthMode == EndMonthMode.NEXT_MONTH) "الشهر التالي" else "نفس الشهر",
                    options = listOf(
                        EndMonthMode.NEXT_MONTH to "الشهر التالي",
                        EndMonthMode.SAME_MONTH to "نفس الشهر"
                    ),
                    onSelect = { mode -> onUpdateSettings(settings.copy(endMonthMode = mode)) }
                )
            }

            // 2. المستحقات
            SettingsGroupCard(
                title = "المستحقات",
                note = "المرتب الأساسي والبدلات والحافز بيتضافوا في المستحقات كل دورة."
            ) {
                DecimalSettingRow(
                    label = "المرتب الأساسي",
                    value = settings.basicSalary,
                    onValidChange = { onUpdateSettings(settings.copy(basicSalary = it)) },
                    testTag = "setting_basic_salary"
                )
                HorizontalDivider(color = BorderSubtle)
                DecimalSettingRow(
                    label = "بدل الأكل",
                    value = settings.foodAllowance,
                    onValidChange = { onUpdateSettings(settings.copy(foodAllowance = it)) },
                    testTag = "setting_food_allowance"
                )
                HorizontalDivider(color = BorderSubtle)
                DecimalSettingRow(
                    label = "بدل المواصلات",
                    value = settings.transportAllowance,
                    onValidChange = { onUpdateSettings(settings.copy(transportAllowance = it)) },
                    testTag = "setting_transport_allowance"
                )
                HorizontalDivider(color = BorderSubtle)
                DecimalSettingRow(
                    label = "الحافز المتغير",
                    value = settings.incentive,
                    onValidChange = { onUpdateSettings(settings.copy(incentive = it)) },
                    testTag = "setting_incentive"
                )
            }

            // 3. الاستقطاعات
            SettingsGroupCard(
                title = "الاستقطاعات",
                note = "الغياب بدون إذن وساعات الإذن بيتخصموا من إجمالي المستحقات."
            ) {
                DecimalSettingRow(
                    label = "خصم الغياب في اليوم",
                    value = settings.absenceDeductionPerDay,
                    onValidChange = { onUpdateSettings(settings.copy(absenceDeductionPerDay = it)) },
                    testTag = "setting_absence_deduction"
                )
                HorizontalDivider(color = BorderSubtle)
                DecimalSettingRow(
                    label = "سعر ساعة الإذن",
                    value = settings.permissionDeductionPerHour,
                    onValidChange = { onUpdateSettings(settings.copy(permissionDeductionPerHour = it)) },
                    testTag = "setting_permission_rate"
                )
            }

            // 4. الساعات والإضافي
            SettingsGroupCard(
                title = "الساعات والإضافي",
                note = "الساعات الزيادة عن ساعات العمل الأساسية في اليوم بتتحسب إضافي × السعر × المعامل."
            ) {
                IntSettingRow(
                    label = "ساعات العمل الأساسية في اليوم",
                    value = settings.standardHoursPerDay,
                    minVal = 1,
                    maxVal = 24,
                    onValidChange = { onUpdateSettings(settings.copy(standardHoursPerDay = it)) },
                    testTag = "setting_standard_hours"
                )
                HorizontalDivider(color = BorderSubtle)
                DecimalSettingRow(
                    label = "سعر ساعة الإضافي",
                    value = settings.overtimeHourlyRate,
                    onValidChange = { onUpdateSettings(settings.copy(overtimeHourlyRate = it)) },
                    testTag = "setting_overtime_rate"
                )
                HorizontalDivider(color = BorderSubtle)
                DecimalSettingRow(
                    label = "معامل الإضافي",
                    value = settings.overtimeMultiplier,
                    onValidChange = { onUpdateSettings(settings.copy(overtimeMultiplier = it)) },
                    testTag = "setting_overtime_multiplier"
                )
                HorizontalDivider(color = BorderSubtle)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سعر ساعة الإضافي المحسوب",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Formatters.moneyWithCurrency(derivedOvertimeRate, company.currency),
                            style = MaterialTheme.typography.titleSmall,
                            color = NavyPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                onUpdateSettings(settings.copy(overtimeHourlyRate = derivedOvertimeRate))
                            },
                            modifier = Modifier.testTag("use_derived_overtime_button")
                        ) {
                            Text("استخدم الرقم ده", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 5. الإجازات
            SettingsGroupCard(
                title = "الإجازات",
                note = "الإجازة المدفوعة مش بتتخصم."
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLeaveTypes() }
                        .padding(vertical = 12.dp)
                        .testTag("open_leave_types_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "أنواع الإجازات",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = TextMuted
                    )
                }
            }

            // 6. الراحة
            SettingsGroupCard(
                title = "الراحة",
                note = "يوم الراحة الأسبوعي بيتملي تلقائي في الدورة لو الاختيار ده شغال."
            ) {
                val weekOptions = (1..7).map { iso -> iso to Formatters.arabicDayOfWeekFromIso(iso) }
                DropdownSettingRow(
                    label = "يوم الراحة الأسبوعي",
                    selectedLabel = Formatters.arabicDayOfWeekFromIso(settings.restDayOfWeek),
                    options = weekOptions,
                    onSelect = { iso -> onUpdateSettings(settings.copy(restDayOfWeek = iso)) }
                )
                HorizontalDivider(color = BorderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "املأ أيام الراحة تلقائيًا في الدورة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.autoFillRestDays,
                        onCheckedChange = { checked ->
                            onUpdateSettings(settings.copy(autoFillRestDays = checked))
                        },
                        modifier = Modifier.testTag("autofill_rest_switch")
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    note: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NavyPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = SurfaceSoft,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun IntSettingRow(
    label: String,
    value: Int,
    minVal: Int,
    maxVal: Int,
    onValidChange: (Int) -> Unit,
    testTag: String
) {
    var isFocused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(value.toString()) }
    LaunchedEffect(value, isFocused) {
        if (!isFocused && text.toIntOrNull() != value) {
            text = value.toString()
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() }
                text = filtered
                val parsed = filtered.toIntOrNull()
                if (parsed != null && parsed in minVal..maxVal) {
                    onValidChange(parsed)
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center),
            modifier = Modifier
                .width(116.dp)
                .onFocusChanged { focusState ->
                    isFocused = focusState.isFocused
                    if (!focusState.isFocused) {
                        text = value.toString()
                    }
                }
                .testTag(testTag),
            shape = RoundedCornerShape(10.dp)
        )
    }
}

@Composable
private fun DecimalSettingRow(
    label: String,
    value: BigDecimal,
    onValidChange: (BigDecimal) -> Unit,
    testTag: String
) {
    var isFocused by remember { mutableStateOf(false) }
    var text by remember {
        mutableStateOf(Formatters.money(value))
    }
    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            val parsed = text.toBigDecimalOrNull()
            if (parsed == null || parsed.compareTo(value) != 0) {
                text = Formatters.money(value)
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val cleaned = raw.replace(",", ".")
                if (cleaned.count { it == '.' } <= 1 && cleaned.all { it.isDigit() || it == '.' }) {
                    text = cleaned
                    val bd = cleaned.toBigDecimalOrNull()
                    if (bd != null && bd >= BigDecimal.ZERO) {
                        onValidChange(bd.setScale(2, RoundingMode.HALF_UP))
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center),
            modifier = Modifier
                .width(126.dp)
                .onFocusChanged { focusState ->
                    isFocused = focusState.isFocused
                    if (!focusState.isFocused) {
                        text = Formatters.money(value)
                    }
                }
                .testTag(testTag),
            shape = RoundedCornerShape(10.dp)
        )
    }
}

@Composable
private fun <T> DropdownSettingRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(selectedLabel, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (value, title) ->
                    DropdownMenuItem(
                        text = { Text(title) },
                        onClick = {
                            expanded = false
                            onSelect(value)
                        }
                    )
                }
            }
        }
    }
}

// S6: Leave Types Screen (أنواع الإجازات)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveTypesScreen(
    currency: String,
    leaveTypes: List<LeaveTypeEntity>,
    onBack: () -> Unit,
    onAddLeaveType: (name: String, isPaid: Boolean, deductionPerDay: BigDecimal) -> Unit,
    onUpdateLeaveType: (existing: LeaveTypeEntity, name: String, isPaid: Boolean, deductionPerDay: BigDecimal) -> Unit,
    onDeleteLeaveType: (Long) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<LeaveTypeEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("أنواع الإجازات") },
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
                    editingItem = null
                    showDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(50.dp)
                    .testTag("add_leave_type_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إضافة نوع إجازة", fontWeight = FontWeight.Bold)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(leaveTypes, key = { it.id }) { lt ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = lt.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = if (lt.isPaid) {
                                        "مدفوعة"
                                    } else {
                                        "غير مدفوعة، خصم ${Formatters.money(lt.deductionPerDay)} $currency في اليوم"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        editingItem = lt
                                        showDialog = true
                                    },
                                    modifier = Modifier.testTag("edit_leave_${lt.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = NavyPrimary)
                                }
                                IconButton(
                                    onClick = { onDeleteLeaveType(lt.id) },
                                    modifier = Modifier.testTag("delete_leave_${lt.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        LeaveTypeDialog(
            existing = editingItem,
            currency = currency,
            onDismiss = { showDialog = false },
            onSave = { name, isPaid, deduction ->
                showDialog = false
                val item = editingItem
                if (item == null) {
                    onAddLeaveType(name, isPaid, deduction)
                } else {
                    onUpdateLeaveType(item, name, isPaid, deduction)
                }
            }
        )
    }
}

@Composable
private fun LeaveTypeDialog(
    existing: LeaveTypeEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (name: String, isPaid: Boolean, deduction: BigDecimal) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var isPaid by remember(existing) { mutableStateOf(existing?.isPaid ?: false) }
    var deductionText by remember(existing) {
        mutableStateOf(
            if (existing != null && !existing.isPaid) Formatters.money(existing.deductionPerDay) else "200.00"
        )
    }
    var nameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة نوع إجازة" else "تعديل نوع الإجازة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = false
                    },
                    label = { Text("الاسم") },
                    singleLine = true,
                    isError = nameError,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("مدفوعة", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = isPaid,
                        onCheckedChange = {
                            isPaid = it
                            if (it) deductionText = "0.00"
                        }
                    )
                }
                if (!isPaid) {
                    OutlinedTextField(
                        value = deductionText,
                        onValueChange = { raw ->
                            val cleaned = raw.replace(",", ".")
                            if (cleaned.count { it == '.' } <= 1 && cleaned.all { it.isDigit() || it == '.' }) {
                                deductionText = cleaned
                            }
                        },
                        label = { Text("خصم اليوم ($currency)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    nameError = true
                } else {
                    val dec = if (isPaid) {
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    } else {
                        Formatters.parseDecimalOrZero(deductionText)
                    }
                    onSave(name, isPaid, dec)
                }
            }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
