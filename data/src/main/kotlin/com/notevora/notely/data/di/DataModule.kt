package com.notevora.notely.data.di

import com.notevora.notely.core.common.DefaultDispatcherProvider
import com.notevora.notely.core.common.DispatcherProvider
import com.notevora.notely.data.repository.DrawingOcrAttachmentRepositoryImpl
import com.notevora.notely.data.repository.NoteRepositoryImpl
import com.notevora.notely.data.repository.PreferencesRepositoryImpl
import com.notevora.notely.data.repository.ProductivityRepositoryImpl
import com.notevora.notely.data.repository.SecurityAndBackupRepositoryImpl
import com.notevora.notely.data.repository.VoiceAndSpeechRepositoryImpl
import com.notevora.notely.domain.repository.DrawingOcrAttachmentRepository
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.PreferencesRepository
import com.notevora.notely.domain.repository.ProductivityRepository
import com.notevora.notely.domain.repository.SecurityAndBackupRepository
import com.notevora.notely.domain.repository.VoiceAndSpeechRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(impl: DefaultDispatcherProvider): DispatcherProvider

    @Binds
    @Singleton
    abstract fun bindNoteRepository(impl: NoteRepositoryImpl): NoteRepository

    @Binds
    @Singleton
    abstract fun bindVoiceAndSpeechRepository(impl: VoiceAndSpeechRepositoryImpl): VoiceAndSpeechRepository

    @Binds
    @Singleton
    abstract fun bindDrawingOcrAttachmentRepository(impl: DrawingOcrAttachmentRepositoryImpl): DrawingOcrAttachmentRepository

    @Binds
    @Singleton
    abstract fun bindProductivityRepository(impl: ProductivityRepositoryImpl): ProductivityRepository

    @Binds
    @Singleton
    abstract fun bindSecurityAndBackupRepository(impl: SecurityAndBackupRepositoryImpl): SecurityAndBackupRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: PreferencesRepositoryImpl): PreferencesRepository
}
