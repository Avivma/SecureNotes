package com.example.securenotes.features.reminder.di

import com.example.securenotes.features.reminder.data.AlarmReminderScheduler
import com.example.securenotes.features.reminder.data.ReminderRepositoryImp
import com.example.securenotes.features.reminder.domain.ReminderRepository
import com.example.securenotes.features.reminder.domain.ReminderScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
abstract class ReminderModule {
    @Singleton
    @Binds
    abstract fun bindReminderRepository(repository: ReminderRepositoryImp): ReminderRepository

    @Singleton
    @Binds
    abstract fun bindReminderScheduler(scheduler: AlarmReminderScheduler): ReminderScheduler
}
