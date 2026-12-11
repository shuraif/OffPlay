package dev.blackout.player.core.di

import android.content.ContentResolver
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.blackout.player.core.common.Clock
import dev.blackout.player.core.common.DefaultDispatcherProvider
import dev.blackout.player.core.common.DispatcherProvider
import dev.blackout.player.core.common.SystemClock
import dev.blackout.player.data.db.PlayerDatabase
import dev.blackout.player.data.db.ProgressDao
import dev.blackout.player.data.repository.LibraryRepositoryImpl
import dev.blackout.player.data.repository.ProgressRepositoryImpl
import dev.blackout.player.domain.repository.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import dev.blackout.player.domain.repository.LibraryRepository
import javax.inject.Singleton

/** Process-wide scope for single-threaded, ordered database writes that must outlive a service/screen. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideContentResolver(@ApplicationContext context: Context): ContentResolver = context.contentResolver

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.settingsDataStore

    /** Migrations are mandatory (CLAUDE.md §5.5): never add `fallbackToDestructiveMigration`. */
    @Provides
    @Singleton
    fun providePlayerDatabase(@ApplicationContext context: Context): PlayerDatabase =
        Room.databaseBuilder(context, PlayerDatabase::class.java, PlayerDatabase.NAME).build()

    @OptIn(ExperimentalCoroutinesApi::class)
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(dispatchers: DispatcherProvider): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatchers.io.limitedParallelism(1))

    @Provides
    fun provideProgressDao(db: PlayerDatabase): ProgressDao = db.progressDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds
    abstract fun bindDispatchers(impl: DefaultDispatcherProvider): DispatcherProvider

    @Binds
    abstract fun bindClock(impl: SystemClock): Clock

    @Binds
    abstract fun bindProgressRepository(impl: ProgressRepositoryImpl): ProgressRepository

    @Binds
    abstract fun bindLibraryRepository(impl: LibraryRepositoryImpl): LibraryRepository
}
