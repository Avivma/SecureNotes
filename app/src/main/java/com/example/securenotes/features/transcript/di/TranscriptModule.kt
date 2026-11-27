package com.example.securenotes.features.transcript.di

import com.example.securenotes.features.transcript.data.GeminiRecordingAi
import com.example.securenotes.features.transcript.data.KeystoreAiKeyStore
import com.example.securenotes.features.transcript.data.RoomRecordingTextRepository
import com.example.securenotes.features.transcript.domain.AiKeyStore
import com.example.securenotes.features.transcript.domain.RecordingAi
import com.example.securenotes.features.transcript.domain.RecordingTextRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@InstallIn(SingletonComponent::class)
@Module
abstract class TranscriptModule {
    @Binds
    abstract fun bindRecordingAi(ai: GeminiRecordingAi): RecordingAi

    @Binds
    abstract fun bindAiKeyStore(store: KeystoreAiKeyStore): AiKeyStore

    @Binds
    abstract fun bindRecordingTextRepository(repository: RoomRecordingTextRepository): RecordingTextRepository
}
