package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        CompanyEntity::class,
        CompanySettingsEntity::class,
        LeaveTypeEntity::class,
        PayPeriodEntity::class,
        AttendanceDayEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class MoratabiDatabase : RoomDatabase() {
    abstract fun companyDao(): CompanyDao
    abstract fun companySettingsDao(): CompanySettingsDao
    abstract fun leaveTypeDao(): LeaveTypeDao
    abstract fun payPeriodDao(): PayPeriodDao
    abstract fun attendanceDayDao(): AttendanceDayDao

    companion object {
        @Volatile
        private var INSTANCE: MoratabiDatabase? = null

        fun getInstance(context: Context): MoratabiDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MoratabiDatabase::class.java,
                    "moratabi.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
