package com.example.zenith.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Small install-wide flags (not per account): has this phone seen onboarding, and has the app
// already asked for the notification permission. Kept in DataStore, never sent anywhere.
interface OnboardingStore {
    val onboardingSeen: Flow<Boolean>
    val notificationAsked: Flow<Boolean>
    /** The guided tour is owed: set only when onboarding is finished on this install, cleared when the tour ends. */
    val tourPending: Flow<Boolean>
    suspend fun markOnboardingSeen()
    suspend fun markNotificationAsked()
    suspend fun markTourPending()
    suspend fun markTourDone()
}

class DataStoreOnboardingStore @Inject constructor(
    private val prefs: DataStore<Preferences>
) : OnboardingStore {

    override val onboardingSeen: Flow<Boolean> =
        prefs.data.map { it[ONBOARDING_SEEN] ?: false }.distinctUntilChanged()

    override val notificationAsked: Flow<Boolean> =
        prefs.data.map { it[NOTIFICATION_ASKED] ?: false }.distinctUntilChanged()

    override val tourPending: Flow<Boolean> =
        prefs.data.map { it[TOUR_PENDING] ?: false }.distinctUntilChanged()

    override suspend fun markTourPending() {
        prefs.edit { it[TOUR_PENDING] = true }
    }

    override suspend fun markTourDone() {
        prefs.edit { it[TOUR_PENDING] = false }
    }

    override suspend fun markOnboardingSeen() {
        prefs.edit { it[ONBOARDING_SEEN] = true }
    }

    override suspend fun markNotificationAsked() {
        prefs.edit { it[NOTIFICATION_ASKED] = true }
    }

    private companion object {
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val NOTIFICATION_ASKED = booleanPreferencesKey("notification_asked")
        val TOUR_PENDING = booleanPreferencesKey("tour_pending")
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PrefsModule {

    @Binds
    abstract fun bindOnboardingStore(impl: DataStoreOnboardingStore): OnboardingStore

    companion object {
        // One preferences file for the app's small local flags.
        @Provides
        @Singleton
        fun providePreferences(@ApplicationContext context: Context): DataStore<Preferences> =
            zenithPreferences { context.preferencesDataStoreFile("zenith_prefs") }
    }
}

/** The app's small preferences file. A corrupt file is replaced with empty flags instead of crashing every launch. */
fun zenithPreferences(
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    produceFile: () -> File
): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = produceFile
    )
