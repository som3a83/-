package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.AttendanceDayEntity
import com.example.data.local.BackupBundle
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.domain.AttendanceStatus
import com.example.domain.Formatters
import com.example.domain.PayrollCalculator
import com.example.domain.PeriodStatement
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.time.LocalDate

data class AnnualCompanySummary(
    val companyName: String,
    val currency: String,
    val periodsCount: Int,
    val totalEarnings: BigDecimal,
    val totalDeductions: BigDecimal,
    val totalNet: BigDecimal
)

object StatementExporter {

    fun exportCsv(
        statement: PeriodStatement,
        days: List<AttendanceDayEntity>,
        settings: CompanySettingsEntity,
        leaveTypes: List<LeaveTypeEntity>,
        outputFile: File
    ) {
        outputFile.parentFile?.mkdirs()
        val sb = StringBuilder()
        fun row(vararg cols: String) {
            sb.append(cols.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }

        row("كشف المرتب والحضور", statement.companyName)
        row("الفترة", Formatters.periodRangeText(statement.startDate, statement.endDate))
        row("أيام الدورة", statement.periodDaysCount.toString())
        row("أيام الحضور", statement.presentDays.toString())
        row("أيام غياب بدون إذن", statement.absentDays.toString())
        row("أيام إجازة بإذن", statement.leaveDays.toString())
        row("أيام الراحة", statement.restDays.toString())
        row("إجمالي ساعات العمل", Formatters.hours(statement.totalWorkedHours))
        row("إجمالي ساعات الإضافي", Formatters.hours(statement.totalOvertimeHours))
        row("إجمالي ساعات الإذن", Formatters.hours(statement.totalPermissionHours))
        row("")
        row("المستحقات", "المبلغ (${statement.currency})")
        row("المرتب الأساسي", Formatters.money(statement.basicSalary))
        row("بدل اللبن", Formatters.money(statement.foodAllowance))
        if (statement.transportAllowance > BigDecimal.ZERO) {
            row("بدل المواصلات", Formatters.money(statement.transportAllowance))
        }
        row("الحافز المتغير", Formatters.money(statement.incentive))
        row("أجر الإضافي (${Formatters.hours(statement.totalOvertimeHours)})", Formatters.money(statement.overtimePay))
        row("إجمالي المستحقات", Formatters.money(statement.totalEarnings))
        row("")
        row("الاستقطاعات", "المبلغ (${statement.currency})")
        row("خصم غياب بدون إذن (${statement.absentDays})", Formatters.money(statement.absenceDeduction))
        row("خصم الإجازة بإذن (${statement.leaveDays})", Formatters.money(statement.leaveDeduction))
        row("خصم الإذن (${Formatters.hours(statement.totalPermissionHours)})", Formatters.money(statement.permissionDeduction))
        row("إجمالي الاستقطاعات", Formatters.money(statement.totalDeductions))
        row("")
        row("صافي المرتب المتوقع", Formatters.money(statement.netPay))
        row("")
        row("التاريخ", "اليوم", "الحالة", "الحضور", "الانصراف", "الساعات", "الإضافي", "الإذن", "نوع الإجازة", "ملاحظات")

        val dayMap = days.associateBy { it.date }
        val leaveMap = leaveTypes.associateBy { it.id }
        var cursor = statement.startDate
        while (!cursor.isAfter(statement.endDate)) {
            val d = dayMap[cursor]
            if (d == null) {
                row(Formatters.dateFull(cursor), Formatters.arabicDayOfWeek(cursor.dayOfWeek), "مش مسجل", "-", "-", "0.00", "0.00", "0.00", "-", "")
            } else {
                val metrics = PayrollCalculator.computeDailyWorkMetrics(d, settings.standardHoursPerDay)
                row(
                    Formatters.dateFull(cursor),
                    Formatters.arabicDayOfWeek(cursor.dayOfWeek),
                    Formatters.attendanceStatusLabel(d.status),
                    if (d.status == AttendanceStatus.PRESENT) d.checkInMinutes?.let { Formatters.timeMinutes(it) } ?: "-" else "-",
                    if (d.status == AttendanceStatus.PRESENT) d.checkOutMinutes?.let { Formatters.timeMinutes(it) } ?: "-" else "-",
                    Formatters.hours(metrics.workedHours),
                    Formatters.hours(metrics.overtimeHours),
                    Formatters.hours(d.permissionHours),
                    if (d.status == AttendanceStatus.LEAVE) d.leaveTypeId?.let { leaveMap[it]?.name } ?: "-" else "-",
                    d.note ?: ""
                )
            }
            cursor = cursor.plusDays(1)
        }

        FileOutputStream(outputFile).use { out ->
            out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())) // UTF-8 BOM for Arabic in Excel
            out.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
        }
    }

    fun exportPdf(
        context: Context,
        statement: PeriodStatement,
        outputFile: File
    ) {
        outputFile.parentFile?.mkdirs()
        val cairoBase = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val cairoBold = Typeface.create(cairoBase, Typeface.BOLD)

        val pageWidth = 595
        val pageHeight = 842
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Color.parseColor("#0F2342")
        val gold = Color.parseColor("#D4AF37")
        val textDark = Color.parseColor("#1A1F2B")
        val textMuted = Color.parseColor("#5C677D")
        val borderLight = Color.parseColor("#DDE3EE")
        val surfaceSoft = Color.parseColor("#F4F6FA")

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            strokeWidth = 1f
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBase
            textAlign = Paint.Align.RIGHT
            color = textDark
            textSize = 12f
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBold
            textAlign = Paint.Align.RIGHT
            color = textDark
            textSize = 13f
        }
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBase
            textAlign = Paint.Align.LEFT
            color = textDark
            textSize = 12f
        }
        val leftBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBold
            textAlign = Paint.Align.LEFT
            color = textDark
            textSize = 13f
        }

        val margin = 32f
        val rightX = pageWidth - margin
        val leftX = margin

        // Header Navy Card
        fillPaint.color = navy
        canvas.drawRoundRect(RectF(margin, 28f, pageWidth - margin, 148f), 12f, 12f, fillPaint)

        rightBoldPaint.color = gold
        rightBoldPaint.textSize = 20f
        canvas.drawText("كشف المرتب والحضور", rightX - 18f, 60f, rightBoldPaint)

        rightPaint.color = Color.WHITE
        rightPaint.textSize = 13f
        val metaLine = listOfNotNull(
            statement.jobTitle?.takeIf { it.isNotBlank() },
            statement.employeeCode?.takeIf { it.isNotBlank() }?.let { "كود: $it" },
            statement.department?.takeIf { it.isNotBlank() }
        ).joinToString("  •  ").ifEmpty { statement.companyName }
        canvas.drawText(metaLine, rightX - 18f, 86f, rightPaint)

        canvas.drawText(
            "${Formatters.periodRangeText(statement.startDate, statement.endDate)}   (${statement.periodDaysCount} يوم)",
            rightX - 18f,
            108f,
            rightPaint
        )

        rightBoldPaint.color = gold
        rightBoldPaint.textSize = 13f
        canvas.drawText(statement.companyName, rightX - 18f, 132f, rightBoldPaint)

        var y = 174f

        // Attendance summary grid (2 columns)
        fillPaint.color = surfaceSoft
        canvas.drawRoundRect(RectF(margin, y - 16f, pageWidth - margin, y + 98f), 10f, 10f, fillPaint)

        val summaryPairs = listOf(
            "أيام الحضور" to statement.presentDays.toString(),
            "أيام غياب بدون إذن" to statement.absentDays.toString(),
            "أيام إجازة بإذن" to statement.leaveDays.toString(),
            "أيام الراحة" to statement.restDays.toString(),
            "إجمالي ساعات العمل" to Formatters.hours(statement.totalWorkedHours),
            "إجمالي ساعات الإضافي" to Formatters.hours(statement.totalOvertimeHours),
            "إجمالي ساعات الإذن" to Formatters.hours(statement.totalPermissionHours),
            "أيام الدورة" to statement.periodDaysCount.toString()
        )
        val col1Right = rightX - 14f
        val col1Left = pageWidth / 2f + 16f
        val col2Right = pageWidth / 2f - 16f
        val col2Left = leftX + 14f

        rightPaint.color = textDark
        rightPaint.textSize = 11.5f
        leftBoldPaint.color = navy
        leftBoldPaint.textSize = 11.5f

        for (rowIdx in 0 until 4) {
            val rowY = y + rowIdx * 24f + 4f
            val leftPair = summaryPairs[rowIdx * 2]
            val rightPair = summaryPairs[rowIdx * 2 + 1]
            canvas.drawText(leftPair.first, col1Right, rowY, rightPaint)
            canvas.drawText(leftPair.second, col1Left, rowY, leftBoldPaint)
            canvas.drawText(rightPair.first, col2Right, rowY, rightPaint)
            canvas.drawText(rightPair.second, col2Left, rowY, leftBoldPaint)
        }

        y += 124f

        fun drawSectionHeader(title: String) {
            rightBoldPaint.color = navy
            rightBoldPaint.textSize = 14f
            canvas.drawText(title, rightX, y, rightBoldPaint)
            y += 8f
            canvas.drawLine(leftX, y, rightX, y, linePaint)
            y += 20f
        }

        fun drawLineItem(label: String, value: BigDecimal, bold: Boolean = false) {
            val labelP = if (bold) rightBoldPaint else rightPaint
            val valP = if (bold) leftBoldPaint else leftPaint
            labelP.color = textDark
            labelP.textSize = if (bold) 13f else 12f
            valP.color = if (bold) navy else textDark
            valP.textSize = if (bold) 13f else 12f
            canvas.drawText(label, rightX, y, labelP)
            canvas.drawText(Formatters.moneyWithCurrency(value, statement.currency), leftX, y, valP)
            y += 22f
        }

        // Earnings
        drawSectionHeader("المستحقات")
        drawLineItem("المرتب الأساسي", statement.basicSalary)
        drawLineItem("بدل اللبن", statement.foodAllowance)
        if (statement.transportAllowance > BigDecimal.ZERO) {
            drawLineItem("بدل المواصلات", statement.transportAllowance)
        }
        drawLineItem("الحافز المتغير", statement.incentive)
        drawLineItem("أجر الإضافي (${Formatters.hours(statement.totalOvertimeHours)} س)", statement.overtimePay)
        canvas.drawLine(leftX, y - 10f, rightX, y - 10f, linePaint)
        drawLineItem("إجمالي المستحقات", statement.totalEarnings, bold = true)

        y += 12f

        // Deductions
        drawSectionHeader("الاستقطاعات")
        drawLineItem("خصم غياب بدون إذن (${statement.absentDays} يوم)", statement.absenceDeduction)
        drawLineItem("خصم الإجازة بإذن (${statement.leaveDays} يوم)", statement.leaveDeduction)
        drawLineItem("خصم الإذن (${Formatters.hours(statement.totalPermissionHours)} س)", statement.permissionDeduction)
        canvas.drawLine(leftX, y - 10f, rightX, y - 10f, linePaint)
        drawLineItem("إجمالي الاستقطاعات", statement.totalDeductions, bold = true)

        y += 16f

        // Net Pay Banner
        fillPaint.color = navy
        canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 64f), 12f, 12f, fillPaint)
        rightBoldPaint.color = Color.WHITE
        rightBoldPaint.textSize = 15f
        canvas.drawText("صافي المرتب المتوقع", rightX - 18f, y + 38f, rightBoldPaint)

        leftBoldPaint.color = gold
        leftBoldPaint.textSize = 19f
        canvas.drawText(Formatters.moneyWithCurrency(statement.netPay, statement.currency), leftX + 18f, y + 40f, leftBoldPaint)

        y += 88f
        rightPaint.color = textMuted
        rightPaint.textSize = 11f
        canvas.drawText("الصافي = إجمالي المستحقات − إجمالي الاستقطاعات.", rightX, y, rightPaint)

        doc.finishPage(page)
        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()
    }

    fun exportAnnualPdf(
        context: Context,
        year: Int,
        bundle: BackupBundle,
        outputFile: File
    ) {
        outputFile.parentFile?.mkdirs()
        val cairoBase = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val cairoBold = Typeface.create(cairoBase, Typeface.BOLD)

        val summaries = bundle.companies.map { company ->
            val settings = bundle.settings.firstOrNull { it.companyId == company.id }
                ?: CompanySettingsEntity(companyId = company.id)
            val leaveTypes = bundle.leaveTypes.filter { it.companyId == company.id }
            val companyDays = bundle.attendanceDays.filter { it.companyId == company.id }
            val yearPeriods = bundle.periods.filter {
                it.companyId == company.id && it.endDate.year == year
            }

            var earnings = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            var deductions = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            var net = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)

            for (period in yearPeriods) {
                val periodDays = companyDays.filter {
                    !it.date.isBefore(period.startDate) && !it.date.isAfter(period.endDate)
                }
                val st = PayrollCalculator.computeStatement(company, settings, period, periodDays, leaveTypes)
                earnings = earnings.add(st.totalEarnings)
                deductions = deductions.add(st.totalDeductions)
                net = net.add(st.netPay)
            }

            AnnualCompanySummary(
                companyName = company.name,
                currency = company.currency,
                periodsCount = yearPeriods.size,
                totalEarnings = earnings.setScale(2, RoundingMode.HALF_UP),
                totalDeductions = deductions.setScale(2, RoundingMode.HALF_UP),
                totalNet = net.setScale(2, RoundingMode.HALF_UP)
            )
        }

        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val rightX = pageWidth - margin
        val leftX = margin

        val navy = Color.parseColor("#0F2342")
        val gold = Color.parseColor("#D4AF37")
        val textDark = Color.parseColor("#1A1F2B")
        val textMuted = Color.parseColor("#5C677D")
        val borderLight = Color.parseColor("#DDE3EE")
        val surfaceSoft = Color.parseColor("#F4F6FA")

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            strokeWidth = 1f
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBase
            textAlign = Paint.Align.RIGHT
            color = textDark
            textSize = 11.5f
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBold
            textAlign = Paint.Align.RIGHT
            color = textDark
            textSize = 12.5f
        }
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBase
            textAlign = Paint.Align.LEFT
            color = textDark
            textSize = 11.5f
        }
        val leftBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cairoBold
            textAlign = Paint.Align.LEFT
            color = navy
            textSize = 12.5f
        }

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        // Header Banner
        fillPaint.color = navy
        canvas.drawRoundRect(RectF(margin, 28f, pageWidth - margin, 126f), 12f, 12f, fillPaint)

        rightBoldPaint.color = gold
        rightBoldPaint.textSize = 19f
        canvas.drawText("التقرير السنوي الشامل - $year", rightX - 18f, 60f, rightBoldPaint)

        rightPaint.color = Color.WHITE
        rightPaint.textSize = 12f
        canvas.drawText("إجمالي المستحقات والاستقطاعات لكل الشركات خلال عام $year", rightX - 18f, 86f, rightPaint)
        canvas.drawText("تاريخ الإصدار: ${Formatters.dateFull(LocalDate.now())}  •  عدد الشركات: ${summaries.size}", rightX - 18f, 108f, rightPaint)

        var y = 152f

        // Table header
        fillPaint.color = surfaceSoft
        canvas.drawRoundRect(RectF(margin, y - 16f, pageWidth - margin, y + 14f), 6f, 6f, fillPaint)
        rightBoldPaint.color = navy
        rightBoldPaint.textSize = 11.5f
        canvas.drawText("الشركة", rightX - 10f, y + 3f, rightBoldPaint)
        canvas.drawText("الدورات", rightX - 175f, y + 3f, rightBoldPaint)
        canvas.drawText("المستحقات", rightX - 255f, y + 3f, rightBoldPaint)
        canvas.drawText("الاستقطاعات", rightX - 365f, y + 3f, rightBoldPaint)
        leftBoldPaint.color = navy
        leftBoldPaint.textSize = 11.5f
        canvas.drawText("الصافي", leftX + 10f, y + 3f, leftBoldPaint)
        y += 32f

        if (summaries.isEmpty()) {
            rightPaint.color = textMuted
            rightPaint.textSize = 13f
            canvas.drawText("لا توجد شركات مسجلة حتى الآن.", rightX, y, rightPaint)
            y += 30f
        } else {
            for (item in summaries) {
                if (y > pageHeight - 160f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
                rightBoldPaint.color = textDark
                rightBoldPaint.textSize = 11.5f
                rightPaint.color = textDark
                rightPaint.textSize = 11.5f
                leftBoldPaint.color = navy
                leftBoldPaint.textSize = 11.5f

                canvas.drawText(item.companyName.take(22), rightX - 10f, y, rightBoldPaint)
                canvas.drawText("${item.periodsCount}", rightX - 185f, y, rightPaint)
                canvas.drawText(Formatters.money(item.totalEarnings), rightX - 255f, y, rightPaint)
                canvas.drawText(Formatters.money(item.totalDeductions), rightX - 365f, y, rightPaint)
                canvas.drawText(Formatters.moneyWithCurrency(item.totalNet, item.currency), leftX + 10f, y, leftBoldPaint)
                y += 10f
                canvas.drawLine(leftX, y, rightX, y, linePaint)
                y += 22f
            }
        }

        // Totals by currency
        val byCurrency = summaries.groupBy { it.currency }
        y += 10f
        for ((currency, group) in byCurrency) {
            if (y > pageHeight - 110f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            val totEarnings = group.fold(BigDecimal.ZERO) { acc, it -> acc.add(it.totalEarnings) }
            val totDeductions = group.fold(BigDecimal.ZERO) { acc, it -> acc.add(it.totalDeductions) }
            val totNet = group.fold(BigDecimal.ZERO) { acc, it -> acc.add(it.totalNet) }

            fillPaint.color = navy
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 76f), 10f, 10f, fillPaint)

            rightBoldPaint.color = Color.WHITE
            rightBoldPaint.textSize = 12.5f
            canvas.drawText("الإجمالي السنوي ($currency)", rightX - 14f, y + 24f, rightBoldPaint)

            rightPaint.color = Color.WHITE
            rightPaint.textSize = 11.5f
            canvas.drawText("المستحقات: ${Formatters.moneyWithCurrency(totEarnings, currency)}", rightX - 14f, y + 48f, rightPaint)
            canvas.drawText("الاستقطاعات: ${Formatters.moneyWithCurrency(totDeductions, currency)}", rightX - 210f, y + 48f, rightPaint)

            leftBoldPaint.color = gold
            leftBoldPaint.textSize = 15f
            canvas.drawText(Formatters.moneyWithCurrency(totNet, currency), leftX + 14f, y + 46f, leftBoldPaint)

            y += 92f
        }

        rightPaint.color = textMuted
        rightPaint.textSize = 10.5f
        canvas.drawText("الصافي = إجمالي المستحقات − إجمالي الاستقطاعات (حسب الدورات المنتهية في عام $year).", rightX, y + 6f, rightPaint)

        doc.finishPage(page)
        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
