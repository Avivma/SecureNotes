package com.example.securenotes.features.recordings.di

import com.example.securenotes.features.recordings.data.RecordingRepositoryImp
import com.example.securenotes.features.recordings.domain.RecordingRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
abstract class RecordingsModule {
    @Singleton
    @Binds
    abstract fun bindRecordingRepository(repository: RecordingRepositoryImp): RecordingRepository
}
