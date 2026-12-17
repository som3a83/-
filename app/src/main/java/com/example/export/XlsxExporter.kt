package com.example.export

import com.example.data.local.AttendanceDayEntity
import com.example.data.local.BackupBundle
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.domain.AttendanceStatus
import com.example.domain.Formatters
import com.example.domain.PayrollCalculator
import com.example.domain.PeriodStatement
import com.example.domain.PeriodStatus
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class XlsxCell(val styleIndex: Int) {
    class Text(val value: String, styleIndex: Int = 0) : XlsxCell(styleIndex)
    class Num(val value: BigDecimal, styleIndex: Int = 2) : XlsxCell(styleIndex)
    class IntNum(val value: Int, styleIndex: Int = 3) : XlsxCell(styleIndex)
}

data class XlsxSheet(
    val name: String,
    val rows: List<List<XlsxCell>>
)

object XlsxExporter {

    private const val STYLE_NORMAL = 0
    private const val STYLE_HEADER = 1
    private const val STYLE_MONEY = 2
    private const val STYLE_INT = 3
    private const val STYLE_BOLD_LABEL = 4
    private const val STYLE_NET_MONEY = 5

    fun exportPeriodStatementWorkbook(
        statement: PeriodStatement,
        days: List<AttendanceDayEntity>,
        settings: CompanySettingsEntity,
        leaveTypes: List<LeaveTypeEntity>,
        outputFile: File
    ) {
        val statementRows = mutableListOf<List<XlsxCell>>()
        statementRows.add(listOf(text("كشف المرتب والحضور", STYLE_HEADER), text(statement.companyName, STYLE_HEADER)))
        statementRows.add(listOf(text("الفترة", STYLE_BOLD_LABEL), text(Formatters.periodRangeText(statement.startDate, statement.endDate))))
        statementRows.add(listOf(text("أيام الدورة", STYLE_BOLD_LABEL), XlsxCell.IntNum(statement.periodDaysCount)))
        if (!statement.employeeCode.isNullOrBlank()) {
            statementRows.add(listOf(text("كود الموظف", STYLE_BOLD_LABEL), text(statement.employeeCode)))
        }
        if (!statement.department.isNullOrBlank()) {
            statementRows.add(listOf(text("القسم", STYLE_BOLD_LABEL), text(statement.department)))
        }
        statementRows.add(emptyList())

        statementRows.add(listOf(text("ملخص الحضور", STYLE_HEADER), text("القيمة", STYLE_HEADER)))
        statementRows.add(listOf(text("أيام الحضور"), XlsxCell.IntNum(statement.presentDays)))
        statementRows.add(listOf(text("أيام غياب بدون إذن"), XlsxCell.IntNum(statement.absentDays)))
        statementRows.add(listOf(text("أيام إجازة بإذن"), XlsxCell.IntNum(statement.leaveDays)))
        statementRows.add(listOf(text("أيام الراحة"), XlsxCell.IntNum(statement.restDays)))
        statementRows.add(listOf(text("إجمالي ساعات العمل"), XlsxCell.Num(statement.totalWorkedHours)))
        statementRows.add(listOf(text("إجمالي ساعات الإضافي"), XlsxCell.Num(statement.totalOvertimeHours)))
        statementRows.add(listOf(text("إجمالي ساعات الإذن"), XlsxCell.Num(statement.totalPermissionHours)))
        statementRows.add(emptyList())

        statementRows.add(listOf(text("المستحقات", STYLE_HEADER), text("المبلغ (${statement.currency})", STYLE_HEADER)))
        statementRows.add(listOf(text("المرتب الأساسي"), XlsxCell.Num(statement.basicSalary)))
        statementRows.add(listOf(text("بدل الأكل"), XlsxCell.Num(statement.foodAllowance)))
        if (statement.transportAllowance > BigDecimal.ZERO) {
            statementRows.add(listOf(text("بدل المواصلات"), XlsxCell.Num(statement.transportAllowance)))
        }
        statementRows.add(listOf(text("الحافز المتغير"), XlsxCell.Num(statement.incentive)))
        statementRows.add(listOf(text("أجر الإضافي (${Formatters.hours(statement.totalOvertimeHours)} س)"), XlsxCell.Num(statement.overtimePay)))
        statementRows.add(listOf(text("إجمالي المستحقات", STYLE_BOLD_LABEL), XlsxCell.Num(statement.totalEarnings, STYLE_NET_MONEY)))
        statementRows.add(emptyList())

        statementRows.add(listOf(text("الاستقطاعات", STYLE_HEADER), text("المبلغ (${statement.currency})", STYLE_HEADER)))
        statementRows.add(listOf(text("خصم غياب بدون إذن (${statement.absentDays} يوم)"), XlsxCell.Num(statement.absenceDeduction)))
        statementRows.add(listOf(text("خصم الإجازة بإذن (${statement.leaveDays} يوم)"), XlsxCell.Num(statement.leaveDeduction)))
        statementRows.add(listOf(text("خصم الإذن (${Formatters.hours(statement.totalPermissionHours)} س)"), XlsxCell.Num(statement.permissionDeduction)))
        statementRows.add(listOf(text("إجمالي الاستقطاعات", STYLE_BOLD_LABEL), XlsxCell.Num(statement.totalDeductions, STYLE_NET_MONEY)))
        statementRows.add(emptyList())

        statementRows.add(listOf(text("صافي المرتب المتوقع", STYLE_HEADER), XlsxCell.Num(statement.netPay, STYLE_NET_MONEY)))

        val attendanceRows = buildAttendanceRows(statement.startDate, statement.endDate, days, settings, leaveTypes)

        writeWorkbook(
            sheets = listOf(
                XlsxSheet("كشف المرتب", statementRows),
                XlsxSheet("الحضور والانصراف", attendanceRows)
            ),
            outputFile = outputFile
        )
    }

