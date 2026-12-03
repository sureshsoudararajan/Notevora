package com.notevora.notely.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.notevora.notely.core.database.dao.MediaAndProductivityDao
import com.notevora.notely.core.database.dao.NoteDao
import com.notevora.notely.core.database.dao.VoiceAndSpeechDao
import com.notevora.notely.core.database.entity.AttachmentEntity
import com.notevora.notely.core.database.entity.AudioBookmarkEntity
import com.notevora.notely.core.database.entity.AudioRecordingEntity
import com.notevora.notely.core.database.entity.DrawingEntity
import com.notevora.notely.core.database.entity.FolderEntity
import com.notevora.notely.core.database.entity.NoteEntity
import com.notevora.notely.core.database.entity.NoteRevisionEntity
import com.notevora.notely.core.database.entity.NoteTagCrossRef
import com.notevora.notely.core.database.entity.OcrResultEntity
import com.notevora.notely.core.database.entity.ReminderEntity
import com.notevora.notely.core.database.entity.SearchHistoryEntity
import com.notevora.notely.core.database.entity.SpeechLanguageModelEntity
import com.notevora.notely.core.database.entity.TagEntity
import com.notevora.notely.core.database.entity.TranscriptSegmentEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        NoteEntity::class,
        NoteRevisionEntity::class,
        FolderEntity::class,
        TagEntity::class,
        NoteTagCrossRef::class,
        AudioRecordingEntity::class,
        TranscriptSegmentEntity::class,
        AudioBookmarkEntity::class,
        DrawingEntity::class,
        OcrResultEntity::class,
        AttachmentEntity::class,
        ReminderEntity::class,
        SearchHistoryEntity::class,
        SpeechLanguageModelEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class NotelyDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun voiceAndSpeechDao(): VoiceAndSpeechDao
    abstract fun mediaAndProductivityDao(): MediaAndProductivityDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE folders ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE folders ADD COLUMN trashedAtMs INTEGER")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_folders_isTrashed ON folders(isTrashed)")
        }
    }

    @Provides
    @Singleton
    fun provideNotelyDatabase(@ApplicationContext context: Context): NotelyDatabase =
        Room.databaseBuilder(context, NotelyDatabase::class.java, "notely_encrypted_vault.db")
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()

    @Provides
    fun provideNoteDao(db: NotelyDatabase): NoteDao = db.noteDao()

    @Provides
    fun provideVoiceAndSpeechDao(db: NotelyDatabase): VoiceAndSpeechDao = db.voiceAndSpeechDao()

    @Provides
    fun provideMediaAndProductivityDao(db: NotelyDatabase): MediaAndProductivityDao = db.mediaAndProductivityDao()
}
