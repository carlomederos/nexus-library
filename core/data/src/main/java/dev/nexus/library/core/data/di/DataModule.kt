package dev.nexus.library.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.data.repository.OfflineGameRepository

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds
    abstract fun bindGameRepository(impl: OfflineGameRepository): GameRepository
}