    fun exportAllCompaniesWorkbook(
        bundle: BackupBundle,
        outputFile: File
    ) {
        val sheets = if (bundle.companies.isEmpty()) {
            listOf(XlsxSheet("مرتبي", listOf(listOf(text("لا توجد شركات مسجلة")))))
        } else {
            val usedNames = mutableSetOf<String>()
            bundle.companies.mapIndexed { idx, company ->
                val settings = bundle.settings.firstOrNull { it.companyId == company.id }
                    ?: CompanySettingsEntity(companyId = company.id)
                val leaveTypes = bundle.leaveTypes.filter { it.companyId == company.id }
                val periods = bundle.periods.filter { it.companyId == company.id }.sortedByDescending { it.startDate }
                val days = bundle.attendanceDays.filter { it.companyId == company.id }.sortedBy { it.date }

                val rows = mutableListOf<List<XlsxCell>>()
                rows.add(listOf(text("الشركة", STYLE_HEADER), text(company.name, STYLE_HEADER), text("العملة", STYLE_HEADER), text(company.currency, STYLE_HEADER)))
                rows.add(listOf(
                    text("كود الموظف", STYLE_BOLD_LABEL), text(company.employeeCode ?: "-"),
                    text("القسم", STYLE_BOLD_LABEL), text(company.department ?: "-")
                ))
                rows.add(emptyList())

                rows.add(listOf(
                    text("الدورة", STYLE_HEADER),
                    text("الحالة", STYLE_HEADER),
                    text("أيام الدورة", STYLE_HEADER),
                    text("الحضور", STYLE_HEADER),
                    text("غياب", STYLE_HEADER),
                    text("إجازة", STYLE_HEADER),
                    text("راحة", STYLE_HEADER),
                    text("الإضافي (س)", STYLE_HEADER),
                    text("المستحقات", STYLE_HEADER),
                    text("الاستقطاعات", STYLE_HEADER),
                    text("الصافي", STYLE_HEADER)
                ))
                for (period in periods) {
                    val periodDays = days.filter { !it.date.isBefore(period.startDate) && !it.date.isAfter(period.endDate) }
                    val st = PayrollCalculator.computeStatement(company, settings, period, periodDays, leaveTypes)
                    rows.add(listOf(
                        text(Formatters.periodRangeText(period.startDate, period.endDate)),
                        text(if (period.status == PeriodStatus.OPEN) "مفتوحة" else "مقفولة"),
                        XlsxCell.IntNum(st.periodDaysCount),
                        XlsxCell.IntNum(st.presentDays),
                        XlsxCell.IntNum(st.absentDays),
                        XlsxCell.IntNum(st.leaveDays),
                        XlsxCell.IntNum(st.restDays),
                        XlsxCell.Num(st.totalOvertimeHours),
                        XlsxCell.Num(st.totalEarnings),
                        XlsxCell.Num(st.totalDeductions),
                        XlsxCell.Num(st.netPay, STYLE_NET_MONEY)
                    ))
                }
                rows.add(emptyList())
                rows.add(listOf(
                    text("التاريخ", STYLE_HEADER),
                    text("اليوم", STYLE_HEADER),
                    text("الحالة", STYLE_HEADER),
                    text("الحضور", STYLE_HEADER),
                    text("الانصراف", STYLE_HEADER),
                    text("ساعات العمل", STYLE_HEADER),
                    text("الإضافي", STYLE_HEADER),
                    text("ساعات الإذن", STYLE_HEADER),
                    text("نوع الإجازة", STYLE_HEADER),
                    text("ملاحظات", STYLE_HEADER)
                ))
                val leaveMap = leaveTypes.associateBy { it.id }
                for (d in days) {
                    val metrics = PayrollCalculator.computeDailyWorkMetrics(d, settings.standardHoursPerDay)
                    rows.add(listOf(
                        text(Formatters.dateFull(d.date)),
                        text(Formatters.arabicDayOfWeek(d.date.dayOfWeek)),
                        text(Formatters.attendanceStatusLabel(d.status)),
                        text(d.checkInMinutes?.let { Formatters.timeMinutes(it) } ?: "-"),
                        text(d.checkOutMinutes?.let { Formatters.timeMinutes(it) } ?: "-"),
                        XlsxCell.Num(metrics.workedHours),
                        XlsxCell.Num(metrics.overtimeHours),
                        XlsxCell.Num(d.permissionHours),
                        text(d.leaveTypeId?.let { leaveMap[it]?.name } ?: "-"),
                        text(d.note ?: "")
                    ))
                }

                XlsxSheet(uniqueSheetName(company.name, idx + 1, usedNames), rows)
            }
        }
        writeWorkbook(sheets, outputFile)
    }

