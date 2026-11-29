package com.example.di

import android.content.Context
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CareLocalRepository
import com.example.data.repository.DeviceRepository
import com.example.util.AudioMessageManager
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** One instance of each repository for the whole app (screens, services and receivers). */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun userPreferences(@ApplicationContext context: Context) = UserPreferencesRepository(context)

    @Provides @Singleton
    fun authRepository() = AuthRepository()

    @Provides @Singleton
    fun deviceRepository() = DeviceRepository()

    @Provides @Singleton
    fun localRepository(@ApplicationContext context: Context) = CareLocalRepository(context)

    /** Not a singleton: each screen model owns one and releases it when cleared. */
    @Provides
    fun audioMessageManager(@ApplicationContext context: Context) = AudioMessageManager(context)
}

/**
 * For classes Hilt cannot inject into directly: broadcast receivers, the SOS widget
 * and plain objects.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppEntryPoint {
    fun userPreferences(): UserPreferencesRepository
    fun deviceRepository(): DeviceRepository
}

fun Context.appGraph(): AppEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, AppEntryPoint::class.java)
