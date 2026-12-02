package com.example.zenith.data.remote.backup

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// Accounts whose backup restore was REFUSED by the cloud (permission denied or another hard
// failure, for example while the new security rules are not deployed yet). Things that wait for a
// restore (the leaderboard baseline, the "achievement unlocked" check) treat such an account like a
// restored one, so a refused backup can never stop the rest of the app. Offline does not block: the
// restore is simply still pending. In memory only; the next sync run sets it again if it still applies.
@Singleton
class BackupGate @Inject constructor() {
    private val _blocked = MutableStateFlow<Set<String>>(emptySet())
    val blocked: StateFlow<Set<String>> = _blocked.asStateFlow()

    fun block(uid: String) = _blocked.update { it + uid }

    fun unblock(uid: String) = _blocked.update { it - uid }

    fun isBlocked(uid: String): Boolean = uid in _blocked.value
}
