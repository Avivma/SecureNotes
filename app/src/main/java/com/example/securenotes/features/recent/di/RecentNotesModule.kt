package com.example.securenotes.features.recent.di

import com.example.securenotes.features.recent.data.RecentNotesRepositoryImp
import com.example.securenotes.features.recent.domain.repository.RecentNotesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
abstract class RecentNotesModule {
    @Singleton
    @Binds
    abstract fun bindRecentNotesRepository(impl: RecentNotesRepositoryImp): RecentNotesRepository
}
