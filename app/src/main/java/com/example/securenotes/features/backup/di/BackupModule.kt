package com.example.securenotes.features.backup.di

import android.content.Context
import com.example.securenotes.backup.auth.DriveAuthManager
import com.example.securenotes.backup.auth.GoogleDriveAuthManager
import com.example.securenotes.backup.service.DriveBackupService
import com.example.securenotes.backup.service.GoogleDriveBackupService
import com.example.securenotes.backup.store.BackupPrefs
import com.example.securenotes.features.backup.data.local.AndroidConnectionInfo
import com.example.securenotes.features.backup.data.local.RoomLocalBackupStore
import com.example.securenotes.features.backup.data.remote.DriveAccountRepositoryImp
import com.example.securenotes.features.backup.domain.repository.DriveAccountRepository
import com.example.securenotes.features.backup.data.remote.DriveRemoteBackupStore
import com.example.securenotes.features.backup.domain.repository.ConnectionInfo
import com.example.securenotes.features.backup.domain.repository.LocalBackupStore
import com.example.securenotes.features.backup.domain.repository.RemoteBackupStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
abstract class BackupModule {

    @Binds
    abstract fun bindLocalBackupStore(store: RoomLocalBackupStore): LocalBackupStore

    @Binds
    abstract fun bindConnectionInfo(info: AndroidConnectionInfo): ConnectionInfo

    @Singleton
    @Binds
    abstract fun bindDriveAccountRepository(repo: DriveAccountRepositoryImp): DriveAccountRepository

    @Singleton
    @Binds
    abstract fun bindRemoteBackupStore(store: DriveRemoteBackupStore): RemoteBackupStore

    /** The :backup module has no Hilt; its classes are created here. */
    companion object {
        @Provides
        @Singleton
        fun provideBackupPrefs(@ApplicationContext context: Context): BackupPrefs = BackupPrefs(context)

        @Provides
        @Singleton
        fun provideDriveAuthManager(
            @ApplicationContext context: Context,
            prefs: BackupPrefs,
        ): DriveAuthManager = GoogleDriveAuthManager(context, prefs)

        @Provides
        @Singleton
        fun provideDriveBackupService(auth: DriveAuthManager, prefs: BackupPrefs): DriveBackupService =
            GoogleDriveBackupService(auth, prefs)
    }
}
