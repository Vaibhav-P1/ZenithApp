package com.example.zenith.data.local.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.zenith.domain.achievements.NewUnlocks
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Per account: which achievements have already had their "unlocked" moment on this phone.
// Kept in the app's local preferences, never sent anywhere.
interface AchievementSeenStore {
    /** null when nothing has been stored for [uid] yet. */
    fun seen(uid: String): Flow<Set<String>?>
    suspend fun save(uid: String, ids: Set<String>)

    /** Forgets this account's record (account deletion). */
    suspend fun clear(uid: String)
}

class DataStoreAchievementSeenStore @Inject constructor(
    private val prefs: DataStore<Preferences>
) : AchievementSeenStore {

    override fun seen(uid: String): Flow<Set<String>?> {
        val key = stringSetPreferencesKey(NewUnlocks.seenKey(uid))
        return prefs.data.map { it[key] }.distinctUntilChanged()
    }

    override suspend fun save(uid: String, ids: Set<String>) {
        prefs.edit { it[stringSetPreferencesKey(NewUnlocks.seenKey(uid))] = ids }
    }

    override suspend fun clear(uid: String) {
        prefs.edit { it.remove(stringSetPreferencesKey(NewUnlocks.seenKey(uid))) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AchievementSeenModule {
    @Binds
    abstract fun bindAchievementSeenStore(impl: DataStoreAchievementSeenStore): AchievementSeenStore
}
