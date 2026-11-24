package com.example.securenotes.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.securenotes.shared.utils.SPKeys
import com.example.securenotes.shared.data.db.BackupDao
import com.example.securenotes.shared.data.db.NoteDao
import com.example.securenotes.shared.data.db.NoteDatabase
import com.example.securenotes.shared.data.db.NoteEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideNoteDatabase(
        @ApplicationContext context: Context,
        noteDaoProvider: Provider<NoteDao>
    ): NoteDatabase {
        return Room.databaseBuilder(
            context,
            NoteDatabase::class.java,
            SPKeys.DATABASE_NAME
        ).addMigrations(NoteDatabase.MIGRATION_1_2, NoteDatabase.MIGRATION_2_3, NoteDatabase.MIGRATION_3_4, NoteDatabase.MIGRATION_4_5)
        .addCallback(object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoroutineScope(Dispatchers.IO).launch {
                    noteDaoProvider.get().insertNote(NoteEntity(title = "Note 1", content = "Content 1", plainContent = "Content 1"))
                    noteDaoProvider.get().insertNote(NoteEntity(title = "Note 2", content = "Content 2", plainContent = "Content 2"))
                }
            }
        }).build()

    }

    @Provides
    fun provideNoteDao(noteDatabase: NoteDatabase): NoteDao {
        return noteDatabase.noteDao()
    }

    @Provides
    fun provideBackupDao(noteDatabase: NoteDatabase): BackupDao {
        return noteDatabase.backupDao()
    }
}
