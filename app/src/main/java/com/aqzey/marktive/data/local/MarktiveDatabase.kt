package com.aqzey.marktive.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aqzey.marktive.data.model.DefaultTemplates
import com.aqzey.marktive.data.model.IntegrityStatus
import com.aqzey.marktive.data.model.PhotoRecord
import com.aqzey.marktive.data.model.PhotoSourceType
import com.aqzey.marktive.data.model.ProjectEntity
import com.aqzey.marktive.data.model.TimeSourceType
import com.aqzey.marktive.data.model.WatermarkFontFamily
import com.aqzey.marktive.data.model.WatermarkStyleKind
import com.aqzey.marktive.data.model.WatermarkTemplate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MarktiveTypeConverters {
    @TypeConverter fun fromPhotoSource(v: PhotoSourceType): String = v.name
    @TypeConverter fun toPhotoSource(v: String): PhotoSourceType = PhotoSourceType.valueOf(v)

    @TypeConverter fun fromTimeSource(v: TimeSourceType): String = v.name
    @TypeConverter fun toTimeSource(v: String): TimeSourceType = TimeSourceType.valueOf(v)

    @TypeConverter fun fromIntegrityStatus(v: IntegrityStatus): String = v.name
    @TypeConverter fun toIntegrityStatus(v: String): IntegrityStatus = IntegrityStatus.valueOf(v)

    @TypeConverter fun fromFontFamily(v: WatermarkFontFamily): String = v.name
    @TypeConverter fun toFontFamily(v: String): WatermarkFontFamily = WatermarkFontFamily.valueOf(v)

    @TypeConverter fun fromStyleKind(v: WatermarkStyleKind): String = v.name
    @TypeConverter fun toStyleKind(v: String): WatermarkStyleKind = WatermarkStyleKind.valueOf(v)
}

@Database(
    entities = [PhotoRecord::class, ProjectEntity::class, WatermarkTemplate::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(MarktiveTypeConverters::class)
abstract class MarktiveDatabase : RoomDatabase() {
    abstract fun photoDao(): PhotoDao
    abstract fun projectDao(): ProjectDao
    abstract fun templateDao(): TemplateDao

    companion object {
        @Volatile
        private var INSTANCE: MarktiveDatabase? = null

        fun getInstance(context: Context): MarktiveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): MarktiveDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                MarktiveDatabase::class.java,
                "marktive.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            getInstance(context).templateDao().insertAllIgnore(DefaultTemplates.all)
                        }
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            getInstance(context).templateDao().insertAllIgnore(DefaultTemplates.all)
                        }
                    }
                })
                .build()
        }
    }
}
