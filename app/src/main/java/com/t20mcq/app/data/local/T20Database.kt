package com.t20mcq.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.t20mcq.app.data.local.dao.T20Dao
import com.t20mcq.app.data.local.entity.BlogEntity
import com.t20mcq.app.data.local.entity.CategoryEntity
import com.t20mcq.app.data.local.entity.CategorySubjectEntity
import com.t20mcq.app.data.local.entity.ChapterEntity
import com.t20mcq.app.data.local.entity.McqQuestionEntity
import com.t20mcq.app.data.local.entity.ModelTestEntity
import com.t20mcq.app.data.local.entity.ModelTestQuestionEntity
import com.t20mcq.app.data.local.entity.NoteEntity
import com.t20mcq.app.data.local.entity.OfflineAttemptEntity
import com.t20mcq.app.data.local.entity.QuestionBankEntity
import com.t20mcq.app.data.local.entity.QuestionBankQuestionEntity
import com.t20mcq.app.data.local.entity.SubjectEntity

@Database(
    entities = [
        CategoryEntity::class,
        SubjectEntity::class,
        CategorySubjectEntity::class,
        ChapterEntity::class,
        McqQuestionEntity::class,
        NoteEntity::class,
        ModelTestEntity::class,
        ModelTestQuestionEntity::class,
        QuestionBankEntity::class,
        QuestionBankQuestionEntity::class,
        BlogEntity::class,
        OfflineAttemptEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class T20Database : RoomDatabase() {
    abstract fun dao(): T20Dao

    companion object {
        @Volatile
        private var INSTANCE: T20Database? = null

        fun getInstance(context: Context): T20Database {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    T20Database::class.java,
                    "t20mcq_offline.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
