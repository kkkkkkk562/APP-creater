package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ModuleType
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectModule
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class ModuleConverters {
    @TypeConverter
    fun fromModuleType(value: ModuleType?): String = value?.name ?: ModuleType.JAVA_KOTLIN_LIB.name

    @TypeConverter
    fun toModuleType(value: String?): ModuleType {
        return try {
            if (value != null) ModuleType.valueOf(value) else ModuleType.JAVA_KOTLIN_LIB
        } catch (_: Exception) {
            ModuleType.JAVA_KOTLIN_LIB
        }
    }
}

@Database(
    entities = [ProjectFile::class, ProjectModule::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(ModuleConverters::class)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        fun getDatabase(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "droid_studio_db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
