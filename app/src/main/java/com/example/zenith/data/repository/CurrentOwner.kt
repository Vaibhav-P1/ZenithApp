package com.example.zenith.data.repository

import com.example.zenith.data.remote.AuthGateway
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

// The signed-in account from whichever sign-in the build uses (Firebase, or the demo account).
@Singleton
class AuthCurrentOwner @Inject constructor(
    private val auth: AuthGateway
) : CurrentOwner {
    override val uid: Flow<String?> = auth.currentUser.map { it?.uid }
    override fun currentUid(): String? = auth.signedInUser()?.uid
    override fun currentDisplayName(): String? = auth.signedInUser()?.displayName
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CurrentOwnerModule {
    @Binds
    abstract fun bindCurrentOwner(impl: AuthCurrentOwner): CurrentOwner
}
