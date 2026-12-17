package com.example.data.local

import androidx.room.TypeConverter
import com.example.domain.AttendanceStatus
import com.example.domain.EndMonthMode
import com.example.domain.PeriodStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromLocalDate(date: LocalDate?): String? = date?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }

    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? =
        value?.setScale(2, RoundingMode.HALF_UP)?.toPlainString()

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal? =
        value?.toBigDecimalOrNull()?.setScale(2, RoundingMode.HALF_UP)

    @TypeConverter
    fun fromEndMonthMode(mode: EndMonthMode): String = mode.name

    @TypeConverter
    fun toEndMonthMode(value: String): EndMonthMode = EndMonthMode.valueOf(value)

    @TypeConverter
    fun fromPeriodStatus(status: PeriodStatus): String = status.name

    @TypeConverter
    fun toPeriodStatus(value: String): PeriodStatus = PeriodStatus.valueOf(value)

    @TypeConverter
    fun fromAttendanceStatus(status: AttendanceStatus): String = status.name

    @TypeConverter
    fun toAttendanceStatus(value: String): AttendanceStatus = AttendanceStatus.valueOf(value)
}
