# مرتبي (Moratabi) — تطبيق حساب المرتب ومتابعة الحضور والانصراف

> واجهة عربية بالكامل (RTL) بخط Cairo • تخزين محلي بقاعدة بيانات Room • مزامنة سحابية آمنة عبر Firebase

---

## العربية

### نظرة عامة على التطبيق
**مرتبي** هو تطبيق أندرويد أصلي (Native Android) بلغة Kotlin وJetpack Compose مخصص لإدارة الحضور والانصراف وحساب المرتبات بدقة مالية تامة (`BigDecimal` بدون أي تقريب عشري غير دقيق). يتيح التطبيق الاحتفاظ بملف مستقل لكل شركة يعمل بها المستخدم، وتحديد قواعد المرتب الخاصة بكل شركة مرة واحدة، ثم تسجيل الحضور اليومي وإصدار كشوف المرتبات وتصديرها ومزامنتها.

### أبرز المميزات
- **إدارة متعددة الشركات:** ملف مستقل لكل شركة يشمل إعداداتها، أنواع إجازاتها، دورات المرتب، وسجل حضورها اليومي مع التبديل السريع بينها.
- **حساب دقيق للمرتب والدورات:** دعم دورات المرتب المخصصة (داخل نفس الشهر أو عبر شهرين متتاليين)، إقفال الدورة مع حفظ لقطة مجمدة من الأرقام، أو إعادة فتحها عند الحاجة.
- **تسجيل حضور يومي متكامل:**
  - أربع حالات لليوم: **حضور**، **غياب بدون إذن**، **إجازة بإذن**، **راحة**.
  - **بصمة حضور وبصمة انصراف** بضغطة واحدة مع ترحيب صوتي ناطق (*«نورت ي مدير»* عند الحضور و*«مع السلامه ي مدير»* عند الانصراف) واهتزاز تأكيدي.
  - تسجيل ساعات الإذن والملاحظات النصية.
  - **ملاحظات صوتية محلية:** تسجيل ملاحظة صوتية قصيرة (حتى 60 ثانية) مرتبطة بكل يوم مع إمكانية التشغيل والحذف محلياً.
- **التصدير والتقارير:**
  - تصدير كشف كل دورة بصيغ **PDF** و**Excel (.xlsx)** و**CSV**.
  - تصدير كتاب Excel شامل لكل الشركات والدورات والأيام.
  - **تقرير سنوي شامل PDF** يجمع إجمالي المستحقات والاستقطاعات والصافي لكل الشركات خلال العام المحدد.
- **الحماية والنسخ الاحتياطي والمزامنة:**
  - تسجيل الدخول بحساب جوجل (Credential Manager + Firebase Auth) مع مزامنة واستعادة عبر Cloud Firestore، وعزل تلقائي للبيانات المحلية عند تبديل الحساب.
  - **قفل التطبيق بالبصمة / رمز الجهاز** عند الفتح وعند العودة من الخلفية.
  - **حماية الشاشة (`FLAG_SECURE`)** لمنع لقطات الشاشة وإخفاء الأرقام في شاشة التطبيقات المفتوحة.
  - **نسخ احتياطي محلي (JSON)** مع خيار التشفير بكلمة سر (**AES-256-GCM + PBKDF2WithHmacSHA256**)، وتشفير تفضيلات الأمان عبر Android Keystore.

---

### جميع الإعدادات التي يدعمها التطبيق

#### 1. بيانات ملف الشركة (`ملف الشركة`)
| الإعداد | الوصف |
|---|---|
| **اسم الشركة** | اسم جهة العمل (إلزامي) |
| **كود الموظف** | الرقم الوظيفي للمستخدم داخل الشركة (اختياري) |
| **القسم** | اسم الإدارة أو القسم (اختياري) |
| **المسمى الوظيفي** | المسمى الوظيفي داخل الشركة (اختياري) |
| **العملة** | عملة صرف المرتب (الافتراضي: `ج.م`) |
| **تاريخ بداية العمل** | تاريخ التعيين؛ يتم تجاهل الأيام السابقة له في الحسابات (اختياري) |

