package com.example.securenotes.features.allnotes.di

import com.example.securenotes.features.allnotes.data.AllNotesRepositoryImp
import com.example.securenotes.features.allnotes.domain.repository.AllNotesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
abstract class AllNotesModule {
    @Singleton
    @Binds
    abstract fun bindAllNotesRepository(impl: AllNotesRepositoryImp): AllNotesRepository
}
