package com.example.securenotes.features.applock.di

import com.example.securenotes.features.applock.data.PatternStoreImp
import com.example.securenotes.features.applock.domain.PatternLock
import com.example.securenotes.features.applock.domain.PatternStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
abstract class AppLockModule {
    @Singleton
    @Binds
    abstract fun bindPatternStore(store: PatternStoreImp): PatternStore

    companion object {
        @Provides
        fun provideClock(): PatternLock.Clock = PatternLock.Clock { System.currentTimeMillis() }
    }
}