#### 2. إعدادات المرتب والحضور لكل شركة (`إعدادات المرتب`)
| القسم | الإعداد | القيمة الافتراضية / النطاق | الوصف |
|---|---|---|---|
| **فترة الحساب** | يوم بداية الدورة | `19` (`1` – `31`) | اليوم الذي تبدأ فيه دورة المرتب |
| **فترة الحساب** | يوم نهاية الدورة | `20` (`1` – `31`) | اليوم الذي تنتهي فيه دورة المرتب |
| **فترة الحساب** | نهاية الدورة في | `الشهر التالي` | الاختيار بين `الشهر التالي` أو `نفس الشهر` |
| **المستحقات** | المرتب الأساسي | `6000.00` | الراتب الأساسي للدورة |
| **المستحقات** | بدل اللبن | `250.00` | بدل الوجبات المضاف للمستحقات |
| **المستحقات** | بدل المواصلات | `0.00` | بدل الانتقالات المضاف للمستحقات |
| **المستحقات** | الحافز المتغير | `1750.00` | الحافز الشهري/الدوري |
| **الاستقطاعات** | خصم الغياب في اليوم | `200.00` | قيمة الخصم عن كل يوم غياب بدون إذن |
| **الاستقطاعات** | سعر ساعة الإذن | `25.00` | قيمة الخصم عن كل ساعة إذن |
| **الساعات والإضافي** | ساعات العمل الأساسية في اليوم | `8` (`1` – `24`) | عدد ساعات الدوام اليومي القياسي؛ ما يزيد عنها يُحسب إضافياً |
| **الساعات والإضافي** | سعر ساعة الإضافي | `25.00` | أجر ساعة العمل الإضافي (مع زر لحسابه تلقائياً: `الأساسي ÷ 30 ÷ ساعات اليوم`) |
| **الساعات والإضافي** | معامل الإضافي | `1.00` | معامل ضرب أجر الساعة الإضافية (مثل `1.00` أو `1.50` أو `2.00`) |
| **الإجازات** | أنواع الإجازات | افتراضي: `اعتيادي بإذن` (`غير مدفوعة - 200.00`) | إضافة/تعديل/حذف أنواع إجازات لكل شركة مع تحديد هل هي مدفوعة أم بخصم يومي |
| **الراحة** | يوم الراحة الأسبوعي | `الجمعة` (`1` – `7`) | تحديد يوم الإجازة الأسبوعية للشركة |
| **الراحة** | ملء أيام الراحة تلقائياً في الدورة | `مفعّل` | إدراج أيام الراحة الأسبوعية تلقائياً عند فتح الدورة |

#### 3. إعدادات الحماية والنسخ الاحتياطي والمزامنة (`الحماية والنسخ الاحتياطي`)
- **قفل التطبيق بالبصمة:** قفل التطبيق فورياً عند الفتح وعند العودة من الخلفية باستخدام البصمة أو قفل الجهاز.
- **منع تصوير الشاشة وحماية المعاينة:** تفعيل `FLAG_SECURE` لمنع لقطات الشاشة وحماية الخصوصية.
- **المزامنة السحابية مع Firebase:** مزامنة فورية مع حساب جوجل، استعادة البيانات من السحابة، وتسجيل الخروج.
- **النسخ الاحتياطي المحلي:** تصدير واسترجاع نسخة JSON عادية أو مشفرة بكلمة سر (AES-256).
- **التصدير والتقارير الشاملة:** تصدير كل البيانات في ملف Excel واحد، وتصدير **التقرير السنوي الشامل PDF** باختيار السنة.

---