    private fun buildAttendanceRows(
        startDate: java.time.LocalDate,
        endDate: java.time.LocalDate,
        days: List<AttendanceDayEntity>,
        settings: CompanySettingsEntity,
        leaveTypes: List<LeaveTypeEntity>
    ): List<List<XlsxCell>> {
        val dayMap = days.associateBy { it.date }
        val leaveMap = leaveTypes.associateBy { it.id }
        val rows = mutableListOf<List<XlsxCell>>()
        rows.add(listOf(
            text("التاريخ", STYLE_HEADER),
            text("اليوم", STYLE_HEADER),
            text("الحالة", STYLE_HEADER),
            text("الحضور", STYLE_HEADER),
            text("الانصراف", STYLE_HEADER),
            text("ساعات العمل", STYLE_HEADER),
            text("الإضافي", STYLE_HEADER),
            text("ساعات الإذن", STYLE_HEADER),
            text("نوع الإجازة", STYLE_HEADER),
            text("ملاحظات", STYLE_HEADER)
        ))
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            val d = dayMap[cursor]
            if (d == null) {
                rows.add(listOf(
                    text(Formatters.dateFull(cursor)),
                    text(Formatters.arabicDayOfWeek(cursor.dayOfWeek)),
                    text("مش مسجل"),
                    text("-"),
                    text("-"),
                    XlsxCell.Num(BigDecimal.ZERO),
                    XlsxCell.Num(BigDecimal.ZERO),
                    XlsxCell.Num(BigDecimal.ZERO),
                    text("-"),
                    text("")
                ))
            } else {
                val metrics = PayrollCalculator.computeDailyWorkMetrics(d, settings.standardHoursPerDay)
                rows.add(listOf(
                    text(Formatters.dateFull(cursor)),
                    text(Formatters.arabicDayOfWeek(cursor.dayOfWeek)),
                    text(Formatters.attendanceStatusLabel(d.status)),
                    text(if (d.status == AttendanceStatus.PRESENT) d.checkInMinutes?.let { Formatters.timeMinutes(it) } ?: "-" else "-"),
                    text(if (d.status == AttendanceStatus.PRESENT) d.checkOutMinutes?.let { Formatters.timeMinutes(it) } ?: "-" else "-"),
                    XlsxCell.Num(metrics.workedHours),
                    XlsxCell.Num(metrics.overtimeHours),
                    XlsxCell.Num(d.permissionHours),
                    text(if (d.status == AttendanceStatus.LEAVE) d.leaveTypeId?.let { leaveMap[it]?.name } ?: "-" else "-"),
                    text(d.note ?: "")
                ))
            }
            cursor = cursor.plusDays(1)
        }
        return rows
    }

    private fun text(value: String, styleIndex: Int = STYLE_NORMAL) = XlsxCell.Text(value, styleIndex)

    private fun uniqueSheetName(raw: String, fallbackIdx: Int, used: MutableSet<String>): String {
        val cleaned = raw.replace(Regex("[\\[\\]:*?/\\\\]"), " ").trim().ifEmpty { "شركة $fallbackIdx" }
        var candidate = cleaned.take(31)
        var counter = 2
        while (candidate in used) {
            val suffix = " ($counter)"
            candidate = cleaned.take(31 - suffix.length) + suffix
            counter++
        }
        used.add(candidate)
        return candidate
    }

    fun writeWorkbook(sheets: List<XlsxSheet>, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            fun addEntry(path: String, xml: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(xml.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            addEntry("[Content_Types].xml", contentTypesXml(sheets.size))
            addEntry("_rels/.rels", rootRelsXml())
            addEntry("xl/workbook.xml", workbookXml(sheets))
            addEntry("xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            addEntry("xl/styles.xml", stylesXml())
            sheets.forEachIndexed { index, sheet ->
                addEntry("xl/worksheets/sheet${index + 1}.xml", sheetXml(sheet))
            }
        }
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun workbookXml(sheets: List<XlsxSheet>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { index, sheet ->
            append("""<sheet name="${escapeXml(sheet.name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="#,##0.00"/>
    <numFmt numFmtId="165" formatCode="0"/>
  </numFmts>
  <fonts count="3">
    <font><sz val="11"/><color rgb="FF1A1F2B"/><name val="Arial"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Arial"/></font>
    <font><b/><sz val="11"/><color rgb="FF0F2342"/><name val="Arial"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F2342"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFDF6E3"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="6">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""

    private fun sheetXml(sheet: XlsxSheet): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews>""")
        append("""<sheetFormatPr defaultColWidth="18" defaultRowHeight="20"/>""")
        append("<sheetData>")
        sheet.rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${colLetter(cIdx)}$rowNum"
                when (cell) {
                    is XlsxCell.Text -> {
                        append("""<c r="$ref" s="${cell.styleIndex}" t="inlineStr"><is><t xml:space="preserve">${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is XlsxCell.Num -> {
                        append("""<c r="$ref" s="${cell.styleIndex}"><v>${cell.value.toPlainString()}</v></c>""")
                    }
                    is XlsxCell.IntNum -> {
                        append("""<c r="$ref" s="${cell.styleIndex}"><v>${cell.value}</v></c>""")
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun escapeXml(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch == '\t' || ch == '\n' || ch == '\r' || ch.code >= 0x20) sb.append(ch)
            }
        }
        return sb.toString()
    }
}
