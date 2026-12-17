package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanyOverview
import com.example.domain.Formatters
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnLight
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import java.time.LocalDate

// S1: Lock Screen (قفل التطبيق)
@Composable
fun LockScreen(
    failedAttempts: Int,
    onSuppressLock: (Boolean) -> Unit,
    onUnlockSuccess: () -> Unit,
    onUnlockFailure: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricManager = remember(context) { BiometricManager.from(context) }
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val canAuthenticate = remember(biometricManager) {
        biometricManager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometric() {
        if (activity == null) {
            onUnlockSuccess()
            return
        }
        onSuppressLock(true)
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuppressLock(false)
                    onUnlockSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onSuppressLock(false)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onUnlockFailure()
                    }
                }

                override fun onAuthenticationFailed() {
                    onUnlockFailure()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("فتح مرتبي")
            .setSubtitle("استخدم البصمة أو رمز الجهاز للدخول")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(promptInfo)
    }

    BackHandler(enabled = true) {
        // Consume back presses while locked so underlying NavHost cannot mutate
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(24.dp),
            color = NavyPrimary,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NavySurface,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "قفل التطبيق",
                            tint = GoldAccent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Text(
                    text = "مرتبي",
                    style = MaterialTheme.typography.displaySmall,
                    color = GoldAccent
                )
                Text(
                    text = "كشف المرتب والحضور",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (canAuthenticate) {
                    Button(
                        onClick = { launchBiometric() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("unlock_biometric_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldAccent,
                            contentColor = NavyPrimary
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "افتح بالبصمة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (failedAttempts >= 3) {
                        Text(
                            text = "جرّب تاني أو استخدم رمز الجهاز",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GoldAccent,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        text = "البصمة مش متاحة على الجهاز",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onUnlockSuccess,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("unlock_fallback_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldAccent,
                            contentColor = NavyPrimary
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "دخول",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// S2: Companies Screen (شركاتي)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CompaniesScreen(
    companies: List<CompanyOverview>,
    onSelectCompany: (Long) -> Unit,
    onAddCompany: () -> Unit,
    onEditCompany: (Long) -> Unit,
    onDeleteCompany: (Long) -> Unit,
    onOpenBackup: () -> Unit,
    onExportAnnualPdf: (Int) -> Unit,
    onShowAbout: () -> Unit
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CompanyEntity?>(null) }
    var showAnnualDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "شركاتي",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    Box {
                        IconButton(
                            onClick = { overflowExpanded = true },
                            modifier = Modifier.testTag("companies_overflow_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "القائمة")
                        }
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("النسخ الاحتياطي") },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenBackup()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("التقرير السنوي PDF") },
                                onClick = {
                                    overflowExpanded = false
                                    showAnnualDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("عن التطبيق") },
                                onClick = {
                                    overflowExpanded = false
                                    onShowAbout()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddCompany,
                modifier = Modifier.testTag("add_company_fab"),
                containerColor = NavyPrimary,
                contentColor = GoldAccent,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة شركة", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        if (companies.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = GoldContainer,
                        modifier = Modifier.size(80.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Business,
                                contentDescription = null,
                                tint = GoldOnLight,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Text(
                        text = "ابدأ بإضافة شركة عشان تحسب مرتبك",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(companies, key = { it.company.id }) { overview ->
                    val company = overview.company
                    val openPeriod = overview.openPeriod
                    var cardMenuExpanded by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onSelectCompany(company.id) },
                                onLongClick = { cardMenuExpanded = true }
                            )
                            .testTag("company_card_${company.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (company.isActive) GoldAccent else BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                        ) {
                            if (company.isActive) {
                                // Gold right edge in RTL (start edge in RTL layout)
                                Box(
                                    modifier = Modifier
                                        .width(6.dp)
                                        .fillMaxHeight()
                                        .background(GoldAccent)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = company.name,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NavyPrimary
                                        )
                                        if (company.isActive) {
                                            Surface(
                                                color = GoldContainer,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "الشركة الحالية",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = GoldOnLight,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }

                                    Box {
                                        IconButton(
                                            onClick = { cardMenuExpanded = true },
                                            modifier = Modifier.testTag("company_menu_${company.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = "خيارات الشركة",
                                                tint = TextMuted
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = cardMenuExpanded,
                                            onDismissRequest = { cardMenuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("تعديل") },
                                                onClick = {
                                                    cardMenuExpanded = false
                                                    onEditCompany(company.id)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    cardMenuExpanded = false
                                                    deleteTarget = company
                                                }
                                            )
                                        }
                                    }
                                }

                                val codeAndDept = listOfNotNull(
                                    company.employeeCode?.takeIf { it.isNotBlank() }?.let { "كود: $it" },
                                    company.department?.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = codeAndDept.ifEmpty { "العملة: ${company.currency}" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                    if (codeAndDept.isNotEmpty()) {
                                        Text(
                                            text = company.currency,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = NavyPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Text(
                                    text = if (openPeriod != null) {
                                        "الدورة الحالية: ${Formatters.periodRangeText(openPeriod.startDate, openPeriod.endDate)}"
                                    } else {
                                        "مفيش دورة مفتوحة"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (openPeriod != null) NavySurface else TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDeleteCompanyDialog(
            companyName = target.name,
            onDismiss = { deleteTarget = null },
            onConfirmDelete = {
                deleteTarget = null
                onDeleteCompany(target.id)
            }
        )
    }

    if (showAnnualDialog) {
        AnnualYearPickerDialog(
            onDismiss = { showAnnualDialog = false },
            onConfirmYear = { year ->
                showAnnualDialog = false
                onExportAnnualPdf(year)
            }
        )
    }
}

// S3: Company Profile Screen (بيانات الشركة)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyProfileScreen(
    existingCompany: CompanyEntity?,
    onSave: (
        name: String,
        employeeCode: String?,
        department: String?,
        jobTitle: String?,
        currency: String,
        employmentStartDate: LocalDate?
    ) -> Unit,
    onDelete: (Long) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var name by remember(existingCompany?.id) { mutableStateOf(existingCompany?.name ?: "") }
    var employeeCode by remember(existingCompany?.id) { mutableStateOf(existingCompany?.employeeCode ?: "") }
    var department by remember(existingCompany?.id) { mutableStateOf(existingCompany?.department ?: "") }
    var jobTitle by remember(existingCompany?.id) { mutableStateOf(existingCompany?.jobTitle ?: "") }
    var currency by remember(existingCompany?.id) { mutableStateOf(existingCompany?.currency ?: "ج.م") }
    var startDate by remember(existingCompany?.id) { mutableStateOf(existingCompany?.employmentStartDate) }
    var nameError by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("بيانات الشركة") },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LabeledTextField(
                label = "اسم الشركة *",
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) nameError = false
                },
                isError = nameError,
                supportingText = if (nameError) "اسم الشركة مطلوب" else null,
                testTag = "company_name_input"
            )
            LabeledTextField(
                label = "كود الموظف",
                value = employeeCode,
                onValueChange = { employeeCode = it },
                testTag = "company_code_input"
            )
            LabeledTextField(
                label = "القسم",
                value = department,
                onValueChange = { department = it },
                testTag = "company_department_input"
            )
            LabeledTextField(
                label = "المسمى الوظيفي",
                value = jobTitle,
                onValueChange = { jobTitle = it },
                testTag = "company_job_input"
            )
            LabeledTextField(
                label = "العملة",
                value = currency,
                onValueChange = { currency = it },
                testTag = "company_currency_input"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "تاريخ بداية العمل",
                    style = MaterialTheme.typography.titleSmall,
                    color = NavyPrimary
                )
                Surface(
                    onClick = {
                        val init = startDate ?: LocalDate.now()
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> startDate = LocalDate.of(y, m + 1, d) },
                            init.year,
                            init.monthValue - 1,
                            init.dayOfMonth
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = NavyPrimary
                            )
                            Text(
                                text = startDate?.let { Formatters.dateFull(it) } ?: "اختياري (اضغط للاختيار)",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (startDate != null) MaterialTheme.colorScheme.onSurface else TextMuted
                            )
                        }
                        if (startDate != null) {
                            IconButton(onClick = { startDate = null }) {
                                Icon(Icons.Default.Clear, contentDescription = "مسح التاريخ", tint = TextMuted)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                    } else {
                        onSave(name, employeeCode, department, jobTitle, currency, startDate)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_company_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("حفظ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cancel_company_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("إلغاء", style = MaterialTheme.typography.titleMedium)
            }

            if (existingCompany != null) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_company_button"),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف الشركة", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDeleteDialog && existingCompany != null) {
        ConfirmDeleteCompanyDialog(
            companyName = existingCompany.name,
            onDismiss = { showDeleteDialog = false },
            onConfirmDelete = {
                showDeleteDialog = false
                onDelete(existingCompany.id)
            }
        )
    }
}

@Composable
private fun LabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean = false,
    supportingText: String? = null,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = NavyPrimary
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            isError = isError,
            supportingText = supportingText?.let { msg -> { Text(msg) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun ConfirmDeleteCompanyDialog(
    companyName: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    var typed by remember { mutableStateOf("") }
    val matches = typed.trim() == companyName.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حذف الشركة", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("هيتم حذف الشركة وكل إعداداتها ودوراتها وأيام الحضور الخاصة بيها.")
                Text("اكتب اسم الشركة للتأكيد: $companyName", fontWeight = FontWeight.Bold, color = NavyPrimary)
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    placeholder = { Text(companyName) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = matches,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("حذف نهائي")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun AnnualYearPickerDialog(
    onDismiss: () -> Unit,
    onConfirmYear: (Int) -> Unit
) {
    var selectedYear by remember { mutableStateOf(LocalDate.now().year) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تقرير سنوي شامل (PDF)", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("اختر السنة لتصدير إجمالي المستحقات والاستقطاعات لكل الشركات:")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedButton(onClick = { selectedYear-- }) {
                        Text("-")
                    }
                    Text(
                        text = "$selectedYear",
                        style = MaterialTheme.typography.headlineSmall,
                        color = NavyPrimary
                    )
                    OutlinedButton(onClick = { selectedYear++ }) {
                        Text("+")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmYear(selectedYear) }) {
                Text("تصدير PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
