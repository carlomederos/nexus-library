package dev.nexus.library.core.database.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.nexus.library.core.database.NexusDatabase
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.dao.RomFolderDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NexusDatabase =
        Room.databaseBuilder(context, NexusDatabase::class.java, "nexus-library.db").build()

    @Provides
    fun provideGameDao(db: NexusDatabase): GameDao = db.gameDao()

    @Provides
    fun provideRomFolderDao(db: NexusDatabase): RomFolderDao = db.romFolderDao()
}
