package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.local.SecuritySettings
import com.example.data.remote.CloudSyncUiState
import com.example.domain.Formatters
import com.example.export.BackupPreview
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnLight
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusPresentBg
import com.example.ui.theme.StatusPresentFg
import com.example.ui.theme.SurfaceSoft
import com.example.ui.theme.TextMuted
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// S11: Backup, Security & Reports Screen (النسخ الاحتياطي)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndSettingsScreen(
    securitySettings: SecuritySettings,
    userName: String,
    userEmail: String?,
    cloudSyncState: CloudSyncUiState,
    cloudCompaniesCount: Int,
    pendingRestorePreview: BackupPreview?,
    pendingEncryptedBackupText: String?,
    onBack: () -> Unit,
    onSuppressLock: (Boolean) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onSetScreenProtectionEnabled: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onSyncToCloud: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onSignOut: () -> Unit,
    onExportBackupJson: (passphrase: String?) -> Unit,
    onPickRestoreUri: (Uri) -> Unit,
    onDecryptBackup: (encryptedText: String, passphrase: String) -> Unit,
    onDismissEncryptedPrompt: () -> Unit,
    onConfirmRestore: (BackupPreview) -> Unit,
    onDismissRestore: () -> Unit,
    onExportAllExcel: () -> Unit,
    onExportAnnualPdf: (Int) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var selectedYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var showBackupExportDialog by remember { mutableStateOf(false) }
    var showRestoreCloudDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        onSuppressLock(false)
        if (uri != null) {
            onPickRestoreUri(uri)
        }
    }

    fun authenticateToEnableLock() {
        val biometricManager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (biometricManager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onShowMessage("البصمة أو قفل الجهاز مش متاح على التليفون ده")
            return
        }
        if (activity == null) {
            onSetAppLockEnabled(true)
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
                    onSetAppLockEnabled(true)
                    onShowMessage("تم تفعيل قفل التطبيق")
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onSuppressLock(false)
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("تفعيل قفل التطبيق")
            .setSubtitle("أكد بالبصمة أو رمز الجهاز لتفعيل القفل")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الحماية والنسخ الاحتياطي") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Security Status Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NavyPrimary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = GoldAccent)
                        Text(
                            text = "مركز الحماية والخصوصية",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(color = StatusPresentBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "مزامنة سحابية Firebase",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusPresentFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(color = GoldContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "تشفير Keystore AES-256",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldOnLight,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    val lastBackupText = securitySettings.lastBackupAtMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                        "آخر نسخة محلية: ${Formatters.dateFull(date)}"
                    } ?: "ماتعملتش نسخة محلية لسه"
                    Text(
                        text = lastBackupText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Google Account & Firebase Cloud Sync Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = NavyPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Column {
                                Text(
                                    text = userName.ifBlank { "حساب جوجل" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                        Surface(color = GoldContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "$cloudCompaniesCount شركة على السحابة",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldOnLight,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val syncStatusLabel = when (cloudSyncState) {
                        is CloudSyncUiState.Idle -> "المزامنة التلقائية مفعّلة مع حساب جوجل"
                        is CloudSyncUiState.Syncing -> "جارٍ المزامنة مع Firebase..."
                        is CloudSyncUiState.Synced -> {
                            val timeText = cloudSyncState.lastSyncedMillis?.let { ms ->
                                val zdt = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
                                String.format("%02d:%02d", zdt.hour, zdt.minute)
                            }
                            if (timeText != null) {
                                "آخر مزامنة ناجحة الساعة $timeText"
                            } else {
                                "تمت المزامنة بنجاح"
                            }
                        }
                        is CloudSyncUiState.Error -> "تعذر المزامنة: ${cloudSyncState.message}"
                    }
                    Text(
                        text = syncStatusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (cloudSyncState is CloudSyncUiState.Error) MaterialTheme.colorScheme.error else TextMuted
                    )

                    val isSyncing = cloudSyncState is CloudSyncUiState.Syncing
                    Button(
                        onClick = onSyncToCloud,
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = GoldAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_cloud_now_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = GoldAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("مزامنة مع السحابة الآن", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showRestoreCloudDialog = true },
                            enabled = !isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("restore_cloud_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("استعادة السحابة", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { showSignOutDialog = true },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تسجيل الخروج", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Protection Toggles Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = NavyPrimary)
                            Column {
                                Text(
                                    text = "قفل التطبيق بالبصمة",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "قفل فوري عند فتح التطبيق أو العودة من الخلفية",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }
                        Switch(
                            checked = securitySettings.appLockEnabled,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled) {
                                    authenticateToEnableLock()
                                } else {
                                    onSetAppLockEnabled(false)
                                }
                            },
                            modifier = Modifier.testTag("app_lock_switch")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ScreenshotMonitor, contentDescription = null, tint = NavyPrimary)
                            Column {
                                Text(
                                    text = "منع تصوير الشاشة وحماية المعاينة",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "يمنع لقطات الشاشة ويخفي الأرقام في قائمة التطبيقات",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }
                        Switch(
                            checked = securitySettings.screenProtectionEnabled,
                            onCheckedChange = onSetScreenProtectionEnabled,
                            modifier = Modifier.testTag("screen_protection_switch")
                        )
                    }
                }
            }

            // Backup & Restore Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showBackupExportDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("export_backup_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تصدير نسخة احتياطية", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            onSuppressLock(true)
                            openDocumentLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("restore_backup_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استرجاع نسخة", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onExportAllExcel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("export_all_excel_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تصدير كل البيانات", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Annual Comprehensive PDF Report Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "التقارير السنوية",
                        style = MaterialTheme.typography.titleMedium,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تقرير سنوي شامل بصيغة PDF يوضح إجمالي المستحقات والاستقطاعات لكل الشركات خلال العام.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("السنة:", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { selectedYear-- },
                                modifier = Modifier.testTag("annual_year_minus")
                            ) {
                                Text("-")
                            }
                            Text(
                                text = "$selectedYear",
                                style = MaterialTheme.typography.titleMedium,
                                color = NavyPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { selectedYear++ },
                                modifier = Modifier.testTag("annual_year_plus")
                            ) {
                                Text("+")
                            }
                        }
                    }
                    Button(
                        onClick = { onExportAnnualPdf(selectedYear) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = GoldAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("export_annual_pdf_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تصدير التقرير السنوي PDF", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Surface(
                color = SurfaceSoft,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "بياناتك محفوظة محلياً ومربوطة بحساب جوجل على Firebase للمزامنة والنسخ الاحتياطي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NavyPrimary
                    )
                    Text(
                        text = "الإصدار 1.0",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }
    }

    if (showRestoreCloudDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreCloudDialog = false },
            title = { Text("استعادة البيانات من السحابة", fontWeight = FontWeight.Bold) },
            text = {
                Text("هيتم تحميل الشركات والدورات وسجلات الحضور من حسابك على Firebase واستبدال البيانات المحلية الحالية بيها. متأكد؟")
            },
            confirmButton = {
                Button(onClick = {
                    showRestoreCloudDialog = false
                    onRestoreFromCloud()
                }) {
                    Text("استعادة الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreCloudDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("تسجيل الخروج", fontWeight = FontWeight.Bold) },
            text = {
                Text("متأكد إنك عايز تسجّل الخروج من حساب جوجل؟ يمكنك تسجيل الدخول تاني في أي وقت.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("تسجيل الخروج")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showBackupExportDialog) {
        EncryptedBackupExportDialog(
            onDismiss = { showBackupExportDialog = false },
            onExportEncrypted = { pass ->
                showBackupExportDialog = false
                onExportBackupJson(pass)
            },
            onExportPlain = {
                showBackupExportDialog = false
                onExportBackupJson(null)
            }
        )
    }

    if (pendingEncryptedBackupText != null) {
        DecryptBackupPasswordDialog(
            onDismiss = onDismissEncryptedPrompt,
            onConfirmPassword = { pass ->
                onDecryptBackup(pendingEncryptedBackupText, pass)
            }
        )
    }

    if (pendingRestorePreview != null) {
        AlertDialog(
            onDismissRequest = onDismissRestore,
            title = { Text("تأكيد استرجاع النسخة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${pendingRestorePreview.companiesCount} شركات، ${pendingRestorePreview.daysCount} يوم، ${pendingRestorePreview.periodsCount} دورات",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                    Text(
                        text = "الاسترجاع هيمسح كل البيانات الحالية ويحل محلها النسخة دي. متأكد؟",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmRestore(pendingRestorePreview) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("استرجاع")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRestore) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun EncryptedBackupExportDialog(
    onDismiss: () -> Unit,
    onExportEncrypted: (String) -> Unit,
    onExportPlain: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.EnhancedEncryption, contentDescription = null, tint = NavyPrimary)
                Text("تصدير نسخة احتياطية", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اكتب كلمة سر لتشفير النسخة (AES-256) قبل حفظها أو مشاركتها، أو صدّرها بدون كلمة سر:",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMsg = null
                    },
                    label = { Text("كلمة السر (4 أحرف على الأقل)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMsg = null
                    },
                    label = { Text("تأكيد كلمة السر") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                TextButton(
                    onClick = onExportPlain,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("تصدير نسخة عادية بدون كلمة سر (JSON)")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    password.length < 4 -> errorMsg = "اكتب كلمة سر 4 أحرف على الأقل"
                    password != confirmPassword -> errorMsg = "كلمتا السر مش متطابقتين"
                    else -> onExportEncrypted(password)
                }
            }) {
                Text("تصدير مشفر")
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
private fun DecryptBackupPasswordDialog(
    onDismiss: () -> Unit,
    onConfirmPassword: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("نسخة احتياطية مشفرة", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("اكتب كلمة السر لفك تشفير النسخة الاحتياطية:")
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("كلمة السر") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmPassword(password) },
                enabled = password.isNotEmpty()
            ) {
                Text("فك التشفير")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