### متطلبات البناء والتشغيل (Arabic)
1. **Android Studio** حديث يدعم **Android Gradle Plugin 9.1+** و**JDK 11+**.
2. **Android SDK** (`compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`).
3. ملف إعدادات Firebase الخاص بك في المسار `app/google-services.json` (ومعرف قاعدة Firestore في `app/src/main/res/values/firebase_applet_config.xml`، مع تفعيل Google Sign-In وإضافة بصمة SHA-1/SHA-256 لمفتاح التوقيع في مشروع Firebase).
4. نسخ `.env.example` إلى `.env` عند الحاجة لإدارة متغيرات Secrets Gradle Plugin.
5. أوامر البناء والاختبار من الطرفية:
   ```bash
   ./gradlew assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```
   ولبناء نسخة Release موقعة، عرّف متغيرات البيئة `KEYSTORE_PATH` و`STORE_PASSWORD` و`KEY_PASSWORD` ثم نفّذ:
   ```bash
   ./gradlew assembleRelease
   ```

---

## English

### Overview
**Moratabi (مرتبي)** is a native Android payroll and attendance tracking application built with **Kotlin**, **Jetpack Compose**, and **Material 3**. Designed with an Arabic-only RTL interface using the bundled **Cairo** font and exact `BigDecimal` financial calculations, it enables maintaining separate employer profiles, configuring per-company payroll rules, logging daily attendance with voice notes and spoken greetings, exporting statements (PDF, XLSX, CSV, Annual PDF), and syncing securely via Firebase.

### Key Features
- **Multi-Company Isolation:** Separate settings, leave types, pay periods, and attendance logs per employer.
- **Exact Payroll Engine (`BigDecimal`):** Custom payroll period ranges, earnings & deductions breakdown, overtime calculation (including overnight shifts), and period closing with immutable JSON snapshots.
- **Daily Attendance Tracking:**
  - Four daily statuses: Present, Unexcused Absence, Permitted Leave, and Weekly Rest.
  - One-tap Check-In / Check-Out stamps with haptic feedback and Arabic Text-to-Speech greetings.
  - Local short voice notes (AAC `.m4a`, up to 60 seconds) attached per day.
- **Exports & Reporting:**
  - Per-period **PDF**, **Excel (.xlsx)**, and **CSV** (UTF-8 BOM) statements.
  - Full multi-company **Excel** workbook export.
  - **Comprehensive Annual PDF Report** aggregating earnings, deductions, and net pay across all companies for a selected year.
- **Security, Local Backups & Cloud Sync:**
  - Google Sign-In (`CredentialManager` + Firebase Auth) and per-user Cloud Firestore sync (`firestore.rules` with zero-trust user ownership checks), plus automatic local cache clearing on account switch.
  - Biometric / device credential lock (`BiometricPrompt`) and screenshot/recents protection (`FLAG_SECURE`).
  - Android Keystore AES-256-GCM encrypted preferences and optional password-encrypted backups (PBKDF2WithHmacSHA256 + AES-256-GCM).

---

### Supported Settings

#### 1. Company Profile (`CompanyEntity`)
- **Company Name** (required)
- **Employee Code** (optional)
- **Department** (optional)
- **Job Title** (optional)
- **Currency** (default: `ج.م`)
- **Employment Start Date** (optional; days prior to this date are excluded from payroll and attendance entry)

