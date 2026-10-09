package com.example.zenith.data.repository

import com.example.zenith.data.remote.AuthRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// The account whose data the app is allowed to show. An interface so tests can switch accounts.
interface CurrentOwner {
    /** UID of the signed-in account, or null when signed out. */
    val uid: Flow<String?>

    fun currentUid(): String?

    /** Name shown next to this account's leaderboard entries. */
    fun currentDisplayName(): String?
}

@Singleton
class FirebaseCurrentOwner @Inject constructor(
    private val auth: AuthRepository
) : CurrentOwner {
    override val uid: Flow<String?> = auth.currentUser.map { it?.uid }
    override fun currentUid(): String? = auth.getCurrentUser()?.uid
    override fun currentDisplayName(): String? = auth.getCurrentUser()?.displayName
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CurrentOwnerModule {
    @Binds
    abstract fun bindCurrentOwner(impl: FirebaseCurrentOwner): CurrentOwner
}
