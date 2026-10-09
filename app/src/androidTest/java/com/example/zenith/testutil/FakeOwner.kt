package com.example.zenith.testutil

import com.example.zenith.data.repository.CurrentOwner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A signed-in account that tests can switch (null = signed out). */
class FakeOwner(initial: String? = null, var displayName: String? = "Test User") : CurrentOwner {
    private val state = MutableStateFlow(initial)
    override val uid: Flow<String?> = state
    override fun currentUid(): String? = state.value
    override fun currentDisplayName(): String? = displayName
    fun signIn(uid: String?) { state.value = uid }
}