#### 2. Per-Company Payroll & Attendance Settings (`CompanySettingsEntity`)
| Category | Setting | Default / Range | Description |
|---|---|---|---|
| **Period** | Period Start Day | `19` (`1`–`31`) | Day of month the pay period starts |
| **Period** | Period End Day | `20` (`1`–`31`) | Day of month the pay period ends |
| **Period** | End Month Mode | `NEXT_MONTH` | `NEXT_MONTH` or `SAME_MONTH` |
| **Earnings** | Basic Salary | `6000.00` | Base period salary |
| **Earnings** | Food Allowance | `250.00` | Fixed meal allowance per period |
| **Earnings** | Transport Allowance | `0.00` | Fixed transport allowance per period |
| **Earnings** | Variable Incentive | `1750.00` | Incentive amount per period |
| **Deductions** | Absence Deduction / Day | `200.00` | Deduction per unexcused absence day |
| **Deductions** | Permission Rate / Hour | `25.00` | Deduction per permission hour |
| **Hours & Overtime** | Standard Hours / Day | `8` (`1`–`24`) | Daily baseline hours; extra hours count as overtime |
| **Hours & Overtime** | Overtime Hourly Rate | `25.00` | Manual rate or one-tap derived `basicSalary / 30 / standardHoursPerDay` |
| **Hours & Overtime** | Overtime Multiplier | `1.00` | Multiplier applied to overtime pay |
| **Leaves** | Custom Leave Types | Default: unpaid `200.00`/day | Add/edit/delete per-company leave types (`paid` or `unpaid` with custom daily deduction) |
| **Rest** | Weekly Rest Day | Friday (`ISO 5`, `1`–`7`) | Designated weekly rest day |
| **Rest** | Auto-Fill Rest Days | `true` | Automatically fills weekly rest days when creating/updating an open period |

#### 3. Security, Cloud Sync & Backup Settings
- **App Biometric Lock:** Locks the app on cold start and when returning from the background.
- **Screen Protection:** Toggles `WindowManager.LayoutParams.FLAG_SECURE` to block screenshots and recents previews.
- **Firebase Cloud Sync:** Sync local data to Firestore, restore from cloud, or sign out.
- **Encrypted & Plain Local Backups:** Export/restore `.json` or password-encrypted `.enc.json` backup files.
- **Global Reports:** Multi-company `.xlsx` workbook export and year-selectable Annual PDF Report.

---

### How to Build

#### Prerequisites
- **Android Studio** (supporting **AGP 9.1.1** and **Kotlin 2.4+**)
- **JDK 11+**
- **Android SDK** (`compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`)
- **Firebase Setup:**
  1. Place your Firebase Android configuration file at `app/google-services.json`.
  2. Set your Firestore database ID in `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`).
  3. Enable Google Sign-In in Firebase Authentication and register your signing keystore's SHA-1 & SHA-256 fingerprints in the Firebase Console.
  4. Optionally copy `.env.example` to `.env` if providing custom environment keys for the Secrets Gradle Plugin.

#### Project Structure
```text
├── app/
│   ├── src/main/java/com/example/
│   │   ├── MainActivity.kt               # Single-activity host with FLAG_SECURE & background lock lifecycle
│   │   ├── audio/                        # GreetingSpeaker (TTS) & VoiceNoteManager (AAC recorder/player)
│   │   ├── auth/                         # Credential Manager Google Sign-In & Firebase Auth helpers
│   │   ├── data/local/                   # Room database, DAOs, Entities, PayrollRepository, AppPreferences
│   │   ├── data/remote/                  # FirestorePayrollRepository, Cloud models/mappers, error handling
│   │   ├── domain/                       # BigDecimal PayrollCalculator & RTL-safe Formatters
│   │   ├── export/                       # PdfDocument, XLSX ZIP-XML & CSV exporters, BackupSerializer
│   │   ├── security/                     # Android Keystore AES-256 & PBKDF2+AES-256-GCM backup crypto
│   │   └── ui/                           # Jetpack Compose Navigation, ViewModel, Screens & Theme
│   └── src/test/java/com/example/
│       └── PayrollCalculatorTest.kt      # JVM unit tests for payroll rules, formatters & XLSX export
├── firestore.rules                       # Zero-trust Firestore security rules
├── firestore.test.js                     # Firestore security rules emulator tests
├── firebase-blueprint.json               # Firestore schema blueprint
└── gradle/libs.versions.toml             # Gradle Version Catalog
```

#### Build & Test Commands
```bash
# Build Debug APK
./gradlew assembleDebug

# Run JVM Unit Tests
./gradlew :app:testDebugUnitTest

# Build Release APK / AAB (requires signing environment variables)
# export KEYSTORE_PATH=/path/to/upload-key.jks
# export STORE_PASSWORD=...
# export KEY_PASSWORD=...
./gradlew assembleRelease
```
